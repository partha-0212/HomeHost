#!/usr/bin/env python3
"""Static guardrails for the isolated Mochi cuteness and Kiki voice test flavour."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]

REQUIRED = {
    "android/app/src/main/java/com/homehost/redmipad/MochiVoicePlayer.java": [
        "MediaPlayer", "mochi_voice/kiki/", "CONTENT_TYPE_SPEECH",
    ],
    "android/app/src/main/java/com/homehost/redmipad/MochiVoiceScheduler.java": [
        "SPOKEN_TARGET_PERCENT = 40", "MIN_GAP_MS = 15_000L", "MASTER_MUTE",
    ],
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java": [
        "MochiVoiceScheduler.shouldSpeak", "MochiVoicePlayer.play", "CharacterId.MOCHI",
    ],
    "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java": [
        'new Category("companion"', "MOCHI_VOICE_ENABLED", "MOCHI_VOICE_VOLUME",
    ],
    "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java": [
        "BuildConfig.MOCHI_CUTENESS_LAB", "voice_audition",
    ],
    "android/app/build.gradle.kts": [
        'create("standard")', 'create("mochiLab")', "MOCHI_CUTENESS_LAB", 'noCompress += "ogg"',
    ],
    "android/app/src/mochiLab/AndroidManifest.xml": [
        'android.permission.INTERNET" tools:node="remove"',
        'android.permission.RECORD_AUDIO" tools:node="remove"',
        'android.permission.CAMERA" tools:node="remove"',
        'android:name=".HostService" tools:node="remove"',
    ],
    "scripts/generate-mochi-voice-bank.py": [
        "kitten-tts-mini-0.8", 'VOICE = "Kiki"', "libvorbis", "text_sha256",
    ],
    "docs/MOCHI-VOICE-AUDITION.md": [
        "0.8 Mini", "Kiki", "expr-voice-5-f", "no LLM",
    ],
}

def main() -> int:
    errors = []
    for relative, needles in REQUIRED.items():
        path = ROOT / relative
        if not path.is_file():
            errors.append(f"Missing required file: {relative}")
            continue
        content = path.read_text(encoding="utf-8")
        for needle in needles:
            if needle not in content:
                errors.append(f"{relative}: missing {needle!r}")

    companion = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java")
    if companion.is_file():
        source = companion.read_text(encoding="utf-8")
        for forbidden in ("TextToSpeech", "SpeechRecognizer", "android.speech.RecognizerIntent"):
            if forbidden in source:
                errors.append(f"Native game companion unexpectedly contains {forbidden}")

    if errors:
        print("Mochi voice validation failed:")
        for error in errors:
            print(" - " + error)
        return 1
    print("Mochi voice validation passed: isolated variants, local clip playback, Kiki generator, settings and privacy boundary.")
    return 0

if __name__ == "__main__":
    sys.exit(main())
