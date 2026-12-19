#!/usr/bin/env python3
"""Offline static checks for the HomeHost Release 2 source tree."""
from pathlib import Path
import json
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
failures = []
checks = []

def check(name, condition, detail=""):
    checks.append((name, bool(condition), detail))
    if not condition:
        failures.append(name)

# Required source files.
required = [
    "android/settings.gradle.kts",
    "android/app/build.gradle.kts",
    "android/app/src/main/AndroidManifest.xml",
    "android/app/src/main/java/com/homehost/redmipad/HostService.java",
    "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java",
    "android/app/src/main/java/com/homehost/redmipad/FileTreeAccess.java",
    "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryService.java",
    "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java",
    "android/app/src/main/java/com/homehost/redmipad/CloudflareTurnManager.java",
    "web/index.html",
    "web/app.js",
    ".github/workflows/homehost-build.yml",
    ".github/workflows/homehost-pages.yml",
    "config/firebase-web.template.js",
    "docs/architecture/README.md",
]
check("required files exist", all((ROOT / f).is_file() for f in required))
webrtc_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java").read_text()
check("WebRtcHost imports java.util.List", "import java.util.List;" in webrtc_source)
file_access_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/FileTreeAccess.java").read_text()
check("broad storage grant is checked before hosting", "Environment.isExternalStorageManager()" in file_access_source)
check("file paths are canonicalized within shared-storage root", "getCanonicalFile()" in file_access_source and "rootPath + File.separator" in file_access_source)
check("Android/data and Android/obb are explicitly excluded", "isProtectedAndroidPath" in file_access_source and '"data"' in file_access_source and '"obb"' in file_access_source)
check("browser waits for Cloudflare TURN status before ICE setup", "timeoutMs = 65000" in (ROOT / "web/app.js").read_text())

# XML and JSON validity.
try:
    manifest = ET.parse(ROOT / "android/app/src/main/AndroidManifest.xml").getroot()
    check("Android manifest XML parses", True)
except Exception as exc:
    manifest = None
    check("Android manifest XML parses", False, str(exc))
for rel in ["database.rules.json", "firebase.json"]:
    try:
        json.loads((ROOT / rel).read_text())
        check(f"{rel} parses", True)
    except Exception as exc:
        check(f"{rel} parses", False, str(exc))

# Manifest declarations are important for Android 14 behavior.
if manifest is not None:
    ns = "{http://schemas.android.com/apk/res/android}"
    permissions = {e.get(ns + "name") for e in manifest.findall("uses-permission")}
    check("camera and microphone permissions declared", {"android.permission.CAMERA", "android.permission.RECORD_AUDIO"}.issubset(permissions))
    check("MANAGE_EXTERNAL_STORAGE declared", "android.permission.MANAGE_EXTERNAL_STORAGE" in permissions)
    app = manifest.find("application")
    services = {e.get(ns + "name"): e for e in app.findall("service")}
    notification = services.get(".NotificationHistoryService")
    check("Notification Listener is exported with system binding permission",
          notification is not None
          and notification.get(ns + "exported") == "true"
          and notification.get(ns + "permission") == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE")
    host = services.get(".HostService")
    check("HostService declares dataSync/camera/microphone FGS types",
          host is not None and host.get(ns + "foregroundServiceType") == "dataSync|camera|microphone")

# HTML-to-JS selector consistency.
html = (ROOT / "web/index.html").read_text()
js = (ROOT / "web/app.js").read_text()
html_ids = set(re.findall(r'\bid="([^"]+)"', html))
js_ids = set(re.findall(r'\$\("([A-Za-z0-9_-]+)"\)', js))
check("all JavaScript ID selectors exist in dashboard HTML", js_ids.issubset(html_ids),
      "Missing: " + ", ".join(sorted(js_ids - html_ids)))

# Quota guard must be a literal, and errors must fail closed.
turn = (ROOT / "android/app/src/main/java/com/homehost/redmipad/CloudflareTurnManager.java").read_text()
webrtc = (ROOT / "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java").read_text()
check("250 GB decimal monthly cutoff present", "250_000_000_000L" in turn)
check("TURN analytics query uses egressBytes", "egressBytes" in turn and "callsTurnUsageAdaptiveGroups" in turn)
check("TURN usage errors fail closed", "Refusing to assume zero usage" in turn and "blockTurn(" in webrtc)
check("app uses temporary Cloudflare credentials", "generate-ice-servers" in turn and "CREDENTIAL_TTL_SECONDS" in turn)
check("notification history is encrypted and bounded", "SecretStore.encrypt" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text()
      and "MAX_ROWS = 3000" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text())

# Expected placeholders must remain visible until the owner adds their own project config.
config = (ROOT / "config/firebase-web.template.js").read_text()
check("Firebase browser config is a placeholder template", "REPLACE_WITH_FIREBASE_WEB_API_KEY" in config)

# YAML parse. PyYAML is optional; if absent the GitHub Actions runner will parse the real files.
try:
    import yaml
    for rel in [".github/workflows/homehost-build.yml", ".github/workflows/homehost-pages.yml"]:
        try:
            yaml.safe_load((ROOT / rel).read_text())
            check(f"{rel} YAML parses", True)
        except Exception as exc:
            check(f"{rel} YAML parses", False, str(exc))
except ImportError:
    check("PyYAML available for workflow parse", False, "Install PyYAML to run the optional YAML check.")

for name, ok, detail in checks:
    print(("PASS" if ok else "FAIL") + "  " + name + (f" — {detail}" if detail and not ok else ""))
print(f"\n{sum(ok for _, ok, _ in checks)}/{len(checks)} checks passed")
sys.exit(1 if failures else 0)
