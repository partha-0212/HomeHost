#!/usr/bin/env python3
"""Static checks for the React Native Little World cast preview."""
from __future__ import annotations

import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(relative: str) -> str:
    path = ROOT / relative
    if not path.is_file():
        raise AssertionError(f"Missing required file: {relative}")
    return path.read_text(encoding="utf-8")

def main() -> int:
    errors: list[str] = []
    cast = read("src/little-world/characterCast.js")
    avatar = read("src/little-world/CharacterAvatar.js")
    app = read("src/little-world/App.js")
    pet_state = read("src/little-world/petState.js")
    pet_store = read("src/little-world/petStateStore.js")
    pet_test = "src/little-world/petState.contract.test.cjs"

    action_ids = re.findall(r"^\s*\{id: '([a-z]+)', label:", pet_state, flags=re.MULTILINE)
    expected_actions = {"feed", "rub", "tickle", "boop", "play", "rest"}
    if len(action_ids) != 6 or set(action_ids) != expected_actions:
        errors.append("Little World must expose exactly the six approved first-slice care actions.")
    for token in (
        "createPetState", "normalisePetState", "getPetMood", "applyPetAction",
        "hunger", "energy", "comfort", "playfulness", "interactions",
        "const LIMIT = 100", "Number.isFinite", "function clamp",
    ):
        if token not in pet_state:
            errors.append(f"Pet state model is missing {token!r}.")
    effect_ids = set(re.findall(r"^  ([a-z]+): \{", pet_state.split("const EFFECTS = {", 1)[-1].split("\n};", 1)[0], flags=re.MULTILINE))
    if effect_ids != expected_actions:
        errors.append("Every care action must have exactly one explicit, local state effect.")
    for token in (
        "petStates", "applyPetAction", "createPetState", "getPetMood",
        "advancePetStates", "loadPetStateSnapshot", "savePetStateSnapshot",
        "resetPetStateSnapshot", "AppState", "setInterval", "confirmPetReset",
        "NeedMeter", "ACTIONS.map", "performPetAction",
        'accessibilityRole="progressbar"', "accessibilityValue",
        "Loading your little world", "Saved on this device",
        "Temporary memory only", "Away-time catch-up is capped at eight hours",
        "storageDurable", "Updating temporary memory",
    ):
        if token not in app:
            errors.append(f"Little World pet-room UI is missing {token!r}.")
    for token in (
        "createPetStateStore", "createMemoryPetStateAdapter", "PET_STATE_SCHEMA_VERSION = 1",
        "loadPetStateSnapshot", "savePetStateSnapshot", "resetPetStateSnapshot",
        "legacyPetStates", "future-version", "protectCorruptSave",
        "PET_STATE_KEY", "PET_STATE_RECOVERY_KEY", "schemaVersion", "isPersistent", "durable",
    ):
        if token not in pet_store:
            errors.append(f"Little World pet-state storage is missing {token!r}.")
    for token in (
        "NativeModules", "HomeHostPetStorage", "createNativePetStateAdapter",
        "nativePetStateAdapter", "isPersistent: true",
    ):
        if token not in pet_store:
            errors.append(f"Little World native persistence integration is missing {token!r}.")
    for token in (
        "PET_PROGRESSION", "maxElapsedMs: 8 * HOUR_MS",
        "hungerPerHour: 1.5", "energyLossPerHour: 1",
        "playfulnessLossPerHour: 1.25", "comfort: state.comfort",
        "advancePetState", "advancePetStates",
    ):
        if token not in pet_state:
            errors.append(f"Little World pet progression is missing {token!r}.")
    if any(term in (pet_state + pet_store).lower() for term in (
        "speechrecognizer", "texttospeech", "llama", "whisper", "kitten",
        "https://", "fetch(",
    )):
        errors.append("Pet state and persistence must remain local and independent of voice/model/network runtimes.")
    if "State resets when this screen session ends" in app:
        errors.append("Little World still contains the obsolete ephemeral-state claim.")

    character_ids = re.findall(r"^\s*id:\s*'([a-z]+)',\s*$", cast, flags=re.MULTILINE)
    roles = re.findall(r"^\s*role:\s*'([^']+)',\s*$", cast, flags=re.MULTILINE)
    line_ids = re.findall(r"id:\s*'(littleworld\.[a-z]+\.\d{3})'", cast)
    line_moods = re.findall(r"mood:\s*'([A-Za-z]+)'", cast)
    accessory_pools = re.findall(r"accessories:\s*\[([^\]]+)\]", cast)

    if len(character_ids) != 7 or len(set(character_ids)) != 7:
        errors.append(f"Expected seven unique characters; found {len(character_ids)}.")
    if len(roles) != 7 or len(set(roles)) != 7:
        errors.append("Every character must have a distinct individual role.")
    if len(line_ids) < 28 or len(set(line_ids)) != len(line_ids):
        errors.append("Each character needs four unique, stable Little World line IDs.")
    if len(accessory_pools) != 7 or any(len(pool.split(",")) < 3 for pool in accessory_pools):
        errors.append("Each character needs at least three curated accessory choices.")

    mood_block = cast.split("export const MOOD_PALETTES = {", 1)[-1].split("\n};", 1)[0]
    palette_moods = set(re.findall(r"^\s{2}([A-Za-z]+):\s*\{", mood_block, flags=re.MULTILINE))
    missing_moods = sorted(set(line_moods) - palette_moods)
    if missing_moods:
        errors.append("Dialogue lines refer to missing mood palettes: " + ", ".join(missing_moods))
    if re.search(r"halo:\s*'#[0-9A-Fa-f]{8}'", cast):
        errors.append("Use CSS-order 6-digit hex for RN mood halos; avoid Android ARGB 8-digit values.")

    for token in ("CharacterAvatar", "chooseAccessory", "chooseNextLine", "getMoodPalette"):
        if token not in app:
            errors.append(f"Little World screen is missing {token} integration.")
    for token in ("cat", "chick", "hamster", "blob"):
        if token not in avatar:
            errors.append(f"Avatar renderer is missing the {token} silhouette.")
    if "TextToSpeech" in app or "react-native-tts" in app or "MochiAudioController" in app:
        errors.append("Little World cast preview must not implement or alter voice playback.")
    if "voice-pending" not in cast or "existing-kiki-selection" not in cast:
        errors.append("Voice identities must remain separated from this visual/text preview.")

    if not (ROOT / pet_test).is_file():
        errors.append(f"Missing executable pet-state contract tests: {pet_test}")
    elif not shutil.which("node"):
        errors.append("Node.js is required to execute Little World pet-state contract tests.")
    else:
        completed = subprocess.run(
            ["node", str(ROOT / pet_test)],
            cwd=ROOT,
            check=False,
            capture_output=True,
            text=True,
        )
        if completed.returncode != 0:
            detail = (completed.stdout + "\n" + completed.stderr).strip()
            errors.append("Little World pet-state contract tests failed: " + detail[-2500:])
        elif completed.stdout.strip():
            print(completed.stdout.strip())

    if errors:
        print("Little World cast validation failed:")
        for error in errors:
            print(f" - {error}")
        return 1

    print(
        "Little World cast validation passed: 7 roles, "
        f"{len(line_ids)} stable text lines, mood palettes and accessory pools."
    )
    return 0

if __name__ == "__main__":
    sys.exit(main())
