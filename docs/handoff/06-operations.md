# 6. Operations

## Scheduled and automatic jobs

| Job | Where | When | Needs secrets (names only) |
|---|---|---|---|
| Android unit tests | `.github/workflows/android-tests.yml` | Push / PR touching `android/` | none |
| Nightly ASR pilot training | `.github/workflows/train-improve-model.yml` | Daily 19:40 UTC (01:10 IST) + manual | `HF_TOKEN`, `HISAAB_PRIVATE_KEYS_B64`, `HISAAB_MODEL_KEY_PEM` |
| Promote pilot model to production | `.github/workflows/promote-model.yml` | Manual | `HF_TOKEN`, `HISAAB_MODEL_KEY_PEM` |
| Inspect audio batch ("Extract Telugu Audio Dataset") | `.github/workflows/inspect-audio-batch.yml` | Manual (edited 2026-12-12) | `HF_TOKEN`, `HISAAB_PRIVATE_KEYS_B64` |
| Upload service ("Help improve") | `server/`, Azure Container App per `server/deploy/azure.md`, or HF Space via `tools/deploy-server.sh` | Always on | Azure: `HISAABIMPROVE_AZURE_CREDENTIALS`, `HISAABIMPROVE_REGISTRY_USERNAME`, `HISAABIMPROVE_REGISTRY_PASSWORD` |
| Nightly improve pipeline | `server/hisaab_improve/pipeline/` on Azure | Nightly | Team private key (Azure Key Vault per `server/deploy/azure.md`) |
| Phone: model and app update check | In the app | Weekly, Wi-Fi only | none (signed manifests) |
| Phone: reminders | In the app | 15:00 and 21:00 daily | none |

Repository Actions secrets that exist (names only, checked 2026-12-15): `HF_TOKEN`, `HISAABIMPROVE_AZURE_CREDENTIALS`,
`HISAABIMPROVE_REGISTRY_PASSWORD`, `HISAABIMPROVE_REGISTRY_USERNAME`, `HISAAB_MODEL_KEY_PEM`, `HISAAB_PRIVATE_KEYS_B64`.
After the repo moves, they must be **re-created** in the new repo from the vault. GitHub secrets can't be read or exported.

**Not verified:** whether the Azure upload service and nightly job are deployed and running, which `SHARE_URL` live builds use
(`android/gradle.properties` has `https://hisaab-pilot.onrender.com`, whose root returned 404 on 2026-12-15), and who receives alerts.

## Monitoring (what to check, and where)

| Check | Where |
|---|---|
| Play review status, crashes and ANRs, pre-launch report, policy emails | Play Console → Publishing overview; Quality → Android vitals; developer account email |
| CI health | GitHub → Actions |
| Nightly training output | Actions run logs; `pilot_state_en.json` in `AcxelinLabs/hisaab-pilot-model` |
| What phones are offered | `release.json` / `models.json` in `AcxelinLabs/hisaabsaathi-model` |
| Upload service health | Not verified (no health endpoint documented for the Render URL) |

No crash-reporting SDK (Firebase Crashlytics, Sentry) is in the app. Android vitals in Play Console is the only crash signal.

## Routine tasks

- **Rotate a leaked token:** revoke it at the provider (HF → Settings → Access tokens; Azure → app registration), create a new one,
  update the vault record, then update the GitHub Actions secret.
- **Worker data deletion requests:** handled by the nightly job before anything else (`server/README.md`, "The path of one
  exchange"). Workers can also turn "Help improve" off in Settings, which deletes what is still waiting on the phone.
- **Minimum-wage tables:** update `data/minimum-wages` when states revise rates. Not verified who owns this task.
