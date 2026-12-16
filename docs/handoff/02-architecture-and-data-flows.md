# 2. Architecture and data flows

## What the app is

A voice-first, offline wage and expense ledger for India's daily-wage workers, in Hindi, Odia, Telugu, Kannada, Tamil
and English. The worker speaks one entry, the app reads it back, the worker says yes or no, and the app saves it. Product and
accounting rules are in `CLAUDE.md` (authoritative).

## Modules

| Path | What it is |
|---|---|
| `android/core` | Pure Kotlin (JVM) logic, no Android: `Ledger.kt` (totals, owed, money in pocket), `RuleBasedExtractor.kt` / `Understand.kt` (parsing speech into entries), `Strings.kt` + `i18n/` (all six languages), `SpokenDate.kt`, `Contractors.kt`, `Seal.kt` (RSA-OAEP + AES-GCM sealing), `ShareClient.kt` / `HfDirectShareClient.kt` (uploads), `ModelUpdates.kt` / `AppUpdates.kt` (signed manifests), `TinyTts.kt` (voices). Most unit tests live here. |
| `android/app` | Compose UI and Android glue. Packages: `ui/` (screens), `speech/` (sherpa-onnx ASR, TTS), `ai/` (LiteRT-LM model), `models/` (voice/model pack downloads), `data/` (Room + SQLCipher), `export/` (PDF and WhatsApp slip), `work/` (WorkManager jobs, reminders, uploads). |
| `server/` | Python 3.11 upload service and nightly "improve" pipeline for Azure (`server/README.md`, `server/deploy/azure.md`). Has its own pytest suite. |
| `android/tools/` | Python scripts for model fine-tuning, evaluation, TTS assets, promo video, and `models/model_manifest.py` (signs `models.json` / `release.json`). |
| `data/minimum-wages` | State minimum-wage tables (CC-BY-4.0). |
| `.github/workflows/` | CI: unit tests, nightly ASR training, model promotion, an audio-batch inspection job. |
| `*.patch`, `hf_*.py` at root | Leftovers from earlier ASR work. Not part of the app build. |

## On-device stack

| Job | Library | Model |
|---|---|---|
| Speech to text | sherpa-onnx 1.13.8 | IndicConformer (AI4Bharat, MIT) per language; English: NVIDIA Parakeet TDT-CTC 110M int8 (CC-BY-4.0) |
| Voice activity | sherpa-onnx | Silero VAD (MIT) |
| Understanding | LiteRT-LM 0.19.1 (CPU) | `hisaabsaathi-qwen3-ft-q8.litertlm`, a fine-tuned Qwen3-0.6B, 8-bit (Apache-2.0) |
| Text to speech | ONNX Runtime 1.29 (renamed `libortvoice.so`) + phone TTS fallback | Indic Tiny TTS (CC-BY-4.0) + Vocos (MIT) |
| OCR, QR, face | ML Kit (bundled) | Google ML Kit models; SFace (Apache-2.0) for face lock |
| Storage | Room 2.7.2 + SQLCipher 4.9.0 | Key in Android Keystore |

## The two Hugging Face model repos

### `AcxelinLabs/hisaabsaathi-model` (production, public)

- **`hisaabsaathi-qwen3-ft-q8.litertlm`** (616,873,984 bytes) is the understanding model. It labels the numbers in a sentence
  (hours, pieces, rate, wage, received, advance, expense) and spots questions about the worker's records. The app does all
  arithmetic itself. The app downloads it once, from a URL **pinned to HF commit `4eea332…`**
  (`HISAAB_MODEL_URL` in `app/build.gradle.kts`), so a later push to `main` can't change what phones get.
- **`speech/en-parakeet/`** is the English speech model, downloaded as part of the English voice pack.
- **`models.json`** (+ `.sig`) is the signed list of newer models. The app checks it weekly on Wi-Fi (`MODEL_MANIFEST_URL`) and
  installs a model only if the ECDSA P-256 signature verifies against `hisaab.modelKey` in `android/gradle.properties` and the URL
  is pinned to a commit. **Not verified:** `models.json` was not in the repo's file list on 2026-12-15, so phones find nothing to update.
- **`release.json`** (+ `.sig`) is the signed sideload update notice (`APP_RELEASE_URL`). On 2026-12-15 it still announces
  **0.9.42 (versionCode 60)**, not 0.9.43.
- **`HisaabSaathi.apk`** (sideload, original key) and **`HisaabSaathi.aab`** (Play upload key), the 0.9.43 builds.
- Older files: `hisaabsaathi-qwen05-ft-q8.*` (earlier Qwen2.5-0.5B candidate) and `hisaabsaathi-asr-pilot-en-v3.pt`.
  **Not verified** whether any shipped build still uses them.

### `AcxelinLabs/hisaab-pilot-model` (pilot, **public**; the docs say it should be private)

Output of the nightly ASR pilot (`.github/workflows/train-improve-model.yml`, `docs/testing/hf-direct-pipeline.md`):
`hisaabsaathi-asr-pilot-en-v1..v3.pt` (English ASR fine-tunes, PyTorch checkpoints), `models.json` + `.sig` (version 3, pinned
to a commit) and `pilot_state_en.json`. The **production app on `main` doesn't read this repo**. Only a pilot build reads it,
after its `MODEL_MANIFEST_URL` and `HISAAB_MODEL_URL` are swapped to this repo. When a pilot model passes, the
`promote-model.yml` workflow opens a PR on the production repo.

## Data flows

```
Worker ──voice──▶ phone ASR (offline) ──text──▶ rules + on-device model ──▶ read back ──yes──▶ SQLCipher DB (phone)

Phone ──weekly, Wi-Fi──▶ huggingface.co  GET models.json / release.json  (signed; verified on phone)
Phone ──once──▶ huggingface.co / voice-pack hosts  GET model and voice packs

"Help improve" (default ON, can be turned off):
Phone ──sealed batch (RSA-OAEP-3072 + AES-256-GCM)──▶ SHARE_URL upload service ──▶ Azure storage (India)
                                                      └─ nightly job holds the private key: screen, snapshot, train

Test-only pilot build (hfTestRepo/hfTestToken set at build time):
Phone ──sealed batch──▶ huggingface.co dataset AcxelinLabs/hisaab-pilot-audio  (instead of SHARE_URL)

Share proof: phone ──▶ WhatsApp / any share target  (image slip or PDF, worker-initiated)
```

What leaves the phone: only the signed-manifest checks, pack downloads, the worker's own shares, and (while "Help improve"
is on) sealed voice clips plus what the app understood. Names, phone, Aadhaar, bank and UPI numbers are never sent.

**Not verified:** the production `SHARE_URL` in `android/gradle.properties` is `https://hisaab-pilot.onrender.com` (Render),
not an Azure address, and its root returned HTTP 404 on 2026-12-15. Confirm which upload service is actually live and who
runs it (see [08](08-open-issues.md)).
