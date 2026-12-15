# HisaabSaathi handoff pack

Written 2026-12-15 for the handoff of HisaabSaathi from the original maintainer to Acxelin Quantum.
Anything marked **Not verified** was not checked when this was written. Don't treat it as fact until someone confirms it.

Read in this order:

| # | Page | What it covers |
|---|---|---|
| 1 | [Requirements](01-requirements.md) | Tool versions, accounts and access a developer needs |
| 2 | [Architecture and data flows](02-architecture-and-data-flows.md) | Modules, models, what leaves the phone and where it goes |
| 3 | [Local setup](03-local-setup.md) | Clone, configure, build, run; safe example config |
| 4 | [Testing](04-testing.md) | Unit, integration and Compose UI tests; exact commands |
| 5 | [Release, deployment and rollback](05-release-deploy-rollback.md) | Package ID, signing, Play Console, test tracks, updates, rollback |
| 6 | [Operations](06-operations.md) | Routine jobs, CI, model updates, monitoring |
| 7 | [Third-party services and owners](07-third-party-and-owners.md) | Every external URL and who owns the account or credential |
| 8 | [Open issues](08-open-issues.md) | Known problems, risks and every "Not verified" item |
| 9 | [Repository migration](09-repo-migration.md) | Moving the code into a private `AcxelinQuantum` repo with its history |

Also read, in the repo root: `CLAUDE.md` (product and accounting rules), `rules.md`, `skills.md`. The release-level
`HANDOFF.md` (release state and AI-agent context) sits in the repo root.

## Snapshot at handoff (2026-12-15)

| Item | Value |
|---|---|
| Repo | https://github.com/AcxelinLabs/hisaabshathi (**public**, Apache-2.0) |
| Default / release branch | `main` at `423e334` (2026-12-12, "Update inspect-audio-batch.yml"), 208 commits. History rewritten 2026-12-15 (email clean-up), so older notes quoting `6333fd3` refer to this commit |
| Other branches | `Qubit-Man-workspace` (`f2a3189`), `pilot/hf-direct` (`da36834`), both already merged into `main`; `claude/sharp-bardeen-3tkuuh` (`d9776f0`, not reviewed) |
| Tags | None. Releases are identified by commit messages (`Release v0.9.xx`) and `versionName` |
| App version on `main` | `0.9.43`, `versionCode 62` |
| Play package ID | `com.acxelinlabs.hisaabsaathi` (Kotlin namespace `com.acxelin.hisaabsaathi`) |
| Min / target / compile SDK | 29 (Android 10) / 36 / 36 |
| Models | https://huggingface.co/AcxelinLabs/hisaabsaathi-model (production), https://huggingface.co/AcxelinLabs/hisaab-pilot-model (pilot ASR) |
| Promo media | Google Drive folder "HisaabSaathi-YT": https://drive.google.com/drive/folders/1oKYsjCxFjgzt6295JSZ8JKccQ2_UoMJz |

## Credentials: what this pack does and does not contain

This pack and the SharePoint copy contain **no** keystores, passwords, tokens, private keys or recovery codes.
For each credential they name only **who owns it** and **the vault record that should hold it**
(see [07](07-third-party-and-owners.md#credentials)). Anything in git, SharePoint or chat is copied, indexed and kept
in backups and history, and you can't reliably pull it back out. A leaked upload key or Hugging Face write token
would let someone ship code to every installed phone.
