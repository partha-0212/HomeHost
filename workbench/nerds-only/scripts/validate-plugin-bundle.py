#!/usr/bin/env python3
"""Validate Nerds Only bundle source, archive structure, hashes and release signature."""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import unicodedata
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "bundle"
MAX_FILES = 128
MAX_FILE_BYTES = 5 * 1024 * 1024
MAX_TOTAL_BYTES = 20 * 1024 * 1024
MAX_COMPRESSION_RATIO = 200
FORBIDDEN_SUFFIXES = {
    ".apk", ".aar", ".dex", ".jar", ".class", ".so", ".dll", ".dylib",
    ".exe", ".bin", ".pyc", ".pyo", ".sh", ".bat", ".cmd", ".ps1"
}
WORKSPACES = ["CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"]


def fail(errors: list[str], message: str) -> None:
    errors.append(message)


def canonical_json(value: object) -> bytes:
    return (json.dumps(value, ensure_ascii=False, sort_keys=True,
                       separators=(",", ":")) + "\n").encode("utf-8")


def safe_path(value: str) -> bool:
    if (not value or "\\" in value or value.startswith("/") or
            "\x00" in value or ":" in value or
            unicodedata.normalize("NFC", value) != value or
            any(ord(character) < 32 or ord(character) == 127 for character in value)):
        return False
    parts = value.split("/")
    if any(part in ("", ".", "..") or part.endswith((" ", ".")) for part in parts):
        return False
    path = PurePosixPath(value)
    return not path.is_absolute() and path.as_posix() == value


def find_path_collisions(names: list[str]) -> list[str]:
    """Reject case/Unicode aliases and file-vs-directory prefix collisions."""
    collisions: list[str] = []
    folded: dict[str, str] = {}
    for name in names:
        key = unicodedata.normalize("NFC", name).casefold()
        previous = folded.get(key)
        if previous is not None and previous != name:
            collisions.append(f"Path aliases collide: {previous!r} and {name!r}")
        else:
            folded[key] = name

    for name in names:
        parts = name.split("/")
        for index in range(1, len(parts)):
            parent_key = unicodedata.normalize("NFC", "/".join(parts[:index])).casefold()
            parent = folded.get(parent_key)
            if parent is not None:
                collisions.append(f"File path conflicts with a child path: {parent!r} and {name!r}")
                break
    return collisions


def read_bounded(archive: zipfile.ZipFile, info: zipfile.ZipInfo,
                 limit: int) -> bytes:
    """Read a ZIP member incrementally and enforce the actual decompressed size."""
    output = bytearray()
    with archive.open(info, "r") as source:
        while True:
            remaining = limit + 1 - len(output)
            chunk = source.read(min(64 * 1024, remaining))
            if not chunk:
                break
            output.extend(chunk)
            if len(output) > limit:
                raise ValueError(f"Decompressed ZIP entry exceeds {limit} bytes: {info.filename}")
    return bytes(output)


def _read_text(path: Path, errors: list[str]) -> str:
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError) as error:
        fail(errors, f"Unable to read {path.relative_to(ROOT)} as UTF-8: {error}")
        return ""


def validate_source(errors: list[str]) -> None:
    template_path = SOURCE / "manifest.template.json"
    try:
        manifest = json.loads(template_path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as error:
        fail(errors, f"Manifest template is missing or invalid: {error}")
        return

    required = {
        "format": "homehost.plugin",
        "formatVersion": 1,
        "pluginId": "nerds-only",
        "entryPoint": "index.html",
        "audience": "developers-and-beta-testers",
        "requiresSafetyKey": True,
        "nativeCode": False,
        "signatureAlgorithm": "Ed25519",
        "hostApiVersion": 1,
    }
    for key, expected in required.items():
        if manifest.get(key) != expected:
            fail(errors, f"Manifest field {key!r} must equal {expected!r}.")
    if manifest.get("workspaces") != WORKSPACES:
        fail(errors, "The six original Nerds Only workspaces must remain in the bundle.")
    requested = manifest.get("requestedCapabilities")
    if not isinstance(requested, list) or not requested:
        fail(errors, "Plugin must declare a non-empty requestedCapabilities array.")
    elif not {"device.status.read", "notes.read"}.issubset(set(requested)):
        fail(errors, "The v1 read-only device-status and Notes capabilities must be declared.")

    required_files = [
        SOURCE / "index.html",
        SOURCE / "styles/app.css",
        SOURCE / "styles/fonts.css",
        SOURCE / "scripts/app.js",
    ]
    for path in required_files:
        if not path.is_file():
            fail(errors, f"Missing bundle source file: {path.relative_to(ROOT)}")

    html_path = SOURCE / "index.html"
    css_path = SOURCE / "styles/app.css"
    js_path = SOURCE / "scripts/app.js"
    html = _read_text(html_path, errors) if html_path.is_file() else ""
    css = _read_text(css_path, errors) if css_path.is_file() else ""
    js = _read_text(js_path, errors) if js_path.is_file() else ""

    for token in (
        "Content-Security-Policy",
        "connect-src 'none'",
        "script-src 'self'",
        "style-src 'self'",
    ):
        if token not in html:
            fail(errors, f"Entry point CSP is missing required directive: {token}")
    if 'src="scripts/app.js"' not in html or 'href="styles/app.css"' not in html:
        fail(errors, "Plugin must load its own local script and stylesheet.")
    if "DEVELOPERS &amp; BETA TESTERS ONLY" not in html:
        fail(errors, "Plugin lock page must retain the developer/beta-tester classification.")

    for label, source in (("HTML", html), ("CSS", css), ("JavaScript", js)):
        if re.search(r"https?://|url\(\s*['\"]?//", source, flags=re.IGNORECASE):
            fail(errors, f"{label} must not reference remote origins or assets.")
    for token in ("<iframe", "onload=", "onclick=", "onerror=", "javascript:"):
        if token in html.lower():
            fail(errors, f"HTML must not contain frames, inline event handlers or script URLs: {token}")
    if "@import url(\"fonts.css\")" not in css:
        fail(errors, "Stylesheet may import only the local fonts.css file.")

    for token in (
        "security.unlock",
        "security.lock",
        "deviceStatus.getSnapshot",
        "notes.list",
        "notes.read",
        "capabilities.get",
        "window.HomeHostPlugin.postMessage",
        "window.HomeHostPlugin.onmessage",
    ):
        if token not in js:
            fail(errors, f"Plugin JavaScript is missing the SDK v1 host API usage: {token}")
    for workspace in WORKSPACES:
        if workspace not in js:
            fail(errors, f"Plugin JavaScript is missing workspace {workspace}.")
    for token in (
        "localStorage", "sessionStorage", "fetch(", "XMLHttpRequest",
        "WebSocket(", "EventSource(", "eval(", "new Function",
        "import(", "DexClassLoader", "password ===",
    ):
        if token in js:
            fail(errors, f"Plugin must not store/verify secrets locally or load network/dynamic code: {token}")
    if re.search(r"(?<!payload\.)\bsafetyKey\s*===\s*['\"]", js):
        fail(errors, "Plugin must not compare a safety key against a hard-coded literal.")
    if "function escapeHtml" not in js or "escapeHtml(" not in js:
        fail(errors, "Dynamic host-provided text must be escaped before HTML rendering.")
    if "textContent" not in js:
        fail(errors, "Plugin must use textContent for direct text insertion.")

    total = 0
    files = 0
    for path in SOURCE.rglob("*"):
        if path.is_symlink():
            fail(errors, f"Symlinks are not allowed in plugin source: {path.relative_to(SOURCE)}")
            continue
        if path.is_file():
            files += 1
            rel = path.relative_to(SOURCE).as_posix()
            if not safe_path(rel):
                fail(errors, f"Unsafe plugin source path: {rel}")
            if path.suffix.lower() in FORBIDDEN_SUFFIXES:
                fail(errors, f"Native or executable payload is not permitted: {rel}")
            size = path.stat().st_size
            if size > MAX_FILE_BYTES:
                fail(errors, f"Plugin file exceeds size limit: {rel}")
            total += size
    if files - 1 > MAX_FILES:  # manifest.template.json is not shipped
        fail(errors, "Plugin source contains more than 128 payload files.")
    if total > MAX_TOTAL_BYTES:
        fail(errors, "Plugin source exceeds 20 MiB total uncompressed payload.")


def verify_release_signature(manifest_bytes: bytes, signature_bytes: bytes,
                             manifest: dict, trusted_key: Path | None,
                             trusted_key_id: str | None, errors: list[str]) -> None:
    try:
        signature = json.loads(signature_bytes.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as error:
        fail(errors, f"Release signature metadata is malformed: {error}")
        return
    if not isinstance(signature, dict):
        fail(errors, "Release signature metadata must be a JSON object.")
        return
    if canonical_json(signature) != signature_bytes:
        fail(errors, "Release signature metadata is not canonical JSON.")
    if set(signature) != {"algorithm", "keyId", "signatureBase64"}:
        fail(errors, "Release signature metadata has unexpected or missing fields.")
    if signature.get("algorithm") != "Ed25519":
        fail(errors, "Release signature algorithm must be Ed25519.")
    key_id = signature.get("keyId")
    if not isinstance(key_id, str) or key_id != manifest.get("signingKeyId"):
        fail(errors, "Signature keyId does not match manifest signingKeyId.")
    if trusted_key is None or trusted_key_id is None:
        fail(errors, "Signed archives require an explicit host-pinned --trusted-key and --trusted-key-id.")
        return
    if key_id != trusted_key_id:
        fail(errors, "Bundle signing key ID is not the trusted key ID supplied by the host.")
        return
    if not trusted_key.is_file():
        fail(errors, "Trusted public key file does not exist.")
        return
    try:
        from cryptography.exceptions import InvalidSignature
        from cryptography.hazmat.primitives import serialization
        from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PublicKey
        public_key = serialization.load_pem_public_key(trusted_key.read_bytes())
        if not isinstance(public_key, Ed25519PublicKey):
            fail(errors, "Trusted public key must be Ed25519 PEM.")
            return
        encoded = signature.get("signatureBase64")
        if not isinstance(encoded, str):
            fail(errors, "signatureBase64 must be a string.")
            return
        raw_signature = base64.b64decode(encoded, validate=True)
        try:
            public_key.verify(raw_signature, manifest_bytes)
        except InvalidSignature:
            fail(errors, "Ed25519 signature verification failed.")
    except ImportError:
        fail(errors, "Install the cryptography package to verify signed plugin archives.")
    except (OSError, ValueError, TypeError) as error:
        fail(errors, f"Unable to verify release signature: {error}")


def validate_archive(path: Path, errors: list[str],
                     trusted_key: Path | None = None,
                     trusted_key_id: str | None = None,
                     require_signed_release: bool = False) -> None:
    if not path.is_file():
        fail(errors, f"Plugin archive does not exist: {path}")
        return
    if path.stat().st_size > MAX_TOTAL_BYTES + 1024 * 1024:
        fail(errors, "Compressed plugin archive exceeds the maximum accepted size.")
        return

    try:
        with zipfile.ZipFile(path, "r") as archive:
            infos = archive.infolist()
            names = [item.filename for item in infos]
            if len(names) > MAX_FILES + 2:
                fail(errors, "Archive contains too many entries.")
            if len(names) != len(set(names)):
                fail(errors, "Archive contains duplicate file paths.")
            for collision in find_path_collisions(names):
                fail(errors, collision)
            if "manifest.json" not in names:
                fail(errors, "Archive is missing manifest.json.")
                return

            payload: dict[str, bytes] = {}
            total = 0
            for item in infos:
                name = item.filename
                if not safe_path(name):
                    fail(errors, f"Archive path is unsafe: {name!r}")
                    continue
                if item.flag_bits & 0x1:
                    fail(errors, f"Encrypted ZIP entries are not allowed: {name}")
                    continue
                mode = (item.external_attr >> 16) & 0xFFFF
                if mode and not stat.S_ISREG(mode):
                    fail(errors, f"Non-regular ZIP entry is not allowed: {name}")
                    continue
                if Path(name).suffix.lower() in FORBIDDEN_SUFFIXES:
                    fail(errors, f"Archive contains executable/native code: {name}")
                    continue
                entry_limit = 256 * 1024 if name == "manifest.json" else MAX_FILE_BYTES
                if item.file_size > entry_limit:
                    fail(errors, f"Archive entry exceeds its size limit: {name}")
                    continue
                if item.file_size and item.compress_size == 0:
                    fail(errors, f"Archive entry has an invalid compression size: {name}")
                    continue
                if item.compress_size and item.file_size / item.compress_size > MAX_COMPRESSION_RATIO:
                    fail(errors, f"Archive entry compression ratio is too high: {name}")
                    continue
                if name in ("manifest.json", "META-INF/signature.json"):
                    continue
                total += item.file_size
                if total > MAX_TOTAL_BYTES:
                    fail(errors, "Archive exceeds 20 MiB total uncompressed payload.")
                    continue
                payload[name] = read_bounded(archive, item, MAX_FILE_BYTES)

            try:
                manifest_bytes = read_bounded(archive, archive.getinfo("manifest.json"), 256 * 1024)
                manifest = json.loads(manifest_bytes.decode("utf-8"))
            except (KeyError, UnicodeDecodeError, json.JSONDecodeError, ValueError) as error:
                fail(errors, f"Archive manifest is malformed: {error}")
                return

            if not isinstance(manifest, dict):
                fail(errors, "Archive manifest must be a JSON object.")
                return
            if canonical_json(manifest) != manifest_bytes:
                fail(errors, "Archive manifest is not canonical UTF-8 JSON with one trailing LF.")
            if manifest.get("format") != "homehost.plugin" or manifest.get("formatVersion") != 1:
                fail(errors, "Archive format/version is not supported.")
            if manifest.get("pluginId") != "nerds-only":
                fail(errors, "Archive plugin identity is not nerds-only.")
            if manifest.get("hostApiVersion") != 1:
                fail(errors, "Archive host API version must be 1.")
            if manifest.get("entryPoint") != "index.html":
                fail(errors, "Archive entry point must be index.html.")
            if manifest.get("audience") != "developers-and-beta-testers":
                fail(errors, "Archive audience is invalid.")
            if not isinstance(manifest.get("pluginVersion"), str) or not manifest["pluginVersion"].strip():
                fail(errors, "Archive plugin version is missing.")
            if not isinstance(manifest.get("minimumHostVersionCode"), int) or manifest["minimumHostVersionCode"] < 1:
                fail(errors, "Archive minimum host version is invalid.")
            if manifest.get("themes") != ["jarvis", "mochi"]:
                fail(errors, "Archive must retain both J.A.R.V.I.S. and Mochi themes.")
            if manifest.get("workspaces") != WORKSPACES:
                fail(errors, "Archive must retain all six workspace IDs in SDK order.")
            if not isinstance(manifest.get("requestedCapabilities"), list) or not manifest["requestedCapabilities"]:
                fail(errors, "Archive requestedCapabilities must be a non-empty array.")
            if not isinstance(manifest.get("plannedCapabilities"), list) or not manifest["plannedCapabilities"]:
                fail(errors, "Archive plannedCapabilities must preserve the feature roadmap.")
            if manifest.get("nativeCode") is not False or manifest.get("requiresSafetyKey") is not True:
                fail(errors, "Archive native-code and safety-key requirements are invalid.")

            listed = manifest.get("files")
            if not isinstance(listed, list):
                fail(errors, "Manifest files must be an array.")
                listed = []
            listed_paths = [
                item.get("path") for item in listed if isinstance(item, dict)
            ]
            if len(listed_paths) != len(set(listed_paths)):
                fail(errors, "Manifest file inventory contains duplicate paths.")
            manifest_payload_names = set(listed_paths)
            archive_payload_names = set(payload)
            unexpected_payloads = sorted(archive_payload_names - manifest_payload_names)
            missing_payloads = sorted(manifest_payload_names - archive_payload_names)
            if unexpected_payloads or missing_payloads:
                fail(errors, (
                    "Archive payload inventory does not match manifest. "
                    f"Unexpected={unexpected_payloads}; missing={missing_payloads}"
                ))
            expected_names = {"manifest.json"} | set(payload)
            distribution = manifest.get("distribution")
            if require_signed_release and distribution != "signed_release":
                fail(errors, "Production-trust validation requires a signed_release archive.")
            if distribution == "development_preview":
                if "META-INF/signature.json" in names:
                    fail(errors, "Unsigned development preview must not contain a release signature.")
                if manifest.get("signatureAlgorithm") != "NONE" or manifest.get("signingKeyId") is not None:
                    fail(errors, "Development preview must declare NONE and a null signingKeyId.")
            elif distribution == "signed_release":
                if "META-INF/signature.json" not in names:
                    fail(errors, "Signed release is missing META-INF/signature.json.")
                if manifest.get("signatureAlgorithm") != "Ed25519":
                    fail(errors, "Signed release must declare Ed25519.")
                if "META-INF/signature.json" in names:
                    signature_bytes = read_bounded(archive, archive.getinfo("META-INF/signature.json"), MAX_FILE_BYTES)
                    verify_release_signature(manifest_bytes, signature_bytes, manifest,
                                             trusted_key, trusted_key_id, errors)
                expected_names.add("META-INF/signature.json")
            else:
                fail(errors, "Archive distribution marker is invalid.")

            if set(names) != expected_names:
                unexpected = sorted(set(names) - expected_names)
                missing = sorted(expected_names - set(names))
                fail(errors, f"Archive entries do not match manifest payload. Unexpected={unexpected}; missing={missing}")

            actual = [
                {"path": name, "sizeBytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
                for name, data in sorted(payload.items())
            ]
            if listed != actual:
                fail(errors, "Manifest file list, sizes or SHA-256 hashes do not match archive payload.")
            for item in listed:
                if not isinstance(item, dict) or not safe_path(str(item.get("path", ""))):
                    fail(errors, "Manifest contains an unsafe file record.")
                    break
                digest = item.get("sha256")
                if not isinstance(digest, str) or not re.fullmatch(r"[0-9a-f]{64}", digest):
                    fail(errors, "Manifest contains a malformed SHA-256 digest.")
                    break
    except (OSError, zipfile.BadZipFile, RuntimeError, ValueError, KeyError, NotImplementedError) as error:
        fail(errors, f"Unable to inspect plugin archive: {error}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", type=Path)
    parser.add_argument("--trusted-key", type=Path,
                        help="PEM Ed25519 public key pinned by the host; required for signed archives.")
    parser.add_argument("--trusted-key-id",
                        help="Exact release key ID pinned by the host; required for signed archives.")
    parser.add_argument("--require-signed-release", action="store_true",
                        help="Apply production-trust policy; reject unsigned development previews.")
    args = parser.parse_args()
    errors: list[str] = []
    validate_source(errors)
    if args.archive:
        validate_archive(args.archive, errors, args.trusted_key, args.trusted_key_id,
                         args.require_signed_release)
    if errors:
        print("Nerds Only plugin bundle validation failed:")
        for error in errors:
            print(" - " + error)
        return 1
    print("Nerds Only plugin bundle validation passed: canonical manifest, six workspaces, host-owned safety key, local CSP, no native payloads, safe ZIP entries and matching hashes/signature policy.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
