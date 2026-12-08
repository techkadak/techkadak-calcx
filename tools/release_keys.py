#!/usr/bin/env python3
"""
CALCX release tooling — key generation, manifest signing & verification.

Usage:
  python3 tools/release_keys.py genkeys --out ./keys
  python3 tools/release_keys.py sign --manifest server/stable/manifest.json --key keys/ed25519_private.pem
  python3 tools/release_keys.py verify --manifest server/stable/manifest.json --sig server/stable/manifest.json.sig --pub keys/ed25519_public.pem
  python3 tools/release_keys.py hash --file app-release.apk
  python3 tools/release_keys.py make --manifest server/stable/manifest.json --key keys/ed25519_private.pem

Only the PUBLIC key is embedded in the app (UpdateManifestVerifier). The private
key must NEVER be committed to the repository or shipped inside the APK.
"""
import argparse
import hashlib
import json
import os
import pathlib
import sys

try:
    from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey, Ed25519PublicKey
    from cryptography.hazmat.primitives import serialization
    HAS_CRYPTOGRAPHY = True
except ImportError:
    HAS_CRYPTOGRAPHY = False


def genkeys(out_dir: str) -> None:
    if not HAS_CRYPTOGRAPHY:
        sys.exit("Install 'cryptography' (pip install cryptography) to generate keys.")
    pathlib.Path(out_dir).mkdir(parents=True, exist_ok=True)
    key = Ed25519PrivateKey.generate()
    pub = key.public_key()
    priv_path = os.path.join(out_dir, "ed25519_private.pem")
    pub_path = os.path.join(out_dir, "ed25519_public.pem")
    with open(priv_path, "wb") as f:
        f.write(key.private_bytes(
            serialization.Encoding.PEM,
            serialization.PrivateFormat.PKCS8,
            serialization.NoEncryption(),
        ))
    with open(pub_path, "wb") as f:
        f.write(pub.public_bytes(
            serialization.Encoding.PEM,
            serialization.PublicFormat.SubjectPublicKeyInfo,
        ))
    pub_hex = pub.public_bytes(serialization.Encoding.Raw, serialization.PublicFormat.Raw).hex()
    print(f"Private key: {priv_path}  (KEEP SECRET — never commit)")
    print(f"Public key:  {pub_path}")
    print(f"Public key hex (embed this in app via CALCX_MANIFEST_PUBKEY):")
    print(pub_hex)


def load_private_key(path: str):
    with open(path, "rb") as f:
        return serialization.load_pem_private_key(f.read(), password=None)


def sign(manifest_path: str, key_path: str) -> None:
    if not HAS_CRYPTOGRAPHY:
        sys.exit("Install 'cryptography' (pip install cryptography) to sign manifests.")
    key = load_private_key(key_path)
    data = pathlib.Path(manifest_path).read_bytes()
    sig = key.sign(data)
    sig_path = manifest_path + ".sig"
    pathlib.Path(sig_path).write_bytes(sig)
    print(f"Signed {manifest_path} -> {sig_path} ({len(sig)} bytes)")


def verify(manifest_path: str, sig_path: str, pub_path: str) -> None:
    if not HAS_CRYPTOGRAPHY:
        sys.exit("Install 'cryptography' (pip install cryptography) to verify manifests.")
    with open(pub_path, "rb") as f:
        pub = serialization.load_pem_public_key(f.read())
    data = pathlib.Path(manifest_path).read_bytes()
    sig = pathlib.Path(sig_path).read_bytes()
    try:
        pub.verify(sig, data)
        print("OK — signature is valid.")
    except Exception as e:
        print(f"INVALID signature: {e}")
        sys.exit(1)


def sha256(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def make_manifest(manifest_path: str, key_path: str, apk: str, version_name: str,
                  version_code: int, channel: str, url: str, min_code: int,
                  mandatory: bool, priority: int, notes: list[str]) -> None:
    if not HAS_CRYPTOGRAPHY:
        sys.exit("Install 'cryptography' (pip install cryptography) to sign manifests.")
    apk_sha = sha256(apk)
    size = os.path.getsize(apk)
    manifest = {
        "schema_version": 1,
        "app_name": "CALCX",
        "package_name": "com.calcx.app",
        "channel": channel,
        "version_name": version_name,
        "version_code": int(version_code),
        "minimum_supported_version_code": int(min_code),
        "published_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "mandatory": bool(mandatory),
        "priority": int(priority),
        "file_size_bytes": size,
        "download_url": url,
        "sha256": apk_sha,
        "signing_certificate_sha256": "",
        "release_notes": list(notes),
    }
    pathlib.Path(manifest_path).parent.mkdir(parents=True, exist_ok=True)
    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2, ensure_ascii=False)
        f.write("\n")
    sign(manifest_path, key_path)
    print(f"Manifest written: {manifest_path}")
    print(f"APK SHA-256: {apk_sha}")
    print(f"APK size:    {size} bytes")


if __name__ == "__main__":
    from datetime import datetime, timezone
    ap = argparse.ArgumentParser(description="CALCX release tooling")
    sub = ap.add_subparsers(dest="cmd", required=True)

    p = sub.add_parser("genkeys", help="Generate Ed25519 keypair")
    p.add_argument("--out", default="./keys")

    p = sub.add_parser("sign", help="Sign a manifest")
    p.add_argument("--manifest", required=True)
    p.add_argument("--key", required=True)

    p = sub.add_parser("verify", help="Verify manifest signature")
    p.add_argument("--manifest", required=True)
    p.add_argument("--sig", required=True)
    p.add_argument("--pub", required=True)

    p = sub.add_parser("hash", help="SHA-256 of a file")
    p.add_argument("--file", required=True)

    p = sub.add_parser("make", help="Create + sign a full manifest")
    p.add_argument("--manifest", required=True)
    p.add_argument("--key", required=True)
    p.add_argument("--apk", required=True)
    p.add_argument("--version-name", required=True)
    p.add_argument("--version-code", required=True, type=int)
    p.add_argument("--channel", default="stable", choices=["stable", "beta", "developer"])
    p.add_argument("--url", required=True)
    p.add_argument("--min-code", default=1, type=int)
    p.add_argument("--mandatory", action="store_true")
    p.add_argument("--priority", default=0, type=int)
    p.add_argument("--note", action="append", default=[])

    args = ap.parse_args()
    if args.cmd == "genkeys":
        genkeys(args.out)
    elif args.cmd == "sign":
        sign(args.manifest, args.key)
    elif args.cmd == "verify":
        verify(args.manifest, args.sig, args.pub)
    elif args.cmd == "hash":
        print(sha256(args.file))
    elif args.cmd == "make":
        make_manifest(args.manifest, args.key, args.apk, args.version_name,
                      args.version_code, args.channel, args.url, args.min_code,
                      args.mandatory, args.priority, args.note)
