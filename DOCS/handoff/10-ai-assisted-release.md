# 10. Releasing a new version with an AI agent (signing files on SharePoint)

Audience: the maintainer, the mentor who approves the process, and the AI coding agent (Claude Code or similar) that is asked to do the release.
Status: draft for review. Nothing in this document is a secret. Keep it that way.

---

## 1. Purpose

A release of HisaabSaathi needs two signing identities (see `rules.md` section 9). The Play upload key is stored on the company SharePoint (`Keys & Secrets` folder); the original APK key still has to be added there (section 2). This document tells an AI agent how to fetch them, build, sign, verify and publish a new version without ever exposing the keys, and tells the people involved what they must provide and approve.

## 2. What is stored on SharePoint

Location: SharePoint site **Acxelin Quantum** → Documents → `General/HisaabSaathi/Keys & Secrets` (the sharing link is given by the mentor to the maintainer; it is not written in this repo or in any chat with the agent).

Contents of the folder when this document was written:

| File | What it is | Use |
|---|---|---|
| `hisaabsaathi-release.jks` | A keystore. To be confirmed by its fingerprint after download: it should be the **Play upload key**, certificate SHA-256 starts `4E:F1:C2:5B`. | Signing the Play **AAB** (Hugging Face `HisaabSaathi.aab`, Play Console upload). |
| `play-upload.properties` | The build's signing settings for that keystore (they include passwords). | Passed to Gradle with `-Phisaab.signing=`. |
| `HISAABSAATHI keys.docx` | A notes document. Not read for this draft. If it contains passwords, treat it as a secret (section 3). | None for the agent. |

**Missing from the folder:**

| Item | Used for | Public fingerprint (safe to write down) |
|---|---|---|
| Original release keystore and its `.properties` (kept in `~/.android-keys/` on the maintainer's old PC) | Signing the sideload **APK** (Hugging Face `HisaabSaathi.apk`). Phones that installed an earlier APK only accept updates signed with this key. | starts `CF:32:76:E6` |
| (Optional) model signing key `hisaab-model-key.pem` | Signing `release.json` (in-app update manifest); only when it changes. | n/a |

Until the original APK key is also stored (in its own folder, for example `Keys & Secrets/apk-key/`), an AI agent can build and sign the **AAB** from SharePoint but **cannot release the APK**. Do not sign the APK with the Play upload key: installed phones would refuse the update.

The two keystores share the file name `hisaabsaathi-release.jks`, so keep them in clearly named separate folders (`apk-key/`, `play-upload-key/`) and never copy them into the same folder.

## 3. Security rules (read before anything else)

1. **A keystore is only as safe as its password.** The `.properties` files contain the passwords. Do not keep a keystore and its `.properties` file in the same SharePoint folder with the same permissions. Preferred: keystore in one restricted folder, passwords in the company password manager (or a second restricted location).
2. **Least access.** Only the maintainer and the mentor can open the folder. No "anyone with the link". Turn on SharePoint version history and access logging for it.
3. **The AI agent never prints, pastes, summarises or commits** a keystore, a `.properties` file, a password, an alias password, or a `.pem` file. It does not put their contents in chat, logs, commit messages, pull requests, Hugging Face uploads or this repo.
4. **Passwords are handed over by a person, not in chat.** The maintainer exports them into the shell session (`$env:...`) or points the build at the `.properties` file. The agent must never ask for a password in the conversation and must stop if one is pasted into the chat (tell the maintainer to rotate it).
5. **Temporary, outside the repo and outside OneDrive.** Download the files to a new empty folder such as `C:\keys-tmp\<date>\`, use them, then delete the folder when the release is finished. Never place them under `C:\Projects\HisaabSaathi\hisaabshathi`. `.gitignore` is not a safeguard.
6. **Workers' recordings are never uploaded to Hugging Face** or anywhere except the team's Azure account in India.
7. **The agent asks first** before: pushing to `main`, deleting anything, changing a repo's visibility, editing a model card, accepting terms, publishing or sending anything to Google for review.
8. **Lost or leaked key?** Stop. Tell the mentor. Play can reset an upload key; the original APK key cannot be replaced for existing sideloaded installs, so a leak of it is serious.

## 4. What the person running the release provides

- Access to SharePoint (signed in on the machine; the agent does not type passwords).
- The keystore passwords, set as environment variables or inside the local `.properties` file the build reads (the agent does not open that file).
- The version number to release, and what changed (one or two lines per language where possible).
- The SHA-256 of the build they expect, if they want the agent to compare before uploading (see step 9).
- Logged-in `hf` CLI (QubitMan, access to AcxelinLabs) and, for Play, a signed-in Play Console browser session.

## 5. Procedure the AI agent follows

Run PowerShell. Replace `0.9.NN` and `NN+1` with the real numbers.

1. **Get the code.** `git checkout main`, `git pull`, confirm a clean tree. Read `CLAUDE.md`, `rules.md`, `skills.md`, `HANDOFF.md`.
2. **Fetch the keys** from SharePoint (`Keys & Secrets`) into `C:\keys-tmp\<date>\play-upload-key\` (and `...\apk-key\` once the original key is stored there) (use the SharePoint sync client, the browser download, or the maintainer's drag-and-drop). Do not open the files. Check the fingerprints (step 3) before using anything.
3. **Verify identity of each key without printing secrets:**
   ```powershell
   keytool -list -v -keystore C:\keys-tmp\<date>\apk-key\hisaabsaathi-release.jks   # prompts for the password: the maintainer types it
   ```
   The certificate SHA-256 must start `CF:32:76:E6` for the APK key and `4E:F1:C2:5B` for the Play upload key. If not, stop and tell the maintainer.
4. **Bump the version** in `android/app/build.gradle.kts` (`versionCode` +1, `versionName`). A new Play upload needs a new `versionCode`.
5. **Test.** `cd android; .\gradlew.bat test --console=plain`. If OneDrive locks the build folders, build outside it with an init script (`allprojects { layout.buildDirectory = file("C:/hs-build/${project.name}") }`). All tests must pass; rerun `SharingTest` and `FaceAndPeopleFlowTest` alone if they fail under load.
6. **Build the APK with the original key** and the **AAB with the Play upload key**, as two separate runs:
   ```powershell
   .\gradlew.bat :app:assembleRelease -Phisaab.signing=C:/keys-tmp/<date>/apk-key/hisaabsaathi-release.properties
   .\gradlew.bat :app:bundleRelease   -Phisaab.signing=C:/keys-tmp/<date>/play-upload-key/play-upload.properties
   ```
   Publish `app-arm64-v8a-release.apk`. Do not publish the x86_64 or armeabi-v7a APKs.
7. **Verify signatures and version:**
   ```powershell
   apksigner verify --print-certs app-arm64-v8a-release.apk     # SHA-256 starts cf3276e6
   aapt2 dump badging app-arm64-v8a-release.apk                 # versionCode / versionName correct
   keytool -printcert -jarfile app-release.aab                  # SHA256 starts 4E:F1:C2:5B
   ```
8. **Print each file's SHA-256 and size.**
9. **Checksum gate.** Compare the APK's SHA-256 with the checksum the maintainer gave for this build. If it differs, stop and tell the maintainer. If no checksum was given, say so in the report and continue only on the maintainer's explicit instruction.
10. **Upload to Hugging Face** (`AcxelinLabs/hisaabsaathi-model`), always under the fixed names:
    ```powershell
    hf upload AcxelinLabs/hisaabsaathi-model <apk> HisaabSaathi.apk --commit-message "HisaabSaathi 0.9.NN"
    hf upload AcxelinLabs/hisaabsaathi-model <aab> HisaabSaathi.aab --commit-message "HisaabSaathi 0.9.NN (AAB)"
    curl -sIL https://huggingface.co/AcxelinLabs/hisaabsaathi-model/resolve/main/HisaabSaathi.apk | findstr /i "x-linked"
    ```
    `X-Linked-Size` and `X-Linked-ETag` must equal the size and SHA-256 from step 8. Do not upload `models.json` and do not edit the model card unless asked.
11. **Commit and push.** Author as QubitMan: `git -c user.name=QubitMan -c user.email=<maintainer email> commit`, no co-author lines. Ask the maintainer before pushing to `main`. Do not commit APKs, AABs, keystores or `.properties` files. Do not edit `README.md` in a release job.
12. **Play Console** (only if the maintainer asked): Test and release, create the release, add the AAB, add release notes (en-US, hi-IN, ta-IN, te-IN, kn-IN; Play has no Odia), Save, then stop at "Publishing overview" and ask before "Send for review".
13. **Clean up.** Delete `C:\keys-tmp\<date>\`, stop Gradle daemons (`.\gradlew.bat --stop`), confirm `git status` is clean.
14. **Report back:** versionName/versionCode, test counts, signing fingerprints (first bytes only), each upload's commit URL, file size and SHA-256, the git commit, and anything skipped or unverified.

## 6. Prompt to give the AI agent

Copy this, fill in the placeholders, and paste it as the first message.

> You are releasing HisaabSaathi version **0.9.NN (versionCode NN)** from the `main` branch of `github.com/AcxelinLabs/hisaabshathi`. Read `CLAUDE.md`, `rules.md`, `skills.md`, `HANDOFF.md` and `DOCS/handoff/10-ai-assisted-release.md`, then follow section 5 of that last file exactly.
> The signing files are on SharePoint in `General/HisaabSaathi/Keys & Secrets` (Acxelin Quantum site); I am signed in and will download them to `C:\keys-tmp\<date>\` (or tell you to). The APK uses the original key (certificate SHA-256 starts CF:32:76:E6) and the AAB uses the Play upload key (starts 4E:F1:C2:5B). Verify both fingerprints before using them.
> Never open, print, paste, copy, upload or commit a keystore, a `.properties` file, a password or a `.pem` file, and never ask me to paste a password in this chat; I will set passwords myself. Delete the key folder when the release is done.
> Expected APK SHA-256 for this build: `<checksum or "none, ask me">`. If it does not match, stop and tell me.
> Release notes: `<one line per language, or "ask me">`.
> Upload the APK and AAB to `AcxelinLabs/hisaabsaathi-model` as `HisaabSaathi.apk` and `HisaabSaathi.aab` and report each commit URL, size and SHA-256. Commits are authored as QubitMan with no co-author line. Ask me before pushing to `main`, deleting anything, editing a model card, or sending anything to Google for review.

## 7. Acceptance checklist (the person approving the release ticks these)

- [ ] Version and tests: `versionCode` increased, all tests green.
- [ ] APK signed with the original key (`CF:32:76:E6…`); AAB signed with the Play upload key (`4E:F1:C2:5B…`).
- [ ] Hugging Face `X-Linked-Size` and `X-Linked-ETag` match the printed size and SHA-256 for both files.
- [ ] No key, password or `.properties` content appears in chat, commits, logs or Hugging Face.
- [ ] `C:\keys-tmp\<date>\` deleted; `git status` clean.
- [ ] Play release created and saved, not sent for review until approved.

## 8. Open points for the mentor to decide

0. The original APK key is not in the folder yet: who uploads it, and to which folder?
1. Where do the passwords live (password manager entry name) so they are not beside the keystores on SharePoint?
2. Who may open the SharePoint folder, and is access logging on?
3. Should the Play upload key be rotated (Play supports upload-key reset), since it has now been copied to a shared location?
4. Should releases move to a CI job with the keys as encrypted secrets, so an AI agent (or a person) never handles the keystore at all? This is the safest long-term option.
5. Who holds the offline backup of the original APK key, which cannot be replaced for already-installed sideloaded copies?
