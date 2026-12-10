"""Screens phones, then freezes what training and testing may use into a snapshot.

snapshots/<id>/
    manifest.json        what is in it: phones, counts, thresholds, code version
    train/ and eval/     cases.jsonl, to_label.jsonl, asr_manifest.jsonl (eval = held-out phones)
    agent/               what an AI agent may read: train only, text only, no phone ids
    report.md            where the app fails, per language

A snapshot is never changed. If a phone in it asks for deletion, the whole snapshot is
retired (ingest.purge) and the next run makes a new one without it.
"""
from __future__ import annotations

import hashlib
import os
import re
from collections import Counter, defaultdict

from .. import __version__
from ..storage import delete_prefix
from .common import LANGS, installs, jsonl, norm, now, read_bytes, read_json, read_jsonl, split_assignments, stamp, write_json
from .screening import THRESHOLDS, phone_flags, shared_recordings

PER_PHONE_CAP = 300  # no single phone may make up much of what the app learns from
KEEP_SNAPSHOTS = 7
LABEL = re.compile(r"^(ASK (DAY|WEEK|MONTH|YEAR|YESTERDAY|LAST_WEEK|LAST_MONTH) (ALL|EARNED|ADVANCE|EXPENSE|DUE|MIN_WAGE)"
                   r"|TALK [A-Z_]+|NONE|ENTRY (WORK|ADVANCE|EXPENSE|WAGE_RECEIVED|WAGE_DUE)\b.*)$")
FAILED = ("not_understood", "rejected", "corrected", "dismissed")


def screen(work) -> dict:
    """Updates the quarantine list. Returns {install: reasons} for phones held back now."""
    by_install = {i: read_jsonl(work, f"index/{i}.jsonl") for i in installs(work)}
    shared = shared_recordings(by_install)
    quarantine = read_json(work, "state/quarantine.json", {})
    cleared = read_json(work, "state/cleared.json", {})
    for install, rows in by_install.items():
        reasons = phone_flags(rows, shared)
        if reasons and install not in quarantine:
            quarantine[install] = {"reasons": reasons, "since": now().isoformat(timespec="seconds")}
        elif reasons:
            quarantine[install]["reasons"] = reasons
        elif install in quarantine:
            del quarantine[install]
    write_json(work, "state/quarantine.json", quarantine)
    return {i: q["reasons"] for i, q in quarantine.items() if i not in cleared}


def _rank(sample_id: str) -> str:
    return hashlib.sha256(sample_id.encode()).hexdigest()


def snapshot(work, held_back: dict) -> dict:
    labels = {l["id"]: l for l in read_jsonl(work, "state/labels.jsonl")}
    out = {s: {"cases": [], "to_label": [], "asr_manifest": []} for s in ("train", "eval")}
    agent = {"cases": [], "to_label": []}
    included, counts = [], Counter()
    rows_by_install = {}
    language_counts = defaultdict(Counter)
    for install in installs(work):
        if install in held_back:
            counts["phones_held_back"] += 1
            continue
        rows = sorted(read_jsonl(work, f"index/{install}.jsonl"), key=lambda r: _rank(r["id"]))[:PER_PHONE_CAP]
        if not rows:
            continue
        rows_by_install[install] = rows
        included.append(install)
        for r in rows:
            lang = r.get("lang")
            if lang not in LANGS or not r.get("audio_sha256") or r.get("quality") != "good":
                continue
            # Split using every quality-approved recording so language coverage reflects
            # the actual audio inventory. Transcript trust is tracked separately below and
            # remains a training gate in hf_test_sync.py for Indic languages.
            language_counts[install][lang] += 1
    assignments = split_assignments(work, included, language_counts)
    for install in included:
        rows = rows_by_install[install]
        split = assignments[install]
        for r in rows:
            base = {"id": r["id"], "lang": r["lang"], "text": r["heard"]}
            o, case = r["outcome"], None
            if r["id"] in labels:
                case = {**base, "expect": labels[r["id"]]["label"], "gate": True, "why": "label checked by a person"}
            elif o == "saved":
                case = {**base, "expect": r["understood"], "gate": True, "why": "worker saved it as understood"}
            elif o == "corrected" and r.get("kept"):
                case = {**base, "expect": "ENTRY " + r["kept"], "gate": False, "why": "worker fixed it"}
            elif o == "answered" and not r["understood"].startswith("MODEL"):
                case = {**base, "expect": r["understood"], "gate": False, "why": "answered, not confirmed"}
            if case:
                out[split]["cases"].append(case)
                if split == "train":
                    agent["cases"].append({k: case[k] for k in ("id", "lang", "text", "expect", "gate")})
            elif o in ("not_understood", "rejected"):
                item = {**base, "understood": r["understood"], "outcome": o}
                out[split]["to_label"].append(item)
                if split == "train":
                    agent["to_label"].append(item)
            if r.get("audio_sha256") and r.get("quality") == "good":
                trust = "confirmed" if o in ("saved", "confirm") else "unverified"
                out[split]["asr_manifest"].append({
                    "id": r["id"], "audio_filepath": f"audio/{install}/{r['id']}.wav", "duration": r.get("audioSeconds", 0),
                    "text": r["heard"], "lang": r["lang"], "trust": trust, "engine": r.get("engine", ""),
                })
            counts[f"{split}_exchanges"] += 1
    sid = f"{stamp()}-{os.urandom(2).hex()}"  # time first, so names sort in order; unique even within a second
    base = f"snapshots/{sid}/"
    for split, files in out.items():
        for name, rows in files.items():
            work.put(f"{base}{split}/{name}.jsonl", jsonl(rows))
            counts[f"{split}_{name}"] = len(rows)
    for name, rows in agent.items():
        work.put(f"{base}agent/{name}.jsonl", jsonl(rows))
    # Explicit phone and language counts make it possible to distinguish a missing
    # evaluation phone from clips excluded by language/trust/audio-quality filters.
    language_coverage = {}
    for split in ("train", "eval"):
        counts[f"{split}_phones"] = sum(1 for i in included if assignments[i] == split)
        split_rows = [r for r in out[split]["asr_manifest"]]
        lang_counts = Counter(r["lang"] for r in split_rows)
        confirmed_counts = Counter(r["lang"] for r in split_rows if r.get("trust") == "confirmed")
        for lang in LANGS:
            counts[f"{split}_asr_{lang}"] = lang_counts[lang]
            counts[f"{split}_asr_phones_{lang}"] = len({
                i for i in included if assignments[i] == split and language_counts[i].get(lang, 0)
            })
            counts[f"{split}_confirmed_asr_{lang}"] = confirmed_counts[lang]
    for lang in LANGS:
        train_clips = sum(language_counts[i].get(lang, 0) for i in included if assignments[i] == "train")
        eval_clips = sum(language_counts[i].get(lang, 0) for i in included if assignments[i] == "eval")
        train_phones = sum(1 for i in included if assignments[i] == "train" and language_counts[i].get(lang, 0))
        eval_phones = sum(1 for i in included if assignments[i] == "eval" and language_counts[i].get(lang, 0))
        train_confirmed = sum(1 for r in out["train"]["asr_manifest"]
                              if r["lang"] == lang and r.get("trust") == "confirmed")
        eval_confirmed = sum(1 for r in out["eval"]["asr_manifest"]
                             if r["lang"] == lang and r.get("trust") == "confirmed")
        # Indic publication uses confirmed transcripts; English keeps its existing audio path.
        eval_publish_clips = eval_confirmed if lang != "en" else eval_clips
        language_coverage[lang] = {
            "train_phones": train_phones, "eval_phones": eval_phones,
            "train_eligible_clips": train_clips, "eval_eligible_clips": eval_clips,
            "train_confirmed_clips": train_confirmed, "eval_confirmed_clips": eval_confirmed,
            "independent_eval_minimum": 25,
            "independent_eval_ready": eval_publish_clips >= 25 and eval_phones >= 1,
        }
    manifest = {
        "snapshot": sid, "created_at": now().isoformat(timespec="seconds"), "code_version": __version__,
        "installs": included, "split_policy": "language_aware_installation_level_v2",
        "split_assignments": {i: assignments[i] for i in included},
        "language_coverage": language_coverage,
        "counts": dict(counts), "per_phone_cap": PER_PHONE_CAP, "thresholds": THRESHOLDS,
    }
    write_json(work, f"{base}manifest.json", manifest)
    work.put(f"{base}report.md", report(work, included, held_back).encode())
    work.put(f"{base}agent/report.md", report(work, [i for i in included if assignments[i] == "train"], held_back, quotes=True).encode())
    work.put("snapshots/latest", sid.encode())
    # Keep the newest few; older snapshots are deleted.
    ids = sorted({k.split("/")[1] for k in work.keys("snapshots/") if k.count("/") >= 2})
    for old in ids[:-KEEP_SNAPSHOTS]:
        delete_prefix(work, f"snapshots/{old}/")
    return manifest


def report(work, included: list[str], held_back: dict, quotes: bool = True) -> str:
    rows = [r for i in included for r in read_jsonl(work, f"index/{i}.jsonl")]
    by_lang = defaultdict(list)
    for r in rows:
        by_lang[r["lang"]].append(r)
    lines = ["# Where the app fails", "", f"{len(rows)} exchanges from {len(included)} phones; "
             f"{len(held_back)} phones held back for a person to check.", "",
             "| Language | Exchanges | With voice | Answered | Saved | Fixed | Said wrong | Not understood | Closed | Failure rate |",
             "|---|---|---|---|---|---|---|---|---|---|"]
    for lang in sorted(by_lang):
        ss = [s for s in by_lang[lang] if s["outcome"] != "confirm"]
        c = Counter(s["outcome"] for s in ss)
        fail = sum(c[o] for o in FAILED)
        lines.append(f"| {lang} | {len(ss)} | {sum(1 for s in ss if s.get('audio_sha256'))} | {c['answered']} | {c['saved']} | "
                     f"{c['corrected']} | {c['rejected']} | {c['not_understood']} | {c['dismissed']} | {fail * 100 // max(len(ss), 1)}% |")
    lines.append("")
    if held_back:
        why = Counter(r for reasons in held_back.values() for r in reasons)
        lines += ["## Phones held back", ""] + [f"- {n}: {r}" for r, n in why.most_common()] + [""]
    if quotes:
        for lang in sorted(by_lang):
            lines += [f"## {lang}", ""]
            for outcome, title in (("not_understood", "Not understood"), ("rejected", "Worker said it was wrong"), ("corrected", "Worker fixed it")):
                groups = defaultdict(list)
                for s in by_lang[lang]:
                    if s["outcome"] == outcome:
                        groups[norm(s["heard"])].append(s)
                if not groups:
                    continue
                lines += [f"### {title} ({sum(map(len, groups.values()))})", ""]
                for _, ss in sorted(groups.items(), key=lambda kv: -len(kv[1]))[:30]:
                    s = ss[0]
                    extra = f" → kept `{s.get('kept')}`" if outcome == "corrected" else ""
                    lines.append(f"- {len(ss)}× “{s['heard']}” — understood `{s['understood']}`{extra}")
                lines.append("")
    return "\n".join(lines) + "\n"


# A week is shown only when at least this many phones sent counts for it, so no single phone shows.
MIN_PHONES_PER_WEEK = 3


def usage_report(work) -> tuple[str, str]:
    """Weekly use across all phones that agreed: totals and the share of entries the app got wrong.
    No phone ids; weeks with fewer than MIN_PHONES_PER_WEEK phones are left out."""
    from .common import USAGE_KEYS

    weeks = defaultdict(list)
    for key in work.keys("usage/"):
        for week, counts in read_json(work, key, {}).items():
            weeks[week].append(counts)
    cols = sorted(USAGE_KEYS)
    csv_lines = [",".join(["week", "phones"] + cols)]
    md = ["# Use per week", "", "Weekly counts from phones whose worker agreed to help improve the app. Numbers only; "
          f"a week shows when at least {MIN_PHONES_PER_WEEK} phones sent counts.", "",
          "| Week | Phones | Entries saved | Fixed before saving | Said wrong | Edited later | Questions | Not understood | Days used per phone |",
          "|---|---|---|---|---|---|---|---|---|"]
    for week in sorted(weeks):
        rows = weeks[week]
        if len(rows) < MIN_PHONES_PER_WEEK:
            continue
        total = {c: sum(r.get(c, 0) for r in rows) for c in cols}
        csv_lines.append(",".join([week, str(len(rows))] + [str(total[c]) for c in cols]))
        saved = max(total["entries_saved"], 1)
        md.append(f"| {week} | {len(rows)} | {total['entries_saved']} | {total['entries_fixed_before_saving']} "
                  f"({total['entries_fixed_before_saving'] * 100 // saved}%) | {total['said_wrong']} | {total['entries_edited_later']} | "
                  f"{total['questions_answered']} | {total['not_understood']} | {total['days_used'] / len(rows):.1f} |")
    return "\n".join(md) + "\n", "\n".join(csv_lines) + "\n"


def export(work) -> dict:
    held_back = screen(work)
    m = snapshot(work, held_back)
    work.put("reports/latest.md", read_bytes(work, f"snapshots/{m['snapshot']}/report.md") or b"")
    md, csv = usage_report(work)
    work.put("reports/usage.md", md.encode())
    work.put("reports/usage.csv", csv.encode())
    return m
