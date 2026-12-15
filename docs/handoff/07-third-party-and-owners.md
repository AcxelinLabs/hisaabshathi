# 7. Third-party services, URLs and owners

Owners are named by role or public handle. "Not verified" means nobody has confirmed who controls the account.
Hand each account to a **company-owned** identity (a shared admin mailbox or an org account) before the original maintainer leaves.

## Services and URLs

| Service | URL | Used for | Account owner |
|---|---|---|---|
| GitHub repo | https://github.com/AcxelinLabs/hisaabshathi | Source, CI, Actions secrets | Org `AcxelinLabs`. Repo admins: `QubitMan-hub`, `ADITYAp2005`, `ranjanacxelinlabs` (checked 2026-12-15) |
| GitHub target org | https://github.com/AcxelinQuantum | Future private home of the code ([09](09-repo-migration.md)) | Company org owner. Not verified who |
| Hugging Face (production models, APK, AAB, manifests) | https://huggingface.co/AcxelinLabs/hisaabsaathi-model | Model downloads, sideload APK, update manifests | HF org `AcxelinLabs`. Admins not verified |
| Hugging Face (pilot ASR) | https://huggingface.co/AcxelinLabs/hisaab-pilot-model | Nightly pilot models | Same org |
| Hugging Face (pilot audio dataset, private) | https://huggingface.co/datasets/AcxelinLabs/hisaab-pilot-audio | Test-only pilot uploads | Same org. Not verified (private, not checked) |
| Google Play Console | https://play.google.com/console | Store listing, releases, tracks | Developer account "AcxelinLabs". Owner not verified |
| Play Store listing | https://play.google.com/store/apps/details?id=com.acxelinlabs.hisaabsaathi | Public listing (live only once a public track is approved) | as above |
| Microsoft Azure (India) | https://portal.azure.com | "Help improve" upload service, storage, nightly job, Azure ML | Subscription owner not verified |
| Render | https://hisaab-pilot.onrender.com | `hisaab.shareUrl` in `android/gradle.properties` | Not verified |
| Google Drive "HisaabSaathi-YT" | https://drive.google.com/drive/folders/1oKYsjCxFjgzt6295JSZ8JKccQ2_UoMJz | Promo videos and thumbnails (6 languages) for YouTube and Play | The maintainer's **personal** Google account, shared as anyone-with-the-link. Copy it to company storage |
| YouTube | Not verified | Promo videos (the Play listing links the English one) | Not verified |
| ElevenLabs | https://elevenlabs.io | Promo video narration and lip-sync (not used by the app) | Not verified |
| Company website | https://acxelinlabs.com | Play contact website, privacy policy link | Not verified |
| SharePoint handoff copy | AcxelinQuantum site → Shared Documents → General → HisaabSaathi | This pack, for non-developers | Acxelin Quantum SharePoint admins |
| JitPack | https://jitpack.io | Build dependency: sherpa-onnx | Public, no account |
| Google Maven, Maven Central | https://maven.google.com, https://repo.maven.apache.org | Build dependencies | Public, no account |
| R8 releases | https://storage.googleapis.com/r8-releases/raw | R8 9.1.29 build override | Public, no account |

Upstream model sources (download only, no account): AI4Bharat IndicConformer, NVIDIA Parakeet, Qwen3-0.6B,
`huggingface.co/sulabhkatiyar` Indic Tiny TTS, OpenCV Zoo SFace. Licences are in the root `README.md` → "Credits and licences".

## Credentials

**Values are never written here, in SharePoint, in chat or in git.** Each credential lives in one company vault record. This table
says who owns it and what the record is called. Record names are **proposed**: the vault admin creates them, and the owner
moves each secret in and then deletes local copies.

| Credential | What it unlocks | Owner (accountable) | Vault record |
|---|---|---|---|
| Sideload release keystore + passwords (`CF:32:76:E6`) | Updates for every sideloaded phone | Not verified (maintainer today) | `HisaabSaathi – Android sideload release key` |
| Play upload keystore + passwords (`4E:F1:C2:5B`) | Uploading builds to Play | Not verified (maintainer today) | `HisaabSaathi – Play upload key` |
| Model/release manifest private key (ECDSA P-256 PEM) | What models and APKs phones accept | Not verified | `HisaabSaathi – model manifest signing key` |
| "Help improve" team private key(s) (RSA-3072) | Opening workers' sealed voice batches | Not verified | `HisaabSaathi – improve sealing private key` |
| Hugging Face write token(s) | Publishing models and APKs | Not verified | `HisaabSaathi – Hugging Face AcxelinLabs write token` |
| Azure service principal + registry credentials | Deploying the upload service | Not verified | `HisaabSaathi – Azure deploy credentials` |
| Google Play Console sign-in (+ 2-step recovery codes) | The developer account | Not verified | `HisaabSaathi – Google Play developer account` |
| GitHub org admin recovery codes | The repo and secrets | Not verified | `AcxelinQuantum – GitHub org owner` |
| Render account | `hisaab-pilot.onrender.com` | Not verified | `HisaabSaathi – Render` |
| ElevenLabs API key | Promo narration only | Not verified | `HisaabSaathi – ElevenLabs` |

**Why values never go in git or SharePoint (even though they were asked for):** both keep every version, and copies spread to
backups, sync clients, search indexes and anyone the folder is later shared with. A leaked upload or manifest key lets an attacker
push a malicious update to every worker's phone, and a leaked sealing key exposes workers' voice recordings. A vault gives one
place, access logging and rotation. Two keys here, the sideload key and the Play app signing setup, can't be replaced
without stranding installed phones, so they must be backed up in the vault before the maintainer leaves.
