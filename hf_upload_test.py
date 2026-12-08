#!/usr/bin/env python3
"""Prove the live upload service can really write into the Hugging Face dataset.

Walks the same four steps the phone walks:
    1. POST /v1/installs                     register
    2. POST /v1/batches                      ask for an upload ticket
    3. PUT  <upload_url>                     send the bytes  <-- this is the HF write
    4. POST /v1/batches/<id>/complete        server verifies size + hash + HSE1 seal

Usage:
    python hf_upload_test.py https://hisaab-pilot.onrender.com
"""
import hashlib
import json
import os
import sys
import urllib.error
import urllib.request


def call(method, url, token=None, body=None, raw=None, ctype="application/json"):
    data = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Accept", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if data is not None:
        req.add_header("Content-Type", ctype)
    with urllib.request.urlopen(req, timeout=120) as r:
        text = r.read().decode().strip()
        return r.status, (json.loads(text) if text.startswith(("{", "[")) else text)


def main():
    if len(sys.argv) < 2:
        sys.exit("usage: python hf_upload_test.py https://your-service.onrender.com")
    base = sys.argv[1].rstrip("/")

    # Must start with HSE1: the server refuses unsealed batches (HISAAB_REQUIRE_SEALED).
    payload = b"HSE1" + b" hisaabsaathi upload-path test, safe to delete " + os.urandom(64)
    digest = hashlib.sha256(payload).hexdigest()
    step = "start"

    try:
        step = "1. health"
        print("1. health              ...", end=" ", flush=True)
        print(call("GET", base + "/healthz")[1])

        step = "2. register install"
        print("2. register install    ...", end=" ", flush=True)
        reg = call("POST", base + "/v1/installs", body={"app_version": "upload-test"})[1]
        install, token = reg["install_id"], reg["token"]
        print(install)

        step = "3. ask for a ticket"
        print("3. ask for a ticket    ...", end=" ", flush=True)
        b = call("POST", base + "/v1/batches", token=token,
                 body={"bytes": len(payload), "sha256": digest, "count": 1})[1]
        print(b["upload_url"])

        step = "4. PUT bytes (the Hugging Face write)"
        print("4. PUT bytes to HF     ...", end=" ", flush=True)
        ctype = (b.get("headers") or {}).get("Content-Type", "application/zip")
        print("HTTP", call("PUT", b["upload_url"], raw=payload, ctype=ctype)[0])

        step = "5. complete"
        print("5. complete            ...", end=" ", flush=True)
        print(call("POST", "%s/v1/batches/%s/complete" % (base, b["batch_id"]), token=token)[1])

        print()
        print("PASS - the server wrote to Hugging Face.")
        print()
        print("Check it landed, at:")
        print("  https://huggingface.co/datasets/AcxelinLabs/hisaab-pilot-audio/tree/main/incoming/%s" % install)
        print("Delete that folder when you have seen it. It is test junk, not real audio.")
    except urllib.error.HTTPError as e:
        detail = e.read().decode()[:600]
        print("\n\nFAILED at step %s -> HTTP %s %s\n%s" % (step, e.code, e.reason, detail))
        sys.exit(1)
    except Exception as e:
        print("\n\nFAILED at step %s -> %s: %s" % (step, type(e).__name__, e))
        sys.exit(1)


if __name__ == "__main__":
    main()
