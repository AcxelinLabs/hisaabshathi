#!/usr/bin/env bash
# Server code lives in three places and none of them sync: GitHub (the source of truth), the
# Hugging Face Space (the live service), and hisaab-pilot-code (what the scheduled training job
# downloads and runs). Pushing to only one of them fails quietly -- the others keep running the
# old code with no error anywhere. This sends all three.
#
#   tools/deploy-server.sh "what changed"
#
# Needs: a git remote named "space" pointing at the Space, and `hf auth login` done.
set -euo pipefail

MSG="${1:-Update server}"
CODE_REPO="${CODE_REPO:-AcxelinLabs/hisaab-pilot-code}"
cd "$(git rev-parse --show-toplevel)"

if ! git remote get-url space >/dev/null 2>&1; then
    echo "No 'space' remote. Add it once:" >&2
    echo "  git remote add space https://huggingface.co/spaces/AcxelinLabs/<space-name>" >&2
    exit 1
fi

if ! git diff --quiet || ! git diff --cached --quiet; then
    echo "Uncommitted changes. Commit them first, so the three copies match." >&2
    git status --short >&2
    exit 1
fi

echo "==> 1/3 GitHub"
git push

echo "==> 2/3 Hugging Face Space (live service)"
git subtree push --prefix=server space main

echo "==> 3/3 $CODE_REPO (training job)"
hf upload "$CODE_REPO" ./server server --repo-type dataset --commit-message "$MSG"
hf upload "$CODE_REPO" ./android/tools android/tools --repo-type dataset --commit-message "$MSG"

echo
echo "All three updated. The Space rebuilds itself; the job picks it up on its next run."
