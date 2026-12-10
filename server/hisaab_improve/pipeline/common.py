"""Shared pieces of the pipeline: identifiers, small storage helpers, the train/eval split.

Two stores, both private:
- raw: what the upload service received (incoming/<install>/<batch>.zip sealed, .json receipt;
  deleted/<install> tombstones);
- work: the pipeline's own state, opened and checked:

    index/<install>.jsonl            every kept exchange of one phone (text and metadata)
    audio/<install>/<id>.wav         its voice clips
    state/ingested/<install>/<batch> batches already read
    state/quarantine.json            phones held back from training, and why
    state/cleared.json               phones a person checked and released
    state/install_splits.json        legacy split assignments retained for migration provenance
    state/install_splits_v2.json     language-aware, persistent, exclusive phone assignments
    state/labels.jsonl               labels a person accepted
    state/aml.json                   snapshots registered as Azure ML data assets
    snapshots/<id>/...               frozen exports (see export.py); snapshots/latest names the newest
    reports/<id>.md, reports/latest.md
    audit/<time>.json                one record per run: counts only
"""
from __future__ import annotations

import hashlib
import itertools
import json
import re
import unicodedata
from datetime import datetime, timezone

LANGS = ("hi", "or", "te", "kn", "ta", "en")
SAMPLE_ID = re.compile(r"^[0-9a-f]{16}$")
INSTALL_ID = re.compile(r"^i[0-9a-f]{24}$")
OUTCOMES = {"answered", "not_understood", "saved", "corrected", "rejected", "dismissed", "confirm"}
# Versions of the "Help improve HisaabSaathi?" question this pipeline knows (Improve.CONSENT_VERSION).
KNOWN_CONSENT = {1, 2, 3}  # 3: on by default from app 0.9.12, told once, can be turned off
# From this version on, the worker's yes also covers weekly counts (core/Usage.kt in the app).
COUNTS_FROM_CONSENT = 2
WEEK = re.compile(r"^20\d\d-W(0[1-9]|[1-4]\d|5[0-3])$")
# What the app counts each week (Usage.Event); nothing else is kept.
USAGE_KEYS = {
    "entries_saved", "entries_by_voice", "entries_typed", "entries_from_photo", "entries_fixed_before_saving",
    "said_wrong", "entries_edited_later", "entries_deleted", "questions_answered", "not_understood",
    "photos_taken", "evidence_packs_shared", "reports_shared", "days_used",
}


def now() -> datetime:
    return datetime.now(timezone.utc)


def stamp(t: datetime | None = None) -> str:
    return (t or now()).strftime("%Y%m%dT%H%M%SZ")


def read_bytes(store, key: str) -> bytes | None:
    return b"".join(store.chunks(key)) if store.exists(key) else None


def read_json(store, key: str, default):
    b = read_bytes(store, key)
    return json.loads(b) if b is not None else default


def write_json(store, key: str, obj) -> None:
    store.put(key, json.dumps(obj, ensure_ascii=False, indent=1, sort_keys=True).encode())


def read_jsonl(store, key: str) -> list[dict]:
    b = read_bytes(store, key)
    return [json.loads(l) for l in b.decode("utf-8").splitlines() if l.strip()] if b else []


def jsonl(rows) -> bytes:
    return "".join(json.dumps(r, ensure_ascii=False, sort_keys=True) + "\n" for r in rows).encode()


def norm(text: str) -> str:
    t = unicodedata.normalize("NFC", text).lower()
    return re.sub(r"\s+", " ", re.sub(r"[^\w\s]", " ", t)).strip()


SPLIT_REGISTRY = "state/install_splits_v2.json"
LEGACY_SPLIT_REGISTRY = "state/install_splits.json"


def _split_score(assignments: dict[str, str], language_counts: dict[str, dict[str, int]],
                 preferred: dict[str, str]) -> tuple:
    """Lower is better: language coverage, phone balance, singleton training, then stability."""
    train_n = sum(v == "train" for v in assignments.values())
    eval_n = sum(v == "eval" for v in assignments.values())
    missing_coverage = 0
    single_language_in_eval = 0
    clip_imbalance = 0.0
    for lang in LANGS:
        contributors = [i for i, counts in language_counts.items() if counts.get(lang, 0) > 0]
        train_clips = sum(language_counts.get(i, {}).get(lang, 0) for i, split in assignments.items() if split == "train")
        eval_clips = sum(language_counts.get(i, {}).get(lang, 0) for i, split in assignments.items() if split == "eval")
        if len(contributors) >= 2:
            if not train_clips or not eval_clips:
                missing_coverage += 1
            total = train_clips + eval_clips
            if total:
                clip_imbalance += abs(train_clips - eval_clips) / total
        elif len(contributors) == 1 and eval_clips:
            # A language with only one contributing phone must remain trainable; it cannot
            # provide an independent installation-level evaluation set yet.
            single_language_in_eval += 1
    moves = sum(1 for i, split in assignments.items()
                if i in preferred and preferred[i] in ("train", "eval") and preferred[i] != split)
    return (missing_coverage, abs(train_n - eval_n), single_language_in_eval, moves,
            round(clip_imbalance, 12), -eval_n, hashlib.sha256("|".join(sorted(i for i, s in assignments.items() if s == "eval")).encode()).hexdigest())


def _initial_language_split(install_ids: list[str], language_counts: dict[str, dict[str, int]],
                            preferred: dict[str, str]) -> dict[str, str]:
    """Find a language-stratified split. Exact search is cheap for small pilot-sized fleets."""
    ids = sorted(install_ids)
    if not ids:
        return {}
    if len(ids) == 1:
        return {ids[0]: "train"}
    if len(ids) <= 16:
        best_score = None
        best = None
        # Enumerate every partition once; unlike clip-level splitting, phones never cross sides.
        for eval_size in range(1, len(ids)):
            for eval_ids in itertools.combinations(ids, eval_size):
                eval_set = set(eval_ids)
                candidate = {i: ("eval" if i in eval_set else "train") for i in ids}
                score = _split_score(candidate, language_counts, preferred)
                if best_score is None or score < best_score:
                    best_score, best = score, candidate
        return best

    # Larger fleets use deterministic greedy initialization followed by improving swaps.
    # Rare-language phones are placed first so they influence the split before common phones.
    def rarity(i):
        langs = [lang for lang in LANGS if language_counts.get(i, {}).get(lang, 0)]
        return (min((sum(1 for j in ids if language_counts.get(j, {}).get(lang, 0)) for lang in langs), default=99),
                -sum(language_counts.get(i, {}).values()), i)
    ordered = sorted(ids, key=rarity)
    result = {}
    for i in ordered:
        choices = []
        for split in ("train", "eval"):
            candidate = {**result, i: split}
            # Partial assignments are scored for coverage and size; ties are deterministic.
            choices.append((_split_score(candidate, language_counts, preferred), split))
        result[i] = min(choices)[1]
    improved = True
    while improved:
        improved = False
        current = _split_score(result, language_counts, preferred)
        for train_id in sorted(i for i, s in result.items() if s == "train"):
            for eval_id in sorted(i for i, s in result.items() if s == "eval"):
                candidate = dict(result)
                candidate[train_id], candidate[eval_id] = "eval", "train"
                score = _split_score(candidate, language_counts, preferred)
                if score < current:
                    result, current, improved = candidate, score, True
                    break
            if improved:
                break
    return result


def split_assignments(work, install_ids: list[str],
                      language_counts: dict[str, dict[str, int]] | None = None) -> dict[str, str]:
    """Assign whole installations after inspecting all indexed audio and its language.

    On the first v2 run, all known installations are rebalanced together using the complete
    language inventory. Later arrivals are assigned without moving existing v2 assignments.
    A language with >=2 contributing installations is represented on both sides whenever
    feasible. A sole contributor is preferentially kept in train, subject to the overall phone
    balance. The old registry is used only as a stability preference on migration.
    """
    language_counts = language_counts or {}
    ids = sorted(set(install_ids))
    registry = read_json(work, SPLIT_REGISTRY, {})
    if isinstance(registry, dict) and isinstance(registry.get("assignments"), dict):
        assignments = {str(k): v for k, v in registry["assignments"].items()
                       if v in ("train", "eval") and k in ids}
        preferred = dict(assignments)
    else:
        assignments = {}
        legacy = read_json(work, LEGACY_SPLIT_REGISTRY, {})
        preferred = ({str(k): v for k, v in legacy.items() if v in ("train", "eval")}
                     if isinstance(legacy, dict) else {})

    if not assignments:
        assignments = _initial_language_split(ids, language_counts, preferred)
    else:
        # Keep existing assignments fixed. Add new phones in rare-language-first order and
        # choose the side that best restores language coverage and balance.
        new_ids = [i for i in ids if i not in assignments]
        def rarity(i):
            langs = [lang for lang in LANGS if language_counts.get(i, {}).get(lang, 0)]
            return (min((sum(1 for j in ids if language_counts.get(j, {}).get(lang, 0)) for lang in langs), default=99),
                    -sum(language_counts.get(i, {}).values()), i)
        for install in sorted(new_ids, key=rarity):
            choices = []
            for split in ("train", "eval"):
                candidate = {**assignments, install: split}
                choices.append((_split_score(candidate, language_counts, preferred), split))
            assignments[install] = min(choices)[1]

    # Persist the v2 registry separately. The old registry remains available as migration
    # provenance and is never silently overwritten with a different schema.
    write_json(work, SPLIT_REGISTRY, {
        "version": 2,
        "policy": "language_aware_installation_level_v2",
        "assignments": assignments,
    })
    return assignments


def installs(work) -> list[str]:
    return sorted(k[len("index/"):-len(".jsonl")] for k in work.keys("index/") if k.endswith(".jsonl"))
