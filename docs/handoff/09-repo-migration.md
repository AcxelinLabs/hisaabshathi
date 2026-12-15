# 9. Moving the code into a private company repo

Goal: the full history of `AcxelinLabs/hisaabshathi` in a **private** repo under https://github.com/AcxelinQuantum.
**Nothing here has been run.** Creating or transferring a repo needs the company GitHub org owner's go-ahead.

## Option A: transfer the existing repo (keeps issues, PRs, stars and redirects)

Needs admin on the source repo **and** permission to create repos in `AcxelinQuantum`.

1. Make it private first: Settings → General → Danger Zone → Change visibility → Private.
2. Settings → General → Danger Zone → **Transfer** → new owner `AcxelinQuantum` (optionally rename to `hisaabsaathi`).
3. GitHub redirects the old URL. **Not verified** whether repository Actions secrets carry over in a transfer. Check the new
   repo's Settings → Secrets and re-create any that are missing from the vault.
4. Everyone runs `git remote set-url origin https://github.com/AcxelinQuantum/<name>.git`.

The public repo's history was already cleaned on 2026-12-15: a non-company committer email was rewritten on all 4 branches
and force-pushed (see [08](08-open-issues.md) #17). A transfer therefore carries only clean history. **Option A is now the
recommended route**, because it also keeps issues, PRs and redirects.

## Option B: new private repo from a mirror

Use this if the org owner prefers a fresh repo over a transfer. Issues and PRs do not move.

```powershell
# 1. Mirror clone (all branches), in a scratch folder outside OneDrive
git clone --mirror https://github.com/AcxelinLabs/hisaabshathi.git C:\scratch\hisaabshathi.git
cd C:\scratch\hisaabshathi.git
git log --all --format='%ae %ce' | Sort-Object -Unique      # check that only company or GitHub addresses appear

# 2. Org owner creates an EMPTY private repo AcxelinQuantum/hisaabsaathi (no README, licence or .gitignore)

# 3. Push all branches
git push https://github.com/AcxelinQuantum/hisaabsaathi.git 'refs/heads/*:refs/heads/*'
```

There are no tags to push. Don't use `git push --mirror`: it would also try to push GitHub's read-only `refs/pull/*`.

After either option:

- Re-create the Actions secrets (Option B) from the vault: `HF_TOKEN`, `HISAABIMPROVE_AZURE_CREDENTIALS`,
  `HISAABIMPROVE_REGISTRY_PASSWORD`, `HISAABIMPROVE_REGISTRY_USERNAME`, `HISAAB_MODEL_KEY_PEM`, `HISAAB_PRIVATE_KEYS_B64`.
- Turn on branch protection for `main` (require the "Android unit tests" check and one review).
- Make sure the org's Actions minutes cover private-repo CI (private repos use paid minutes).
- Update links that point at the old repo: `README.md`, `HANDOFF.md`, `docs/handoff/*`, the Hugging Face model card
  ("code repository" link), the Play listing/privacy policy if they link to it, and `tools/deploy-server.sh` comments.
- After Option B, decide what happens to the old public repo: archive it with a pointer README, or delete it. That is the owner's decision.
- Commits from before the 2026-12-15 rewrite can still be opened on GitHub by their old ID until GitHub Support purges
  unreferenced objects (https://support.github.com, "remove cached views"). Ask Support if the old email must be gone completely.
- Make `AcxelinLabs/hisaab-pilot-model` private ([08](08-open-issues.md) #6) and review who has write access on Hugging Face.
