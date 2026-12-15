# 3. Local setup

Windows (PowerShell) is the maintainer's setup. CI runs the same Gradle commands on Ubuntu.

## 1. Install

- JDK 21 (for example Temurin 21) on `PATH`, or `JAVA_HOME` set to it.
- Android SDK with Platform 36 and build-tools 36.0.0 (Android Studio's SDK Manager, or `sdkmanager "platforms;android-36" "build-tools;36.0.0"`).
- NDK 27.2.12479018 (`sdkmanager "ndk;27.2.12479018"`). Not verified whether a plain unit-test build needs it.
- Git with LFS is **not** needed: no large files live in the git repo. Models and APKs are on Hugging Face.

## 2. Clone (outside OneDrive)

```powershell
git clone https://github.com/AcxelinLabs/hisaabshathi.git C:\Projects\HisaabSaathi\hisaabshathi
cd C:\Projects\HisaabSaathi\hisaabshathi\android
```

After the move to the company org, use the new URL (see [09](09-repo-migration.md)).

## 3. Point Gradle at the SDK

Either set the environment variable:

```powershell
$env:ANDROID_HOME = 'C:\Android\sdk'
```

or create `android/local.properties` (untracked, machine-specific) with one line, `sdk.dir=C\:\\Android\\sdk`.

## 4. Build and run a debug build

```powershell
.\gradlew.bat :app:assembleDebug          # APKs in app\build\outputs\apk\debug\ (one per ABI)
.\gradlew.bat :app:installDebug           # installs on the connected phone or emulator (adb)
```

Most phones need the `arm64-v8a` APK. On first launch the app downloads its voice pack and model (about 0.6 to 1 GB). Use Wi-Fi.

## 5. Configuration

Build-time settings are Gradle properties. Shared, **public** values are committed in `android/gradle.properties`:

| Property | Purpose | Committed? |
|---|---|---|
| `hisaab.shareUrl` | Upload service for "Help improve" | Yes (public URL) |
| `hisaab.shareKey` | **Public** half of the team's sealing key | Yes (public key only) |
| `hisaab.modelKey` | **Public** half of the model/release signing key | Yes (public key only) |
| `hisaab.signing` | Path to a signing `.properties` file | **Never**: pass with `-P` |
| `hisaab.hfTestRepo` / `hisaab.hfTestToken` | Test-only pilot direct upload | **Never**: the token is a write credential, and it ends up readable inside the APK |

Per-developer or secret values go in `%USERPROFILE%\.gradle\gradle.properties` (outside the repo) or on the command line, never in the repo.

### Safe example config

[`examples/signing.example.properties`](examples/signing.example.properties) shows the shape of a signing file, with placeholders
only. Copy it **outside the repo**, for example to `%USERPROFILE%\.android-keys\hisaabsaathi-release.properties` (the default
path the build looks for), and fill it in from the company vault (see [07](07-third-party-and-owners.md#credentials)).
`.gitignore` blocks `*.jks`, `*.keystore`, `*.pem`, `*.key`, `*.p12` and `.env*`, but **not** `*.properties`, so never save a
filled-in copy inside the checkout.

[`examples/user-gradle.example.properties`](examples/user-gradle.example.properties) shows optional per-user Gradle settings.

## 6. Server (optional)

```powershell
cd server
py -3.11 -m venv .venv; .\.venv\Scripts\Activate.ps1
pip install -r requirements.txt -r requirements-dev.txt
pytest
```

Not verified on this machine: Python was not on `PATH` when this was written. Deploying it needs Azure access (`server/deploy/azure.md`).

## Common problems

- `Unable to delete directory ...\build\...` or `AccessDeniedException`: something holds a lock on `build/` (OneDrive, an
  IDE, or another Gradle daemon). Stop the other process, run `.\gradlew.bat --stop`, or build into another folder with an init
  script that sets `layout.buildDirectory` (see `rules.md` §9).
- `SharingTest` / `FaceAndPeopleFlowTest` time out on a busy machine. Rerun them alone before investigating.
- A harmless `failed to delete '.git/worktrees/...'` message on `git fetch` comes from OneDrive.
