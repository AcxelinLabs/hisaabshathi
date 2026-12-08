# Internal pilot: audio straight to Hugging Face (test only)

A second, test-only path alongside the real one in [improve-loop.md](../improve-loop.md), for a
small (~10-person) internal pilot using team or synthetic recordings. It must never be the path a
published build uses: see "Why not for real users" at the end.

## What's different from the real pipeline

| | Real (production) | Pilot (this doc) |
|---|---|---|
| Transport | Phone → Azure Container App → Blob Storage | Phone → Hugging Face dataset repo directly |
| Training | Azure ML, scheduled Container Apps job | Hugging Face Jobs (scheduled) |
| Screening / consent / splits | `ingest.py` / `export.py` | the same code, unmodified |
| Model release | human-reviewed, `model_manifest.py` | the same tool, after an automatic WER check |
| Published to | Hugging Face (model + APK only) | the same |

On-phone sealing (`Seal`, HSE1) and the server-side screening pipeline are **unchanged**. Only
where the sealed zip is dropped off, and where training runs, are different.

## What you need before starting

| | What | Who sets it up |
|---|---|---|
| Accounts | A Hugging Face account that can create repos under `AcxelinLabs` | you, once |
| | Hugging Face Jobs enabled (needs a PRO account or an org plan) | you, once |
| On your machine | `hf` CLI (`pip install -U huggingface_hub`), JDK 17, Android SDK | you, once |
| Existing keys | the team's upload key (`HISAAB_PRIVATE_KEYS_B64`) and model-signing key | already exist for the Azure pipeline; reuse them |

If the two keys don't exist yet, make them once:

```
python -m hisaab_improve.crypto new-key /path/outside/the/repo/upload-key.pem
python android/tools/models/model_manifest.py new-key --out /path/outside/the/repo/model-key.pem
```

Both commands print a **public** half for the app build and write a **private** half to the file.
Keep both private files outside the repository, exactly as the Azure pipeline already requires.

## Stage 0 — get this code onto your machine

The pipeline is four files: three new, two edited.

| File | New or edited | What it does |
|---|---|---|
| `android/core/.../core/HfDirectShareClient.kt` | new | the phone → Hugging Face transport |
| `server/hisaab_improve/pipeline/hf_test_sync.py` | new | the scheduled sync + train + publish job |
| `docs/testing/hf-direct-pipeline.md` | new | this file |
| `android/app/build.gradle.kts` | edited | two new gradle properties |
| `android/app/src/main/kotlin/.../HisaabApp.kt` | edited | picks the new transport when they're set |

Apply the patch on a branch of its own, so it never lands in `main` by accident:

```
git checkout main && git pull
git checkout -b pilot/hf-direct
git apply --stat hf-direct-pipeline.patch     # look at what it touches
git apply hf-direct-pipeline.patch
git add -A && git commit -m "Test-only direct-to-Hugging-Face pilot pipeline"
git push -u origin pilot/hf-direct
```

**Checkpoint:** `./gradlew :app:assembleDebug` builds with no extra arguments and behaves exactly
as before — both new gradle properties default to empty, so `shareServer()` still returns the
Azure client.

## Stage 1 — make the two Hugging Face repos

```
hf auth login                                        # paste a write token when asked
hf repo create AcxelinLabs/hisaab-pilot-audio --repo-type dataset --private
hf repo create AcxelinLabs/hisaab-pilot-code  --repo-type dataset --private
hf repo create AcxelinLabs/hisaab-pilot-model --repo-type model   --private
```

Keep all three private. The audio repo holds sealed ciphertext, but there's no reason to publish it.

**Do not use `AcxelinLabs/hisaabsaathi-model` as the pilot model repo.** That is the production
repo. The job writes `models.json` and `models.json.sig` there, and every released phone polls
that file weekly, so a pilot model published to it would reach real users. `hf_test_sync.py`
refuses to start if `MODEL_REPO` is set to it, but make the separate repo anyway.

### Why there is a code repo

A Hugging Face Job is handed the single script you name and nothing else, so `hisaab_improve`,
`train2.py` and `model_manifest.py` are not present unless you put them there. `hf_test_sync.py`
downloads them from `CODE_REPO` at the start of each run, which is what keeps GitHub out of the
running pipeline. Push the code once now, and again after any change you want the job to pick up:

```
hf upload AcxelinLabs/hisaab-pilot-code ./server server --repo-type dataset
hf upload AcxelinLabs/hisaab-pilot-code ./android/tools android/tools --repo-type dataset
```

## Stage 2 — make the tokens

Two different credentials, in two different places, on purpose.

**The APK token.** huggingface.co → Settings → Access Tokens → *Create new token* →
**Fine-grained**. Give it write access to **`AcxelinLabs/hisaab-pilot-audio` only** — no other
repo, no org-wide permission, no read on the model repo. This one ends up inside the APK.

**The job token.** A second token, also fine-grained, with write access to **all three** pilot
repos. This one never leaves Hugging Face's infrastructure.

## Stage 3 — build and hand out the pilot APK

```
./gradlew assembleDebug \
    -Phisaab.shareKey=<the team's existing public upload key> \
    -Phisaab.hfTestRepo=AcxelinLabs/hisaab-pilot-audio \
    -Phisaab.hfTestToken=<the APK token from Stage 2>
```

Put those three in `~/.gradle/gradle.properties` if you'd rather not retype them — just never in
`android/gradle.properties`, which is committed.

Install on the pilot phones, open the app, and turn on "Help improve HisaabSaathi" in Settings.

**Checkpoint:** every other build is untouched. Run `./gradlew assembleRelease` without those
properties and confirm the release APK still points at Azure.

## Stage 4 — check the audio is arriving

Speak a few entries on a pilot phone, then either tap "Send now" in Settings or wait for the
twice-daily Wi-Fi upload.

```
hf download AcxelinLabs/hisaab-pilot-audio --repo-type dataset --include "incoming/**" \
    --local-dir /tmp/pilot-check
find /tmp/pilot-check/incoming -name '*.zip' | head
```

**Checkpoint:** you see `incoming/<install>/<batch>.zip` next to a matching `.json`. The zip is
HSE1 ciphertext — it will not open as a zip, and that is correct. Don't go further until files
are landing here; everything downstream reads this layout.

## Stage 5 — schedule the training job

```
hf jobs scheduled uv run @daily server/hisaab_improve/pipeline/hf_test_sync.py \
    --flavor cpu-basic \
    --secrets HF_TOKEN=<the job token from Stage 2> \
    --secrets HISAAB_PRIVATE_KEYS_B64=<the team's upload private key, one line> \
    --secrets HISAAB_MODEL_KEY_PEM="$(cat /path/to/model-key.pem)" \
    --env AUDIO_REPO=AcxelinLabs/hisaab-pilot-audio \
    --env CODE_REPO=AcxelinLabs/hisaab-pilot-code \
    --env MODEL_REPO=AcxelinLabs/hisaab-pilot-model \
    --env HISAAB_ASR_CKPT=<base IndicConformer checkpoint, see android/tools/asr/README.md>
```

Manage it with `hf jobs scheduled ps`, `inspect <id>`, `suspend <id>`, `resume <id>`,
`delete <id>`. To try one run immediately instead of waiting for the schedule, drop `scheduled`
and the cadence: `hf jobs uv run server/hisaab_improve/pipeline/hf_test_sync.py --flavor cpu-basic …`.

**Checkpoint:** `hf jobs logs <id>` shows an `ingest:` line with a non-zero `batches` count, then
an `export:` line with the snapshot counts. Below about 20 training clips the script prints
"not enough data yet" and stops — expected early on, not a failure.

## Stage 6 — check the model published

Once there's enough data, the same run trains and, if dev WER didn't get worse, publishes.

```
hf download AcxelinLabs/hisaab-pilot-model pilot_state.json --local-dir /tmp/pilot-model
cat /tmp/pilot-model/pilot_state.json      # {"version": 1, "dev_wer": 0.xx}
```

**Checkpoint:** `pilot_state.json` exists, and `models.json` + `models.json.sig` sit beside the
`.pt` file in the model repo.

## Stage 7 — let the pilot phones pick it up

Point the pilot build's model URLs at the pilot model repo rather than the production one: in
`android/app/build.gradle.kts`, the `MODEL_MANIFEST_URL` and `HISAAB_MODEL_URL` fields, swapping
`hisaabsaathi-model` for `hisaab-pilot-model` in this build only. Everything else about the OTA
flow (weekly Wi-Fi check, signature verification, test-before-switch) is unchanged — see
[updating-the-model.md](../models/updating-the-model.md).

## Stage 8 — promoting a pilot model to real users (optional)

Set `PROMOTE_REPO=AcxelinLabs/hisaabsaathi-model` on the job and every accepted model also opens
a **pull request** on the production repo, with its dev WER and snapshot counts in the
description. Nothing is live: you read the numbers and click merge, or close it.

The PR carries the model file only. The manifest is signed after merging, not before, because
`model_manifest.py` verifies the file is on `main` first — that check is what stops a signed
manifest from pointing at something nobody merged. The two commands are in the PR description:

```
python android/tools/models/model_manifest.py sign \
    --key <model-key.pem> --file <model name> --version <n> --model-file <downloaded copy>
hf upload AcxelinLabs/hisaabsaathi-model models.json models.json
hf upload AcxelinLabs/hisaabsaathi-model models.json.sig models.json.sig
```

### Making the merge the only step

By default the PR stages the file and you publish the manifest yourself. Add
`--secrets AUTO_PUBLISH_MANIFEST=1` and the next run after a merge signs and publishes the
manifest for whatever landed on `main`, so **merging is the whole decision** and phones start
picking it up within a day.

The trade: merging becomes irreversible-ish. Merge a PR you meant to close and the pipeline will
release it within 24 hours. Without the flag, a mistaken merge is harmless — the file sits in the
repo and nothing points at it.

Leave both `PROMOTE_REPO` and `AUTO_PUBLISH_MANIFEST` unset while you are still proving the
pipeline works.

## When the pilot ends

Delete the scheduled job, revoke the APK token (Settings → Access Tokens), and delete or archive
the audio repo. Revoking that token is the one step not to skip: see below.

## Why not for real users

An APK is a zip; anyone holding the file can run `apktool` or `strings` on it and read out any
string baked in, `hisaab.hfTestToken` included. That holds whether or not the source is open
source — code visibility and credential security are different things. Fine for ten phones you
control; not something to ship publicly, which is why `Strings.kt`'s consent text and
`docs/improve-loop.md` both commit to worker data staying in Azure.

The scoping in Stage 2 is what limits the damage if the APK leaks: that token can only add files
to one test-audio repo. The credentials that can actually decrypt audio or publish a model stay
as Hugging Face Job secrets and never touch a phone.
