# 4. Testing

All commands run from `android/` (PowerShell; on macOS/Linux use `./gradlew`). Run `.\gradlew.bat test` before every commit.

## Quick reference

| What | Command | Where results go |
|---|---|---|
| Everything (core + app debug + app release unit tests) | `.\gradlew.bat test` | `*/build/reports/tests/` |
| Core logic only (fast, no Android) | `.\gradlew.bat :core:test` | `core/build/reports/tests/test/index.html` |
| App tests, debug variant | `.\gradlew.bat :app:testDebugUnitTest` | `app/build/reports/tests/testDebugUnitTest/` |
| One test class | `.\gradlew.bat :app:testDebugUnitTest --tests "com.acxelinlabs.hisaabsaathi.AppFlowTest"` | |
| Core accounting rules | `.\gradlew.bat :core:test --tests "com.acxelinlabs.hisaabsaathi.core.LedgerTest"` | |
| Promo / store screenshots (6 languages) | `$env:PROMO_SCREENS=1; .\gradlew.bat :app:testDebugUnitTest --tests "com.acxelinlabs.hisaabsaathi.PromoScreensTest"` | `app/build/screens/` |
| Upload-service integration test against a running server | `$env:HISAAB_SHARE_URL='http://localhost:8080'; .\gradlew.bat :core:test --tests "*ShareClientLiveTest"` | Skipped when `HISAAB_SHARE_URL` is unset |
| Server tests (Python) | `cd ..\server; pytest` | |

Results at the 0.9.43 release (from `HANDOFF.md`): core 249 tests (4 skipped); app debug and release 96 each (6 skipped);
0 failures after reruns. **Re-run for this handoff on 2026-12-15** (`main` at `6333fd3`, now `423e334` after the 2026-12-15 history rewrite; same files; JDK 21.0.13, Windows 11):
`.\gradlew.bat test` passed in 12 min 21 s. Core 249 tests (4 skipped); app debug 96 (6 skipped); app release 96
(6 skipped); 0 failures. The first attempt failed with `Unable to delete directory ...\core\build\...` (a locked build
folder). It passed once the build folder was redirected with an init script (see [03](03-local-setup.md#common-problems)).

## Unit tests (`android/core/src/test`)

Plain JUnit 4 on the JVM. They cover the accounting rules (`LedgerTest`, `ContractorsTest`), parsing in six languages
(`CorpusTest`: 638 prompts, which must stay at 100%; `LongformMultiEntryTest`, `SpokenDateTest`, `SpokenNumbersTest`,
`MisheardSpeechTest`, `RealWorldStressTest`, `FuzzTest`), translations (a missing string in any language fails the build),
sealing (`SealTest`), and signed update manifests (`ModelUpdatesTest`, `AppUpdatesTest`).

## Integration tests (`android/app/src/test`, Robolectric)

Robolectric 4.15 runs the real app, its Room/SQLCipher database, WorkManager (`work-testing`) and DataStore on the JVM, with no
device needed: `MigrationTest` (database migrations), `PackDownloadTest`, `LanguagePacksDownloadTest`, `ModelUpdaterTest`,
`SharingTest`, `ResumeTest`, `SetupVersionTest`.

## Android UI automation (Compose UI tests)

UI tests use **Jetpack Compose UI testing** (`androidx.compose.ui:ui-test-junit4`, `createComposeRule` /
`createAndroidComposeRule`). They run under Robolectric, and **Roborazzi** saves a screenshot of every screen visited to
`app/build/screens/`. The suites are `AppFlowTest` (end-to-end voice flow), `WelcomeTest`, `SequentialOnboardingTest`,
`VoiceFirstTest`, `VoiceNavigationTest`, `ReviewFlowTest`, `LedgerEditTest`, `FaceAndPeopleFlowTest`, `PhotosTest`,
`PlaceFieldsTest`, `FontScaleAndThemeTest`, `EditFormScreenshotTest` and `PromoScreensTest`.

**There is no on-device instrumented suite (`app/src/androidTest`) yet.** The Compose tests above run on the JVM only. To run the
same kind of test on a real phone or emulator, add `app/src/androidTest`, set
`testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"` and add `androidTestImplementation` dependencies
(`ui-test-junit4`, `androidx.test.ext:junit`, `androidx.test:runner`, and optionally `espresso-core`). Then run
`.\gradlew.bat :app:connectedDebugAndroidTest` with a device attached. This is listed in [08](08-open-issues.md).
Playwright is not used. It does not drive native Android UI.

## CI

`.github/workflows/android-tests.yml` runs `./gradlew :core:test :app:testDebugUnitTest` on Ubuntu with JDK 21 on every
push to `main` / `Qubit-Man-workspace` and every PR that touches `android/`. On failure it uploads the test reports as an
artifact. `main` has no branch protection, so CI does not block merges.

## Known flaky tests

`SharingTest` (DataStore rename on Windows) and `FaceAndPeopleFlowTest` (timeouts) fail under heavy CPU load. Rerun them alone
before investigating.

## Manual release smoke test (before promoting a build)

1. Install the release APK/AAB build on an Android 10 phone and a current phone.
2. Choose each of the six languages once; check that the app speaks first and listens.
3. Say "Today I earned 600 rupees", confirm with "yes", then check Home, Ledger and the Hisaab tab totals.
4. Update over an existing install (sideload APK over the previous APK) and confirm the records survive.
5. Turn "Help improve" off and on in Settings.
