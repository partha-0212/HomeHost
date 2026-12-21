#!/usr/bin/env python3
"""Guard the standalone Nerds Only package and its read-only host boundary."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
errors = []

def fail(message: str) -> None:
    errors.append(message)

manifest_path = ROOT / "plugin/src/main/AndroidManifest.xml"
manifest = ET.parse(manifest_path).getroot()
app_id_source = (ROOT / "plugin/build.gradle.kts").read_text(encoding="utf-8")
plugin_contract = (ROOT / "plugin/src/main/java/com/homehost/nerdsonly/plugin/PluginContract.java").read_text(encoding="utf-8")
bridge_source = (ROOT / "plugin/src/main/java/com/homehost/nerdsonly/plugin/HostBridgeStatus.java").read_text(encoding="utf-8")
entry_source = (ROOT / "plugin/src/main/java/com/homehost/nerdsonly/plugin/NerdsOnlyPluginActivity.java").read_text(encoding="utf-8")
application_source = (ROOT / "plugin/src/main/java/com/homehost/nerdsonly/plugin/NerdsOnlyPluginApplication.java").read_text(encoding="utf-8")
provider_sources = (ROOT / "plugin/src/main/java/com/homehost/nerdsonly/plugin/ProviderSnapshotSources.java").read_text(encoding="utf-8")
contract_doc = (ROOT / "PLUGIN-CONTRACT.md").read_text(encoding="utf-8")
dashboard_paths = [
    ROOT / "jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java",
    ROOT / "cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java",
]

if 'applicationId = "com.homehost.nerdsonly.plugin"' not in app_id_source:
    fail("Standalone plugin applicationId is missing or changed.")
if 'android:name=".NerdsOnlyPluginApplication"' not in manifest_path.read_text(encoding="utf-8"):
    fail("Plugin Application must install the provider adapters.")
if "DeviceStatusRegistry.install(ProviderSnapshotSources.createDeviceStatus(this))" not in application_source:
    fail("Plugin Application does not install the read-only device-status adapter.")
if "NotesAccessRegistry.install(ProviderSnapshotSources.createNotes(this))" not in application_source:
    fail("Plugin Application does not install the read-only Notes adapter.")
for required in ("DeviceStatusSource", "NotesSource", "ContentObserver",
                 "DeviceStatusSnapshot.notAuthorized", "NotesSnapshot.unavailable",
                 "ContentResolver", "UnsupportedOperationException"):
    if required not in provider_sources:
        fail(f"Provider adapter is missing required boundary behaviour: {required}")

application = manifest.find("application")
if application is None:
    fail("Plugin manifest has no application element.")
else:
    launchers = [
        activity for activity in application.findall("activity")
        if activity.get(ANDROID + "exported") == "true"
    ]
    if not any(activity.get(ANDROID + "name") == ".NerdsOnlyPluginActivity" for activity in launchers):
        fail("Plugin launcher Activity must be exported explicitly.")

requested_permissions = {
    item.get(ANDROID + "name")
    for item in manifest.findall("uses-permission")
}
expected_permission = "com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS"
if requested_permissions != {expected_permission}:
    fail("Plugin must request only the host's signature-protected read-only status permission.")

for forbidden in (
    "android.permission.CAMERA",
    "android.permission.RECORD_AUDIO",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
):
    if forbidden in requested_permissions:
        fail(f"Plugin requests a forbidden host/device permission: {forbidden}")

for required in (
    'PLUGIN_PACKAGE = "com.homehost.nerdsonly.plugin"',
    'HOST_PACKAGE = "com.homehost.redmipad"',
    'PROTOCOL_VERSION = 1',
    'HOST_PROVIDER_AUTHORITY',
    'HOST_READ_PERMISSION',
    'CAPABILITIES_PATH = "/v1/capabilities"',
    'STATUS_PATH = "/v1/status"',
    'NOTES_PATH = "/v1/notes"',
):
    if required not in plugin_contract:
        fail(f"Plugin bridge contract is missing: {required}")

for required in (
    "PROVIDER_NOT_AVAILABLE",
    "PERMISSION_NOT_GRANTED",
    "UNTRUSTED_PERMISSION",
    "PROTOCOL_MISMATCH",
    "PROVIDER_UNREACHABLE",
    "UNTRUSTED_PERMISSION",
    "COLUMN_PROTOCOL_VERSION",
):
    if required not in bridge_source:
        fail(f"Host bridge detector is missing explicit failure handling: {required}")

for required in (
    "NerdsOnlyAccess.bindToSettingsRow",
    "getLaunchIntentForPackage(PluginContract.HOST_PACKAGE)",
    "JarvisDashboardActivity.class",
    "MochiDashboardActivity.class",
):
    if required not in entry_source:
        fail(f"Plugin entry point is missing: {required}")

if "android:protectionLevel=\"signature\"" not in contract_doc:
    fail("Plugin contract must require signature-level provider permission.")
if "UNAVAILABLE" not in contract_doc or "NOT_AUTHORIZED" not in contract_doc:
    fail("Plugin contract must preserve unavailable and not-authorized states.")

for path in dashboard_paths:
    source = path.read_text(encoding="utf-8")
    if "setClassName(this, \"com.homehost.redmipad.MainActivity\")" in source:
        fail(f"{path.name} must not invoke the host's private MainActivity.")
    if "getLaunchIntentForPackage(\"com.homehost.redmipad\")" not in source:
        fail(f"{path.name} must return to HomeHost through its public launcher.")
    if "private void chooseNotesFolder()" in source and "Manage Notes in HomeHost" not in source:
        fail(f"{path.name} must direct standalone Notes setup through the host app.")

if errors:
    print("Nerds Only plugin boundary validation failed:")
    for item in errors:
        print(" - " + item)
    sys.exit(1)

print("Nerds Only plugin boundary validation passed: separate package, signature-only read access, no sensor/service permissions, public launcher handoff and explicit unavailable states.")
