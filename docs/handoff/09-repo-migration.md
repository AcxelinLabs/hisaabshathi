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

Option A keeps history exactly as it is, including the committer email in point 17 of [08](08-open-issues.md). Use Option B
to remove that.

## Option B: new private repo from a cleaned mirror (recommended)

Keeps all commits, branches and history, but rewrites one committer email so it never reaches the company repo. Commit IDs
**change** from the first rewritten commit onward (the SHAs quoted in [05](05-release-deploy-rollback.md) will differ). Issues
and PRs do not move.

```powershell
# 1. Mirror clone (all branches and refs), in a scratch folder outside OneDrive
git clone --mirror https://github.com/AcxelinLabs/hisaabshathi.git C:\scratch\hisaabshathi.git
cd C:\scratch\hisaabshathi.git

# 2. Rewrite the non-company committer email (needs git-filter-repo: pip install git-filter-repo)
#    mailmap.txt has one line in this form (fill in the old address from the owner, not from this file):
#    QubitMan <lakshmimonish@acxelinquantum.com> Monish <OLD-ADDRESS>
git filter-repo --mailmap C:\scratch\mailmap.txt
git log --all --format='%ae %ce' | Sort-Object -Unique      # check that only company addresses remain

# 3. Org owner creates an EMPTY private repo AcxelinQuantum/hisaabsaathi (no README, licence or .gitignore)

# 4. Push everything
git push --mirror https://github.com/AcxelinQuantum/hisaabsaathi.git
```

The mirror also includes GitHub's read-only `refs/pull/*`. If the push rejects them, push branches only:
`git push https://github.com/AcxelinQuantum/hisaabsaathi.git 'refs/heads/*:refs/heads/*'`. There are no tags to push.

After either option:

- Re-create the Actions secrets (Option B) from the vault: `HF_TOKEN`, `HISAABIMPROVE_AZURE_CREDENTIALS`,
  `HISAABIMPROVE_REGISTRY_PASSWORD`, `HISAABIMPROVE_REGISTRY_USERNAME`, `HISAAB_MODEL_KEY_PEM`, `HISAAB_PRIVATE_KEYS_B64`.
- Turn on branch protection for `main` (require the "Android unit tests" check and one review).
- Make sure the org's Actions minutes cover private-repo CI (private repos use paid minutes).
- Update links that point at the old repo: `README.md`, `HANDOFF.md`, `docs/handoff/*`, the Hugging Face model card
  ("code repository" link), the Play listing/privacy policy if they link to it, and `tools/deploy-server.sh` comments.
- Decide what happens to the old public repo: archive it with a pointer README, or delete it. **Deleting it, or force-pushing
  the rewritten history to it, is the only way to remove the old email from the public copy.** That is the owner's decision.
- Make `AcxelinLabs/hisaab-pilot-model` private ([08](08-open-issues.md) #6) and review who has write access on Hugging Face.
