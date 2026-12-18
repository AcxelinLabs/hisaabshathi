# HisaabSaathi: developer handoff and AI context prompt

Written 2026-12-14, at the end of the 0.9.43 release work. Updated 2026-12-15 for the handoff to Acxelin Quantum.
Read this first, then [`docs/handoff/`](docs/handoff/README.md), `CLAUDE.md`, `rules.md` and `skills.md`.
Everything here was true on `main` when it was written. If code and this file disagree, the code wins: fix the file.

---

## Company handoff (2026-12-15): start here

| What | Where |
|---|---|
| Full handoff pack (requirements, architecture, setup, testing, release/rollback, operations, owners, open issues, repo move) | [`docs/handoff/`](docs/handoff/README.md) |
| Company copy for non-developers | SharePoint: Acxelin Quantum → Documents → General → HisaabSaathi |
| Code today | https://github.com/AcxelinLabs/hisaabshathi (**public**). Moving to a private repo under https://github.com/AcxelinQuantum is planned and needs the org owner ([09](docs/handoff/09-repo-migration.md)) |
| Models | https://huggingface.co/AcxelinLabs/hisaabsaathi-model (production), https://huggingface.co/AcxelinLabs/hisaab-pilot-model (pilot ASR) |
| Promo videos and thumbnails | Google Drive "HisaabSaathi-YT": https://drive.google.com/drive/folders/1oKYsjCxFjgzt6295JSZ8JKccQ2_UoMJz (personal account; copy to company storage) |
| Package ID | `com.acxelinlabs.hisaabsaathi`, 0.9.43 (versionCode 62) |

**Checked on 2026-12-15:** `.\gradlew.bat test` passes (core 249 tests, 4 skipped; app debug and release 96 each, 6 skipped;
0 failures). No keystore, key file or `.properties` with secrets is anywhere in git history. `release.json` on Hugging Face
still announces 0.9.42.

**Credentials policy:** keystores, passwords, tokens, private keys and recovery codes are never written in git, SharePoint,
chat or this file. Each one lives in a company vault record. Its owner and record name are listed in
[`docs/handoff/07-third-party-and-owners.md`](docs/handoff/07-third-party-and-owners.md#credentials). Moving the keys off the
maintainer's PC into the vault is the first handoff task.

**Not verified at handoff** (full list in [`08-open-issues.md`](docs/handoff/08-open-issues.md#not-verified)): the Play review result
for 0.9.43; Play developer account owner and whether Play App Signing is on; which upload service live builds use (the
committed `hisaab.shareUrl` is a Render URL whose root returns 404) and whether the Azure deployment is running; owners of the
Hugging Face org, Azure, Render, YouTube and ElevenLabs accounts; on-device (instrumented) tests, since none exist yet.

---

## 0. Paste this to your AI coding agent

> You are continuing work on **HisaabSaathi (हिसाब साथी)**, a voice-first, offline Android wage and expense ledger for India's
> daily-wage workers, in six languages (Hindi, Odia, Telugu, Kannada, Tamil, English). The repo is
> `github.com/AcxelinLabs/hisaabshathi`; `main` is the release branch. Read `HANDOFF.md`, `CLAUDE.md`, `rules.md` and
> `skills.md` before changing anything. Judge every decision against a tired worker with a cheap phone, patchy data and little
> reading ability. Voice comes first and typing is the fallback. Every new string needs all six languages. Money in is green,
> money out and owed is red. Follow the accounting rules in `CLAUDE.md` exactly (advances are wages paid early; "Balance" is
> "Money in pocket"; "Still owed to you" is summed per contractor). Run `./gradlew test` before every commit; commit as
> QubitMan with no co-author line. Never print, paste, commit or upload signing keys, keystore passwords, `.properties` contents,
> API keys or tokens, and never upload workers' recordings to Hugging Face. Ask before pushing to `main`, deleting anything,
> changing a repo's visibility, editing model cards, accepting terms, publishing, or sending anything to Google for review.

---

## 1. What the product is

- **Who it is for:** construction, brick-kiln, loading, farm and domestic workers. Many read little or not at all. Cheap Android 10+ phones, prepaid data.
- **Core loop:** the worker taps one mic button and says one entry (*"Today I worked 8 hours, 120 pieces at 5 rupees, took 300 advance"*). The app reads it back, listens for yes/no, then saves. Typing and buttons are always a fallback, never the first path.
- **Works offline** after a one-time voice-pack download. The ledger is encrypted on the phone (SQLCipher + Android Keystore).
- **Share proof of wages:** one tap shares a WhatsApp slip (image) or a PDF in the worker's language.
- **Other features:** bill / advance-slip photo scanning (on-device OCR), loans and friends tracked separately, daily 3 PM and 9 PM reminders, several people per phone with optional on-device face lock, minimum-wage lookup by state (`data/minimum-wages`), backup and restore.
- **"Help improve" (default on, team decision since 0.9.12):** short voice clips and what the app understood go to the team's Azure account in India over Wi-Fi, sealed with RSA-OAEP + AES-256-GCM. The worker is told once, aloud and on a card, and can turn it off any time (turning it off deletes what is waiting). Names, phone, Aadhaar, bank and UPI numbers are never kept or sent.

## 2. Repo map

| Path | What it is |
|---|---|
| `android/core` | Pure Kotlin logic with the unit tests: `Ledger.kt` (totals, owed, money in pocket), `Strings.kt` + `i18n/Te.kt, Kn.kt, Ta.kt, Voice.kt` (all six languages), `SpokenDate.kt`, `Contractors.kt`, the 638-prompt `CorpusTest`. |
| `android/app` | Compose UI and Android glue: `Screens.kt` (Home, Ledger, Hisaab tab), `SetupScreens.kt`, `PeopleScreens.kt`, `OnboardingScreens.kt`, `Photos.kt`, `Speech.kt` (TTS), `Sharing` (uploads), `export/Exporter.kt` (PDF + slip). |
| `server/` | Python upload service and the "improve" pipeline for the Azure deployment (`server/README.md`, `tools/deploy-server.sh`). |
| `DOCS/` | Privacy policy, play-store text, design, models, testing notes, `improve-loop.md`. |
| `data/minimum-wages` | State minimum-wage tables. |
| `release.json` / `release.json.sig` | Signed update manifest (ECDSA P-256; verified in the app against `hisaab.modelKey` in `android/gradle.properties`). |
| `*.patch`, `hf_*.py` | Training and model-publish scratch from earlier ASR work; not part of the app build. |
| `rules.md`, `skills.md`, `CLAUDE.md` | The working agreements. `CLAUDE.md` is the short authoritative one. |
| **Outside the repo:** `playstore-assets/` | Store graphics, the promo-video pipeline (`promo/`), the foreground-service demo clip. It sits next to the repo on the maintainer's machine and is **not in git**: ask the maintainer for a copy. |

Models and APK/AAB files live on Hugging Face: `AcxelinLabs/hisaabsaathi-model`. Workers' recordings never go there.

## 3. Where things stand (2026-12-14)

- **Version 0.9.43 (versionCode 62)** is built, committed and on `main`.
  - APK: arm64, 132,700,202 bytes, SHA-256 `1e51a799f2b84945323745963d2be54364ea680254dba009fc3c7448e14e2ac2`, signed with the original key (`CF:32:76:E6…`), uploaded to Hugging Face as `HisaabSaathi.apk` (commit `4339e76`).
  - AAB: 169,420,418 bytes, SHA-256 `7533661d504eeadc0f9894d85303d22403923c5bf3c0bb9f31b9aaf62816160e`, signed with the Play upload key (`4E:F1:C2:5B…`), uploaded to Hugging Face as `HisaabSaathi.aab` (commit `cb60dbc`) and to Play Console.
- **Tests at release:** `core` 249 tests (4 skipped), app debug and release 96 each (6 skipped, the promo screen test), 0 failures after reruns. `SharingTest` and `FaceAndPeopleFlowTest` failed once each under CPU load and passed alone.
- **Google Play:** on 2026-12-12 all 11 pending changes were **submitted for review** (open-testing release 0.9.43 in 6 countries, store listing with the English promo video, Finance category, content rating, target audience 18+, privacy policy, ads, data safety, health apps, foreground-service declaration, website `https://acxelinlabs.com`). Google's review takes up to about 7 days; the result arrives by email and in Play Console → Publishing overview. The status after submission has **not been checked**.
- **Promo videos:** six finished films (`hi or te kn ta en`, 77 to 86 s each, 1080p) and six 1280x720 thumbnails plus `youtube-description.md` are in `playstore-assets/promo/out/`. The maintainer uploads them to YouTube.

## 4. What was built in this stretch (0.9.43 and the launch kit)

1. **New accounting rules** (see `CLAUDE.md`): advances are wages paid early; unnamed work with an unnamed advance is owed like a contractor; "Still owed to you" shown in red on the Hisaab tab and spoken when > 0; "Mark paid" only when something is owed; **"Balance" renamed "Money in pocket"** (cash actually held) in all six languages (e.g. *जेब में पैसे*, *பாக்கெட்டில் பணம்*).
2. **Promo video engine** (`playstore-assets/promo`): HTML/JS scenes rendered frame by frame with puppeteer + local Chrome, piped to ffmpeg; one build parameterised by `HS_LANG`; parallel chunk rendering; ElevenLabs `eleven_v4` voices (narrator speed 0.85); Raju's line lip-synced with ElevenLabs web Sync 3; real Acxelin Labs logo; "khatha" spelling; a share-slip shot showing "Still owed" and "Money in pocket"; per-language captions, thumbnails and YouTube chapter times. A scene can be re-rendered alone (`patch-payday.sh`).
3. **`PromoScreensTest`** captures real app screens in all six languages for the store and videos.
4. **Foreground-service demo recording** for Play's `dataSync` declaration (voice-pack download), with private notifications cut and other apps blurred.
5. **Play Console setup:** website fixed to `https://`, foreground-service declaration saved, open-testing release created and uploaded, Data safety reviewed, everything submitted.
6. **Signing clarified:** two keys exist (see section 6).

## 5. Decisions already made (do not re-litigate)

- Voice first, typing second; the app speaks, listens, reads back, confirms yes/no.
- "Help improve" is on by default and disclosed everywhere (listing, privacy policy, Data safety).
- **Money in pocket means cash actually held** (not "wages minus spending" in the abstract).
- An unnamed work entry with an unnamed advance counts as owed ("Yes, owed ₹300"), unlike an unnamed work entry alone, which counts as paid in hand.
- Videos are made in all six languages from one engine rather than re-shot; only Raju's lip-synced line is regenerated per language.
- The English text spells it **khatha**, not "khata".
- Narrator is a slower female voice (0.85).
- The 0.9.43 APK stays on the original key so existing installs update; the Play bundle uses the new key.
- The README is not edited in release jobs (its download badge still says v0.9.42), and `models.json` is not uploaded unless asked.
- Commits are authored as QubitMan, no co-author lines; `main` is the release branch.

## 6. Signing and release (short form; full rules in `rules.md` §9 and `skills.md` skills 5 and 9)

| Artifact | Key | Certificate SHA-256 starts | Owner / vault record (no values here) |
|---|---|---|---|
| Sideload APK (Hugging Face) | original release key | `CF:32:76:E6` | Maintainer today (not verified) → `HisaabSaathi – Android sideload release key` |
| Play AAB | Play upload key | `4E:F1:C2:5B` | Maintainer today (not verified) → `HisaabSaathi – Play upload key` |
| `models.json` / `release.json` | model manifest key (ECDSA P-256) | public half in `hisaab.modelKey` | Not verified → `HisaabSaathi – model manifest signing key` |

Until the vault records exist, the keystores sit only on the maintainer's PC, outside the repo. Keep each signing
`.properties` file outside the checkout (shape: `docs/handoff/examples/signing.example.properties`).

- Choose with `-Phisaab.signing=<properties file>`; verify with `apksigner verify --print-certs` / `keytool -printcert -jarfile`.
- An APK signed with the `4E:F1` key will **not** update a phone that has the `CF:32` build (the user would have to uninstall and lose data).
- Build APK and AAB in two separate Gradle runs (the ABI splits switch off for bundle tasks).
- Environment: JDK 21, `ANDROID_HOME=C:\Android\sdk`. Keep the repo and build output out of OneDrive.

## 6a. Quick start

```powershell
git clone https://github.com/AcxelinLabs/hisaabshathi.git
cd hisaabshathi\android
$env:ANDROID_HOME = 'C:\Android\sdk'
.\gradlew.bat test                       # core + app unit tests (run before every commit)
.\gradlew.bat :app:assembleRelease       # split APKs (needs a signing .properties, else the debug key is used)
.\gradlew.bat :app:bundleRelease         # Play bundle
```

Promo screens: `$env:PROMO_SCREENS=1; .\gradlew.bat :app:testDebugUnitTest --tests "com.acxelin.hisaabsaathi.PromoScreensTest"`.

## 7. Open items and gotchas for the next developer

- [ ] **Check Play review status** (sign in to Play Console as the AcxelinLabs developer; passwords are never typed by an agent). Fix anything Google flags. Warning already known: no native debug symbols uploaded (does not block review).
- [ ] **Update the 8 Play phone screenshots**: they were made on 11 Dec and may still say "Balance". Retake with `PromoScreensTest` and replace them in Main store listing (a listing-only change, no new build).
- [ ] **Add the promo video link per language** once the maintainer has uploaded the films to YouTube (Play takes one video per listing language; only the English one is attached today).
- [ ] **`release.json` / `release.json.sig` were not regenerated for 0.9.43.** Only the APK and AAB were uploaded to Hugging Face. Check whether the in-app update manifest should point at 0.9.43 and, if so, sign it with the model manifest key (vault record `HisaabSaathi – model manifest signing key`, never printed) per `skills.md` skill 5.
- [x] **History clean-up (2026-12-15):** a non-company committer email was rewritten on all branches and force-pushed. Commit IDs from v0.9.22 onward changed (for example `main` `6333fd3` is now `423e334`); re-clone any older checkout.
- [ ] **README download badge** still shows v0.9.42 (intentionally not touched in the release job).
- [ ] Odia has no Play release-notes language; Odia users read the in-app text only.
- [ ] Production track is not set up yet (the dashboard lists: countries, a production release, review, publish).
- [ ] Phone screenshots, thumbnails and the promo pipeline sit outside the repo; keep a copy somewhere shared.
- Known flaky tests under load: `SharingTest` (DataStore rename on Windows) and `FaceAndPeopleFlowTest` (timeouts). Rerun alone before investigating.
- OneDrive can lock `build/` folders and `.git/worktrees`; a harmless `failed to delete '.git/worktrees/...'` message may appear on `git fetch`.
- Play re-adds `http://` to the website field if you type only the domain: use the full `https://acxelinlabs.com`.

## 8. Developer skills this project uses (index; details in `skills.md`)

1. Voice, audio and lifecycle audit (TTS and mic stop on every dismiss, tab switch and `onPause`).
2. Adding strings in all six languages and keeping `Strings.missing` empty.
3. Multilingual NLP: spending vocabulary, spoken dates, loans, `CorpusTest` at 100%.
4. Auditing silent or dead UI actions (feedback, IO threads, intent fallbacks).
5. Windows build, sign and publish playbook (superseded in part by skill 9).
6. Changing an accounting rule end to end (rule text, `Ledger.totals`, every consumer, tests, six languages).
7. Capturing promo screens from the real app (`PromoScreensTest`, `screens.py`).
8. Building promo videos in six languages (ElevenLabs voices, lip sync, parallel rendering, single-scene patching).
9. Shipping a release to Hugging Face and Play (two keys, checksum rule, Play Console steps).

## 9. Rules added or tightened recently (index; details in `rules.md` and `CLAUDE.md`)

- Accounting formula updated (advances are early wages; owed per contractor; Money in pocket) and mirrored in `CLAUDE.md` and `rules.md` §4.
- Release signing, Hugging Face upload and Play Console rules (`rules.md` §9), including the checksum-before-upload step.
- Promo rules: real logo, "khatha", slow narrator, no private data in recordings, API keys never opened or pasted.
- Never put worker data, keys, tokens or passwords in git, logs, chats or uploads.
- Ask first for: pushing to `main` in the normal case, deleting anything, changing a repo's visibility, editing model cards, accepting terms, publishing, sending for review. (Pushing this file to `main` was explicitly requested.)

## 10. Features added across this work (checklist)

- [x] Advances count as wages paid early (never extra income, never an expense).
- [x] "Money in pocket" replaces "Balance", spoken and shown in six languages.
- [x] "Still owed to you" on the Hisaab tab, contractor card and spoken summary; "Mark paid" only when owed > 0.
- [x] Slip (image) and PDF export show owed and money in pocket.
- [x] `PromoScreensTest` capturing all six languages.
- [x] Six promo films, thumbnails, YouTube titles, description and per-language chapters.
- [x] Foreground-service demo clip for Play.
- [x] Play Console: website, foreground-service declaration, open-testing release 0.9.43 with five-language notes, Data safety check, submission.
- [x] Signed APK and AAB uploaded to Hugging Face with size and ETag confirmed.
- [ ] Production release, screenshot refresh, per-language video links, `release.json` refresh (see section 7).
- [ ] Future (2 to 3 months): voice feedback to the developer through the same mic, delivered by WhatsApp. Design and open items: `docs/design/future-voice-feedback.md`.
