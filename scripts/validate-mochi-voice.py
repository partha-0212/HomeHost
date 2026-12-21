#!/usr/bin/env python3
"""Static acceptance checks for Mochi's offline Kitten TTS Mini 0.8 voice path."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "android/app/src/main/java/com/homehost/redmipad"
checks = []


def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))


def read(path: str) -> str:
    target = ROOT / path
    return target.read_text(encoding="utf-8") if target.is_file() else ""


controller = read("android/app/src/main/java/com/homehost/redmipad/MochiVoiceController.java")
cadence = read("android/app/src/main/java/com/homehost/redmipad/MochiVoiceCadence.java")
view = read("android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java")
activity = read("android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java")
generator = read("scripts/build-mochi-voice-bank.py")
test = read("android/app/src/test/java/com/homehost/redmipad/MochiVoiceCadenceTest.java")
gradle = read("android/app/build.gradle.kts")
workflow = read(".github/workflows/homehost-build.yml")

check("generator pins the previously selected Kitten TTS Mini 0.8 model",
      'MODEL_ID = "KittenML/kitten-tts-mini-0.8"' in generator)
check("generator pins Kiki at speed 1.0 and 24 kHz",
      'VOICE = "Kiki"' in generator and 'voice=VOICE, speed=1.0' in generator
      and 'SAMPLE_RATE = 24_000' in generator)
check("generator extracts the existing game, home and startup banks",
      "MochiCompanionBrain.java" in generator
      and '"COMMENTS"' in generator and '"PHRASES"' in generator)
check("generator renders to compressed Ogg/Opus rather than bundling model weights",
      '"libopus"' in generator and 'Kitten TTS Mini 0.8' in generator
      and 'Model weights are not copied.' in generator)
check("native player resolves clips by deterministic SHA-256 ID",
      "MessageDigest.getInstance(\"SHA-256\")" in controller
      and 'ASSET_PREFIX = "mochi_voice/"' in controller)
check("native playback is local-only and has no system TTS or microphone path",
      "MediaPlayer" in controller
      and "TextToSpeech" not in controller
      and "SpeechRecognizer" not in controller
      and "RECORD_AUDIO" not in controller
      and "HttpURLConnection" not in controller)
check("game comments use a two-in-five spoken cadence",
      "MochiVoiceCadence" in view and "playGameLine" in view
      and "SPOKEN_SLOTS = {true, false, true, false, false}" in cadence)
check("startup greetings and home thoughts can be heard as Kiki",
      "playWelcomeLine(this, phrase)" in activity
      and "MochiVoiceController.play(this, homeThought)" in activity
      and "TAP TO HEAR" in activity)
check("voice playback stops when the arcade activity pauses",
      "MochiVoiceController.stop()" in activity)
check("Ogg assets remain uncompressed for AssetManager.openFd",
      'noCompress += "ogg"' in gradle)
check("CI creates and verifies the fixed Kiki bank before APK assembly",
      "build-mochi-voice-bank.py --generate" in workflow
      and "build-mochi-voice-bank.py --verify-assets" in workflow)
check("unit tests enforce cadence ratio and consecutive-thought limits",
      test.count("@Test") >= 3 and "noMoreThanTwoOrdinaryThoughts" in test)

for name, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + name)
passed = sum(1 for _, ok in checks if ok)
print(f"\n{passed}/{len(checks)} Mochi Kiki voice-integration checks passed")
sys.exit(0 if passed == len(checks) else 1)
