# /// script
# requires-python = ">=3.10"
# dependencies = [
#   "huggingface_hub>=0.35",
#   "cryptography",
#   "numpy",
#   "soundfile",
#   "pyyaml",
#   "sentencepiece",
#   "torch",
#   "nemo_toolkit[asr]",
# ]
# ///
"""TEST-ONLY: an internal-pilot pipeline that runs entirely on Hugging Face.

No Azure and no GitHub at run time: the audio comes from a Hugging Face dataset repo, the code
comes from a Hugging Face dataset repo, training runs on Hugging Face Jobs, and the model is
published to a Hugging Face model repo. For the ~10-person pilot on team or synthetic
recordings only; docs/testing/hf-direct-pipeline.md says why this must not serve real workers.
Nothing here changes the production pipeline (pipeline/nightly.py), which still runs on Azure.

Each run:
  1. Downloads this repository's `server/` and `android/tools/` from CODE_REPO, because a job is
     handed only this one file. Everything below then runs from that copy.
  2. Mirrors every `incoming/` and `deleted/` file in AUDIO_REPO onto local disk, in the exact
     layout the real `raw` store uses.
  3. Calls the UNMODIFIED ingest() and export(): same screening, same consent and quarantine
     checks, same train/eval split as production. Batches stay HSE1-sealed until this point and
     are opened with the team's existing key (HISAAB_PRIVATE_KEYS_B64).
  4. Builds train.jsonl / dev.jsonl from worker-confirmed Indic recordings and runs train2.py.
     Small same-phone holdouts are candidate-only and are never used to publish.
  5. Publishes an Indic model only when enough independent held-out clips exist and fine-tuning
     beats the untouched checkpoint on that same evaluation split. English keeps its existing
     Parakeet path and baseline gate.

Secrets (Hugging Face Job secrets, never in the APK):
    HF_TOKEN                 write access to AUDIO_REPO, CODE_REPO and MODEL_REPO
    HISAAB_PRIVATE_KEYS_B64  the team's existing upload-decryption key (see ../crypto.py)
    HISAAB_MODEL_KEY_PEM     the team's existing model-signing key (model_manifest.py new-key)
Env: AUDIO_REPO, CODE_REPO, MODEL_REPO, HISAAB_ASR_CKPT.

MODEL_REPO must NOT be the production repo AcxelinLabs/hisaabsaathi-model. This script writes
models.json and models.json.sig, which every released phone polls weekly: pointing it at the
production repo would ship a pilot model to real users. Use a separate pilot model repo.
"""
from __future__ import annotations

import json
import io
import os
import subprocess
import re
import sys
import tempfile
import time
from pathlib import Path

from huggingface_hub import HfApi, hf_hub_download, snapshot_download

AUDIO_REPO = os.environ["AUDIO_REPO"]
MODEL_REPO = os.environ["MODEL_REPO"]
# Unset when running from a checkout, e.g. GitHub Actions.
CODE_REPO = os.environ.get("CODE_REPO", "")
HF_TOKEN = os.environ.get("HF_TOKEN")
CKPT_DIR = os.environ.get("HISAAB_ASR_CKPT", "")          # IndicConformer checkpoint
PARAKEET_CKPT_DIR = os.environ.get("HISAAB_PARAKEET_CKPT", "")  # Parakeet checkpoint (English)
# Set to the production repo to have each accepted model opened there as a pull
# request. Empty means the pilot keeps everything to itself.
PROMOTE_REPO = os.environ.get("PROMOTE_REPO", "")
# With this set, merging a promotion PR is the whole decision: the next run signs and
# publishes the manifest for whatever was merged, and phones start picking it up. Leave it
# off and merging only stages the file -- you publish the manifest yourself.
AUTO_PUBLISH_MANIFEST = os.environ.get("AUTO_PUBLISH_MANIFEST", "") == "1"
WER_TOLERANCE = float(os.environ.get("ASR_WER_TOLERANCE") or "0.01")
# Small pilot defaults: after holding out a few rows for candidate-only validation,
# 15 training clips are enough to run an experiment. These are configurable via
# repository Actions variables; they are not user/device-count requirements.
MIN_TRAIN = max(1, int(os.environ.get("ASR_MIN_TRAIN") or "15"))
PSEUDO_DEV_MIN = max(1, int(os.environ.get("ASR_PSEUDO_DEV_MIN") or "3"))
# Production/pilot-model publication requires real held-out evaluation clips.
# Pseudo-dev is useful for debugging training, never for publishing.
MIN_PUBLISH_DEV = max(1, int(os.environ.get("ASR_MIN_PUBLISH_DEV") or "25"))

PRODUCTION_MODEL_REPO = "acxelinlabs/hisaabsaathi-model"
# Languages that the app ships with (must match Packs.kt)
TRAIN_LANGS = ["hi", "or", "te", "kn", "ta", "en"]

# AI4Bharat baseline WER per language (from published benchmarks).
# Used as the first-run baseline when no previous pilot model exists.
# Fine-tuned model must beat this to be published.
BASELINE_WER = {"hi": 0.08, "or": 0.20, "te": 0.15, "kn": 0.15, "ta": 0.15, "en": 0.20}


def bootstrap() -> Path:
    """Find the rest of the code. Returns the folder holding `server/` and `android/`.

    On GitHub Actions the repository is already checked out, so use it. On a Hugging Face Job,
    which is handed this one file and nothing else, download it from CODE_REPO instead.
    """
    if not CODE_REPO:
        here = Path(__file__).resolve().parents[3]  # .../<repo>/server/hisaab_improve/pipeline
        if not (here / "android/tools/asr/train2.py").is_file():
            raise SystemExit("CODE_REPO is unset and this file is not inside a checkout")
        sys.path.insert(0, str(here / "server"))
        return here
    code = Path(snapshot_download(CODE_REPO, repo_type="dataset", token=HF_TOKEN))
    sys.path.insert(0, str(code / "server"))
    return code


def mirror_audio(dest: Path, api: HfApi, LocalStorage):
    """Downloads every incoming/ and deleted/ file into dest, matching the exact layout the real
    Azure `raw` store uses, so ingest() runs completely unmodified."""
    store = LocalStorage(str(dest), "", None)
    for path in api.list_repo_files(AUDIO_REPO, repo_type="dataset"):
        if not (path.startswith("incoming/") or path.startswith("deleted/")):
            continue
        got = hf_hub_download(AUDIO_REPO, path, repo_type="dataset", token=HF_TOKEN,
                              local_dir=str(dest))
        target = dest / path
        if Path(got).resolve() != target.resolve():
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(Path(got).read_bytes())
    return store


def restore_split_registry(api: HfApi, work) -> None:
    """Restore legacy preferences and the current language-aware split registry.

    Jobs use fresh temporary work directories, so both registries live beside sealed uploads.
    The first v2 run deliberately rebalances the complete indexed dataset using language
    coverage; later runs restore v2 and keep existing installation assignments stable.
    """
    legacy_path = "pipeline_state/install_splits.json"
    if api.file_exists(AUDIO_REPO, legacy_path, repo_type="dataset"):
        local = hf_hub_download(AUDIO_REPO, legacy_path, repo_type="dataset", token=HF_TOKEN)
        data = json.loads(Path(local).read_text())
        if not isinstance(data, dict) or any(v not in ("train", "eval") for v in data.values()):
            raise RuntimeError("invalid legacy installation split registry")
        work.put("state/install_splits.json", json.dumps(data, sort_keys=True).encode())

    v2_path = "pipeline_state/install_splits_v2.json"
    if api.file_exists(AUDIO_REPO, v2_path, repo_type="dataset"):
        local = hf_hub_download(AUDIO_REPO, v2_path, repo_type="dataset", token=HF_TOKEN)
        data = json.loads(Path(local).read_text())
        if (not isinstance(data, dict) or data.get("version") != 2
                or not isinstance(data.get("assignments"), dict)
                or any(v not in ("train", "eval") for v in data["assignments"].values())):
            raise RuntimeError("invalid language-aware installation split registry")
        work.put("state/install_splits_v2.json", json.dumps(data, sort_keys=True).encode())


def persist_split_registry(api: HfApi, work, read_bytes) -> None:
    data = read_bytes(work, "state/install_splits_v2.json")
    if data:
        api.upload_file(path_or_fileobj=io.BytesIO(data), path_in_repo="pipeline_state/install_splits_v2.json",
                        repo_id=AUDIO_REPO, repo_type="dataset", token=HF_TOKEN,
                        commit_message="Persist language-aware installation train/eval assignments")


def asr_rows(work, split, read_bytes, read_jsonl, lang: str = None, require_confirmed: bool = False):
    """train.jsonl / dev.jsonl rows as train2.py expects: {"audio": <path>, "text": ...}.

    If lang is specified, filter to only rows matching that language.
    """
    sid = (read_bytes(work, "snapshots/latest") or b"").decode()
    out = []
    for r in read_jsonl(work, f"snapshots/{sid}/{split}/asr_manifest.jsonl"):
        if lang and r.get("lang") != lang:
            continue
        # Indic fine-tuning uses only recordings the worker accepted as understood.
        # Unverified model hypotheses remain available for review, not as ground truth.
        if require_confirmed and r.get("trust") != "confirmed":
            continue
        p = Path(work.root) / r["audio_filepath"]
        if p.is_file():
            out.append({"audio": str(p), "text": r["text"]})
    return out


def pilot_state(api: HfApi, lang: str) -> dict:
    """Per-language state file: pilot_state_<lang>.json"""
    try:
        path = hf_hub_download(MODEL_REPO, f"pilot_state_{lang}.json", repo_type="model", token=HF_TOKEN)
        return json.loads(Path(path).read_text())
    except Exception:
        return {"version": 0, "dev_wer": 1.0}  # first run: anything trained is an improvement


def upload_candidate(api: HfApi, model_file: Path, lang: str, wer: float, initial_wer: float) -> None:
    """Store an experimental checkpoint without changing pilot state or any model manifest."""
    name = f"candidates/{lang}/candidate-{int(time.time())}.pt"
    api.upload_file(path_or_fileobj=str(model_file), path_in_repo=name, repo_id=MODEL_REPO,
                    repo_type="model", token=HF_TOKEN,
                    commit_message=f"Store experimental {lang} ASR candidate (WER {wer:.4f})")
    metadata = {"lang": lang, "candidate_wer": wer, "initial_checkpoint_wer": initial_wer,
                "production_eligible": False, "reason": "candidate-only; independent evaluation threshold not met"}
    api.upload_file(path_or_fileobj=json.dumps(metadata, indent=2).encode(),
                    path_in_repo=name[:-3] + ".json", repo_id=MODEL_REPO,
                    repo_type="model", token=HF_TOKEN,
                    commit_message=f"Record experimental {lang} ASR candidate metrics")
    print(f"{lang}: uploaded candidate-only checkpoint {name}; no model manifest or pilot state changed")


def publish(api: HfApi, code: Path, model_file: Path, version: int, wer: float, lang: str) -> None:
    """Publish a per-language model: hisaabsaathi-asr-pilot-<lang>-v<version>.pt"""
    name = f"hisaabsaathi-asr-pilot-{lang}-v{version}.pt"
    api.upload_file(path_or_fileobj=str(model_file), path_in_repo=name, repo_id=MODEL_REPO,
                    repo_type="model", token=HF_TOKEN,
                    commit_message=f"Pilot ASR {lang} v{version}, dev WER {wer:.4f}")
    api.upload_file(path_or_fileobj=json.dumps({"version": version, "dev_wer": wer}).encode(),
                    path_in_repo=f"pilot_state_{lang}.json", repo_id=MODEL_REPO, repo_type="model",
                    token=HF_TOKEN, commit_message=f"Pilot {lang} state v{version}")
    key_pem = os.environ.get("HISAAB_MODEL_KEY_PEM", "")
    if not key_pem:
        print(f"HISAAB_MODEL_KEY_PEM not set: model uploaded, models.json not (re)signed for {lang}")
        return
    tool = code / "android/tools/models/model_manifest.py"
    with tempfile.TemporaryDirectory() as work_dir:
        key_path = Path(work_dir) / "key.pem"
        key_path.write_text(key_pem)
        subprocess.run([sys.executable, str(tool), "sign", "--key", str(key_path), "--file", name,
                        "--version", str(version), "--model-file", str(model_file),
                        "--repo", MODEL_REPO, "--lang", lang],
                       check=True, cwd=work_dir)
        for out_name in ("models.json", "models.json.sig"):
            api.upload_file(path_or_fileobj=str(Path(work_dir) / out_name), path_in_repo=out_name,
                            repo_id=MODEL_REPO, repo_type="model", token=HF_TOKEN,
                            commit_message=f"Pilot {lang} models.json v{version}")


def promote(api: HfApi, model_file: Path, name: str, version: int, wer: float, counts: dict, lang: str) -> None:
    """Opens a pull request on the production repo carrying the model file, so a person decides
    whether it reaches real phones.

    The manifest is deliberately NOT signed here. model_manifest.py checks the file is on main
    before it will sign, and that check is what stops a signed manifest pointing at something
    nobody merged. So: merge the PR, then run the two commands in its description.
    """
    steps = (
        "python android/tools/models/model_manifest.py sign \\\n"
        f"    --key <model-key.pem> --file {name} \\\n"
        f"    --version {version} --model-file <your downloaded copy of {name}> \\\n"
        f"    --lang {lang}\n"
        f"hf upload {PROMOTE_REPO} models.json models.json\n"
        f"hf upload {PROMOTE_REPO} models.json.sig models.json.sig\n"
    )
    body = (
        f"Pilot model v{version}, trained by the Hugging Face pilot pipeline.\n\n"
        f"- dev WER: {wer:.4f}\n"
        f"- snapshot counts: {json.dumps(counts)}\n"
        f"- staged in: {MODEL_REPO}\n\n"
        "Nothing reaches a phone until this is merged AND the manifest below is published.\n\n"
        f"```\n{steps}```\n"
    )
    res = api.upload_file(
        path_or_fileobj=str(model_file), path_in_repo=name, repo_id=PROMOTE_REPO,
        repo_type="model", token=HF_TOKEN, create_pr=True,
        commit_message=f"Pilot model v{version} (dev WER {wer:.4f})", commit_description=body,
    )
    print("promotion PR:", getattr(res, "pr_url", None) or res)


def finish_promotion(api: HfApi, code: Path) -> None:
    """Publish the manifest for a promotion PR that has been merged.

    This runs as a separate step, on a later run, precisely because model_manifest.py will not
    sign until the file is on main. Merging is the human decision; this is the bookkeeping that
    follows it.
    """
    key_pem = os.environ.get("HISAAB_MODEL_KEY_PEM", "")
    if not key_pem:
        return
    merged = {}
    for f in api.list_repo_files(PROMOTE_REPO, repo_type="model", token=HF_TOKEN):
        m = re.fullmatch(r"hisaabsaathi-asr-pilot-v(\d+)\.pt", f)
        if m:
            merged[int(m.group(1))] = f
    if not merged:
        return
    version = max(merged)

    try:
        live = json.loads(Path(hf_hub_download(PROMOTE_REPO, "models.json", repo_type="model",
                                               token=HF_TOKEN)).read_text())
        if max((r.get("version", 0) for r in live.get("models", [])), default=0) >= version:
            return  # already the live pointer; nothing to do
    except Exception:
        pass  # no manifest yet, or unreadable: treat as nothing published

    name = merged[version]
    local = hf_hub_download(PROMOTE_REPO, name, repo_type="model", token=HF_TOKEN)
    tool = code / "android/tools/models/model_manifest.py"
    with tempfile.TemporaryDirectory() as work_dir:
        key_path = Path(work_dir) / "key.pem"
        key_path.write_text(key_pem)
        subprocess.run([sys.executable, str(tool), "sign", "--key", str(key_path), "--file", name,
                        "--version", str(version), "--model-file", str(local),
                        "--repo", PROMOTE_REPO], check=True, cwd=work_dir)
        for out_name in ("models.json", "models.json.sig"):
            api.upload_file(path_or_fileobj=str(Path(work_dir) / out_name), path_in_repo=out_name,
                            repo_id=PROMOTE_REPO, repo_type="model", token=HF_TOKEN,
                            commit_message=f"Publish v{version} to real phones")
    print(f"published manifest for v{version} on {PROMOTE_REPO}: it is now live")


def main() -> int:
    if MODEL_REPO.strip().lower() == PRODUCTION_MODEL_REPO:
        print(f"refusing to run: MODEL_REPO is the production repo. A pilot model published "
              f"there would reach every released phone. Use a separate pilot model repo.",
              file=sys.stderr)
        return 2

    code = bootstrap()
    from hisaab_improve.crypto import keys_from_env
    from hisaab_improve.pipeline.common import read_bytes, read_jsonl
    from hisaab_improve.pipeline.export import export
    from hisaab_improve.pipeline.ingest import ingest
    from hisaab_improve.storage import LocalStorage

    keys = keys_from_env()
    if not keys:
        print("HISAAB_PRIVATE_KEYS_B64 not set: cannot open sealed batches", file=sys.stderr)
        return 2

    api = HfApi(token=HF_TOKEN)
    if PROMOTE_REPO and AUTO_PUBLISH_MANIFEST:
        finish_promotion(api, code)

    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        try:
            raw = mirror_audio(tmp / "raw", api, LocalStorage)
        except Exception as e:
            # Audio repo may be empty or not exist yet — not an error, just nothing to train on.
            print(f"no audio to download ({e}); nothing to train yet")
            return 0

        work = LocalStorage(str(tmp / "work"), "", None)
        try:
            restore_split_registry(api, work)
        except Exception as e:
            print(f"could not restore installation split registry ({e}); refusing to risk reshuffling phones")
            return 1

        try:
            ingest_result = ingest(raw, work, keys)
            print("ingest:", json.dumps(ingest_result))
        except Exception as e:
            print(f"ingest failed ({e}); no sealed batches yet, skipping")
            return 0

        try:
            exported = export(work)
            counts = exported["counts"]
            print("export:", json.dumps(counts))
            print("installation splits:", json.dumps(exported.get("split_assignments", {}), sort_keys=True))
            if os.environ.get("PERSIST_SPLIT_REGISTRY", "1") != "0":
                persist_split_registry(api, work, read_bytes)
        except Exception as e:
            print(f"export failed ({e}); no data yet, skipping")
            return 0

        if os.environ.get("PREPARE_ONLY", "") == "1":
            print("split preparation complete; language training will start in dependent jobs")
            return 0

        # Train one language per run; set TRAIN_LANG env var, or loop all if unset (for HF Jobs only)
        langs_to_train = [os.environ.get("TRAIN_LANG", "").strip()] if os.environ.get("TRAIN_LANG", "").strip() else TRAIN_LANGS

        for lang in langs_to_train:
            is_indic = lang != "en"
            train_inventory = asr_rows(work, "train", read_bytes, read_jsonl, lang,
                                        require_confirmed=False)
            dev_inventory = asr_rows(work, "eval", read_bytes, read_jsonl, lang,
                                     require_confirmed=False)
            train = asr_rows(work, "train", read_bytes, read_jsonl, lang,
                             require_confirmed=is_indic)
            dev = asr_rows(work, "eval", read_bytes, read_jsonl, lang,
                           require_confirmed=is_indic)
            independent_dev_count = len(dev)
            print(f"{lang}: audio inventory train={len(train_inventory)}, eval={len(dev_inventory)}; "
                  f"confirmed/usable train={len(train)}, eval={len(dev)}")
            used_pseudo_dev = False

            if is_indic:
                # A small same-phone holdout lets a pilot run exercise the training code.
                # It is explicitly candidate-only and can never satisfy the publish gate.
                if not dev and len(train) >= MIN_TRAIN + PSEUDO_DEV_MIN:
                    split = max(PSEUDO_DEV_MIN, len(train) // 5)
                    if len(train) - split >= MIN_TRAIN:
                        print(f"{lang}: no independent eval recordings; reserving {split} train clips as pseudo-dev (candidate only)")
                        dev = train[-split:]
                        train = train[:-split]
                        used_pseudo_dev = True
                if len(train) < MIN_TRAIN:
                    print(f"{lang}: not enough confirmed training clips (train={len(train)}, required={MIN_TRAIN}); skipping")
                    continue
                if not dev:
                    print(f"{lang}: no dev clips available; cannot calculate WER, skipping training")
                    continue
            else:
                # Preserve the existing English Parakeet data path and fallback behaviour.
                if len(dev) == 0 and len(train) >= 20:
                    split = max(1, len(train) // 5)
                    print(f"{lang}: no dev samples from second device; using last {split} train samples as pseudo-dev")
                    dev = train[-split:]
                    train = train[:-split]
                if len(train) < 20:
                    print(f"{lang}: not enough data yet (train={len(train)}, dev={len(dev)}); skipping")
                    continue

            print(f"{lang}: training with {len(train)} train + {len(dev)} dev samples; "
                  f"independent_eval={independent_dev_count}; pseudo_dev={used_pseudo_dev}")
            for name, rows in (("train.jsonl", train), ("dev.jsonl", dev)):
                (tmp / name).write_text("\n".join(json.dumps(r) for r in rows))

            out_dir = tmp / f"out-{lang}"
            # English uses Parakeet (NVIDIA); all other languages use IndicConformer (AI4Bharat)
            if lang == "en":
                if not PARAKEET_CKPT_DIR:
                    print(f"en: HISAAB_PARAKEET_CKPT not set; skipping English training")
                    continue
                train_script = str(code / "android/tools/asr/train_parakeet.py")
                ckpt = PARAKEET_CKPT_DIR
            else:
                train_script = str(code / "android/tools/asr/train2.py")
                ckpt = CKPT_DIR
            subprocess.run([sys.executable, train_script, ckpt,
                            str(tmp / "train.jsonl"), str(tmp / "dev.jsonl"), str(out_dir), "4", "8", "3e-5", lang], check=True)
            log = [json.loads(l) for l in (out_dir / "log.jsonl").read_text().splitlines() if l.strip()]

            if is_indic:
                initial_rows = [r for r in log if r.get("kind") == "initial_checkpoint"]
                trained_rows = [r for r in log if r.get("step", 0) > 0]
                if not initial_rows or not trained_rows:
                    print(f"{lang}: missing initial/training WER records; refusing to publish")
                    continue
                initial_wer = float(initial_rows[0]["dev_wer"])
                wer = min(float(r["dev_wer"]) for r in trained_rows)
                improved = wer <= initial_wer - WER_TOLERANCE
                publish_eligible = (not used_pseudo_dev and independent_dev_count >= MIN_PUBLISH_DEV)
                print(f"{lang}: candidate WER {wer:.4f}; untouched checkpoint WER {initial_wer:.4f}; "
                      f"independent eval clips {independent_dev_count}/{MIN_PUBLISH_DEV}")
                if not publish_eligible:
                    if improved:
                        upload_candidate(api, out_dir / "best.pt", lang, wer, initial_wer)
                    print(f"{lang}: candidate training finished; production publishing disabled until "
                          f"at least {MIN_PUBLISH_DEV} independent eval clips are available")
                    continue
                if not improved:
                    print(f"{lang}: did not improve same-split initial checkpoint by {WER_TOLERANCE}; not publishing")
                    continue
                state = pilot_state(api, lang)
                new_version = state["version"] + 1
                publish(api, code, out_dir / "best.pt", new_version, wer, lang)
                if PROMOTE_REPO:
                    promote(api, out_dir / "best.pt",
                            f"hisaabsaathi-asr-pilot-{lang}-v{new_version}.pt", new_version, wer, counts, lang)
            else:
                # Preserve the existing English Parakeet baseline/publishing path.
                wer = min((r["dev_wer"] for r in log if r.get("step", 0) > 0), default=1.0)
                state = pilot_state(api, lang)
                baseline = BASELINE_WER.get(lang, 0.30) if state["version"] == 0 else state["dev_wer"]
                print(f"{lang}: new WER {wer:.4f} vs baseline {baseline:.4f} (v{state['version']})")
                if wer >= baseline - WER_TOLERANCE:
                    print(f"{lang}: WER {wer:.4f} does not improve on baseline {baseline:.4f} by at least {WER_TOLERANCE}: not publishing")
                    continue
                new_version = state["version"] + 1
                publish(api, code, out_dir / "best.pt", new_version, wer, lang)
                if PROMOTE_REPO:
                    promote(api, out_dir / "best.pt",
                            f"hisaabsaathi-asr-pilot-{lang}-v{new_version}.pt", new_version, wer, counts, lang)
    return 0


if __name__ == "__main__":
    sys.exit(main())
