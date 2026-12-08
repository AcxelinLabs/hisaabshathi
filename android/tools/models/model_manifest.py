#!/usr/bin/env python3
"""Signs the model manifest that tells phones which smart model is current.

    pip install cryptography

1) Once: make the team's model key (keep the private key OFF this repository, like the upload key).
     python tools/models/model_manifest.py new-key --out C:\\keys\\hisaab-model-key.pem
   It prints the public key. Build the app with it:
     ./gradlew assembleRelease -Phisaab.modelKey=<public key>
   (or put hisaab.modelKey=<public key> in android/gradle.properties: it is public, safe to commit).

2) For each new model, after uploading its file to Hugging Face under a NEW name:
     python tools/models/model_manifest.py sign --key C:\\keys\\hisaab-model-key.pem \\
         --file hisaabsaathi-qwen3-ft-v2-q8.litertlm --version 2 --model-file path\\to\\the\\file
   It reads the file's size and SHA-256, finds the Hugging Face commit that holds it, and writes
   models.json and models.json.sig in the current folder. Upload both to the model repo:
     hf upload AcxelinLabs/hisaabsaathi-model models.json models.json --commit-message "Model v2"
     hf upload AcxelinLabs/hisaabsaathi-model models.json.sig models.json.sig --commit-message "Model v2 signature"
   Phones check about once a week on Wi-Fi, download it, test it, switch, and delete the old one.

Rules: never overwrite a published model file; version numbers only go up. To roll back, sign the
old file again with a higher version number. --min-app N stops app versions older than versionCode N
from taking a model whose answers they cannot read.
"""
import argparse, base64, hashlib, json, os, sys, urllib.request

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

REPO = "AcxelinLabs/hisaabsaathi-model"  # default; --repo overrides it
MODEL_ID = "slm-hisaab"
HERE = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))


def new_key(out):
    out = os.path.abspath(out)
    if out.startswith(REPO_ROOT + os.sep):
        sys.exit("Refusing to write the private key inside the repository. Choose a folder outside it.")
    if os.path.exists(out):
        sys.exit(f"{out} exists; not overwriting a key.")
    key = ec.generate_private_key(ec.SECP256R1())
    with open(out, "wb") as f:
        f.write(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    print("Private key written to", out, "(keep it safe; anyone with it can push models to phones)")
    print("Public key (hisaab.modelKey):")
    print(public_b64(key))


def public_b64(key):
    der = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    return base64.b64encode(der).decode()


def sha256_of(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def commit_holding(name, sha, repo=REPO):
    """The latest commit of the model repo whose copy of `name` has this SHA-256 (so the URL is pinned)."""
    with urllib.request.urlopen(f"https://huggingface.co/api/models/{repo}/revision/main", timeout=60) as r:
        commit = json.load(r)["sha"]
    with urllib.request.urlopen(f"https://huggingface.co/api/models/{repo}/tree/{commit}", timeout=60) as r:
        files = {f["path"]: f for f in json.load(r)}
    f = files.get(name)
    if not f or (f.get("lfs") or {}).get("oid") != sha:
        sys.exit(f"{name} with SHA-256 {sha} is not on Hugging Face main yet. Upload it first (under a new name).")
    return commit


def sign(args):
    with open(args.key, "rb") as f:
        key = serialization.load_pem_private_key(f.read(), password=None)
    size = os.path.getsize(args.model_file)
    sha = sha256_of(args.model_file)
    commit = args.revision or commit_holding(args.file, sha, args.repo)

    # For multilingual ASR, merge per-language models into the array
    model_id = MODEL_ID
    if hasattr(args, 'lang') and args.lang:
        model_id = f"asr-{args.lang}"

    release = {
        "id": model_id, "version": args.version, "file": args.file,
        "url": f"https://huggingface.co/{args.repo}/resolve/{commit}/{args.file}",
        "bytes": size, "sha256": sha, "minAppVersion": args.min_app,
    }

    # Try to read existing models.json and merge, don't replace
    models = []
    try:
        with open("models.json", "rb") as f:
            existing = json.load(f)
            models = existing.get("models", [])
    except FileNotFoundError:
        pass

    # Remove old version of this model (by id) and add new one
    models = [m for m in models if m.get("id") != model_id]
    models.append(release)

    manifest = json.dumps({"format": 1, "models": models}, indent=2).encode() + b"\n"
    sig = key.sign(manifest, ec.ECDSA(hashes.SHA256()))
    with open("models.json", "wb") as f:
        f.write(manifest)
    with open("models.json.sig", "w") as f:
        f.write(base64.b64encode(sig).decode() + "\n")
    print(manifest.decode())
    print("Signed with public key:", public_b64(key))
    print("Wrote models.json and models.json.sig here. Upload both to", args.repo)


def sign_app(args):
    with open(args.key, "rb") as f:
        key = serialization.load_pem_private_key(f.read(), password=None)
    url = args.url or f"https://huggingface.co/{args.repo}/resolve/main/HisaabSaathi.apk"
    payload = {
        "format": 1,
        "versionCode": args.version_code,
        "versionName": args.version_name,
        "url": url,
        "notes": args.notes or "",
    }
    manifest = json.dumps(payload, indent=2).encode("utf-8") + b"\n"
    sig = key.sign(manifest, ec.ECDSA(hashes.SHA256()))
    out_dir = args.out_dir or "."
    os.makedirs(out_dir, exist_ok=True)
    json_path = os.path.join(out_dir, "release.json")
    sig_path = os.path.join(out_dir, "release.json.sig")
    with open(json_path, "wb") as f:
        f.write(manifest)
    with open(sig_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(base64.b64encode(sig).decode() + "\n")
    print(manifest.decode("utf-8"))
    print("Signed with public key:", public_b64(key))
    print(f"Wrote {json_path} and {sig_path}. Upload both to {args.repo}")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    k = sub.add_parser("new-key"); k.add_argument("--out", required=True)
    s = sub.add_parser("sign")
    s.add_argument("--key", required=True)
    s.add_argument("--file", required=True, help="file name as uploaded to Hugging Face")
    s.add_argument("--version", type=int, required=True)
    s.add_argument("--model-file", required=True, help="the same file on this computer (size and SHA-256 are read from it)")
    s.add_argument("--min-app", type=int, default=0)
    s.add_argument("--revision", help="Hugging Face commit (default: found automatically)")
    s.add_argument("--lang", default="", help="Language code (hi, or, te, kn, ta, en) for per-language ASR models")
    s.add_argument("--repo", default=REPO,
                   help=f"Hugging Face model repo the manifest points at (default: {REPO})")
    r = sub.add_parser("sign-app", help="sign release.json for in-app APK update checks")
    r.add_argument("--repo", default=REPO, help=f"repo for the default APK URL (default: {REPO})")
    r.add_argument("--key", required=True)
    r.add_argument("--version-code", type=int, required=True)
    r.add_argument("--version-name", required=True)
    r.add_argument("--url", default="", help="APK download URL (default: HisaabSaathi.apk on Hugging Face main)")
    r.add_argument("--notes", default="", help="short release notes")
    r.add_argument("--out-dir", default=".", help="output directory for release.json and release.json.sig")
    a = ap.parse_args()
    if a.cmd == "new-key":
        new_key(a.out)
    elif a.cmd == "sign":
        sign(a)
    else:
        sign_app(a)


if __name__ == "__main__":
    main()
