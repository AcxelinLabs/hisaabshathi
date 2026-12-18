# HisaabSaathi — Engineering & Operational Skills (`skills.md`)

Reusable workflows, checklists, and playbooks for building, auditing, localizing, testing, signing, and shipping HisaabSaathi.

---

## Skill 1: Voice, Audio & Lifecycle Audit
**When to use:** After adding any new screen, dialog, button, tab, or voice flow.
1. Verify every `AlertDialog`, `ModalBottomSheet`, and info panel calls `vm.stopSpeaking()` / `vm.pauseAudio()` in `onDismissRequest` AND on every confirm/OK/cancel button.
2. Verify every tab switch, screen navigation, and swipe calls `vm.pauseAudio()`.
3. Verify `MainActivity.onPause()` calls `vm.pauseAudio()` so leaving the app stops both TTS and mic recording immediately.
4. Verify every listening state renders the pulsing red round `LiveMicButton` and every idle voice-answer prompt renders the amber/marigold round `LiveMicButton`.

---

## Skill 2: Adding or Updating Strings Across All 6 Languages
**When to use:** Whenever adding or editing UI text, spoken prompts, or TTS readback.
1. Add/update the string in `android/core/src/main/kotlin/com/acxelinlabs/hisaabsaathi/core/Strings.kt` (Hindi, Odia, English).
2. Add the **exact English key** and natural colloquial translations in:
   - `android/core/src/main/kotlin/com/acxelinlabs/hisaabsaathi/core/i18n/Te.kt` (Telugu)
   - `android/core/src/main/kotlin/com/acxelinlabs/hisaabsaathi/core/i18n/Kn.kt` (Kannada)
   - `android/core/src/main/kotlin/com/acxelinlabs/hisaabsaathi/core/i18n/Ta.kt` (Tamil)
   - (And `Voice.kt` if it is a voice-navigation prompt.)
3. Avoid hardcoding "today" / "आज का" in general recording prompts so users feel comfortable logging past dates too.
4. Run `:core:test` to verify `Strings.missing` is empty across all 6 `Lang.entries`.

---

## Skill 3: Expanding Multilingual NLP (Spending, Dates, Loans & Queries)
**When to use:** When adding new spending vocabulary, sentence patterns, loan flows, or voice queries.
1. **Check keyword collisions first:**
   - Never add short Indic words that fuzzy-match common postpositions (e.g. Odia `ପାଇପ୍` colliding with `ପାଇଁ`) or verbs that double across roles (e.g. Telugu `కట్టాను` colliding with loan repayment; Odia bare `ଭଡ଼ା` colliding with `TRAVEL` bus fare).
2. **Test sentence formation on unseen items:**
   - Verify `"paid <N> for <unseen item>"`, `"<unseen item> cost <N>"`, `"मैंने <item> के लिए <N> दिए"`, `"<item> కి <N> ఇచ్చాను"`, `"<item> ಗೆ <N> ಕೊಟ್ಟೆ"`, `"<item> க்கு <N> கொடுத்தேன்"`, `"<item> ପାଇଁ <N> ଦେଲି"` all extract `EXPENSE` with a clean `item=` label and never collide with `PAYMENT` (employer wages).
3. **Verify loan separation:**
   - Test both `LOAN_TAKEN` and `LOAN_GIVEN` across all 6 languages with friend/person names (`Contractors.extractLoanPerson`), verifying `Totals.duePaise` (employer dues) stays untouched while `Totals.inHandPaise` updates accurately.
4. **Always run `CorpusTest` (638 prompts):** All 6 language corpora (`en`, `hi`, `hi-Latn`, `or`, `te`, `kn`, `ta`) must hit 100% accuracy.

---

## Skill 4: Auditing Unresponsive / Silent UI Actions
**When to use:** Before every pilot release or after mentor QA.
1. Check every `onClick` handler across `Screens.kt`, `SetupScreens.kt`, `PeopleScreens.kt`, `OnboardingScreens.kt`, and `Photos.kt`:
   - Does it give immediate feedback (spinner, disabled state, Toast, or navigation)?
   - Does any background task use `ExistingWorkPolicy.REPLACE` where re-tapping could kill in-flight work? (Prefer direct foreground coroutine + `ExistingWorkPolicy.KEEP` fallback.)
   - Does any file/PDF/bitmap export run on the main thread? (Move to `Dispatchers.IO` + guard with `exporting` StateFlow.)
   - Do external `startActivity` intents (`mailto:`, `https:`, share sheets) have a graceful fallback (clipboard copy + Toast) when no target app exists?
   - Do network failures surface in **Settings → More → Last problem**?

---

## Skill 5: Windows Build, Sign & Publish Release Playbook
**When to use:** Shipping a new signed release (`v0.9.XX`) to Hugging Face and GitHub.
1. **Environment setup (PowerShell 5.1):**
   ```powershell
   $env:JAVA_HOME='C:\Program Files\Microsoft\jdk-21.0.13.102-hotspot'
   $env:ANDROID_HOME='C:\Android\sdk'
   ```
   Use `--init-script` pointing to the scratch `build-dir.init.gradle.kts` to avoid OneDrive file-locking issues.
2. **Bump version & badge:**
   - Increment `versionCode` and `versionName` in `android/app/build.gradle.kts`.
   - Generate `docs/brand/download-v0.9.XX.png` matching the gold-bordered dark-green pill design and update `README.md`.
3. **Verify tests & build signed release APKs:**
   - Run `:core:test` and `:app:testDebugUnitTest`.
   - Run `:app:assembleRelease` and then `.\gradlew.bat --stop`.
   - Verify APK signature with `apksigner verify --print-certs` (must match local release cert `cf3276e6...`).
4. **Sign `release.json` & upload to Hugging Face (`AcxelinLabs/hisaabsaathi-model`):**
   - Sign `release.json` with ECDSA P-256 SHA-256 using local `C:\keys\hisaab-model-key.pem` (never printing private keys) and verify `release.json.sig` against `hisaab.modelKey` in `android/gradle.properties`.
   - Upload `HisaabSaathi.apk` (`app-arm64-v8a-release.apk`), `release.json`, and `release.json.sig` in one atomic HF commit.
5. **Commit & push to GitHub:**
   - Remove the previous `docs/brand/download-v0.9.prev.png` and stage the new lowercase `docs/brand/download-v0.9.XX.png` via `git hash-object -w` + `git update-index --add --cacheinfo 100644`.
   - Write a UTF-8 no-BOM commit message, commit with `--author="QubitMan <lakshmimonish@acxelinquantum.com>"` (no co-author lines), verify `git status -s` is clean, and push to `origin Qubit-Man-workspace` and `origin HEAD:main`.

---

## Skill 6: Change an Accounting Rule End to End (0.9.43 playbook)
**When to use:** Any change to how earnings, advances, owed amounts or "Money in pocket" are computed.
1. Write the rule and 5+ worked examples in `CLAUDE.md` first (they double as the test cases).
2. Implement in `Ledger.totals` (`core`), exposing new fields on `Totals` (e.g. `owedPaise`, `taggedEarnedPaise`).
3. Update every consumer: Home totals, Ledger day view, Hisaab tab (`Screens.kt`), contractor card + "Mark paid", `Exporter.kt` (PDF + WhatsApp slip), spoken summaries in `Voice.kt`.
4. Update `LedgerTest`, `RealWorldStressTest`, `ItemsTest`, then run `:core:test` and `:app:testDebugUnitTest`.
5. Add any new wording to all 6 languages (Skill 2) and keep green = money in, red = money out/owed.

---

## Skill 7: Capture Promo Screens From the Real App
**When to use:** After any UI or wording change that shows in the store listing or promo videos.
1. Run `$env:PROMO_SCREENS=1; .\gradlew.bat :app:testDebugUnitTest --tests "com.acxelinlabs.hisaabsaathi.PromoScreensTest"` (the test is skipped unless `PROMO_SCREENS` is set). Delete `app/build/test-results` first if OneDrive locked it.
2. PNGs land in `android/app/build/screens/promo/promo-<lang>-<name>.png` (1080x2340, all 6 languages, including `05b-share-slip`).
3. `playstore-assets/promo/screens.py` converts them to `engine/app/<lang>/<name>.png` and measures the highlight boxes into `engine/app/boxes.js`.

---

## Skill 8: Build the Promo Video in 6 Languages (`playstore-assets/promo`, outside the repo)
**When to use:** Updating or re-recording the YouTube / Play promo films.
1. All wording lives in `langs.py` (`NARRATION`, `RAJU`, `UI` per language). Add a new string to all six languages.
2. Voices: ElevenLabs CLI (`eleven_v4`, `--language-code`), narrator speed 0.85, Raju 1.0. Keep the API key in `%USERPROFILE%\.elevenlabs\hisaabsaathi.env`: never open, print or ask for it; set `ELEVENLABS_TELEMETRY=off`.
3. Build one language: `HS_LANG=ta py -3 build.py timeline video mix`; all six: `bash render-all.sh [langs...]`. Output: `out/<lang>/HisaabSaathi-promo-<lang>-1080p.mp4` plus a 720p preview. Frames render in parallel Chrome workers (`engine/render.js --jobs`).
4. To fix one scene without re-rendering everything, use `bash patch-payday.sh <langs>` as the model: render only that time range and overlay it, keeping the audio.
5. Check a contact sheet (`ffmpeg ... fps=1/6,tile=4x4`) of each language before sending: logo, captions in the right script, no overlapping text, the end card.
6. Lip sync for Raju's line uses ElevenLabs web Sync 3 on a slowed clip; downloads must be the full-size `content.mp4`, not the 480p preview. The maintainer uploads the films to YouTube.

---

## Skill 9: Ship a Release to Hugging Face and Play (0.9.43 playbook)
**When to use:** Every release; supersedes the signing details in Skill 5.
1. Bump `versionCode` / `versionName` in `android/app/build.gradle.kts`; run all tests (Skill 5, step 3).
2. Build the APK with the original key and the AAB with the Play upload key (see `rules.md` §9), as two separate Gradle runs, outputs outside OneDrive.
3. Verify both signatures, print SHA-256s, get the maintainer's checksum, upload to `AcxelinLabs/hisaabsaathi-model` with commit message `HisaabSaathi <version>`, confirm size and ETag.
4. Play Console → Test and release → create/edit the release, drag in the AAB, add release notes (5 languages), Save, Preview and confirm, then Publishing overview. Only send for review when told to.
5. Commit as QubitMan with no co-author line; do not edit the README or upload `models.json` unless asked.
