#!/usr/bin/env python3
"""Offline unit tests for validate-game-assets.py (standard library only)."""

from __future__ import annotations

import hashlib
import importlib.util
import io
import json
import tempfile
import unittest
import wave
import zipfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "validate-game-assets.py"
SPEC = importlib.util.spec_from_file_location("validate_game_assets", SCRIPT)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Cannot load validator from {SCRIPT}")
validator = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(validator)

GAME_SOURCE_EFFECTS = {
    "maze": ["maze_goal_reached", "maze_step"],
    "tetris": ["tetris_block_land", "tetris_level_up", "tetris_line_clear"],
    "snake": ["snake_food_pickup", "snake_growth", "snake_wall_bump"],
    "sudoku": ["sudoku_cell_select", "sudoku_entry_invalid", "sudoku_puzzle_solved"],
    "minesweeper": [
        "minesweeper_board_cleared", "minesweeper_flag_place",
        "minesweeper_mine_hit", "minesweeper_reveal",
    ],
}
RUNTIME_GROUPS = {
    "ui": [
        "ui_tap_soft", "ui_select_plip", "ui_toggle_on", "ui_toggle_off",
        "ui_confirm_chime", "ui_cancel_note", "ui_invalid_soft",
        "ui_panel_open", "ui_panel_close", "ui_swipe_whoosh",
        "ui_notification_bell", "ui_success_sparkle",
    ],
    "4096": [
        "game4096_tile_slide", "game4096_merge_small", "game4096_merge_large",
        "game4096_undo", "game4096_victory", "game4096_no_moves",
    ],
    "maze": ["maze_step", "maze_goal_reached"],
    "tetris": ["tetris_block_land", "tetris_line_clear", "tetris_level_up"],
    "snake": ["snake_food_pickup", "snake_growth", "snake_wall_bump"],
    "sudoku": ["sudoku_cell_select", "sudoku_entry_invalid", "sudoku_puzzle_solved"],
    "minesweeper": [
        "minesweeper_reveal", "minesweeper_flag_place",
        "minesweeper_mine_hit", "minesweeper_board_cleared",
    ],
}
MUSIC = {
    "4096": ("assets/audio/music/4096.ogg", "android/app/src/main/res/raw/music_4096.ogg", "ogg"),
    "maze": ("assets/audio/music/maze.ogg", "android/app/src/main/res/raw/music_maze.ogg", "ogg"),
    "tetris": ("assets/audio/music/tetris.mp3", "android/app/src/main/res/raw/music_tetris.mp3", "mp3"),
    "snake": ("assets/audio/music/snake.mp3", "android/app/src/main/res/raw/music_snake.mp3", "mp3"),
    "sudoku": ("assets/audio/music/sudoku.ogg", "android/app/src/main/res/raw/music_sudoku.ogg", "ogg"),
    "minesweeper": ("assets/audio/music/minesweeper.ogg", "android/app/src/main/res/raw/music_minesweeper.ogg", "ogg"),
}


def write_file(root: Path, relative: str, data: bytes) -> Path:
    path = root / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    return path


def write_json(root: Path, relative: str, value: dict) -> None:
    write_file(root, relative, (json.dumps(value, indent=2) + "\n").encode("utf-8"))


def make_wav() -> bytes:
    buffer = io.BytesIO()
    with wave.open(buffer, "wb") as audio:
        audio.setnchannels(1)
        audio.setsampwidth(2)
        audio.setframerate(24000)
        audio.writeframes(b"\x00\x00" * 48)
    return buffer.getvalue()


def make_ogg(name: str) -> bytes:
    # Sufficient to test container-signature and hash validation offline.
    return b"OggS" + bytes((0, 2)) + bytes(20) + name.encode("ascii")


def make_mp3() -> bytes:
    # MPEG-1 Layer III, 128 kbps, 44.1 kHz frame header.
    return bytes((0xFF, 0xFB, 0x90, 0x64)) + bytes(124)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def git_blob_sha(data: bytes) -> str:
    return hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()


class RepositoryFixture:
    """Construct a complete miniature valid repository tree with fake audio bytes."""

    def __init__(self, root: Path):
        self.root = root
        self._build_source_archive()
        self._build_reference_game_effects()
        self._build_runtime_effects()
        self._build_music()
        self._build_runtime_manifest()
        self._build_game_resource_manifest()

    def _build_source_archive(self) -> None:
        groups = dict(validator.EXPECTED_SOURCE_GROUPS)
        sounds = []
        members: dict[str, bytes] = {}
        game_ids = dict(GAME_SOURCE_EFFECTS)
        for category, count in groups.items():
            ids = list(game_ids.get(category.removeprefix("games/"), []))
            while len(ids) < count:
                ids.append(f"{category.replace('/', '_').replace('-', '_')}_{len(ids):02d}")
            for sound_id in ids:
                member = f"{category}/{sound_id}.wav"
                members[member] = make_wav()
                sounds.append({
                    "id": sound_id,
                    "category": category,
                    "path": f"assets/audio/SFX-Library-CC0.zip/{member}",
                    "format": "WAV PCM",
                    "sampleRateHz": 24000,
                    "bitDepth": 16,
                    "channels": 1,
                    "source": "Original Mochi Hub procedural CC0 sound.",
                })
        archive_path = self.root / validator.SFX_ARCHIVE_PATH
        archive_path.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(archive_path, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for member, data in members.items():
                archive.writestr(member, data)
        manifest = {
            "library": "Fixture procedural sounds",
            "version": "1.0.0",
            "status": "STAGING_ONLY_NOT_WIRED",
            "license": "CC0-1.0",
            "archive": "SFX-Library-CC0.zip",
            "archiveBytes": archive_path.stat().st_size,
            "sampleRateHz": 24000,
            "bitDepth": 16,
            "channels": 1,
            "soundCount": len(sounds),
            "groups": groups,
            "sounds": sounds,
        }
        write_json(self.root, validator.SOURCE_AUDIO_MANIFEST_PATH, manifest)
        self.archive_members = members

    def _build_reference_game_effects(self) -> None:
        effects = []
        for game, sound_ids in GAME_SOURCE_EFFECTS.items():
            for sound_id in sound_ids:
                relative = f"assets/audio/games/{game}/{sound_id}.wav"
                data = self.archive_members[f"games/{game}/{sound_id}.wav"]
                write_file(self.root, relative, data)
                effects.append({
                    "game": game,
                    "path": relative,
                    "bytes": len(data),
                    "sha256": sha256(data),
                    "id": sound_id,
                    "plannedRole": "Reference test cue",
                    "status": "REFERENCE_ONLY_NOT_RUNTIME",
                })
        write_json(self.root, validator.SOURCE_GAME_SFX_MANIFEST_PATH, {
            "schemaVersion": 1,
            "status": "REFERENCE_ONLY_NOT_RUNTIME",
            "source": "Original procedural CC0 WAVs, preserved for provenance.",
            "format": "WAV PCM, mono, 24000 Hz, 16-bit",
            "effects": effects,
        })
        self.reference_effects = effects

    def _build_runtime_effects(self) -> None:
        raw_files = {}
        effects = []
        for group, names in RUNTIME_GROUPS.items():
            for name in names:
                relative = f"android/app/src/main/res/raw/{name}.ogg"
                data = make_ogg(name)
                write_file(self.root, relative, data)
                source_path = f"sounds/plinkfx/{group}/{name}.ogg"
                effect = {
                    "resourceName": name,
                    "game": group,
                    "event": f"Fixture event for {name}",
                    "path": relative,
                    "sourcePath": source_path,
                    "bytes": len(data),
                    "gitBlobSha": git_blob_sha(data),
                    "sha256": sha256(data),
                    "durationSeconds": 0.1,
                    "sampleRate": 48000,
                    "channels": 1,
                    "codec": "vorbis",
                    "license": "CC0-1.0",
                }
                effects.append(effect)
                raw_files[name] = effect
        license_path = "assets/audio/licenses/plinkfx/LICENSE-SOUNDS.txt"
        write_file(
            self.root, license_path,
            b"These rendered sounds are dedicated under CC0 1.0 Universal.\n",
        )
        write_json(self.root, validator.RUNTIME_SFX_MANIFEST_PATH, {
            "schemaVersion": 1,
            "status": "INTEGRATED_RUNTIME",
            "source": {
                "name": "PlinkFX sound effects",
                "creator": "Maximilian Feix",
                "mirrorRepository": "https://example.invalid/mirror",
                "mirrorRevision": "a" * 40,
                "upstreamRepository": "https://example.invalid/upstream",
                "license": "CC0-1.0",
                "licenseFile": license_path,
                "licenseScope": "Rendered sound files only.",
            },
            "format": "Ogg Vorbis, mono, 48 kHz",
            "effects": effects,
        })
        self.runtime_effects = raw_files

    def _build_music(self) -> None:
        tracks = []
        for game, (source_path, runtime_path, extension) in MUSIC.items():
            data = make_mp3() if extension == "mp3" else make_ogg(f"music_{game}")
            write_file(self.root, source_path, data)
            write_file(self.root, runtime_path, data)
            tracks.append({
                "game": game,
                "status": "INTEGRATED_RUNTIME",
                "path": source_path,
                "format": "MP3 (MPEG Layer III)" if extension == "mp3" else "OGG Vorbis",
                "bytes": len(data),
                "sha256": sha256(data),
                "source": f"Fixture source for {game}",
                "sourceUrl": f"https://example.invalid/{game}",
                "track": f"Track {game}",
                "license": "CC0 1.0",
                "runtimePath": runtime_path,
                "runtimeBytes": len(data),
                "runtimeSha256": sha256(data),
            })
        write_json(self.root, validator.MUSIC_MANIFEST_PATH, {
            "schemaVersion": 1,
            "status": "SIX_GAME_TRACKS_INTEGRATED",
            "note": "Fixture manifest.",
            "tracks": tracks,
        })
        self.music = {track["game"]: track for track in tracks}

    def _build_runtime_manifest(self) -> None:
        shared_ui = []
        for name in RUNTIME_GROUPS["ui"]:
            effect = self.runtime_effects[name]
            shared_ui.append({
                "file": f"{name}.ogg",
                "path": effect["path"],
                "license": "CC0-1.0",
            })
        display_names = {
            "4096": "4096", "maze": "Maze", "tetris": "Tetris",
            "snake": "Snake", "sudoku": "Sudoku", "minesweeper": "Minesweeper",
        }
        games = []
        for game in validator.EXPECTED_GAMES:
            effects = []
            names = list(RUNTIME_GROUPS[game])
            if game == "maze":
                # The invalid-action cue is shared with the UI pool and Maze.
                names.append("ui_invalid_soft")
            for name in names:
                effect = self.runtime_effects[name]
                effects.append({"file": f"{name}.ogg", "path": effect["path"]})
            track = self.music[game]
            games.append({
                "game": display_names[game],
                "status": "INTEGRATED_GAMEPLAY",
                "music": {
                    "file": Path(track["runtimePath"]).name,
                    "track": track["track"],
                    "source": track["source"],
                    "license": "CC0 1.0",
                },
                "effects": effects,
            })
        startup_path = "android/app/src/main/res/raw/startup_mochi_puff.wav"
        write_file(self.root, startup_path, make_wav())
        write_json(self.root, validator.RUNTIME_MANIFEST_PATH, {
            "schemaVersion": 2,
            "status": "SIX_GAME_MODULES_INTEGRATED_AUDIO_CONNECTED",
            "runtime": {
                "uiEffects": "Bounded UI SoundPool.",
                "gameEffects": "Bounded gameplay SoundPool.",
                "music": "Route-specific looped game music.",
            },
            "sharedUi": shared_ui,
            "startup": [{
                "file": "startup_mochi_puff.wav",
                "path": startup_path,
                "license": "Original Mochi Hub CC0 1.0",
            }],
            "games": games,
            "runtimeSoundEffects": {
                "manifest": validator.RUNTIME_SFX_MANIFEST_PATH,
                "status": "INTEGRATED_RUNTIME",
            },
        })

    def _build_game_resource_manifest(self) -> None:
        games = []
        for game in ("maze", "tetris", "snake", "sudoku", "minesweeper"):
            icon = f"android/app/src/main/res/drawable/ic_game_{game}.xml"
            write_file(self.root, icon, b"<vector/>\n")
            reference_paths = [
                effect["path"] for effect in self.reference_effects
                if effect["game"] == game
            ]
            runtime_names = set(RUNTIME_GROUPS[game])
            if game == "maze":
                runtime_names.add("ui_invalid_soft")
            runtime_paths = [
                effect["path"] for name, effect in self.runtime_effects.items()
                if name in runtime_names
            ]
            track = self.music[game]
            games.append({
                "game": game,
                "implementationStatus": f"GOAL_{game.upper()}_NATIVE_MODULE_IMPLEMENTED",
                "audioPlaybackStatus": "INTEGRATED_RUNTIME",
                "icon": icon,
                "iconStatus": "ALREADY_IN_REPO",
                "gameEffects": reference_paths,
                "gameEffectsStatus": "REFERENCE_ONLY_NOT_RUNTIME",
                "gameEffectsDescription": "First-pass WAV reference assets.",
                "runtimeEffectsManifest": validator.RUNTIME_SFX_MANIFEST_PATH,
                "runtimeGameEffects": runtime_paths,
                "runtimeGameEffectsStatus": "INTEGRATED_RUNTIME",
                "backgroundMusic": track["path"],
                "backgroundMusicStatus": "INTEGRATED_RUNTIME",
                "backgroundMusicRuntime": track["runtimePath"],
                "backgroundMusicRuntimeStatus": "INTEGRATED_RUNTIME",
            })
        write_json(self.root, validator.GAME_RESOURCE_MANIFEST_PATH, {
            "schemaVersion": 1,
            "status": "SIX_NATIVE_GAME_MODULES_IMPLEMENTED_RUNTIME_AUDIO_CONNECTED",
            "games": games,
            "sharedRuntimeSfxManifest": validator.RUNTIME_SFX_MANIFEST_PATH,
            "sharedRuntimeAudioManifest": validator.RUNTIME_MANIFEST_PATH,
            "sourceSfxArchiveStatus": "SOURCE_STAGING_ONLY_NOT_RUNTIME",
        })


class ValidateGameAssetsTests(unittest.TestCase):
    def setUp(self) -> None:
        self.temp_dir = tempfile.TemporaryDirectory()
        self.root = Path(self.temp_dir.name)
        self.fixture = RepositoryFixture(self.root)

    def tearDown(self) -> None:
        self.temp_dir.cleanup()

    def load_json(self, relative: str) -> dict:
        return json.loads((self.root / relative).read_text(encoding="utf-8"))

    def save_json(self, relative: str, value: dict) -> None:
        write_json(self.root, relative, value)

    def assert_validation_fails(self, expected_message: str) -> None:
        with self.assertRaises(SystemExit) as raised:
            validator.validate_repository(self.root)
        self.assertIn(expected_message, str(raised.exception))

    def test_complete_repository_fixture_passes_offline(self) -> None:
        result = validator.validate_repository(self.root)
        self.assertEqual(result, {
            "source_wavs": 70,
            "reference_game_wavs": 15,
            "runtime_sfx": 33,
            "music_tracks": 6,
            "non_4096_game_icons": 5,
        })

    def test_source_archive_byte_count_must_match_manifest(self) -> None:
        manifest = self.load_json(validator.SOURCE_AUDIO_MANIFEST_PATH)
        manifest["archiveBytes"] += 1
        self.save_json(validator.SOURCE_AUDIO_MANIFEST_PATH, manifest)
        self.assert_validation_fails("source SFX archive byte count mismatch")

    def test_source_archive_must_not_contain_unlisted_wav_files(self) -> None:
        archive_path = self.root / validator.SFX_ARCHIVE_PATH
        with zipfile.ZipFile(archive_path, "a", compression=zipfile.ZIP_DEFLATED) as archive:
            archive.writestr("extra/unlisted.wav", make_wav())
        manifest = self.load_json(validator.SOURCE_AUDIO_MANIFEST_PATH)
        manifest["archiveBytes"] = archive_path.stat().st_size
        self.save_json(validator.SOURCE_AUDIO_MANIFEST_PATH, manifest)
        self.assert_validation_fails("source archive/manifest WAV inventory mismatch")

    def test_reference_game_wav_sha256_mismatch_is_rejected(self) -> None:
        effect = self.fixture.reference_effects[0]
        path = self.root / effect["path"]
        path.write_bytes(path.read_bytes() + b"tampered")
        self.assert_validation_fails("expected")

    def test_reference_game_effects_must_be_marked_reference_only(self) -> None:
        manifest = self.load_json(validator.SOURCE_GAME_SFX_MANIFEST_PATH)
        manifest["effects"][0]["status"] = "INTEGRATED_RUNTIME"
        self.save_json(validator.SOURCE_GAME_SFX_MANIFEST_PATH, manifest)
        self.assert_validation_fails("first-pass WAV must be marked reference-only")

    def test_runtime_sfx_git_blob_hash_is_verified(self) -> None:
        manifest = self.load_json(validator.RUNTIME_SFX_MANIFEST_PATH)
        manifest["effects"][0]["gitBlobSha"] = "0" * 40
        self.save_json(validator.RUNTIME_SFX_MANIFEST_PATH, manifest)
        self.assert_validation_fails("upstream Git blob checksum mismatch")

    def test_runtime_sfx_source_files_must_be_unique(self) -> None:
        manifest = self.load_json(validator.RUNTIME_SFX_MANIFEST_PATH)
        manifest["effects"][1]["sourcePath"] = manifest["effects"][0]["sourcePath"]
        self.save_json(validator.RUNTIME_SFX_MANIFEST_PATH, manifest)
        self.assert_validation_fails("duplicate values")

    def test_runtime_sfx_group_counts_are_exact(self) -> None:
        manifest = self.load_json(validator.RUNTIME_SFX_MANIFEST_PATH)
        manifest["effects"].pop()
        self.save_json(validator.RUNTIME_SFX_MANIFEST_PATH, manifest)
        self.assert_validation_fails("expected 33 curated runtime OGG effects")

    def test_integrated_music_source_and_runtime_copies_must_match(self) -> None:
        manifest = self.load_json(validator.MUSIC_MANIFEST_PATH)
        track = manifest["tracks"][0]
        runtime_path = self.root / track["runtimePath"]
        changed = runtime_path.read_bytes() + b"altered"
        runtime_path.write_bytes(changed)
        track["runtimeBytes"] = len(changed)
        track["runtimeSha256"] = sha256(changed)
        self.save_json(validator.MUSIC_MANIFEST_PATH, manifest)
        self.assert_validation_fails("runtime soundtrack differs from its recorded source file")

    def test_missing_game_soundtrack_is_rejected(self) -> None:
        manifest = self.load_json(validator.MUSIC_MANIFEST_PATH)
        manifest["tracks"].pop()
        self.save_json(validator.MUSIC_MANIFEST_PATH, manifest)
        self.assert_validation_fails("expected six game soundtracks")

    def test_game_resource_manifest_cannot_mark_reference_wavs_as_runtime(self) -> None:
        manifest = self.load_json(validator.GAME_RESOURCE_MANIFEST_PATH)
        manifest["games"][0]["gameEffectsStatus"] = "INTEGRATED_RUNTIME"
        self.save_json(validator.GAME_RESOURCE_MANIFEST_PATH, manifest)
        self.assert_validation_fails("procedural WAV references must not be marked runtime")

    def test_game_resource_runtime_music_mapping_must_match_music_manifest(self) -> None:
        manifest = self.load_json(validator.GAME_RESOURCE_MANIFEST_PATH)
        manifest["games"][0]["backgroundMusicRuntime"] = "android/app/src/main/res/raw/wrong.ogg"
        self.save_json(validator.GAME_RESOURCE_MANIFEST_PATH, manifest)
        self.assert_validation_fails("resource and music runtime paths disagree")

    def test_unsafe_manifest_path_traversal_is_rejected(self) -> None:
        manifest = self.load_json(validator.GAME_RESOURCE_MANIFEST_PATH)
        manifest["games"][0]["icon"] = "../outside.xml"
        self.save_json(validator.GAME_RESOURCE_MANIFEST_PATH, manifest)
        self.assert_validation_fails("unsafe repository-relative path")

    def test_runtime_manifest_shared_ui_inventory_must_match_curated_manifest(self) -> None:
        manifest = self.load_json(validator.RUNTIME_MANIFEST_PATH)
        manifest["sharedUi"][0]["file"] = manifest["sharedUi"][1]["file"]
        self.save_json(validator.RUNTIME_MANIFEST_PATH, manifest)
        self.assert_validation_fails("runtime shared UI path disagrees with curated SFX manifest")

    def test_invalid_music_signature_is_rejected(self) -> None:
        manifest = self.load_json(validator.MUSIC_MANIFEST_PATH)
        track = manifest["tracks"][0]
        source_path = self.root / track["path"]
        invalid = b"not an Ogg container" + bytes(40)
        source_path.write_bytes(invalid)
        runtime_path = self.root / track["runtimePath"]
        runtime_path.write_bytes(invalid)
        track["bytes"] = len(invalid)
        track["sha256"] = sha256(invalid)
        track["runtimeBytes"] = len(invalid)
        track["runtimeSha256"] = sha256(invalid)
        self.save_json(validator.MUSIC_MANIFEST_PATH, manifest)
        self.assert_validation_fails("invalid Ogg page signature")

    def test_malformed_manifest_json_fails_with_clear_error(self) -> None:
        write_file(self.root, validator.MUSIC_MANIFEST_PATH, b"{not-json")
        self.assert_validation_fails("cannot read")


if __name__ == "__main__":
    unittest.main()
