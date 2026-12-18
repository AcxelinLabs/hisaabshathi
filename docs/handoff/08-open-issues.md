# 8. Open issues, risks and "Not verified" items

## Do first (handoff blockers)

1. **Move signing material into the company vault.** The sideload key, Play upload key, manifest signing key and sealing
   private key exist only on the maintainer's PC (see [07](07-third-party-and-owners.md#credentials)). Losing the sideload key
   strands every sideloaded phone.
2. **Confirm Play developer account ownership** and add a second company admin. Check whether Play App Signing is on.
3. **Check the Play review result** for open-testing 0.9.43 (submitted 2026-12-12).
4. **Move the source to a private company repo** ([09](09-repo-migration.md)). The current repo is **public**.
5. **Copy the Google Drive "HisaabSaathi-YT" folder** (promo videos and thumbnails) and the `playstore-assets/` folder (store
   graphics, promo pipeline, foreground-service clip, kept beside the repo on the maintainer's PC, not in git) to company storage.

## Known issues and gaps

| # | Issue | Where |
|---|---|---|
| 1 | `release.json` on Hugging Face still announces 0.9.42 (versionCode 60), so sideload users aren't told about 0.9.43 | HF `hisaabsaathi-model` |
| 2 | README download badge still says v0.9.42 | `README.md`, `docs/brand/download-v0.9.42.png` |
| 3 | No production track on Play yet | Play Console |
| 4 | The 8 Play phone screenshots may still say "Balance" instead of "Money in pocket" | Play store listing |
| 5 | Only the English promo video is linked on Play | Play store listing |
| 6 | `AcxelinLabs/hisaab-pilot-model` is **public**, but `docs/testing/hf-direct-pipeline.md` says to create it private | Hugging Face |
| 7 | `main` has no branch protection; three people have admin | GitHub |
| 8 | No git tags for releases | GitHub |
| 9 | No on-device instrumented UI tests (`app/src/androidTest`); Compose UI tests run only under Robolectric | `android/app` |
| 10 | No crash reporting besides Play Android vitals | App |
| 11 | `.gitignore` does not exclude `*.properties` signing files or `local.properties` at the repo root | `.gitignore` |
| 12 | ~~Leftover `*.patch` files and `hf_*.py` scripts at the repo root~~ Removed 2026-12-16 (still in git history) | repo root |
| 13 | `.github/workflows/inspect-audio-batch.yml` (named "Extract Telugu Audio Dataset") was edited directly on `main` on 2026-12-12. Review what it does with `HISAAB_PRIVATE_KEYS_B64` before keeping it | CI |
| 14 | Flaky tests under load: `SharingTest`, `FaceAndPeopleFlowTest` | `android/app` |
| 15 | Odia has no Play release-notes language | Play |
| 16 | Edits to `rules.md` / `skills.md` from 2026-12-14 were not committed when this pack was written | repo root |
| 17 | **Done 2026-12-15:** a non-company committer email was removed from 10 commits by rewriting history and force-pushing all 4 branches. Old clones must be re-cloned; old commit IDs may still open on GitHub by direct ID until GitHub Support purges them | git history |

## Not verified

- NDK 27.2.12479018 installed and needed for a plain build; Android Studio version; Python 3.11 setup on the maintainer's PC.
- Whether the Azure upload service and nightly pipeline are deployed and running, and in which subscription.
- Which upload service live builds use: `hisaab.shareUrl=https://hisaab-pilot.onrender.com` (root returned HTTP 404 on 2026-12-15).
- Owners of: the Play developer account, the Hugging Face org admins, the Azure subscription, Render, YouTube, ElevenLabs,
  acxelinlabs.com, the AcxelinQuantum GitHub org.
- Whether Play App Signing is enabled; whether internal or closed testing tracks exist.
- Play review status of 0.9.43 after 2026-12-12.
- Whether `models.json` exists on the production HF repo (it was not in the file list on 2026-12-15), i.e. whether model OTA is live.
- Whether any shipped build still uses `hisaabsaathi-qwen05-ft-q8.*` or `hisaabsaathi-asr-pilot-en-v3.pt` in the production HF repo.
- The private dataset `AcxelinLabs/hisaab-pilot-audio`: existence and contents not checked.
- Who owns the minimum-wage table updates.
- On-device (instrumented) behaviour: no device test was run for this handoff. Only the JVM test suites were re-run (all passed, see [04](04-testing.md)).
- Debug and release builds (`assembleDebug`, `assembleRelease`, `bundleRelease`) were not re-run for this handoff.
