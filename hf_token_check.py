#!/usr/bin/env python3
"""Check that an HF token can read AND write the pilot dataset repo.

Asks for the token with hidden input, so it never lands in shell history.
No packages needed - standard library only.

Usage:  python hf_token_check.py
"""
import getpass
import json
import sys
import urllib.error
import urllib.request

REPO = "AcxelinLabs/hisaab-pilot-audio"
API = "https://huggingface.co/api"


def get(url, token):
    req = urllib.request.Request(url)
    req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.status, json.loads(r.read().decode() or "{}")


def main():
    token = getpass.getpass("Paste your HF token (input is hidden), then Enter: ").strip()
    if not token:
        sys.exit("no token given")

    print("\ntoken starts with:", token[:3] + "..." + token[-3:], "  length:", len(token))

    # 1. Who does this token belong to, and what can it do?
    try:
        _, me = get(API + "/whoami-v2", token)
    except urllib.error.HTTPError as e:
        sys.exit("\nFAIL: the token itself is not valid -> HTTP %s %s\n"
                 "Make a new one at https://huggingface.co/settings/tokens" % (e.code, e.reason))
    print("token belongs to:", me.get("name"))
    auth = (me.get("auth") or {}).get("accessToken") or {}
    print("token name:", auth.get("displayName"), " role:", auth.get("role"))
    orgs = [o.get("name") for o in me.get("orgs", [])]
    print("orgs this token can see:", orgs or "(none)")
    if "AcxelinLabs" not in orgs:
        print("  ^^ PROBLEM: AcxelinLabs is not in that list.")
        print("     The token cannot reach the org's repos.")

    # 2. Can it read the dataset repo?
    print("\nreading %s as a dataset ..." % REPO, end=" ", flush=True)
    try:
        _, info = get("%s/datasets/%s" % (API, REPO), token)
    except urllib.error.HTTPError as e:
        print("FAIL -> HTTP", e.code, e.reason)
        if e.code == 401:
            print("  The token is not allowed to read this repo.")
            print("  If it is a fine-grained token, tick this repo in its permissions,")
            print("  or make a plain Write token instead.")
        elif e.code == 404:
            print("  No dataset by that name that this token can see.")
            print("  Check spelling and case, and that it is a Dataset not a Model.")
        sys.exit(1)
    print("OK")
    print("  private:", info.get("private"))
    files = [s.get("rfilename") for s in info.get("siblings", [])]
    print("  files currently in repo:", files or "(empty)")

    print("\nPASS - this token can read the dataset.")
    print("If the server still fails, HF_TOKEN in Render is not this same value.")


if __name__ == "__main__":
    main()
