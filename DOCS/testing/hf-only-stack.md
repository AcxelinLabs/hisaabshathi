# Running the whole thing on Hugging Face, with no Azure

This replaces Azure entirely: the upload service, the training and the model release all live on
Hugging Face. Unlike the pilot in [hf-direct-pipeline.md](hf-direct-pipeline.md), **no credential
goes anywhere near a phone** — the app talks to your service, exactly as it does today, and the
service holds the token.

## The shape

```
phone  ->  HF Space (the existing FastAPI app)  ->  HF dataset repo   (audio)
                                                       |
                                           HF Job (scheduled)         (training)
                                                       |
                                     pull request on hisaabsaathi-model
                                                       |
                                              phones fetch models.json
```

Nothing about the app's behaviour changes. It registers an install, asks for an upload link, PUTs
a sealed batch, and calls complete — the same four calls it makes to the Container App now. Only
`hisaab.shareUrl` points somewhere else.

## What was added

`HfStorage` in `server/hisaab_improve/storage.py`, a fourth backend beside S3, Azure and the local
folder. It implements the same `Storage` protocol, so `ingest.py`, `export.py` and everything
downstream are untouched.

Hugging Face has no presigned-PUT equivalent, so upload links point back at the service's own
`PUT /v1/upload/<ticket>` route, exactly as the folder backend does. That is the design, not a
compromise: the write token stays on the server.

## Deploying the Space

1. Create a Space under `AcxelinLabs`, SDK **Docker**, hardware CPU basic. Private is fine; the
phone needs no credential either way.

A Space is its own git repo and never pulls from GitHub. Push `server/` to it as the Space's
root, which `git subtree push` does directly:

```
git remote add space https://huggingface.co/spaces/AcxelinLabs/<space-name>
git subtree push --prefix=server space main
```

Run that again after every server change: GitHub and the Space do not sync.
`server/README.md` already carries the `app_port: 8080` front matter the Space needs, matching
the Dockerfile's `EXPOSE 8080`.
3. A Space serves on port 7860, so put this at the top of the Space's `README.md`:

   ```
   ---
   title: HisaabSaathi improve
   sdk: docker
   app_port: 8080
   ---
   ```

   Use whichever port the Dockerfile exposes.
4. Set these as **Space secrets** (Settings -> Variables and secrets). None of them ever reach a
   phone:

   | Name | Value |
   |---|---|
   | `HISAAB_SECRET` | 32+ random characters, for signing tickets |
   | `HF_TOKEN` | fine-grained, write on the audio dataset repo |
   | `HISAAB_STORAGE` | `hf` |
   | `HISAAB_HF_REPO` | `AcxelinLabs/hisaab-pilot-audio` |
   | `HISAAB_PUBLIC_URL` | the Space's own URL, e.g. `https://acxelinlabs-hisaabsaathi-improve.hf.space` |

   `HISAAB_PUBLIC_URL` must be right or upload links point nowhere.

## Pointing the app at it

In `android/gradle.properties`, change one line:

```properties
hisaab.shareUrl=https://acxelinlabs-hisaabsaathi-improve.hf.space
```

Leave `hisaab.shareKey` alone — batches are still sealed to the same key. Do **not** set
`hisaab.hfTestRepo` or `hisaab.hfTestToken`; those are the pilot shortcut and are not needed here.

Build, sign and publish that APK the way you normally do. It carries no token.

## Training

Unchanged from [hf-direct-pipeline.md](hf-direct-pipeline.md): `hf_test_sync.py` reads the same
`incoming/` layout from the same dataset repo, so Stages 5 to 8 apply as written.

## What to tell workers

Training now happens outside India, which the consent copy in `Strings.kt` does not currently
say. That file is in `leakcheck.py`'s protected list, so changing it needs a person to review —
which is correct. Say plainly where recordings go before this serves real users.

---

# Full deployment runbook

Nine phases, in order. Each ends with something to check before moving on.

## 1. Get the code into GitHub

```bash
git stash -u                          # park any work in progress
git checkout main && git pull
git checkout -b pilot/hf-direct
git apply --stat hf-direct-pipeline.patch
git apply hf-direct-pipeline.patch
git add server/hisaab_improve/storage.py \
        server/hisaab_improve/app.py \
        server/hisaab_improve/pipeline/hf_test_sync.py \
        android/tools/models/model_manifest.py \
        android/core/src/main/kotlin/com/acxelinlabs/hisaabsaathi/core/HfDirectShareClient.kt \
        android/app/build.gradle.kts \
        android/app/src/main/kotlin/com/acxelinlabs/hisaabsaathi/HisaabApp.kt \
        docs/testing/hf-direct-pipeline.md docs/testing/hf-only-stack.md
git status                            # nothing unexpected staged
git commit -m "Run the improve service and training on Hugging Face"
git push -u origin pilot/hf-direct
```

Delete the `.patch` file from the repo root afterwards.

**Check:** `cd android && ./gradlew :app:assembleDebug` still builds, unchanged behaviour.

## 2. Hugging Face CLI and repos

```bash
pip install -U huggingface_hub
hf auth login
```

Three repos are needed. Private is fine for all of them: real phones fetch models from
`hisaabsaathi-model`, and only the job reads the pilot model repo. If they already exist, skip
this.

```bash
hf repo create AcxelinLabs/hisaab-pilot-audio --repo-type dataset --private
hf repo create AcxelinLabs/hisaab-pilot-code  --repo-type dataset --private
hf repo create AcxelinLabs/hisaab-pilot-model --repo-type model   --private
```

You also need two fine-grained tokens from https://huggingface.co/settings/tokens, preset
**Custom**:

| | Scope | Goes in | Set in phase |
|---|---|---|---|
| token A | write on `hisaab-pilot-audio` only | the Space's secrets | 3 |
| token B | write on all three pilot repos | the `hf jobs scheduled` command | 7 |

**Check:** all three repos listed at https://huggingface.co/AcxelinLabs, both tokens copied
somewhere you can paste from. Each is shown once.

## 3. The Space

Create a Space under `AcxelinLabs`, SDK **Docker**, CPU basic. Push `server/` to it; it builds
the existing `server/Dockerfile`. Put this at the top of the Space's `README.md`, with whichever
port the Dockerfile exposes:

```
---
title: HisaabSaathi improve
sdk: docker
app_port: 8080
---
```

Then open the Space, **Settings** tab, **Variables and secrets**. The Space will not work
without these, so set them before testing it:

| Name | Value | Kind |
|---|---|---|
| `HISAAB_SECRET` | 32+ random characters | secret |
| `HF_TOKEN` | **token A** | secret |
| `HISAAB_STORAGE` | `hf` | variable |
| `HISAAB_HF_REPO` | `AcxelinLabs/hisaab-pilot-audio` | variable |
| `HISAAB_PUBLIC_URL` | the Space's own URL | variable |

The first two are sensitive; the rest are not. Saving restarts the Space on its own.
`HISAAB_PUBLIC_URL` must be exactly right or upload links point nowhere.

**Check:** `curl https://<space>.hf.space/healthz` answers.

To change a token later: same page, edit the value, save, it restarts.

## 4. Push the pipeline code to Hugging Face

From the repo root:

```bash
hf upload AcxelinLabs/hisaab-pilot-code ./server server --repo-type dataset
hf upload AcxelinLabs/hisaab-pilot-code ./android/tools android/tools --repo-type dataset
```

Re-run these two after **any** change to `server/` or `android/tools/`. A git push does not
reach the job.

**Check:** `hf repo files AcxelinLabs/hisaab-pilot-code --repo-type dataset | head`

## 5. Build the APK

In `android/gradle.properties`, change one line:

```properties
hisaab.shareUrl=https://<your-space>.hf.space
```

Then **delete** `hisaab.hfTestRepo` and `hisaab.hfTestToken` from `~/.gradle/gradle.properties`
if you ever added them. Left in place they override `shareUrl` and embed a token in every build.

```bash
cd android
./gradlew assembleRelease
unzip -p app/build/outputs/apk/release/app-release.apk classes.dex | strings | grep -c hf_
```

**Check:** that last command prints **0**. Anything else, stop and find out why.

Install it on one phone, turn on "Help improve", send a batch.

**Check:** `hf repo files AcxelinLabs/hisaab-pilot-audio --repo-type dataset` shows
`incoming/<install>/<batch>.zip` and its `.json`. Do not go further until this works.

## 6. Publish the APK to real users

```bash
python android/tools/models/model_manifest.py sign-app \
    --key <model-key.pem> \
    --version-code <versionCode from build.gradle.kts> \
    --version-name <versionName> \
    --notes "Improve uploads move to Hugging Face"

hf upload AcxelinLabs/hisaabsaathi-model <your-release.apk> HisaabSaathi.apk
hf upload AcxelinLabs/hisaabsaathi-model release.json release.json
hf upload AcxelinLabs/hisaabsaathi-model release.json.sig release.json.sig
```

**Check:** phones pick it up on their weekly Wi-Fi check, over the following days.

## 7. Schedule the training job

```bash
hf jobs scheduled uv run @daily server/hisaab_improve/pipeline/hf_test_sync.py \
    --flavor cpu-basic \
    --secrets HF_TOKEN=<token B, pasted straight into this command> \
    --secrets HISAAB_PRIVATE_KEYS_B64=<the upload private key> \
    --secrets HISAAB_MODEL_KEY_PEM="$(cat <model-key.pem>)" \
    --env AUDIO_REPO=AcxelinLabs/hisaab-pilot-audio \
    --env CODE_REPO=AcxelinLabs/hisaab-pilot-code \
    --env MODEL_REPO=AcxelinLabs/hisaab-pilot-model \
    --env HISAAB_ASR_CKPT=<base IndicConformer checkpoint>
```

**Check:** `hf jobs logs <id>` shows an `ingest:` line with a non-zero batch count. Under about
20 clips it prints "not enough data yet" and stops, which is expected early on.

## 8. Turn on promotion, once the rest works

Add `--env PROMOTE_REPO=AcxelinLabs/hisaabsaathi-model` and give token B write on that repo. Each
accepted model then opens a pull request there. Add `--secrets AUTO_PUBLISH_MANIFEST=1` if you
want merging to be the only step.

## 9. Retire Azure, last

Only once uploads to the Container App have gone quiet. Phones migrate over weeks, and a phone
rarely on Wi-Fi may take much longer. Kill it early and those users lose their queued recordings.


---

# The no-subscription variant

Docker Spaces and Hugging Face Jobs both need a PRO plan. If you would rather not pay for one,
the same pipeline runs at no cost with two substitutions. Nothing in the Python changes.

| | Paid version | Free version |
|---|---|---|
| Upload service | Hugging Face Space (Docker, needs PRO) | Google Cloud Run, Koyeb, Render, Oracle Always Free |
| Training | Hugging Face Jobs (needs credits) | GitHub Actions, unmetered on a public repo |
| Audio storage | Hugging Face dataset repo | the same, free |
| Model distribution | Hugging Face model repo | the same, free |

## The server, on Cloud Run

`server/Dockerfile` is what a Space would have built, so it deploys unchanged:

```
gcloud run deploy hisaabsaathi-improve --source server --region asia-south1 \
    --allow-unauthenticated --min-instances 0 \
    --set-env-vars HISAAB_STORAGE=hf,HISAAB_HF_REPO=AcxelinLabs/hisaab-pilot-audio \
    --set-env-vars HISAAB_PUBLIC_URL=https://<service-url> \
    --set-secrets HF_TOKEN=hf-token:latest,HISAAB_SECRET=hisaab-secret:latest
```

Cloud Run gives the URL only after the first deploy, so deploy once, then run it again with
`HISAAB_PUBLIC_URL` set to the URL it printed. Scale-to-zero means a cold start on the first
upload of the day; the app retries, so it does not matter.

Ten phones uploading twice a day is roughly 600 requests a month against a two-million-request
free tier.

## Training, on GitHub Actions

`.github/workflows/train-improve-model.yml` runs nightly. It needs, in repository settings:

**Secrets** — `HF_TOKEN`, `HISAAB_PRIVATE_KEYS_B64`, `HISAAB_MODEL_KEY_PEM`

**Variables** — `AUDIO_REPO`, `MODEL_REPO`, `BASE_CKPT_REPO`, and `PROMOTE_REPO` if you want
promotion PRs

`CODE_REPO` stays unset: the workflow checks the repository out, so `hf_test_sync.py` uses that
instead of downloading a copy.

Run it by hand first from the Actions tab, with **promote** off, and read the log before letting
the schedule take over.

## What this costs

Nothing. Cloud Run free tier, unmetered Actions minutes on a public repo, free dataset and model
repos. The only paid thing left is whatever Azure you switch off.
