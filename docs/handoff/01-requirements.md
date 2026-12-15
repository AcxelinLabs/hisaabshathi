# 1. Requirements

## Tools (versions as pinned in the repo)

| Tool | Version | Where it is set | Checked on the maintainer's PC 2026-12-15 |
|---|---|---|---|
| JDK | **21** (Temurin in CI) | `android/core/build.gradle.kts` (`jvmToolchain(21)`), `.github/workflows/android-tests.yml` | OpenJDK 21.0.13 present |
| Gradle | **8.14.3** (wrapper, downloaded automatically) | `android/gradle/wrapper/gradle-wrapper.properties` | via wrapper |
| Android Gradle Plugin | **8.13.2** | `android/gradle/libs.versions.toml` | |
| R8 override | **9.1.29** (Kotlin 2.4 metadata needs it) | `android/settings.gradle.kts` | |
| Kotlin | **2.4.21**; KSP **2.3.14** | `libs.versions.toml` | |
| Java bytecode target | 17 | `app/` and `core/` build files | |
| Android SDK | Platform **36** (compile and target), build-tools 36.0.0 | `app/build.gradle.kts` | `android-35`, `android-36`, build-tools 35.0.0 and 36.0.0 in `C:\Android\sdk` |
| Android NDK | **27.2.12479018** | `app/build.gradle.kts` (`ndkVersion`) | Not verified |
| Min Android on phones | API 29 (Android 10) | `minSdk = 29` | |
| Python (server, training tools) | **3.11+** | `server/pyproject.toml`, workflows | Not verified locally (`python` not on PATH) |
| Android Studio | Any version that supports AGP 8.13. Not required: everything builds from the command line | | Not verified |

The machine needs about 4 GB of heap for Gradle (`org.gradle.jvmargs=-Xmx4g`). Keep the checkout **outside OneDrive**:
OneDrive locks `build/` folders and Gradle fails with `AccessDeniedException`.

## Accounts and access a developer needs

| Access | Needed for | Granted by |
|---|---|---|
| GitHub repo (write) | Code, CI | A GitHub org admin (see [07](07-third-party-and-owners.md)) |
| Hugging Face org `AcxelinLabs` (write) | Publishing models, APK, `release.json` | HF org admin |
| Google Play Console, app HisaabSaathi | Releases, store listing, review status | Play developer account owner |
| Azure subscription (India region) for "Help improve" | Upload service, nightly pipeline | Azure subscription owner. Not verified (see [08](08-open-issues.md)) |
| Company password vault | Signing keys and tokens | Vault admin |

A developer does **not** need signing keys to build and test: debug builds and unit tests work without them.
Release builds with no signing file fall back to the debug key, which phones with the published app will refuse as an update.
