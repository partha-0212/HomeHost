#!/usr/bin/env python3
"""Validate the source bundle and packed .hhplugin archive without executing it."""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "bundle"
MAX_FILES = 128
MAX_FILE_BYTES = 5 * 1024 * 1024
MAX_TOTAL_BYTES = 20 * 1024 * 1024
FORBIDDEN_SUFFIXES = {".apk", ".aar", ".dex", ".jar", ".class", ".so", ".dll",
                      ".dylib", ".exe", ".bin", ".pyc", ".pyo"}

def fail(errors: list[str], message: str) -> None:
    errors.append(message)

def safe_path(value: str) -> bool:
    if not value or "\\" in value or "\\x00" in value or value.startswith("/") or value.endswith("/"):
        return False
    parts = value.split("/")
    if any(part in ("", ".", "..") for part in parts):
        return False
    if re.match(r"^[A-Za-z]:", parts[0]):
        return False
    path = PurePosixPath(value)
    return not path.is_absolute() and all(part not in ("", ".", "..") for part in path.parts)

def validate_source(errors: list[str]) -> None:
    template_path = SOURCE / "manifest.template.json"
    if not template_path.is_file():
        fail(errors, "Missing manifest.template.json.")
        return
    try:
        manifest = json.loads(template_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        fail(errors, f"Manifest template is invalid: {error}")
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
        "hostApiVersion": 1
    }
    for key, expected in required.items():
        if manifest.get(key) != expected:
            fail(errors, f"Manifest field {key!r} must equal {expected!r}.")
    if manifest.get("workspaces") != ["CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"]:
        fail(errors, "The six original Nerds Only workspaces must remain in the bundle.")
    if len(manifest.get("requestedCapabilities", [])) < 1:
        fail(errors, "Plugin must declare its currently requested host capabilities.")
    required_roadmap = {
        "device.pair", "device.approve", "device.revoke", "device.status.read",
        "storage.browse", "files.transfer", "notes.read", "messages.read",
        "messages.send", "calls.start", "camera.view", "monitoring.arm",
        "remote.screenShare", "remote.input", "network.turn.status",
        "diagnostics.read", "browser.thirdPhone"
    }
    if not required_roadmap.issubset(set(manifest.get("plannedCapabilities", []))):
        fail(errors, "The plugin manifest must preserve the complete planned Nerds Only capability scope.")

    index = SOURCE / "index.html"
    css = SOURCE / "styles/app.css"
    js = SOURCE / "scripts/app.js"
    for path in (index, css, js):
        if not path.is_file():
            fail(errors, f"Missing bundle source file: {path.relative_to(ROOT)}")
    if index.is_file():
        html = index.read_text(encoding="utf-8")
        if "Content-Security-Policy" not in html:
            fail(errors, "Plugin entry point must declare a restrictive Content Security Policy.")
        for token in ("https://", "http://", "<iframe", "onload=", "onclick="):
            if token in html.lower():
                fail(errors, f"HTML must not contain external origins, frames or inline event handlers: {token}")
        if 'src="scripts/app.js"' not in html or 'href="styles/app.css"' not in html:
            fail(errors, "Plugin must load its own local script and stylesheet.")
    for source_path in SOURCE.rglob("*"):
        if source_path.is_file() and source_path.suffix.lower() in (".html", ".css", ".js"):
            source_text = source_path.read_text(encoding="utf-8")
            for external in ("https://", "http://", "url(http", "url(https"):
                if external in source_text.lower():
                    fail(errors, f"Plugin UI must not contain external network references: {source_path.relative_to(SOURCE)} ({external})")
    if js.is_file():
        source = js.read_text(encoding="utf-8")
        for token in ("security.unlock", "deviceStatus.getSnapshot", "notes.list",
                      "window.HomeHostPlugin.postMessage", "window.HomeHostPlugin.onmessage"):
            if token not in source:
                fail(errors, f"Plugin JavaScript is missing required host API usage: {token}")
        for token in ("localStorage", "sessionStorage", "fetch(", "XMLHttpRequest",
                      "WebSocket(", "eval(", "new Function", "DexClassLoader",
                      "password ===", "safetyKey ==="):
            if token in source:
                fail(errors, f"Plugin must not implement insecure/local secret checks or network/code loading: {token}")
    if index.is_file():
        html = index.read_text(encoding="utf-8")
        if "DEVELOPERS &amp; BETA TESTERS ONLY" not in html:
            fail(errors, "Plugin lock page must retain the developer/beta-tester classification.")

    for path in SOURCE.rglob("*"):
        if path.is_symlink():
            fail(errors, f"Symlinks are not allowed in plugin source: {path.relative_to(SOURCE)}")
        if path.is_file():
            rel = path.relative_to(SOURCE).as_posix()
            if not safe_path(rel):
                fail(errors, f"Unsafe plugin source path: {rel}")
            if path.suffix.lower() in FORBIDDEN_SUFFIXES:
                fail(errors, f"Native or executable payload is not permitted: {rel}")
            if path.stat().st_size > MAX_FILE_BYTES:
                fail(errors, f"Plugin file exceeds size limit: {rel}")

def validate_archive(path: Path, errors: list[str]) -> None:
    try:
        with zipfile.ZipFile(path, "r") as archive:
            infos = archive.infolist()
            names = [item.filename for item in infos]
            if len(names) != len(set(names)):
                fail(errors, "Archive contains duplicate file paths.")
            if "manifest.json" not in names:
                fail(errors, "Archive is missing manifest.json.")
                return
            total = 0
            payload = {}
            for item in infos:
                name = item.filename
                mode = (item.external_attr >> 16) & 0xFFFF
                if not safe_path(name):
                    fail(errors, f"Archive path is unsafe: {name}")
                    continue
                if stat.S_ISLNK(mode):
                    fail(errors, f"Archive contains a symbolic link: {name}")
                if Path(name).suffix.lower() in FORBIDDEN_SUFFIXES:
                    fail(errors, f"Archive contains executable native code: {name}")
                if item.flag_bits & 0x1:
                    fail(errors, f"Encrypted ZIP entries are not accepted: {name}")
                if item.file_size > MAX_FILE_BYTES and name != "manifest.json":
                    fail(errors, f"Archive entry exceeds size limit: {name}")
                if item.file_size > 0 and item.compress_size == 0:
                    fail(errors, f"Archive entry has an invalid zero compressed size: {name}")
                if item.file_size > 0 and item.compress_size > 0:
                    if item.file_size / item.compress_size > 100:
                        fail(errors, f"Archive compression ratio is suspicious: {name}")
                if name not in ("manifest.json", "META-INF/signature.json"):
                    total += item.file_size
                    payload[name] = archive.read(item)
            if len(payload) > MAX_FILES:
                fail(errors, "Archive contains too many payload files.")
            if total > MAX_TOTAL_BYTES:
                fail(errors, "Archive exceeds total uncompressed size limit.")
            try:
                manifest = json.loads(archive.read("manifest.json").decode("utf-8"))
            except (UnicodeDecodeError, json.JSONDecodeError) as error:
                fail(errors, f"Archive manifest is malformed: {error}")
                return
            if manifest.get("format") != "homehost.plugin" or manifest.get("formatVersion") != 1:
                fail(errors, "Archive format/version is not supported.")
            if manifest.get("pluginId") != "nerds-only" or manifest.get("nativeCode") is not False:
                fail(errors, "Archive identity or native-code policy is invalid.")
            if manifest.get("requiresSafetyKey") is not True:
                fail(errors, "Archive must require the host-verified safety key.")
            if manifest.get("workspaces") != ["CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"]:
                fail(errors, "Archive has removed or reordered the six original workspaces.")
            if manifest.get("distribution") == "development_preview":
                if "META-INF/signature.json" in names or manifest.get("signatureAlgorithm") != "NONE":
                    fail(errors, "Development preview must be unsigned and explicitly marked NONE.")
            elif manifest.get("distribution") == "signed_release":
                if "META-INF/signature.json" not in names or manifest.get("signatureAlgorithm") != "Ed25519":
                    fail(errors, "Signed release is missing its Ed25519 signature envelope.")
                else:
                    try:
                        signature_info = json.loads(archive.read("META-INF/signature.json").decode("utf-8"))
                        signature = base64.b64decode(signature_info.get("signatureBase64", ""), validate=True)
                        if (signature_info.get("algorithm") != "Ed25519"
                                or signature_info.get("keyId") != manifest.get("signingKeyId")
                                or len(signature) != 64 or not manifest.get("signingKeyId")):
                            fail(errors, "Release signature envelope is malformed or inconsistent.")
                    except (UnicodeDecodeError, json.JSONDecodeError, ValueError, TypeError):
                        fail(errors, "Release signature envelope is not valid Ed25519 metadata.")
            else:
                fail(errors, "Archive distribution marker is invalid.")

            listed = manifest.get("files", [])
            actual = []
            for name, data in sorted(payload.items()):
                actual.append({"path": name, "sizeBytes": len(data),
                               "sha256": hashlib.sha256(data).hexdigest()})
            if listed != actual:
                fail(errors, "Manifest file list, sizes or SHA-256 hashes do not match archive payload.")
    except (OSError, zipfile.BadZipFile, RuntimeError) as error:
        fail(errors, f"Unable to inspect plugin archive: {error}")

def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", type=Path)
    args = parser.parse_args()
    errors: list[str] = []
    validate_source(errors)
    if args.archive:
        validate_archive(args.archive, errors)
    if errors:
        print("Nerds Only plugin bundle validation failed:")
        for error in errors:
            print(" - " + error)
        return 1
    print("Nerds Only plugin bundle validation passed: six workspaces, developer-only classification, host-owned safety key, CSP, local-only assets, no native code, safe paths and matching file hashes.")
    return 0

if __name__ == "__main__":
    sys.exit(main())
