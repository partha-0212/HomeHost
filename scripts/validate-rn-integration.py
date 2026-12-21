#!/usr/bin/env python3
"""Static acceptance checks for the isolated React Native Little World host."""
from pathlib import Path
import json
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
checks = []

def check(name, passed, detail=""):
    checks.append((name, bool(passed), detail))

def read(path):
    candidate = ROOT / path
    return candidate.read_text(encoding="utf-8") if candidate.is_file() else ""

required = [
    "package.json", "index.js", "babel.config.js", "metro.config.js",
    "src/little-world/App.js",
    "android/app/src/main/java/com/homehost/redmipad/MainApplication.kt",
    "android/app/src/main/java/com/homehost/redmipad/LittleWorldActivity.kt",
    "android/app/src/debug/AndroidManifest.xml",
]
check("RN host source/config files exist", all((ROOT / item).is_file() for item in required))

try:
    package = json.loads(read("package.json"))
    dependencies = package.get("dependencies", {})
    dev_dependencies = package.get("devDependencies", {})
    check("React Native and React are exact pinned versions",
          dependencies.get("react-native") == "0.89.1"
          and dependencies.get("react") == "19.3.0")
    check("Node engine floor matches the pinned React Native toolchain",
          package.get("engines", {}).get("node") == ">=22.13.0")
    check("Little World dependencies exclude model, STT and live TTS runtimes",
          set(dependencies) == {"react", "react-native"}
          and not any("llama" in name.lower() or "whisper" in name.lower()
                      or "kitten" in name.lower() or "onnx" in name.lower()
                      for name in dependencies))
    check("React Native CLI, Babel and Metro are pinned to 0.89.1",
          dev_dependencies.get("@react-native/community-cli-plugin") == "0.89.1"
          and dev_dependencies.get("@react-native/babel-preset") == "0.89.1"
          and dev_dependencies.get("@react-native/metro-config") == "0.89.1")
except Exception as exc:
    check("package manifest parses", False, str(exc))

root_gradle = read("android/build.gradle.kts")
settings_gradle = read("android/settings.gradle.kts")
app_gradle = read("android/app/build.gradle.kts")
gradle_props = read("android/gradle.properties")
check("Android build plugins match the RN 0.89 / AGP 9 toolchain",
      'version "9.2.1"' in root_gradle
      and 'version "2.3.21"' in root_gradle
      and 'id("com.facebook.react.rootproject")' in root_gradle)
check("React Native settings plugin and package autolinking are enabled",
      'includeBuild("../node_modules/@react-native/gradle-plugin")' in settings_gradle
      and 'id("com.facebook.react.settings")' in settings_gradle
      and "autolinkLibrariesFromCommand()" in settings_gradle)
check("app enables RN plugin, app autolinking and self-contained debug bundle",
      'id("com.facebook.react")' in app_gradle
      and "autolinkLibrariesWithApp()" in app_gradle
      and "debuggableVariants = emptyList()" in app_gradle
      and 'implementation("com.facebook.react:react-android")' in app_gradle
      and 'implementation("com.facebook.react:hermes-android")' in app_gradle)
check("current app API floor/target remain unchanged",
      "minSdk = 26" in app_gradle and "targetSdk = 34" in app_gradle
      and "compileSdk = 36" in app_gradle
      and 'buildToolsVersion = "36.0.0"' in app_gradle
      and 'ndkVersion = "28.2.13676358"' in app_gradle)
check("Hermes and New Architecture are enabled without changing edge-to-edge policy",
      "newArchEnabled=true" in gradle_props
      and "hermesEnabled=true" in gradle_props
      and "edgeToEdgeEnabled=false" in gradle_props)

main_manifest = read("android/app/src/main/AndroidManifest.xml")
debug_manifest = read("android/app/src/debug/AndroidManifest.xml")
try:
    main_xml = ET.fromstring(main_manifest)
    app = main_xml.find("application")
    activities = app.findall("activity")
    ns = "{http://schemas.android.com/apk/res/android}"
    launcher = next((a for a in activities if a.get(ns + "name") == ".ArcadeActivity"), None)
    rn_activity = next((a for a in activities if a.get(ns + "name") == ".LittleWorldActivity"), None)
    check("native ArcadeActivity remains the exported launcher",
          launcher is not None and launcher.get(ns + "exported") == "true"
          and rn_activity is not None)
    check("LittleWorldActivity is internal and handles configuration changes",
          rn_activity is not None and rn_activity.get(ns + "exported") == "false"
          and "orientation" in (rn_activity.get(ns + "configChanges") or ""))
    check("React Native application host is registered without relaxing main manifest traffic",
          app.get(ns + "name") == ".MainApplication"
          and app.get(ns + "usesCleartextTraffic") == "false")
    debug_xml = ET.fromstring(debug_manifest)
    debug_app = debug_xml.find("application")
    check("cleartext Metro access is restricted to debug manifest",
          debug_app is not None and debug_app.get(ns + "usesCleartextTraffic") == "true")
except Exception as exc:
    check("Android manifests parse", False, str(exc))

application = read("android/app/src/main/java/com/homehost/redmipad/MainApplication.kt")
rn_activity_source = read("android/app/src/main/java/com/homehost/redmipad/LittleWorldActivity.kt")
entry = read("index.js")
screen = read("src/little-world/App.js")
arcade = read("android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java")
check("Application uses the official ReactHost bootstrap",
      "ReactApplication" in application and "getDefaultReactHost(" in application
      and "loadReactNative(this)" in application)
check("isolated RN Activity registers the expected feature and standard Back delegate",
      "ReactActivity()" in rn_activity_source
      and 'getMainComponentName(): String = "MochiLittleWorld"' in rn_activity_source
      and "DefaultReactActivityDelegate(this, mainComponentName)" in rn_activity_source)
check("registered JavaScript component matches the native Activity name",
      "MochiLittleWorld" in entry and "AppRegistry.registerComponent" in entry)
check("home Mochi mascot launches the RN Activity as a distinct accessible action",
      'mascotDisc.setContentDescription("Open Mochi\'s Little World")' in arcade
      and "mascotDisc.setOnClickListener" in arcade
      and "new Intent(this, LittleWorldActivity.class)" in arcade)
check("home returns without unnecessarily rebuilding the native thought panel",
      "preserveHomeOnNextResume" in arcade and "preserveCurrentHome" in arcade)
check("RN preview clearly labels its scaffold status and keeps native destinations native",
      "integration shell" in screen.lower()
      and "not the finished pet room" in screen.lower()
      and "all six games remain native Android screens" in screen)
check("preview screen does not initialise voice capture, model inference or live speech",
      not any(term in screen.lower() for term in (
          "speechrecognizer", "record_audio", "whisper.cpp", "llama.cpp",
          "kitten tts", "onnxruntime", "microphone permission")))

workflow = read(".github/workflows/homehost-build.yml")
check("CI installs pinned Node dependencies and uses the matching Android toolchain",
      "node-version: '22.16.0'" in workflow
      and "gradle-version: '9.4.1'" in workflow
      and "'platforms;android-36'" in workflow
      and "'build-tools;36.0.0'" in workflow
      and "'ndk;28.2.13676358'" in workflow
      and "validate-rn-integration.py" in workflow)

for name, passed, detail in checks:
    print(("PASS" if passed else "FAIL") + "  " + name
          + ((" — " + detail) if detail and not passed else ""))
passed_count = sum(passed for _, passed, _ in checks)
print(f"\n{passed_count}/{len(checks)} React Native integration checks passed")
sys.exit(0 if passed_count == len(checks) else 1)
