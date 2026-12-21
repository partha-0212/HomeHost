#!/usr/bin/env python3
"""Build a deterministic HomeHost .hhplugin bundle.

Release bundles require an Ed25519 PEM private key. CI/dev previews must opt in
explicitly to --dev-unsigned; unsigned previews are never production-installable.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import stat
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "bundle"
MAX_FILES = 128
MAX_FILE_BYTES = 5 * 1024 * 1024
MAX_TOTAL_BYTES = 20 * 1024 * 1024
ZIP_TIME = (2020, 1, 1, 0, 0, 0)
FORBIDDEN_SUFFIXES = {
    ".apk", ".aar", ".dex", ".jar", ".class", ".so", ".dll", ".dylib",
    ".exe", ".bin", ".pyc", ".pyo"
}

def canonical_json(value: object) -> bytes:
    return (json.dumps(value, ensure_ascii=False, sort_keys=True,
                       separators=(",", ":")) + "\n").encode("utf-8")

def safe_relative(path: Path, root: Path) -> str:
    rel = path.relative_to(root).as_posix()
    parsed = PurePosixPath(rel)
    if parsed.is_absolute() or not rel or any(part in ("", ".", "..") for part in parsed.parts):
        raise ValueError(f"Unsafe bundle path: {rel}")
    if "\\" in rel or rel.startswith("/"):
        raise ValueError(f"Unsafe bundle path: {rel}")
    return rel

def gather_files() -> list[tuple[str, bytes]]:
    result = []
    total = 0
    for path in sorted(SOURCE.rglob("*")):
        if path.is_dir():
            continue
        if path.is_symlink() or not path.is_file():
            raise ValueError(f"Bundle source contains a non-regular file: {path}")
        rel = safe_relative(path, SOURCE)
        if rel == "manifest.template.json":
            continue
        if Path(rel).suffix.lower() in FORBIDDEN_SUFFIXES:
            raise ValueError(f"Native/executable payload is not allowed in .hhplugin: {rel}")
        payload = path.read_bytes()
        if len(payload) > MAX_FILE_BYTES:
            raise ValueError(f"Bundle file exceeds {MAX_FILE_BYTES} bytes: {rel}")
        total += len(payload)
        if total > MAX_TOTAL_BYTES:
            raise ValueError(f"Bundle exceeds {MAX_TOTAL_BYTES} uncompressed bytes.")
        result.append((rel, payload))
    if not result:
        raise ValueError("Plugin bundle contains no payload files.")
    if len(result) > MAX_FILES:
        raise ValueError(f"Plugin bundle has more than {MAX_FILES} files.")
    return result

def load_signer(key_path: Path, key_id: str):
    try:
        from cryptography.hazmat.primitives import serialization
        from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
    except ImportError as error:
        raise RuntimeError("Install the cryptography package to sign release bundles.") from error
    key = serialization.load_pem_private_key(key_path.read_bytes(), password=None)
    if not isinstance(key, Ed25519PrivateKey):
        raise ValueError("The signing key must be Ed25519.")
    if not key_id or not key_id.strip():
        raise ValueError("--key-id is required when signing a release bundle.")
    return key, key_id.strip()

def write_zip(output: Path, files: list[tuple[str, bytes]],
              manifest_bytes: bytes, signature_info: bytes | None) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED,
                         compresslevel=9, strict_timestamps=True) as archive:
        def write_entry(name: str, data: bytes) -> None:
            info = zipfile.ZipInfo(name, date_time=ZIP_TIME)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = (stat.S_IFREG | 0o644) << 16
            info.create_system = 3
            archive.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        write_entry("manifest.json", manifest_bytes)
        for name, data in files:
            write_entry(name, data)
        if signature_info is not None:
            write_entry("META-INF/signature.json", signature_info)

def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--dev-unsigned", action="store_true",
                        help="Build a clearly marked, non-installable development preview.")
    parser.add_argument("--private-key", type=Path,
                        help="Ed25519 PEM private key; never commit this file.")
    parser.add_argument("--key-id", default="",
                        help="Public key identifier pinned by the HomeHost host runtime.")
    args = parser.parse_args()

    if bool(args.dev_unsigned) == bool(args.private_key):
        parser.error("Choose exactly one: --dev-unsigned or --private-key.")
    if args.private_key and not args.private_key.is_file():
        parser.error("The signing key file does not exist.")

    template_path = SOURCE / "manifest.template.json"
    template = json.loads(template_path.read_text(encoding="utf-8"))
    files = gather_files()
    file_records = [
        {"path": name, "sizeBytes": len(data),
         "sha256": hashlib.sha256(data).hexdigest()}
        for name, data in files
    ]
    manifest = dict(template)
    manifest["files"] = file_records
    if args.dev_unsigned:
        manifest["distribution"] = "development_preview"
        manifest["signatureAlgorithm"] = "NONE"
        manifest["signingKeyId"] = None
        signature_info = None
    else:
        signer, key_id = load_signer(args.private_key, args.key_id)
        manifest["distribution"] = "signed_release"
        manifest["signatureAlgorithm"] = "Ed25519"
        manifest["signingKeyId"] = key_id
        manifest_bytes = canonical_json(manifest)
        signature = signer.sign(manifest_bytes)
        signature_info = canonical_json({
            "algorithm": "Ed25519",
            "keyId": key_id,
            "signatureBase64": base64.b64encode(signature).decode("ascii")
        })
        write_zip(args.output, files, manifest_bytes, signature_info)
        print(f"Signed release bundle: {args.output} ({len(files)} files)")
        return 0

    manifest_bytes = canonical_json(manifest)
    write_zip(args.output, files, manifest_bytes, signature_info)
    print(f"UNSIGNED DEVELOPMENT PREVIEW ONLY: {args.output} ({len(files)} files)")
    print("A production HomeHost importer must reject this artifact.")
    return 0

if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError, RuntimeError, json.JSONDecodeError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        raise SystemExit(1)
