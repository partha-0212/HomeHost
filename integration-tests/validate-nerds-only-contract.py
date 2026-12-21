#!/usr/bin/env python3
"""Validate the merged HomeHost <-> Nerds Only in-app plugin contract.

Run from any directory after the PR #45 bundle and PR #46 host work are present:
    python3 integration-tests/validate-nerds-only-contract.py

This intentionally checks the integrated working tree, not either pre-pivot PR
branch in isolation. It is a static regression guard; it does not replace
cryptographic, Android instrumentation, WebView or physical-device testing.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=None,
                        help="repository checkout to inspect")
    return parser.parse_args()


ARGS = parse_args()
ROOT = (ARGS.root if ARGS.root else Path(__file__).resolve().parents[1]).resolve()
SDK = ROOT / "workbench/nerds-only/PLUGIN-SDK.md"
BUNDLE = ROOT / "workbench/nerds-only/bundle"
JS = BUNDLE / "scripts/app.js"
HTML = BUNDLE / "index.html"
MANIFEST = BUNDLE / "manifest.template.json"
CORE = ROOT / "android/app/src/main"
APP_SRC = ROOT / "android/app/src"
APP_MANIFEST = CORE / "AndroidManifest.xml"
APP_GRADLE = ROOT / "android/app/build.gradle.kts"
SETTINGS_GRADLE = ROOT / "android/settings.gradle.kts"

METHODS = (
    "security.unlock",
    "security.lock",
    "deviceStatus.getSnapshot",
    "notes.list",
    "notes.read",
    "capabilities.get",
)
WORKSPACES = ["CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"]
PLANNED_CAPABILITIES = {
    "device.pair", "device.approve", "device.revoke", "device.status.read",
    "storage.browse", "files.transfer", "notes.read", "messages.read",
    "messages.send", "calls.start", "camera.view", "monitoring.arm",
    "remote.screenShare", "remote.input", "network.turn.status",
    "diagnostics.read", "browser.thirdPhone",
}
LEGACY_IDENTIFIERS = (
    "NerdsOnlyBridgeProvider",
    "READ_NERDS_ONLY_STATUS",
    "getLaunchIntentForPackage",
    "com.homehost.nerdsonly.plugin",
    "NerdsOnlyBridgeContract",
    "com.homehost.redmipad.nerdsonly.bridge",
    "nerdsonly.bridge",
    "android.permission.QUERY_ALL_PACKAGES",
)


def read(path: Path) -> str:
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeError):
        return ""


def source_files(root: Path, suffixes: tuple[str, ...]) -> list[Path]:
    if not root.exists():
        return []
    return sorted(
        path for path in root.rglob("*")
        if path.is_file() and path.suffix.lower() in suffixes
        and "build" not in path.parts
    )


checks: list[tuple[str, bool, str]] = []


def check(label: str, passed: bool, detail: str = "") -> None:
    checks.append((label, bool(passed), detail))


# Required files and input snapshots.
for label, path in (
    ("plugin SDK contract exists", SDK),
    ("bundle JavaScript entry exists", JS),
    ("bundle HTML entry exists", HTML),
    ("plugin manifest template exists", MANIFEST),
    ("core Android source tree exists", CORE),
    ("core Android manifest exists", APP_MANIFEST),
    ("core Gradle app configuration exists", APP_GRADLE),
    ("core Gradle settings exists", SETTINGS_GRADLE),
):
    check(label, path.is_file() if path != CORE else path.is_dir(), str(path.relative_to(ROOT)))

sdk = read(SDK)
js = read(JS)
html = read(HTML)
manifest_text = read(MANIFEST)
core_paths = source_files(APP_SRC, (".java", ".kt", ".xml", ".gradle", ".kts"))
core_text = "\n".join(read(path) for path in core_paths)
manifest_paths = sorted(APP_SRC.rglob("AndroidManifest.xml")) if APP_SRC.exists() else []
manifest_text = "\n".join(read(path) for path in manifest_paths)
app_manifest = read(APP_MANIFEST)
app_gradle = read(APP_GRADLE)
settings_gradle = read(SETTINGS_GRADLE)

# SDK is the shared source of truth. Check that its API cannot silently drift.
for method in METHODS:
    check(f"SDK declares v1 method {method}", method in sdk, "Keep plugin and host method names identical.")
for state in ("CURRENT", "STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"):
    check(f"SDK defines capability/report state {state}", state in sdk)
for field in ("apiVersion", "requestId", "method", "payload", "requestId", "ok", "data", "message"):
    check(f"SDK documents envelope field {field}", field in sdk)
check("SDK pins a local app-assets origin", "appassets.androidplatform.net" in sdk)
check("SDK requires WebMessageListener", "WebMessageListener" in sdk)
check("SDK specifies Ed25519 release signatures", "Ed25519" in sdk)
check("SDK specifies SHA-256 payload hashes", "SHA-256" in sdk)
check("SDK specifies staged atomic activation and rollback",
      all(word in sdk.lower() for word in ("staging", "atomic", "rollback")))
check("SDK prohibits arbitrary native-code loading",
      "DexClassLoader" in sdk and "native" in sdk.lower())

# Manifest: identity, key gate, themes, workspaces and preservation of the roadmap.
try:
    manifest = json.loads(manifest_text)
except json.JSONDecodeError as exc:
    manifest = {}
    check("plugin manifest template is valid JSON", False, str(exc))
else:
    check("plugin manifest template is valid JSON", True)
check("manifest identifies homehost.plugin v1",
      manifest.get("format") == "homehost.plugin" and manifest.get("formatVersion") == 1)
check("manifest identity is Nerds Only",
      manifest.get("pluginId") == "nerds-only" and manifest.get("entryPoint") == "index.html")
check("manifest requires host-controlled safety-key gating",
      manifest.get("requiresSafetyKey") is True)
check("manifest forbids native code and uses Ed25519",
      manifest.get("nativeCode") is False and manifest.get("signatureAlgorithm") == "Ed25519")
check("manifest preserves J.A.R.V.I.S. and Mochi themes",
      set(manifest.get("themes", [])) == {"jarvis", "mochi"})
check("manifest preserves all six workspaces",
      manifest.get("workspaces") == WORKSPACES)
check("manifest preserves all planned Nerds Only capabilities",
      PLANNED_CAPABILITIES.issubset(set(manifest.get("plannedCapabilities", []))))


def markdown_section(source: str, heading: str) -> str:
    match = re.search(
        rf"^### {re.escape(heading)}\s*$([\s\S]*?)(?=^### |\Z)",
        source,
        re.MULTILINE,
    )
    return match.group(1) if match else ""


def json_example(source: str, index: int) -> dict:
    blocks = re.findall(r"~~~json\s*(\{.*?\})\s*~~~", source, re.DOTALL)
    if index >= len(blocks):
        return {}
    try:
        item = json.loads(blocks[index])
        return item if isinstance(item, dict) else {}
    except json.JSONDecodeError:
        return {}


# Freeze the actual SDK method table and request/response envelopes.
method_section = markdown_section(sdk, "v1 methods")
sdk_method_rows = tuple(
    item for item in re.findall(
        r"^\|\s*\x60?([A-Za-z][A-Za-z0-9.]*)\x60?\s*\|",
        method_section,
        re.MULTILINE,
    )
    if item.lower() != "method"
)
check("SDK v1 method table is exactly the six approved methods",
      sdk_method_rows == METHODS,
      "Observed: " + ", ".join(sdk_method_rows))

request_example = json_example(sdk, 0)
success_example = json_example(sdk, 1)
check("SDK request example has exactly apiVersion/requestId/method/payload",
      set(request_example) == {"apiVersion", "requestId", "method", "payload"}
      and request_example.get("apiVersion") == 1)
check("SDK success example has exactly requestId/ok/data",
      set(success_example) == {"requestId", "ok", "data"}
      and success_example.get("ok") is True)
check("SDK documents the complete error envelope including code",
      re.search(r"\{\s*requestId,\s*ok:\s*false,\s*code,\s*message\s*\}", sdk) is not None)

method_shape_checks = (
    ("security.unlock returns unlocked=true only",
     re.search(r"security\.unlock.*?data\s*=\s*\{\s*\"unlocked\"\s*:\s*true\s*\}", sdk, re.DOTALL)),
    ("security.lock returns locked=true",
     re.search(r"security\.lock.*?data\s*=\s*\{\s*\"locked\"\s*:\s*true\s*\}", sdk, re.DOTALL)),
    ("deviceStatus.getSnapshot returns snapshot availability and devices",
     re.search(r"deviceStatus\.getSnapshot.*?top-level\s+\x60availability\x60.*?\x60devices\x60", sdk, re.DOTALL)),
    ("notes.list nests notes and selected_source_count reports",
     re.search(r"notes\.list.*?data\s*=\s*\{\s*\"notes\"\s*:\s*<Report<NoteMetadata\[\]>>,\s*\"selected_source_count\"\s*:\s*<Report<number>>\s*\}", sdk, re.DOTALL)),
    ("notes.read binds noteId and omits text for non-CURRENT results",
     re.search(r"notes\.read.*?payload\s+is.*?noteId.*?Non-CURRENT.*?omit.*?text", sdk, re.DOTALL)),
    ("capabilities.get returns an explicit capabilities array",
     re.search(r"capabilities\.get.*?data\s*=\s*\{\s*\"capabilities\"\s*:\s*\[\s*\.\.\.\s*\]\s*\}", sdk, re.DOTALL)),
)
for label, match in method_shape_checks:
    check("SDK shape: " + label, match is not None)


# Bundle code: use only the allow-listed bridge, correlate requests, and parse
# the string response required by AndroidX JavaScriptReplyProxy.postMessage.
used_methods = set(re.findall(
    r"""request\s*\(\s*["']([^"']+)["']""", js
))
unknown_methods = sorted(used_methods - set(METHODS))
check("bundle uses only SDK v1 bridge methods", not unknown_methods,
      "Unlisted methods: " + ", ".join(unknown_methods))
for method in METHODS:
    check(f"bundle uses v1 method {method}", method in js)
check("bundle sends JSON request envelopes",
      "HomeHostPlugin" in js and "postMessage" in js
      and "apiVersion" in js and "requestId" in js and "payload" in js)
check("bundle correlates replies to pending request IDs",
      "pending.get" in js and "pending.delete" in js and "response.requestId" in js)
handler_match = re.search(
    r"HomeHostPlugin\.onmessage\s*=\s*function\s*\(\s*event\s*\)\s*\{(.*?)\n\s*\};",
    js, re.DOTALL
)
handler = handler_match.group(1) if handler_match else ""
check("bundle parses JSON string responses from JavaScriptReplyProxy",
      bool(handler) and "event.data" in handler and "JSON.parse" in handler,
      "AndroidX JavaScriptReplyProxy.postMessage(String) dispatches String data in event.data.")
check("bundle handles success and error response envelopes",
      "response.ok" in handler and "response.data" in handler and "response.message" in handler)
check("bundle rejects malformed response JSON safely",
      "JSON.parse" in handler and "try" in handler and "catch" in handler)

# Local-only content: the plugin must not reach around the host bridge.
bundle_sources = source_files(BUNDLE, (".html", ".js", ".css"))
bundle_text = "\n".join(read(path) for path in bundle_sources)
network_patterns = (
    r"\bfetch\s*\(",
    r"\bXMLHttpRequest\b",
    r"\bWebSocket\s*\(",
    r"\bEventSource\s*\(",
)
network_hits = [pattern for pattern in network_patterns if re.search(pattern, bundle_text)]
check("bundle source has no direct network API", not network_hits,
      "Found: " + ", ".join(network_hits))
for csp_directive in ("connect-src 'none'", "frame-src 'none'", "object-src 'none'",
                      "base-uri 'none'", "form-action 'none'"):
    check(f"bundle HTML CSP includes {csp_directive}", csp_directive in html)

# Core host: require WebViewAssetLoader + origin-scoped message bridge.
check("core uses WebViewAssetLoader", "WebViewAssetLoader" in core_text)
check("core registers HomeHostPlugin with WebMessageListener",
      "HomeHostPlugin" in core_text and "addWebMessageListener" in core_text)
check("core validates origin and main-frame status",
      "sourceOrigin" in core_text and "isMainFrame" in core_text)
check("core replies through JavaScriptReplyProxy string messages",
      "JavaScriptReplyProxy" in core_text and "postMessage" in core_text)
check("core has no broad addJavascriptInterface",
      "addJavascriptInterface" not in core_text)
for method in METHODS:
    check(f"core host implements v1 method {method}", method in core_text,
          "Host API must implement the exact SDK method name.")
for state in ("CURRENT", "STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"):
    check(f"core host emits capability/report state {state}", state in core_text)
for field in ("apiVersion", "requestId", "ok", "data", "message"):
    check(f"core host uses response/request field {field}", field in core_text)

# Security-sensitive importer requirements. These are deliberately broad
# token-level guards; the Android unit/instrumentation tests must prove semantics.
check("core verifies Ed25519 signatures", "Ed25519" in core_text)
check("core verifies payload SHA-256 hashes", "SHA-256" in core_text)
check("core inspects ZIP entries", "ZipEntry" in core_text or "ZipInputStream" in core_text
      or "ZipFile" in core_text)
check("core stages and atomically activates plugin content",
      any(token in core_text.lower() for token in ("staging", "staged"))
      and any(token in core_text.lower() for token in ("atomic", "rename", "replace")))
check("core exposes no arbitrary DEX/native class loader",
      "DexClassLoader" not in core_text and "PathClassLoader" not in core_text)

# The base app must not retain the superseded second-package/provider contract.
active_core_config = app_manifest + "\n" + app_gradle + "\n" + settings_gradle + "\n" + core_text
for identifier in LEGACY_IDENTIFIERS:
    check(f"core no longer references obsolete sidecar identifier {identifier}",
          identifier not in active_core_config)
check("core Settings retains a Nerds Only destination", "Nerds Only" in core_text)
check("core Settings provides a download action", "Download Nerds Only plugin" in core_text)
check("core Settings provides an import action", "Import downloaded plugin" in core_text)
check("core Settings handles unpublished release state",
      "not published yet" in core_text.lower() or "not yet published" in core_text.lower())
check("core manifest does not request camera permission",
      "android.permission.CAMERA" not in manifest_text)
check("core manifest does not request microphone permission",
      "android.permission.RECORD_AUDIO" not in manifest_text)
check("core manifest does not request broad storage management",
      "MANAGE_EXTERNAL_STORAGE" not in manifest_text)

# Report actionable results. A failure is intentional on pre-integration main.
for label, passed, detail in checks:
    print(("PASS" if passed else "FAIL") + "  " + label
          + ((" — " + detail) if detail and not passed else ""))
passed_count = sum(1 for _, passed, _ in checks if passed)
failed_count = len(checks) - passed_count
print(f"\n{passed_count}/{len(checks)} integration contract checks passed.")
if failed_count:
    print("This validator expects both the in-app bundle (PR #45) and host runtime (PR #46) in the same checkout.")
sys.exit(1 if failed_count else 0)
