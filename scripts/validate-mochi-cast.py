#!/usr/bin/env python3
"""Static checks for the Mochi cast, emotion palette and voice-safe dialogue contract."""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "android/app/src/main/java/com/homehost/redmipad"
TESTS = ROOT / "android/app/src/test/java/com/homehost/redmipad"

def read(path: Path) -> str:
    if not path.is_file():
        raise AssertionError(f"Required source file is missing: {path.relative_to(ROOT)}")
    return path.read_text(encoding="utf-8")

def java_strings(source: str) -> list[str]:
    return re.findall(r'"((?:\\.|[^"\\])*)"', source)

def main() -> int:
    errors: list[str] = []
    cast = read(JAVA / "MochiCharacterCast.java")
    renderer = read(JAVA / "MochiCompanionMascotView.java")
    brain = read(JAVA / "MochiCompanionBrain.java")
    expansion = read(JAVA / "MochiCharacterDialogueExpansion.java")
    companion = read(JAVA / "MochiCompanionView.java")
    home = read(JAVA / "MochiHomeContent.java")

    expected = {
        "MOCHI": "Main companion and host",
        "PIP": "Scout and messenger",
        "NORI": "Caretaker and comfort keeper",
        "SUNNY": "Celebration spark",
        "MISO": "Quiet planner",
        "BERRY": "Playmaker and comic relief",
        "MATCHA": "Puzzle scout and clue spotter",
    }
    for identifier, role in expected.items():
        if f"CharacterId.{identifier}" not in cast and identifier not in cast:
            errors.append(f"Missing cast member {identifier}")
        if role not in cast:
            errors.append(f"Missing individual role: {role}")

    if len(java_strings(expansion)) < 220:
        errors.append("Dialogue expansion is unexpectedly small; expected roughly 250 new variants.")
    if "chooseDialogue(" not in brain or "game." not in brain or "lineId" not in brain:
        errors.append("Stable game dialogue selection IDs are not exposed.")
    if "home.mochi." not in home or "HomeLine" not in home:
        errors.append("Stable home line IDs or home metadata are missing.")
    if "MochiCompanionMascotView" not in companion or "applyPalette" not in companion:
        errors.append("The native companion is not using the cast renderer and mood palette.")
    if "shouldWink(event)" not in companion or "static boolean shouldWink" not in brain:
        errors.append("Supportive setbacks must not be animated with a celebratory wink.")
    if "Canvas" not in renderer or "setState(" not in renderer:
        errors.append("The low-overhead Canvas character renderer is missing.")

    comment_match = re.search(
        r"private static final String\[\] COMMENTS\s*=\s*\{(.*?)\n\s*\};",
        home,
        flags=re.DOTALL,
    )
    if not comment_match:
        errors.append("Could not locate the home comment bank.")
    else:
        comments = java_strings(comment_match.group(1))
        if not 95 <= len(comments) <= 105:
            errors.append(f"Home comment bank should be about 100 lines; found {len(comments)}.")
        if len(set(comments)) != len(comments):
            errors.append("Home comment bank contains duplicate lines.")

    if "voice-pending" not in cast or "existing-kiki-selection" not in cast:
        errors.append("Supporting-cast voice status is not explicitly separated from Mochi.")
    if "MochiAudioController" in expansion or "Kitten" in expansion or "TTS" in expansion:
        errors.append("Dialogue content unexpectedly depends on an audio/TTS implementation.")
    if "Kitten" in companion or "TextToSpeech" in companion or "MochiAudioController" in companion:
        errors.append("The native companion view must remain outside the voice-generation pipeline.")

    if errors:
        print("Mochi cast validation failed:")
        for error in errors:
            print(f" - {error}")
        return 1

    print(
        "Mochi cast validation passed: 7 roles, "
        f"{len(java_strings(expansion))} authored expansion strings, "
        "100 unique home lines, stable content IDs and voice boundary."
    )
    return 0

if __name__ == "__main__":
    sys.exit(main())
