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
import xml.etree.ElementTree as ET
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
ARCHIVE_VERIFIER = CORE / "java/com/homehost/redmipad/PluginArchiveVerifier.java"
PLUGIN_STORE = CORE / "java/com/homehost/redmipad/PluginBundleStore.java"
HOST_ARCHIVE_TESTS = ROOT / "android/app/src/test/java/com/homehost/redmipad/PluginArchiveVerifierTest.java"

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
plugin_manifest_text = read(MANIFEST)
core_paths = source_files(APP_SRC, (".java", ".kt", ".xml", ".gradle", ".kts"))
core_text = "\n".join(read(path) for path in core_paths)
manifest_paths = sorted(APP_SRC.rglob("AndroidManifest.xml")) if APP_SRC.exists() else []
android_manifest_text = "\n".join(read(path) for path in manifest_paths)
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
    manifest = json.loads(plugin_manifest_text)
except json.JSONDecodeError as exc:
    manifest = {}
    check("plugin manifest template is valid JSON", False, str(exc))
else:
    check("plugin manifest template is valid JSON", True)
check("manifest identifies homehost.plugin v1",
      manifest.get("format") == "homehost.plugin" and manifest.get("formatVersion") == 1)
check("manifest identity is Nerds Only",
      manifest.get("pluginId") == "nerds-only" and manifest.get("entryPoint") == "index.html")
check("manifest declares host API v1 and a minimum host version",
      manifest.get("hostApiVersion") == 1
      and isinstance(manifest.get("minimumHostVersionCode"), int)
      and manifest.get("minimumHostVersionCode", 0) > 0)
check("manifest limits its audience to developers and beta testers",
      manifest.get("audience") == "developers-and-beta-testers")
check("manifest requests only the reviewed read/status capabilities",
      set(manifest.get("requestedCapabilities", [])) == {
          "device.status.read", "notes.read", "storage.status.read",
          "transfer.status.read", "communications.status.read", "diagnostics.read"
      })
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


def json_examples(source: str) -> list[dict]:
    examples = []
    for block in re.findall(r"~~~json\s*(\{.*?\})\s*~~~", source, re.DOTALL):
        try:
            item = json.loads(block)
        except json.JSONDecodeError:
            continue
        if isinstance(item, dict):
            examples.append(item)
    return examples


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

examples = json_examples(sdk)
request_example = next(
    (item for item in examples
     if set(item) == {"apiVersion", "requestId", "method", "payload"}), {}
)
success_example = next(
    (item for item in examples
     if set(item) == {"requestId", "ok", "data"} and item.get("ok") is True), {}
)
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
check("bundle client declares exactly the SDK v1 allow-list",
      re.search(r"METHOD_ALLOWLIST\s*=\s*Object\.freeze\(\s*\[(.*?)\]\s*\)", js, re.DOTALL) is not None
      and set(re.findall(r"[\"']([A-Za-z][A-Za-z0-9.]*)[\"']",
                         re.search(r"METHOD_ALLOWLIST\s*=\s*Object\.freeze\(\s*\[(.*?)\]\s*\)",
                                   js, re.DOTALL).group(1))) == set(METHODS))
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


# Verify the bundle consumes each method according to the SDK body shape.
request_shape = re.search(
    r"apiVersion\s*:\s*1\s*,\s*requestId\s*:\s*id\s*,\s*method\s*:\s*method\s*,\s*payload\s*:\s*payload\s*[,}]",
    js,
    re.DOTALL,
)
check("bundle sends the exact v1 request envelope", request_shape is not None)
check("bundle rejects non-string and oversized bridge replies before parsing",
      re.search(r"typeof\s+serialized\s*!==\s*[\"']string[\"']", handler) is not None
      and "serialized.length > MAX_RESPONSE_CHARS" in handler
      and "JSON.parse(serialized)" in handler,
      "AndroidX JavaScriptReplyProxy.postMessage(String) is delivered as a bounded JSON string.")
check("bundle handles explicit success and error booleans",
      "response.ok === true" in handler and "response.ok === false" in handler)
check("bundle ignores unknown or late request IDs",
      "pending.get(response.requestId)" in handler
      and re.search(r"if\s*\(\s*!item\s*\)\s*return", handler) is not None)
check("bundle removes completed pending requests through one settlement helper",
      "settlePending(response.requestId" in handler
      and "function settlePending(id, callback)" in js
      and "pending.delete(id)" in js)
check("bundle bounds request sizes, response sizes, pending count and wait time",
      "MAX_REQUEST_CHARS" in js and "MAX_RESPONSE_CHARS" in js
      and "MAX_PENDING_REQUESTS" in js and "REQUEST_TIMEOUT_MS" in js
      and "settlePending(id" in js)

check("bundle unlock accepts only unlocked=true",
      re.search(r"result\.unlocked\s*!==\s*true", js) is not None)
check("bundle lock clears local unlocked state and host-derived view data",
      'request("security.lock"' in js and "state.unlocked = false" in js
      and "state.snapshot = null" in js and "state.notes = null" in js
      and "state.capabilities = null" in js)
check("bundle consumes deviceStatus.getSnapshot as the snapshot body",
      'const snapshot = await request("deviceStatus.getSnapshot"' in js
      and "state.snapshot = snapshot" in js
      and "state.snapshot.availability" in js and "state.snapshot.devices" in js)
check("bundle consumes notes.list through data.notes nesting",
      'const notes = await request("notes.list"' in js
      and "state.notes = notes" in js
      and "state.notes && state.notes.notes" in js
      and "notesReport.availability" in js)
check("bundle unavailable notes.list fallback preserves the report wrapper",
      re.search(r"state\.notes\s*=\s*\{\s*notes\s*:\s*\{\s*availability\s*:\s*[\"']UNAVAILABLE[\"']", js) is not None,
      "The SDK shape is data.notes plus data.selected_source_count; do not flatten it.")
check("bundle notes.read matches returned opaque noteId",
      'request("notes.read", { noteId: noteId })' in js
      and "result.noteId !== noteId" in js)
check("bundle notes.read only displays text for CURRENT",
      re.search(r"result\.availability\s*!==\s*[\"']CURRENT[\"']", js) is not None
      and 'typeof result.text !== "string"' in js
      and '$("note-dialog-body").textContent = result.text' in js)
check("bundle capabilities.get consumes an explicit capabilities array",
      'const capabilities = await request("capabilities.get"' in js
      and "state.capabilities = capabilities" in js
      and "state.capabilities.capabilities" in js)
check("bundle does not persist or locally verify the safety key",
      not any(token in js for token in ("localStorage", "sessionStorage", "crypto.subtle")))

BUNDLE_BUILDER = ROOT / "workbench/nerds-only/scripts/build-plugin-bundle.py"
BUNDLE_VALIDATOR = ROOT / "workbench/nerds-only/scripts/validate-plugin-bundle.py"
BUNDLE_TESTS = ROOT / "workbench/nerds-only/tests/test_plugin_bundle.py"
CLIENT_TESTS = ROOT / "workbench/nerds-only/tests/test-plugin-client.js"
for label, path in (
    ("bundle builder exists", BUNDLE_BUILDER),
    ("bundle source/archive validator exists", BUNDLE_VALIDATOR),
    ("bundle archive/signature tests exist", BUNDLE_TESTS),
    ("JavaScript host-bridge regression tests exist", CLIENT_TESTS),
):
    check(label, path.is_file(), str(path.relative_to(ROOT)))

bundle_test_text = read(BUNDLE_TESTS)
client_test_text = read(CLIENT_TESTS)
check("Python bundle test suite actually runs the JavaScript client regression tests",
      "JS_CLIENT_TEST" in bundle_test_text and "test-plugin-client.js" in bundle_test_text
      and "subprocess.run(" in bundle_test_text)
for test_name in (
    "testStringResponseAndRequestCorrelation",
    "testNoteIdBindingHostileTextAndThemeSwitching",
    "testSuccessfulNoteContentIsClearedOnLock",
    "testLockCancelsPendingRequestsAndIgnoresLateReply",
    "testInvalidSuccessEnvelopeFailsClosed",
    "testInvalidOkValuesFailClosedAndClearPending",
    "testTimeoutAndHostErrorAreHandled",
):
    check("JavaScript client test exists: " + test_name, test_name in client_test_text)
check("bundle clears rendered note body/title on lock",
      '$("note-dialog-title").textContent = "";' in js
      and '$("note-dialog-body").textContent = "";' in js
      and "function lock()" in js)
check("bundle clears note text on navigation away from Notes",
      'clearPendingRequests("Workspace view changed."' in js
      and '$("note-dialog").close()' in js)
for test_name in (
    "test_signed_release_verifies_with_pinned_key",
    "test_signed_release_fails_closed_without_trust_anchor",
    "test_signed_release_rejects_wrong_pinned_public_key",
    "test_signed_release_rejects_tampered_signature",
    "test_signed_release_rejects_payload_tampering",
    "test_signed_release_rejects_duplicate_zip_entry",
    "test_signed_release_rejects_unsafe_paths",
    "test_signed_release_rejects_case_and_file_directory_path_collisions",
    "test_signed_release_rejects_too_many_entries",
    "test_signed_release_rejects_oversized_payload_file",
    "test_signed_release_rejects_extreme_compression_ratio",
    "test_signed_release_rejects_encrypted_zip_entries",
    "test_signed_release_rejects_total_uncompressed_payload_over_limit",
    "test_signed_release_rejects_symlink_entries",
    "test_signed_release_rejects_native_and_executable_payloads",
    "test_signed_release_rejects_unlisted_extra_file",
    "test_signed_release_rejects_missing_payload_file",
    "test_signed_release_rejects_unsupported_host_api_version",
):
    check("bundle archive regression exists: " + test_name,
          test_name in bundle_test_text)

SDK_RESPONSE_FIXTURE = (
    ROOT / "workbench/nerds-only/tests/fixtures/sdk-v1-method-responses.json"
)
check("SDK v1 method-response fixture exists", SDK_RESPONSE_FIXTURE.is_file())
try:
    sdk_fixture = json.loads(read(SDK_RESPONSE_FIXTURE))
except (OSError, json.JSONDecodeError):
    sdk_fixture = {}
check("SDK method-response fixture pins the frozen SDK source blob",
      sdk_fixture.get("sdkPath") == "workbench/nerds-only/PLUGIN-SDK.md"
      and sdk_fixture.get("sdkBlobSha") == "e9f1a03f5bcc38ca24a2b860b5defb107d7af0c2")
method_vectors = sdk_fixture.get("methodVectors", [])
vector_methods = {
    item.get("method") for item in method_vectors if isinstance(item, dict)
}
check("method-response fixture contains exactly the six SDK v1 methods",
      vector_methods == set(METHODS) and len(method_vectors) == len(METHODS))
check("method-response vectors use exact successful response envelopes",
      all(isinstance(item, dict)
          and isinstance(item.get("response"), dict)
          and set(item["response"]) == {"requestId", "ok", "data"}
          and item["response"].get("ok") is True
          and isinstance(item["response"].get("requestId"), str)
          and isinstance(item["response"].get("data"), dict)
          for item in method_vectors))
vectors_by_method = {
    item.get("method"): item.get("response", {}).get("data", {})
    for item in method_vectors if isinstance(item, dict)
}
check("method-response fixture locks the security unlock and lock result bodies",
      vectors_by_method.get("security.unlock") == {"unlocked": True}
      and vectors_by_method.get("security.lock") == {"locked": True})
snapshot_vector = vectors_by_method.get("deviceStatus.getSnapshot", {})
notes_vector = vectors_by_method.get("notes.list", {})
note_read_vector = vectors_by_method.get("notes.read", {})
capability_vector = vectors_by_method.get("capabilities.get", {})
check("method-response fixture preserves the top-level device snapshot body",
      set(snapshot_vector) == {"availability", "devices"}
      and isinstance(snapshot_vector.get("availability"), str)
      and isinstance(snapshot_vector.get("devices"), dict))
check("method-response fixture preserves notes and source-count as separate reports",
      set(notes_vector) == {"notes", "selected_source_count"}
      and isinstance(notes_vector.get("notes"), dict)
      and isinstance(notes_vector.get("selected_source_count"), dict))
listed_fixture_notes = notes_vector.get("notes", {}).get("value", [])
listed_fixture_note_id = (
    listed_fixture_notes[0].get("id")
    if listed_fixture_notes and isinstance(listed_fixture_notes[0], dict) else None
)
check("method-response fixture binds note reads to opaque IDs and CURRENT text",
      isinstance(listed_fixture_note_id, str)
      and note_read_vector.get("noteId") == listed_fixture_note_id
      and note_read_vector.get("availability") == "CURRENT"
      and isinstance(note_read_vector.get("text"), str))
check("method-response fixture represents unavailable capabilities explicitly",
      isinstance(capability_vector.get("capabilities"), list)
      and any(isinstance(item, dict)
              and item.get("availability") == "UNAVAILABLE"
              for item in capability_vector.get("capabilities", [])))
non_current_reports = sdk_fixture.get("nonCurrentReports", [])
non_current_states = {
    item.get("availability") for item in non_current_reports
    if isinstance(item, dict)
}
check("method-response fixture covers every non-current report state",
      non_current_states == {"STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"})
check("non-current report fixture values appear only where the SDK permits them",
      all(isinstance(item, dict)
          and ("value" in item) == item.get("expectedHasValue")
          for item in non_current_reports))
check("bundle Python tests compare method vectors against the frozen SDK",
      "test_sdk_v1_method_response_vectors_match_frozen_contract" in bundle_test_text
      and "methodVectors" in bundle_test_text)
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


# Reject browser escapes that are not covered by the narrow host bridge.
for label, pattern in (
    ("remote URL literal", r"https?://"),
    ("iframe element", r"<\s*iframe\b"),
    ("dynamic import", r"\bimport\s*\("),
    ("eval execution", r"\beval\s*\("),
    ("Function constructor", r"\bnew\s+Function\s*\("),
    ("inline HTML event handler", r"<[^>]+\bon[a-z]+\s*="),
    ("EventSource network API", r"\bEventSource\b"),
):
    check("bundle has no " + label, re.search(pattern, bundle_text, re.IGNORECASE) is None,
          "Only verified local bundle assets may execute; use the host bridge for data.")
check("bundle HTML pins local-only script and style sources",
      "default-src 'self'" in html and "script-src 'self'" in html
      and "style-src 'self'" in html)
check("bundle app JS does not attempt local safety-key comparison",
      not any(token in js for token in ("=== storedKey", "=== safetyKeyHash",
                                        "PBKDF2", "SHA-256", "subtle.digest")))


# Core host: require WebViewAssetLoader + origin-scoped message bridge.
check("core uses WebViewAssetLoader", "WebViewAssetLoader" in core_text)
check("core registers HomeHostPlugin with WebMessageListener",
      "HomeHostPlugin" in core_text and "addWebMessageListener" in core_text)
check("core validates origin and main-frame status",
      "sourceOrigin" in core_text and "isMainFrame" in core_text)
check("core replies through JavaScriptReplyProxy string messages",
      "JavaScriptReplyProxy" in core_text and "postMessage" in core_text)
check("core serves only verified private plugin assets at the fixed appassets origin",
      "https://appassets.androidplatform.net" in core_text
      and "activeBundleDirectory()" in core_text
      and "new PluginAssetPathHandler(activeDirectory)" in core_text)
check("core WebView disables file/content access, DOM storage, mixed content and network loads",
      "setAllowFileAccess(false)" in core_text
      and "setAllowContentAccess(false)" in core_text
      and "setDomStorageEnabled(false)" in core_text
      and "MIXED_CONTENT_NEVER_ALLOW" in core_text
      and "setBlockNetworkLoads(true)" in core_text)
check("core blocks external navigation, popups, downloads and Android sensor permissions",
      "isTrustedEntryNavigation" in core_text
      and "onCreateWindow" in core_text
      and "onPermissionRequest" in core_text
      and "setDownloadListener" in core_text)
check("core locks the session when the plugin Activity leaves foreground",
      "protected void onStop()" in core_text and "hostApi.lock()" in core_text)
check("core rolls back if plugin startup health validation fails",
      "failAndRollback()" in core_text and "store.rollback()" in core_text
      and "markActiveHealthy()" in core_text)

HOST_INSTRUMENTED_TESTS = (
    ROOT / "android/app/src/androidTest/java/com/homehost/redmipad/"
    "NerdsOnlyPluginActivityInstrumentedTest.java"
)
HOST_GRADLE = ROOT / "android/app/build.gradle.kts"
HOST_WORKFLOW = ROOT / ".github/workflows/homehost-build.yml"
instrumented_text = read(HOST_INSTRUMENTED_TESTS)
gradle_text = read(HOST_GRADLE)
workflow_text = read(HOST_WORKFLOW)
check("real-host Android WebView instrumentation test exists",
      HOST_INSTRUMENTED_TESTS.is_file())
check("host instrumentation test launches the production plugin Activity",
      "ActivityScenario.launch(NerdsOnlyPluginActivity.class)" in instrumented_text
      and "restrictedWebViewAndMainFrameStringBridgeWorkTogether" in instrumented_text)
check("host instrumentation test asserts restricted WebView settings",
      all(token in instrumented_text for token in (
          "getAllowFileAccess()", "getAllowContentAccess()",
          "getAllowFileAccessFromFileURLs()", "getAllowUniversalAccessFromFileURLs()",
          "getDomStorageEnabled()", "getDatabaseEnabled()",
          "getJavaScriptCanOpenWindowsAutomatically()", "supportMultipleWindows()",
          "getMixedContentMode()", "getBlockNetworkLoads()"
      )))
check("host instrumentation test checks serialized string bridge replies",
      "window.HomeHostPlugin.onmessage" in instrumented_text
      and "typeof event.data==='string'" in instrumented_text
      and "response.contains(\"requestId\")" in instrumented_text)
check("host instrumentation test rejects external and unlisted local navigation",
      "https://example.com/" in instrumented_text
      and "/plugins/nerds-only/not-listed.html" in instrumented_text
      and "assertEquals(ENTRY_URL, currentUrl(view))" in instrumented_text)
check("Android app config declares the instrumentation runner and test libraries",
      "androidx.test.runner.AndroidJUnitRunner" in gradle_text
      and "androidx.test:runner" in gradle_text
      and "androidx.test.ext:junit" in gradle_text)
check("Android CI runs the host WebView test on an emulator",
      "reactivecircus/android-emulator-runner@v2" in workflow_text
      and ":app:connectedStandardDebugAndroidTest" in workflow_text)
check("core has no broad addJavascriptInterface",
      "addJavascriptInterface" not in core_text)
for method in METHODS:
    check(f"core host implements v1 method {method}", method in core_text,
          "Host API must implement the exact SDK method name.")

host_api_path = CORE / "java/com/homehost/redmipad/NerdsOnlyHostApi.java"
host_api = read(host_api_path)
check("host API v1 has explicit message, request-ID and note-ID bounds",
      "MAX_MESSAGE_CHARS" in host_api and "MAX_REQUEST_ID_CHARS" in host_api
      and "MAX_NOTE_ID_CHARS" in host_api)
check("host API requires exactly four envelope fields and an object payload",
      "request.length() != 4" in host_api
      and 'request.optJSONObject("payload")' in host_api)
check("host API validates exact API version and request ID format",
      "API_VERSION = 1" in host_api and "REQUEST_ID" in host_api
      and "REQUEST_ID.matcher(requestId).matches()" in host_api)
check("host API denies methods outside the exact allow-list",
      "if (!SUPPORTED_METHODS.contains(method))" in host_api
      and "METHOD_NOT_ALLOWED" in host_api)
check("host API replies as serialized JSON success/error envelopes",
      '.put("requestId", requestId)' in host_api
      and '.put("ok", true)' in host_api and '.put("data", data)' in host_api
      and '.put("ok", false)' in host_api and '.put("code", code)' in host_api
      and '.put("message", message)' in host_api and 'toString();' in host_api)
check("host API returns the SDK v1 method-specific data bodies",
      '.put("unlocked", true)' in host_api and '.put("locked", true)' in host_api
      and 'data.put("notes", report())' in host_api
      and 'data.put("selected_source_count", report())' in host_api
      and '.put("noteId", noteId)' in host_api
      and 'new JSONObject().put("capabilities", list)' in host_api)

SAFETY_VERIFIER = CORE / "java/com/homehost/redmipad/PluginSafetyKeyVerifier.java"
safety_text = read(SAFETY_VERIFIER)
check("native safety-key verifier exists and is not callable through the v1 bridge",
      SAFETY_VERIFIER.is_file()
      and "provisionForOwnerSetup" in safety_text
      and "provisionForOwnerSetup" not in host_api
      and "SUPPORTED_METHODS" in host_api)
check("safety-key verifier fails closed when its owner verifier is absent",
      "PREF_CIPHERTEXT" in safety_text
      and "decryptVerifier()" in safety_text
      and "if (verifierRecord == null" in safety_text
      and "recordFailure()" in safety_text)
check("safety-key verifier uses Android Keystore encryption and a salted PBKDF2 verifier",
      "AndroidKeyStore" in safety_text
      and 'AES/GCM/NoPadding' in safety_text
      and "PBKDF2WithHmacSHA256" in safety_text
      and "PBKDF2_ITERATIONS" in safety_text)
check("safety-key verifier compares secrets in constant time and rate-limits attempts",
      "MessageDigest.isEqual(expected, actual)" in safety_text
      and "MAX_FAILURES" in safety_text and "LOCKOUT_MS" in safety_text
      and "isRateLimited()" in safety_text)
check("safety-key verifier clears candidate and derived secret buffers",
      "Arrays.fill(candidate" in safety_text
      and "Arrays.fill(expected" in safety_text
      and "Arrays.fill(actual" in safety_text)
for state in ("CURRENT", "STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"):
    check(f"core host emits capability/report state {state}", state in core_text)
for field in ("apiVersion", "requestId", "ok", "data", "message"):
    check(f"core host uses response/request field {field}", field in core_text)

# The archive verifier alone is not an importer. Require a separate store
# responsible for staging, activation and rollback, and verify release trust
# is actually pinned rather than merely mentioning Ed25519 in source.
verifier_text = read(ARCHIVE_VERIFIER)
check("core archive verifier source exists", ARCHIVE_VERIFIER.is_file())
check("core has a plugin bundle store for staging and atomic activation",
      PLUGIN_STORE.is_file(),
      "PluginArchiveVerifier verifies bytes only; installation/rollback belongs to PluginBundleStore.")
key_id_match = re.search(r'RELEASE_KEY_ID\s*=\s*"([^"]*)"', verifier_text)
public_key_match = re.search(r'RELEASE_PUBLIC_KEY_X509_BASE64\s*=\s*"([^"]*)"', verifier_text)
host_archive_tests = read(HOST_ARCHIVE_TESTS)
check("core archive verifier regression tests exist", HOST_ARCHIVE_TESTS.is_file())
check("production signing configuration is either pinned or deliberately fail-closed",
      key_id_match is not None and public_key_match is not None
      and "RELEASE_KEY_NOT_CONFIGURED" in verifier_text
      and "productionTrustAnchor()" in verifier_text)
check("an absent production release key fails closed before signature acceptance",
      re.search(r"if\s*\(\s*RELEASE_KEY_ID\.isEmpty\(\)\s*\|\|\s*RELEASE_PUBLIC_KEY_X509_BASE64\.isEmpty\(\)\s*\)\s*\{\s*return\s+null\s*;", verifier_text, re.DOTALL) is not None
      and "assertNull(PluginArchiveVerifier.productionTrustAnchor())" in host_archive_tests
      and "PluginArchiveVerifier.Rejection.RELEASE_KEY_NOT_CONFIGURED" in host_archive_tests)
check("host archive tests cover fail-closed signing and key rejection",
      "productionImportFailsClosedUntilReleaseKeyIsPinned" in host_archive_tests
      and "RELEASE_KEY_NOT_CONFIGURED" in host_archive_tests)
check("host archive tests cover tamper, bad signature, unsafe path and rollback",
      all(name in host_archive_tests for name in (
          "tamperedPayloadFailsItsManifestSha256Check",
          "invalidEd25519SignatureIsRejected",
          "unsafeZipPathIsRejectedBeforeExtraction",
          "storeActivatesNewVersionAndCanRestoreLastKnownGoodBundle"
      )))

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
active_core_config = android_manifest_text + "\n" + app_gradle + "\n" + settings_gradle + "\n" + core_text
for identifier in LEGACY_IDENTIFIERS:
    check(f"core no longer references obsolete sidecar identifier {identifier}",
          identifier not in active_core_config)
check("core Settings retains a Nerds Only destination", "Nerds Only" in core_text)
check("core Settings shows the disabled official-download action", "Plugin not published yet" in core_text)
check("core Settings provides the enabled .hhplugin import picker",
      "Choose .hhplugin" in core_text and "openPluginDocumentPicker()" in core_text)
check("core Settings uses Android Storage Access Framework document selection",
      "Intent.ACTION_OPEN_DOCUMENT" in core_text
      and "Intent.CATEGORY_OPENABLE" in core_text)
check("core copies selected archives to a bounded private temporary file",
      "copySelectedPluginBounded" in core_text
      and "File.createTempFile" in core_text and "getCacheDir()" in core_text)
check("core verifies selected archive before private-store activation",
      "verifier.verify(" in core_text and "store.installVerified(" in core_text)
check("core Settings handles unpublished release state",
      "not published yet" in core_text.lower() or "not yet published" in core_text.lower())
check("no-plugin Settings explicitly keeps all six games and ordinary Settings usable",
      "Your six games and ordinary Settings remain fully separate and usable without this extension." in core_text)
check("official plugin download remains disabled until signed release publication",
      "Plugin not published yet" in core_text and "download.setEnabled(false)" in core_text)
check("plugin selection remains available while download is unpublished",
      "importBundle.setOnClickListener" in core_text
      and "importBundle.setEnabled(false)" not in core_text)
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
TOOLS_NS = "{http://schemas.android.com/tools}"
FORBIDDEN_CORE_PERMISSIONS = {
    "android.permission.CAMERA",
    "android.permission.RECORD_AUDIO",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
}
active_declared_permissions: set[str] = set()
manifest_parse_errors: list[str] = []
for manifest_path in manifest_paths:
    try:
        root = ET.parse(manifest_path).getroot()
        for permission in root.findall("uses-permission"):
            # A flavour overlay's tools:node="remove" removes an inherited request;
            # it is not itself an active permission declaration.
            if permission.get(TOOLS_NS + "node") == "remove":
                continue
            name = permission.get(ANDROID_NS + "name")
            if name:
                active_declared_permissions.add(name)
    except (OSError, ET.ParseError) as exc:
        manifest_parse_errors.append(f"{manifest_path}: {exc}")
check("all Android source-set manifests parse for permission analysis",
      not manifest_parse_errors, "; ".join(manifest_parse_errors))
check("core and flavour overlays do not actively request camera permission",
      "android.permission.CAMERA" not in active_declared_permissions)
check("core and flavour overlays do not actively request microphone permission",
      "android.permission.RECORD_AUDIO" not in active_declared_permissions)
check("core and flavour overlays do not actively request broad storage management",
      "android.permission.MANAGE_EXTERNAL_STORAGE" not in active_declared_permissions)


# Inspect Android main and flavour source sets together. A clean main manifest
# is insufficient if a flavour overlay restores a provider or privileged grant.
check("all Android source-set manifests are discoverable",
      manifest_paths and APP_MANIFEST in manifest_paths,
      "Inspected: " + ", ".join(str(p.relative_to(ROOT)) for p in manifest_paths))
check("no source-set manifest queries the obsolete plugin package",
      re.search(r"<package\b[^>]*android:name\s*=\s*[\"']com\.homehost\.nerdsonly\.plugin[\"']",
                android_manifest_text) is None)
check("no source-set manifest declares an external Nerds Only provider",
      re.search(r"<provider\b[^>]*(?:NerdsOnly|nerdsonly)", android_manifest_text, re.IGNORECASE) is None)
check("no source-set manifest declares a sidecar signature permission",
      "READ_NERDS_ONLY_STATUS" not in android_manifest_text
      and "android.permission.QUERY_ALL_PACKAGES" not in android_manifest_text)

# Require a reviewable, explicit native API allow-list rather than six strings
# scattered through comments, tests or unrelated code.
allowlist_match = re.search(
    r"(?:SUPPORTED_METHODS|ALLOWED_METHODS)\s*=\s*"
    r"(?:Collections\.unmodifiableSet\s*\(\s*)?"
    r"(?:new\s+HashSet<>\s*\(\s*)?"
    r"(?:Arrays\.asList|Set\.of|setOf|listOf)\s*\((.*?)\)",
    core_text,
    re.DOTALL,
)
allowlist_methods = tuple(
    re.findall(r"[\"']([A-Za-z][A-Za-z0-9.]*)[\"']", allowlist_match.group(1))
) if allowlist_match else ()
check("host declares exactly the six approved methods in one allow-list",
      allowlist_match is not None
      and set(allowlist_methods) == set(METHODS)
      and len(allowlist_methods) == len(METHODS),
      "Expected SUPPORTED_METHODS/ALLOWED_METHODS to equal the SDK v1 method set.")
check("host rejects every unrecognized bridge method",
      re.search(r"(?:default\s*->|else\s*->|default\s*:|else\s*:)[\s\S]{0,260}(?:unsupported|unknown|not allowed|reject|error|throw)",
                core_text, re.IGNORECASE) is not None)

active_core_config = android_manifest_text + "\n" + app_gradle + "\n" + settings_gradle + "\n" + core_text
check("core no longer contains the superseded Nerds Only provider class",
      "NerdsOnlyBridgeProvider" not in active_core_config)
check("core has no ContentProvider authority for Nerds Only",
      "nerdsonly.bridge" not in active_core_config)
check("core does not reference the superseded cross-app package",
      "com.homehost.nerdsonly.plugin" not in active_core_config)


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
