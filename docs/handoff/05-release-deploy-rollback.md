# 5. Release, deployment and rollback

## Identity

| Item | Value |
|---|---|
| Application (package) ID | `com.acxelinlabs.hisaabsaathi` (since 0.9.41; older sideloaded builds used another ID and must back up, uninstall and restore) |
| Kotlin namespace | `com.acxelinlabs.hisaabsaathi` |
| Version on `main` | `versionName 0.9.43`, `versionCode 62` (`android/app/build.gradle.kts`) |
| Distribution channels | 1) Google Play (AAB); 2) sideload APK on Hugging Face (`HisaabSaathi.apk`), announced to installed sideload builds by the signed `release.json` |

## Signing: two keys, never mix them up

| Artifact | Key | Cert SHA-256 starts | Owner | Vault record (holds keystore and passwords) |
|---|---|---|---|---|
| Sideload APK | Original release key (from 0.9.17) | `CF:32:76:E6` | Not verified: the maintainer (GitHub `QubitMan-hub`) | `HisaabSaathi – Android sideload release key` (**proposed; not created yet**) |
| Play AAB | Play **upload** key | `4E:F1:C2:5B` | Not verified: the maintainer | `HisaabSaathi – Play upload key` (**proposed; not created yet**) |
| Play app signing key | Held by Google if Play App Signing is on | | Play developer account owner | n/a. **Not verified** whether Play App Signing is enabled (Play Console → Test and release → App integrity) |
| Model/release manifest key (ECDSA P-256) | Signs `models.json` and `release.json` | public half = `hisaab.modelKey` | Not verified | `HisaabSaathi – model manifest signing key` (**proposed**) |

When this was written, the keystores existed only on the maintainer's PC, outside the repo. No copy is in git, SharePoint or the
GitHub history (checked 2026-12-15). **Losing the sideload key means sideloaded phones can never update again. Losing the
upload key needs a Google upload-key reset.** Moving both into the company vault is the first item in [08](08-open-issues.md).

An APK signed with the Play upload key won't install as an update over a phone that has the `CF:32` sideload build.

## Building a release

Build the APK and AAB in **two separate Gradle runs**: the ABI splits switch off only for bundle tasks.

```powershell
cd android
.\gradlew.bat test
# Sideload APK (original key). Output: app\build\outputs\apk\release\app-arm64-v8a-release.apk
.\gradlew.bat :app:assembleRelease -Phisaab.signing=C:\path\outside\repo\hisaabsaathi-release.properties
# Play bundle (upload key). Output: app\build\outputs\bundle\release\app-release.aab
.\gradlew.bat :app:bundleRelease  -Phisaab.signing=C:\path\outside\repo\play-upload.properties
# Check which key signed each
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-arm64-v8a-release.apk
keytool -printcert -jarfile app\build\outputs\bundle\release\app-release.aab
```

Before each release: bump `versionCode` (must always increase) and `versionName` in `app/build.gradle.kts`; add release
notes in `en-US`, `hi-IN`, `ta-IN`, `te-IN`, `kn-IN` (Play has no Odia release-notes language).

## Google Play Console

| Item | State (from the maintainer's `HANDOFF.md`, 2026-12-14, unless marked) |
|---|---|
| Developer account | AcxelinLabs. **Not verified:** the owner account, and whether the company or a person owns it |
| App | HisaabSaathi, `com.acxelinlabs.hisaabsaathi`, category Finance, target audience 18+ |
| Tracks in use | **Open testing**: 0.9.43 (versionCode 62) in 6 countries, submitted for review 2026-12-12 |
| Production | **Not set up** (countries, a production release, review and publish still to do) |
| Internal / closed testing | Not verified |
| Review result for 0.9.43 | **Not verified** (Play Console → Publishing overview) |
| Store contact | Website `https://acxelinlabs.com` (type the full `https://`), email per `rules.md` §9 |
| Declarations | Data safety, content rating, ads, health apps, foreground service (`dataSync`, voice-pack download) all submitted |

Play Console rules: never accept terms, publish or send for review without the product owner's explicit go-ahead.

### Shipping an update on Play

1. Build and verify the AAB (above).
2. Play Console → Test and release → Testing → **Open testing** (or Internal testing first) → Create new release → upload the AAB
   → release notes → Next → Save.
3. Publishing overview → **Send changes for review** (needs the owner's go-ahead). Review takes up to about 7 days.
4. To reach everyone: Production → Create new release → **Promote release** from open testing, and use a staged rollout (for
   example 10%, then 50%, then 100%).

### Shipping an update to sideload users (Hugging Face)

1. Print the APK's SHA-256 and compare it with the build you tested.
2. Upload as `HisaabSaathi.apk` to `AcxelinLabs/hisaabsaathi-model` and confirm size and ETag with `curl -sIL .../resolve/main/HisaabSaathi.apk`.
3. Regenerate and sign `release.json` with `android/tools/models/model_manifest.py` (model manifest key, from the vault), then
   upload `release.json` + `release.json.sig`. Phones check weekly on Wi-Fi. (Not done for 0.9.43: `release.json` still says 0.9.42.)

### Model updates (no app release)

`docs/models/updating-the-model.md`: upload the model file, sign `models.json` pinned to that HF commit, upload `models.json` + `.sig`.
Phones check weekly on Wi-Fi, verify the signature, test the model, then switch.

## Rollback

| What went wrong | Rollback |
|---|---|
| Bad Play release, **staged rollout still running** | Production → release → **Halt rollout**. Phones that already updated keep it. |
| Bad Play release, fully rolled out | Play can't downgrade installed apps. Ship a fix with a **higher versionCode** (rebuild the last good commit with a bumped versionCode if needed). |
| Bad open-testing release | Create a new open-testing release with the last good code and a higher versionCode, or pause the track. |
| Bad sideload APK | Re-upload the last good APK (HF keeps history: `huggingface.co/AcxelinLabs/hisaabsaathi-model/commits/main`) and re-sign `release.json` pointing at a **higher** versionCode build of good code. Phones won't install a lower versionCode over a higher one. |
| Bad model | Re-sign `models.json` with a higher `version` that points at the previous model's pinned commit URL, then upload. Model URLs are pinned to HF commits, so old files stay reachable. |
| Bad code on `main` | `git revert <sha>`, then a normal release. There are no tags, so note the release commit SHA of each shipped build. |

Release commits on `main`: 0.9.43 = `b0f4ad9`, 0.9.42 = `39cf456`, 0.9.41 = `9e00df1`, 0.9.40 = `02d186b` (IDs after the 2026-12-15 history rewrite). Tags are recommended
from now on: `git tag v0.9.43 b0f4ad9`.
