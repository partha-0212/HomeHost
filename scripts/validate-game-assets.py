#!/usr/bin/env python3
"""Validate staged source audio, curated game SFX and integrated game music.

This validator is intentionally offline and checks the checked-in bytes against
their manifests. It does not claim that audio has been auditioned on hardware.
"""

from __future__ import annotations

import hashlib
import io
import json
import re
import sys
import wave
import zipfile
from collections import Counter
from pathlib import Path, PurePosixPath
from typing import Any

ROOT = Path(__file__).resolve().parents[1]

EXPECTED_GAMES = {"4096", "maze", "tetris", "snake", "sudoku", "minesweeper"}
EXPECTED_REFERENCE_GAME_COUNTS = {
    "maze": 2,
    "tetris": 3,
    "snake": 3,
    "sudoku": 3,
    "minesweeper": 4,
}
EXPECTED_RUNTIME_GROUPS = {
    "ui": 12,
    "4096": 6,
    "maze": 2,
    "tetris": 3,
    "snake": 3,
    "sudoku": 3,
    "minesweeper": 4,
}
EXPECTED_SOURCE_GROUPS = {
    "soft-arcade": 12,
    "cute-mode": 12,
    "jarvis": 11,
    "loading": 3,
    "games/4096": 6,
    "games/maze": 2,
    "games/tetris": 3,
    "games/snake": 3,
    "games/sudoku": 3,
    "games/minesweeper": 4,
    "nerds-only": 11,
}
EXPECTED_GAME_RESOURCE_NAMES = {
    "4096": {
        "game4096_tile_slide", "game4096_merge_small", "game4096_merge_large",
        "game4096_undo", "game4096_victory", "game4096_no_moves",
    },
    "maze": {"maze_step", "maze_goal_reached"},
    "tetris": {"tetris_block_land", "tetris_line_clear", "tetris_level_up"},
    "snake": {"snake_food_pickup", "snake_growth", "snake_wall_bump"},
    "sudoku": {"sudoku_cell_select", "sudoku_entry_invalid", "sudoku_puzzle_solved"},
    "minesweeper": {
        "minesweeper_reveal", "minesweeper_flag_place",
        "minesweeper_mine_hit", "minesweeper_board_cleared",
    },
}
RUNTIME_MANIFEST_PATH = "assets/audio/runtime-manifest.json"
RUNTIME_SFX_MANIFEST_PATH = "assets/audio/runtime-sfx/manifest.json"
MUSIC_MANIFEST_PATH = "assets/audio/music/manifest.json"
SOURCE_AUDIO_MANIFEST_PATH = "assets/audio/manifest.json"
SOURCE_GAME_SFX_MANIFEST_PATH = "assets/audio/games/manifest.json"
GAME_RESOURCE_MANIFEST_PATH = "assets/games/resource-manifest.json"
SFX_ARCHIVE_PATH = "assets/audio/SFX-Library-CC0.zip"


def fail(message: str) -> None:
    raise SystemExit(f"GAME RESOURCE CHECK FAILED: {message}")


def _repo_file(root: Path, relative: str, label: str) -> Path:
    """Return a regular file below root; reject absolute paths and traversal."""
    if not isinstance(relative, str) or not relative.strip():
        fail(f"{label}: missing repository-relative path")
    if "\\" in relative:
        fail(f"{label}: backslashes are not allowed in repository paths: {relative!r}")
    posix = PurePosixPath(relative)
    if posix.is_absolute() or any(part in {"", ".", ".."} for part in posix.parts):
        fail(f"{label}: unsafe repository-relative path: {relative!r}")
    root_resolved = root.resolve()
    candidate = root.joinpath(*posix.parts)
    try:
        candidate.resolve().relative_to(root_resolved)
    except (OSError, ValueError):
        fail(f"{label}: path escapes repository root: {relative!r}")
    if not candidate.is_file():
        fail(f"{label}: missing file: {relative}")
    return candidate


def _required_string(value: Any, label: str) -> str:
    if not isinstance(value, str) or not value.strip():
        fail(f"{label}: expected a non-empty string")
    return value


def _required_int(value: Any, label: str, *, minimum: int = 1) -> int:
    if isinstance(value, bool) or not isinstance(value, int) or value < minimum:
        fail(f"{label}: expected an integer >= {minimum}")
    return value


def _required_sha(value: Any, label: str, *, length: int = 64) -> str:
    if not isinstance(value, str) or re.fullmatch(rf"[0-9a-f]{{{length}}}", value) is None:
        fail(f"{label}: expected a lowercase {length}-character hexadecimal digest")
    return value


def _mapping(value: Any, label: str) -> dict[str, Any]:
    if not isinstance(value, dict):
        fail(f"{label}: expected a JSON object")
    return value


def _list(value: Any, label: str) -> list[Any]:
    if not isinstance(value, list):
        fail(f"{label}: expected a JSON array")
    return value


def read_json(root: Path, relative: str) -> dict[str, Any]:
    path = _repo_file(root, relative, "manifest")
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        fail(f"cannot read {relative}: {exc}")
    return _mapping(data, relative)


def verify_hash(root: Path, relative: str, expected_bytes: Any, expected_sha: Any) -> bytes:
    label = relative or "resource"
    path = _repo_file(root, relative, "resource")
    byte_count = _required_int(expected_bytes, f"{label}: bytes")
    digest = _required_sha(expected_sha, f"{label}: sha256")
    try:
        data = path.read_bytes()
    except OSError as exc:
        fail(f"cannot read {relative}: {exc}")
    if len(data) != byte_count:
        fail(f"{relative}: expected {byte_count} bytes, got {len(data)}")
    actual_sha = hashlib.sha256(data).hexdigest()
    if actual_sha != digest:
        fail(f"{relative}: SHA-256 mismatch ({actual_sha})")
    return data


def verify_git_blob(
    root: Path, relative: str, expected_bytes: Any, expected_git_sha: Any
) -> bytes:
    """Verify an imported runtime file against its upstream Git blob identity."""
    path = _repo_file(root, relative, "runtime SFX")
    byte_count = _required_int(expected_bytes, f"{relative}: bytes")
    git_sha = _required_sha(expected_git_sha, f"{relative}: gitBlobSha", length=40)
    try:
        data = path.read_bytes()
    except OSError as exc:
        fail(f"cannot read runtime SFX {relative}: {exc}")
    if len(data) != byte_count:
        fail(f"{relative}: expected {byte_count} bytes, got {len(data)}")
    header = b"blob " + str(len(data)).encode("ascii") + bytes((0,))
    actual_git_sha = hashlib.sha1(header + data).hexdigest()
    if actual_git_sha != git_sha:
        fail(f"{relative}: upstream Git blob checksum mismatch ({actual_git_sha})")
    if len(data) < 27 or data[:4] != b"OggS" or data[4] != 0:
        fail(f"{relative}: invalid OGG page signature")
    return data


def verify_wave(
    relative: str,
    data: bytes,
    *,
    sample_rate: int | None = None,
    channels: int | None = None,
    bit_depth: int | None = None,
) -> None:
    if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        fail(f"{relative}: not a complete RIFF/WAVE file")
    try:
        with wave.open(io.BytesIO(data), "rb") as wav:
            observed = {
                "channels": wav.getnchannels(),
                "sample_rate": wav.getframerate(),
                "bit_depth": wav.getsampwidth() * 8,
                "compression": wav.getcomptype(),
                "frames": wav.getnframes(),
            }
            if observed["compression"] != "NONE" or observed["frames"] <= 0:
                fail(f"{relative}: expected non-empty uncompressed PCM WAV")
            expected = {
                "channels": channels,
                "sample_rate": sample_rate,
                "bit_depth": bit_depth,
            }
            for key, wanted in expected.items():
                if wanted is not None and observed[key] != wanted:
                    fail(
                        f"{relative}: expected {key}={wanted}, "
                        f"got {observed[key]}"
                    )
    except (wave.Error, EOFError, OSError) as exc:
        fail(f"{relative}: invalid WAV structure: {exc}")


def _verify_ogg(relative: str, data: bytes) -> None:
    if len(data) < 27 or data[:4] != b"OggS" or data[4] != 0:
        fail(f"{relative}: invalid Ogg page signature")


def _verify_mp3(relative: str, data: bytes) -> None:
    offset = 0
    if data.startswith(b"ID3"):
        if len(data) < 10 or any(byte & 0x80 for byte in data[6:10]):
            fail(f"{relative}: invalid ID3 header")
        tag_size = (
            (data[6] << 21) | (data[7] << 14) | (data[8] << 7) | data[9]
        )
        offset = 10 + tag_size + (10 if data[5] & 0x10 else 0)
    if offset + 4 > len(data):
        fail(f"{relative}: truncated MP3 payload")
    first, second, third = data[offset], data[offset + 1], data[offset + 2]
    valid_sync = first == 0xFF and (second & 0xE0) == 0xE0
    mpeg_version = (second >> 3) & 0x03
    layer = (second >> 1) & 0x03
    bitrate_index = (third >> 4) & 0x0F
    sample_rate_index = (third >> 2) & 0x03
    if (
        not valid_sync or mpeg_version == 0x01 or layer == 0
        or bitrate_index in {0, 0x0F} or sample_rate_index == 0x03
    ):
        fail(f"{relative}: invalid MPEG audio frame header")


def verify_audio_signature(relative: str, data: bytes) -> None:
    suffix = PurePosixPath(relative).suffix.lower()
    if suffix == ".ogg":
        _verify_ogg(relative, data)
    elif suffix == ".mp3":
        _verify_mp3(relative, data)
    elif suffix == ".wav":
        verify_wave(relative, data)
    elif suffix == ".flac":
        if len(data) < 42 or not data.startswith(b"fLaC"):
            fail(f"{relative}: invalid FLAC signature")
    else:
        fail(f"{relative}: unsupported audio file extension {suffix!r}")


def _check_unique(values: list[str], label: str) -> None:
    duplicates = sorted(value for value, count in Counter(values).items() if count > 1)
    if duplicates:
        fail(f"{label}: duplicate values: {duplicates[:5]}")


def validate_source_archive(
    root: Path, manifest: dict[str, Any]
) -> tuple[dict[str, bytes], dict[str, int]]:
    if manifest.get("status") != "STAGING_ONLY_NOT_WIRED":
        fail("original procedural SFX archive must remain marked STAGING_ONLY_NOT_WIRED")
    if manifest.get("license") != "CC0-1.0":
        fail("original procedural SFX archive must retain its CC0-1.0 licence")
    if manifest.get("archive") != "SFX-Library-CC0.zip":
        fail("unexpected original SFX archive name")
    archive_path = _repo_file(root, SFX_ARCHIVE_PATH, "source SFX archive")
    expected_archive_bytes = _required_int(
        manifest.get("archiveBytes"), "source SFX archive bytes"
    )
    if archive_path.stat().st_size != expected_archive_bytes:
        fail(
            "source SFX archive byte count mismatch: "
            f"expected {expected_archive_bytes}, got {archive_path.stat().st_size}"
        )
    if manifest.get("sampleRateHz") != 24000 or manifest.get("bitDepth") != 16:
        fail("source SFX archive format must be 24 kHz / 16-bit PCM")
    if manifest.get("channels") != 1:
        fail("source SFX archive format must be mono")

    sounds = _list(manifest.get("sounds"), "source SFX manifest sounds")
    if len(sounds) != _required_int(manifest.get("soundCount"), "source SFX soundCount"):
        fail("source SFX soundCount does not match its sounds array")
    if len(sounds) != sum(EXPECTED_SOURCE_GROUPS.values()):
        fail(f"expected {sum(EXPECTED_SOURCE_GROUPS.values())} source WAV entries")

    declared_groups = _mapping(manifest.get("groups"), "source SFX manifest groups")
    if declared_groups != EXPECTED_SOURCE_GROUPS:
        fail(f"source SFX groups mismatch: expected {EXPECTED_SOURCE_GROUPS}")

    seen_ids: list[str] = []
    seen_members: list[str] = []
    observed_groups: Counter[str] = Counter()
    source_bytes: dict[str, bytes] = {}
    try:
        with zipfile.ZipFile(archive_path) as archive:
            members = [info.filename for info in archive.infolist()]
            wav_members = [name for name in members if name.lower().endswith(".wav")]
            _check_unique(wav_members, "source archive WAV members")
            if archive.testzip() is not None:
                fail("source SFX archive contains a damaged member")
            for raw_sound in sounds:
                sound = _mapping(raw_sound, "source SFX sound entry")
                sound_id = _required_string(sound.get("id"), "source SFX id")
                category = _required_string(sound.get("category"), f"{sound_id}: category")
                path = _required_string(sound.get("path"), f"{sound_id}: path")
                prefix = "assets/audio/SFX-Library-CC0.zip/"
                if not path.startswith(prefix):
                    fail(f"{sound_id}: source path must be inside the original SFX archive")
                member = path[len(prefix):]
                member_path = PurePosixPath(member)
                if member_path.is_absolute() or any(p in {"", ".", ".."} for p in member_path.parts):
                    fail(f"{sound_id}: unsafe source archive member {member!r}")
                if member_path.suffix.lower() != ".wav":
                    fail(f"{sound_id}: source archive entry is not WAV")
                if category not in EXPECTED_SOURCE_GROUPS:
                    fail(f"{sound_id}: unknown source SFX category {category!r}")
                if member not in members:
                    fail(f"{sound_id}: source WAV missing from archive: {member}")
                if sound.get("format") != "WAV PCM":
                    fail(f"{sound_id}: expected WAV PCM format")
                if sound.get("sampleRateHz") != 24000 or sound.get("bitDepth") != 16:
                    fail(f"{sound_id}: expected 24 kHz / 16-bit source format")
                if sound.get("channels") != 1:
                    fail(f"{sound_id}: expected mono source format")
                data = archive.read(member)
                verify_wave(member, data, sample_rate=24000, channels=1, bit_depth=16)
                seen_ids.append(sound_id)
                seen_members.append(member)
                observed_groups[category] += 1
                source_bytes[member] = data
            _check_unique(seen_ids, "source SFX ids")
            _check_unique(seen_members, "source SFX paths")
            if set(seen_members) != set(wav_members):
                missing = sorted(set(wav_members) - set(seen_members))
                undeclared = sorted(set(seen_members) - set(wav_members))
                fail(
                    "source archive/manifest WAV inventory mismatch: "
                    f"unlisted={missing[:5]}, not-in-archive={undeclared[:5]}"
                )
            if dict(observed_groups) != EXPECTED_SOURCE_GROUPS:
                fail(f"source SFX category counts mismatch: {dict(observed_groups)}")
    except (OSError, zipfile.BadZipFile, RuntimeError, KeyError) as exc:
        fail(f"cannot validate source SFX archive: {exc}")
    return source_bytes, dict(observed_groups)


def validate_reference_game_sfx(
    root: Path,
    manifest: dict[str, Any],
    archive_members: dict[str, bytes],
) -> dict[str, dict[str, str]]:
    if manifest.get("status") != "REFERENCE_ONLY_NOT_RUNTIME":
        fail("first-pass game WAV manifest must be marked REFERENCE_ONLY_NOT_RUNTIME")
    effects = _list(manifest.get("effects"), "first-pass game SFX effects")
    expected_total = sum(EXPECTED_REFERENCE_GAME_COUNTS.values())
    if len(effects) != expected_total:
        fail(f"expected {expected_total} first-pass reference game WAVs, found {len(effects)}")

    by_game: dict[str, list[dict[str, Any]]] = {}
    seen_ids: list[str] = []
    seen_paths: list[str] = []
    for raw_effect in effects:
        effect = _mapping(raw_effect, "first-pass game SFX entry")
        game = _required_string(effect.get("game"), "first-pass game SFX game")
        if game not in EXPECTED_REFERENCE_GAME_COUNTS:
            fail(f"unexpected first-pass game SFX group: {game}")
        if effect.get("status") != "REFERENCE_ONLY_NOT_RUNTIME":
            fail(f"{game}: first-pass WAV must be marked reference-only")
        effect_id = _required_string(effect.get("id"), f"{game}: effect id")
        relative = _required_string(effect.get("path"), f"{effect_id}: path")
        expected_path = f"assets/audio/games/{game}/{effect_id}.wav"
        if relative != expected_path:
            fail(f"{effect_id}: expected reference path {expected_path}, got {relative}")
        data = verify_hash(root, relative, effect.get("bytes"), effect.get("sha256"))
        verify_wave(relative, data, sample_rate=24000, channels=1, bit_depth=16)
        archive_member = f"games/{game}/{effect_id}.wav"
        archive_data = archive_members.get(archive_member)
        if archive_data is None:
            fail(f"{relative}: corresponding source WAV missing from master archive")
        if archive_data != data:
            fail(f"{relative}: extracted file differs from the CC0 source archive")
        by_game.setdefault(game, []).append(effect)
        seen_ids.append(effect_id)
        seen_paths.append(relative)

    _check_unique(seen_ids, "first-pass game SFX ids")
    _check_unique(seen_paths, "first-pass game SFX paths")
    observed = {game: len(entries) for game, entries in by_game.items()}
    if observed != EXPECTED_REFERENCE_GAME_COUNTS:
        fail(
            "first-pass game SFX coverage mismatch: "
            f"expected {EXPECTED_REFERENCE_GAME_COUNTS}, got {observed}"
        )
    return {
        entry["path"]: {"game": entry["game"], "id": entry["id"]}
        for entry in effects
    }


def validate_runtime_sfx(
    root: Path, manifest: dict[str, Any]
) -> dict[str, dict[str, Any]]:
    if manifest.get("status") != "INTEGRATED_RUNTIME":
        fail("curated PlinkFX SFX manifest must be marked INTEGRATED_RUNTIME")
    source = _mapping(manifest.get("source"), "runtime SFX source metadata")
    if source.get("license") != "CC0-1.0":
        fail("PlinkFX source metadata must state CC0-1.0")
    license_path = _required_string(source.get("licenseFile"), "PlinkFX licence file")
    license_data = _repo_file(root, license_path, "PlinkFX licence").read_text(
        encoding="utf-8"
    )
    if "CC0 1.0 Universal" not in license_data:
        fail("PlinkFX licence file does not contain the CC0 1.0 Universal text")
    if not _required_string(source.get("upstreamRepository"), "PlinkFX upstream repository").startswith("https://"):
        fail("PlinkFX upstream repository must be HTTPS")
    if not _required_string(source.get("mirrorRepository"), "PlinkFX mirror repository").startswith("https://"):
        fail("PlinkFX mirror repository must be HTTPS")
    _required_string(source.get("mirrorRevision"), "PlinkFX mirror revision")
    if manifest.get("format") != "Ogg Vorbis, mono, 48 kHz":
        fail("PlinkFX runtime SFX format metadata is inconsistent")

    effects = _list(manifest.get("effects"), "runtime SFX effects")
    if len(effects) != sum(EXPECTED_RUNTIME_GROUPS.values()):
        fail(f"expected 33 curated runtime OGG effects, found {len(effects)}")

    observed_groups: Counter[str] = Counter()
    seen_resources: list[str] = []
    seen_paths: list[str] = []
    seen_sources: list[str] = []
    by_resource: dict[str, dict[str, Any]] = {}
    for raw_effect in effects:
        effect = _mapping(raw_effect, "runtime SFX entry")
        resource_name = _required_string(effect.get("resourceName"), "runtime SFX resourceName")
        if re.fullmatch(r"[a-z0-9_]+", resource_name) is None:
            fail(f"invalid runtime SFX resource name: {resource_name!r}")
        game = _required_string(effect.get("game"), f"{resource_name}: game")
        if game not in EXPECTED_RUNTIME_GROUPS:
            fail(f"{resource_name}: unexpected runtime SFX group {game!r}")
        relative = _required_string(effect.get("path"), f"{resource_name}: path")
        expected_path = f"android/app/src/main/res/raw/{resource_name}.ogg"
        if relative != expected_path:
            fail(f"{resource_name}: expected runtime path {expected_path}, got {relative}")
        source_path = _required_string(effect.get("sourcePath"), f"{resource_name}: sourcePath")
        source_posix = PurePosixPath(source_path)
        if (
            not source_path.startswith("sounds/plinkfx/")
            or source_posix.is_absolute()
            or any(part in {"", ".", ".."} for part in source_posix.parts)
        ):
            fail(f"{resource_name}: unsafe or unexpected PlinkFX source path {source_path!r}")
        if effect.get("license") != "CC0-1.0":
            fail(f"{resource_name}: expected CC0-1.0 licence")
        if effect.get("codec") != "vorbis":
            fail(f"{resource_name}: expected Vorbis codec metadata")
        if effect.get("sampleRate") != 48000 or effect.get("channels") != 1:
            fail(f"{resource_name}: expected mono 48 kHz source audio")
        duration = effect.get("durationSeconds")
        if isinstance(duration, bool) or not isinstance(duration, (int, float)) or duration <= 0:
            fail(f"{resource_name}: expected a positive durationSeconds")
        data = verify_git_blob(
            root, relative, effect.get("bytes"), effect.get("gitBlobSha")
        )
        expected_sha = _required_sha(effect.get("sha256"), f"{resource_name}: sha256")
        actual_sha = hashlib.sha256(data).hexdigest()
        if actual_sha != expected_sha:
            fail(f"{relative}: SHA-256 mismatch ({actual_sha})")
        observed_groups[game] += 1
        seen_resources.append(resource_name)
        seen_paths.append(relative)
        seen_sources.append(source_path)
        by_resource[resource_name] = effect

    _check_unique(seen_resources, "runtime SFX resource names")
    _check_unique(seen_paths, "runtime SFX paths")
    _check_unique(seen_sources, "runtime SFX PlinkFX source paths")
    if dict(observed_groups) != EXPECTED_RUNTIME_GROUPS:
        fail(
            "runtime SFX group coverage mismatch: "
            f"expected {EXPECTED_RUNTIME_GROUPS}, got {dict(observed_groups)}"
        )
    if set(by_resource) != set().union(*EXPECTED_GAME_RESOURCE_NAMES.values(), {
        "ui_tap_soft", "ui_select_plip", "ui_toggle_on", "ui_toggle_off",
        "ui_confirm_chime", "ui_cancel_note", "ui_invalid_soft",
        "ui_panel_open", "ui_panel_close", "ui_swipe_whoosh",
        "ui_notification_bell", "ui_success_sparkle",
    }):
        fail("runtime SFX resource inventory does not match the expected 33 named assets")
    return by_resource


def validate_music(
    root: Path, manifest: dict[str, Any]
) -> dict[str, dict[str, Any]]:
    if manifest.get("status") != "SIX_GAME_TRACKS_INTEGRATED":
        fail("music manifest must be marked SIX_GAME_TRACKS_INTEGRATED")
    tracks = _list(manifest.get("tracks"), "music tracks")
    if len(tracks) != len(EXPECTED_GAMES):
        fail(f"expected six game soundtracks, found {len(tracks)}")

    by_game: dict[str, dict[str, Any]] = {}
    source_paths: list[str] = []
    runtime_paths: list[str] = []
    for raw_track in tracks:
        track = _mapping(raw_track, "game music track")
        game = _required_string(track.get("game"), "music game")
        if game not in EXPECTED_GAMES:
            fail(f"unexpected soundtrack game: {game}")
        if game in by_game:
            fail(f"duplicate soundtrack game: {game}")
        if track.get("status") != "INTEGRATED_RUNTIME":
            fail(f"{game}: soundtrack is not marked INTEGRATED_RUNTIME")
        _required_string(track.get("source"), f"{game}: source")
        source_url = _required_string(track.get("sourceUrl"), f"{game}: sourceUrl")
        if not source_url.startswith("https://"):
            fail(f"{game}: sourceUrl must use HTTPS")
        license_name = track.get("license", track.get("licence"))
        if license_name != "CC0 1.0":
            fail(f"{game}: expected CC0 1.0 soundtrack licence")
        source_path = _required_string(track.get("path"), f"{game}: path")
        runtime_path = _required_string(track.get("runtimePath"), f"{game}: runtimePath")
        source_data = verify_hash(
            root, source_path, track.get("bytes"), track.get("sha256")
        )
        runtime_data = verify_hash(
            root, runtime_path,
            track.get("runtimeBytes", track.get("bytes")),
            track.get("runtimeSha256", track.get("sha256")),
        )
        if source_data != runtime_data:
            fail(f"{game}: runtime soundtrack differs from its recorded source file")
        verify_audio_signature(source_path, source_data)
        verify_audio_signature(runtime_path, runtime_data)
        if PurePosixPath(source_path).suffix.lower() != PurePosixPath(runtime_path).suffix.lower():
            fail(f"{game}: source/runtime soundtrack extensions differ")
        by_game[game] = track
        source_paths.append(source_path)
        runtime_paths.append(runtime_path)

    _check_unique(source_paths, "game soundtrack source paths")
    _check_unique(runtime_paths, "game soundtrack runtime paths")
    if set(by_game) != EXPECTED_GAMES:
        fail(f"six-game soundtrack coverage mismatch: {sorted(by_game)}")
    return by_game


def validate_runtime_manifest(
    root: Path,
    manifest: dict[str, Any],
    runtime_sfx: dict[str, dict[str, Any]],
    music: dict[str, dict[str, Any]],
) -> None:
    if manifest.get("status") != "SIX_GAME_MODULES_INTEGRATED_AUDIO_CONNECTED":
        fail("runtime audio manifest does not report all six game modules integrated")
    ui_entries = _list(manifest.get("sharedUi"), "runtime audio sharedUi")
    startup_entries = _list(manifest.get("startup"), "runtime audio startup")
    game_entries = _list(manifest.get("games"), "runtime audio games")
    runtime_names: list[str] = []
    for raw_entry in ui_entries:
        entry = _mapping(raw_entry, "runtime shared UI entry")
        file_name = _required_string(entry.get("file"), "runtime shared UI file")
        if not file_name.endswith(".ogg"):
            fail(f"runtime shared UI resource is not OGG: {file_name}")
        resource_name = PurePosixPath(file_name).stem
        path = _required_string(entry.get("path"), f"{resource_name}: runtime shared UI path")
        if resource_name not in runtime_sfx or path != runtime_sfx[resource_name]["path"]:
            fail(f"{resource_name}: runtime shared UI path disagrees with curated SFX manifest")
        runtime_names.append(resource_name)

    for raw_game in game_entries:
        game_entry = _mapping(raw_game, "runtime audio game entry")
        game = _required_string(game_entry.get("game"), "runtime audio game")
        normalized = game.lower()
        if normalized not in EXPECTED_GAMES:
            fail(f"unexpected game in runtime audio manifest: {game}")
        if game_entry.get("status") != "INTEGRATED_GAMEPLAY":
            fail(f"{game}: runtime audio manifest game status is not integrated")
        effects = _list(game_entry.get("effects"), f"{game}: runtime effects")
        runtime_names_for_game = []
        for raw_effect in effects:
            effect = _mapping(raw_effect, f"{game}: runtime effect")
            file_name = _required_string(effect.get("file"), f"{game}: runtime effect file")
            if not file_name.endswith(".ogg"):
                fail(f"{game}: runtime effect is not OGG: {file_name}")
            resource_name = PurePosixPath(file_name).stem
            path = _required_string(effect.get("path"), f"{game}: {resource_name} path")
            if resource_name not in runtime_sfx or path != runtime_sfx[resource_name]["path"]:
                fail(f"{game}: {resource_name} runtime path disagrees with curated SFX manifest")
            runtime_names.append(resource_name)
            runtime_names_for_game.append(resource_name)
        expected = set(EXPECTED_GAME_RESOURCE_NAMES[normalized])
        if normalized == "maze":
            # Maze intentionally reuses the shared UI invalid cue for blocked arrows.
            expected.add("ui_invalid_soft")
        if set(runtime_names_for_game) != expected or len(runtime_names_for_game) != len(expected):
            fail(f"{game}: runtime audio manifest effect list does not match expected named assets")
        music_entry = _mapping(game_entry.get("music"), f"{game}: runtime music")
        expected_track = music.get(normalized if normalized != "4096" else "4096")
        if expected_track is None:
            fail(f"{game}: soundtrack mapping missing")
        if music_entry.get("file") != PurePosixPath(expected_track["runtimePath"]).name:
            fail(f"{game}: runtime audio music filename disagrees with music manifest")
        if music_entry.get("license") != "CC0 1.0":
            fail(f"{game}: runtime audio music licence must be CC0 1.0")

    _check_unique([_required_string(x, "runtime audio game") for x in [
        _mapping(item, "runtime audio game").get("game") for item in game_entries
    ]], "runtime audio game names")
    expected_ui = {name for name, effect in runtime_sfx.items() if effect["game"] == "ui"}
    observed_ui = {name for name in runtime_names if name.startswith("ui_")}
    if observed_ui != expected_ui:
        fail("runtime audio manifest shared UI inventory disagrees with runtime SFX manifest")
    runtime_game_effects = {
        name for name, effect in runtime_sfx.items() if effect["game"] != "ui"
    }
    observed_all = set(runtime_names)
    if observed_all != expected_ui | runtime_game_effects:
        fail("runtime audio manifest effect inventory has missing references")
    expected_reference_counts = Counter({name: 1 for name in runtime_sfx})
    # The shared invalid-action OGG is intentionally listed in the shared UI
    # pool and again as Maze's blocked-arrow event.
    expected_reference_counts["ui_invalid_soft"] = 2
    if Counter(runtime_names) != expected_reference_counts:
        fail("runtime audio manifest effect inventory has unexpected duplicate references")

    if len(game_entries) != len(EXPECTED_GAMES):
        fail("runtime audio manifest must contain exactly six game entries")
    if len(ui_entries) != EXPECTED_RUNTIME_GROUPS["ui"]:
        fail("runtime audio manifest must contain twelve shared UI SFX entries")
    if len(startup_entries) != 1:
        fail("runtime audio manifest must contain exactly one separate Mochi startup cue")
    startup = _mapping(startup_entries[0], "Mochi startup cue")
    startup_path = _required_string(startup.get("path"), "Mochi startup path")
    startup_data = _repo_file(root, startup_path, "Mochi startup cue").read_bytes()
    verify_wave(startup_path, startup_data)
    if not _required_string(startup.get("license"), "Mochi startup licence").startswith("Original Mochi Hub CC0"):
        fail("Mochi startup cue must retain its original CC0 provenance")
    runtime_sfx_info = _mapping(manifest.get("runtimeSoundEffects"), "runtimeSoundEffects")
    if runtime_sfx_info.get("status") != "INTEGRATED_RUNTIME":
        fail("runtime manifest does not mark curated runtime SFX integrated")
    if runtime_sfx_info.get("manifest") != RUNTIME_SFX_MANIFEST_PATH:
        fail("runtime manifest points to the wrong curated SFX manifest")


def validate_game_resource_manifest(
    root: Path,
    manifest: dict[str, Any],
    reference_sfx: dict[str, dict[str, str]],
    runtime_sfx: dict[str, dict[str, Any]],
    music: dict[str, dict[str, Any]],
) -> None:
    if manifest.get("status") != "SIX_NATIVE_GAME_MODULES_IMPLEMENTED_RUNTIME_AUDIO_CONNECTED":
        fail("game resource manifest does not report six integrated game modules")
    if manifest.get("sourceSfxArchiveStatus") != "SOURCE_STAGING_ONLY_NOT_RUNTIME":
        fail("game resource manifest must mark the procedural source archive as staging-only")
    if manifest.get("sharedRuntimeSfxManifest") != RUNTIME_SFX_MANIFEST_PATH:
        fail("game resource manifest points to the wrong runtime SFX manifest")
    games = _list(manifest.get("games"), "game resource manifest games")
    expected_non_4096 = EXPECTED_GAMES - {"4096"}
    if len(games) != len(expected_non_4096):
        fail("game resource manifest must describe exactly five non-4096 games")

    by_game: dict[str, dict[str, Any]] = {}
    for raw_game in games:
        game_entry = _mapping(raw_game, "game resource entry")
        game = _required_string(game_entry.get("game"), "game resource game")
        if game not in expected_non_4096 or game in by_game:
            fail(f"unexpected or duplicate game resource entry: {game}")
        by_game[game] = game_entry
        if not _required_string(game_entry.get("implementationStatus"), f"{game}: implementationStatus").endswith("NATIVE_MODULE_IMPLEMENTED"):
            fail(f"{game}: native game implementation status is missing")
        if game_entry.get("audioPlaybackStatus") != "INTEGRATED_RUNTIME":
            fail(f"{game}: audio playback is not marked integrated")
        icon = _required_string(game_entry.get("icon"), f"{game}: icon")
        _repo_file(root, icon, f"{game} icon")

        reference_paths = [
            _required_string(path, f"{game}: reference gameEffects path")
            for path in _list(game_entry.get("gameEffects"), f"{game}: reference gameEffects")
        ]
        expected_reference = {
            path for path, data in reference_sfx.items() if data["game"] == game
        }
        if set(reference_paths) != expected_reference or len(reference_paths) != len(expected_reference):
            fail(f"{game}: first-pass reference WAV inventory disagrees with game SFX manifest")
        if game_entry.get("gameEffectsStatus") != "REFERENCE_ONLY_NOT_RUNTIME":
            fail(f"{game}: procedural WAV references must not be marked runtime")
        if game_entry.get("runtimeEffectsManifest") != RUNTIME_SFX_MANIFEST_PATH:
            fail(f"{game}: runtimeGameEffects manifest path mismatch")
        runtime_paths = [
            _required_string(path, f"{game}: runtimeGameEffects path")
            for path in _list(game_entry.get("runtimeGameEffects"), f"{game}: runtimeGameEffects")
        ]
        expected_runtime_names = set(EXPECTED_GAME_RESOURCE_NAMES[game])
        if game == "maze":
            expected_runtime_names.add("ui_invalid_soft")
        expected_runtime_paths = {
            effect["path"] for name, effect in runtime_sfx.items()
            if name in expected_runtime_names
        }
        if set(runtime_paths) != expected_runtime_paths or len(runtime_paths) != len(expected_runtime_paths):
            fail(f"{game}: runtimeGameEffects list disagrees with the curated runtime SFX manifest")
        if game_entry.get("runtimeGameEffectsStatus") != "INTEGRATED_RUNTIME":
            fail(f"{game}: runtime effects are not marked integrated")

        track = music[game]
        if game_entry.get("backgroundMusic") != track["path"]:
            fail(f"{game}: resource and music source manifests disagree")
        if game_entry.get("backgroundMusicStatus") != "INTEGRATED_RUNTIME":
            fail(f"{game}: background music is not marked integrated")
        if game_entry.get("backgroundMusicRuntime") != track["runtimePath"]:
            fail(f"{game}: resource and music runtime paths disagree")
        if game_entry.get("backgroundMusicRuntimeStatus") != "INTEGRATED_RUNTIME":
            fail(f"{game}: background music runtime is not marked integrated")
    if set(by_game) != expected_non_4096:
        fail(f"game resource manifest coverage mismatch: {sorted(by_game)}")


def validate_repository(root: Path = ROOT) -> dict[str, int]:
    """Validate all source/runtime inventories without network access or Android tools."""
    root = Path(root)
    source_audio = read_json(root, SOURCE_AUDIO_MANIFEST_PATH)
    reference_game_sfx_manifest = read_json(root, SOURCE_GAME_SFX_MANIFEST_PATH)
    runtime_sfx_manifest = read_json(root, RUNTIME_SFX_MANIFEST_PATH)
    music_manifest = read_json(root, MUSIC_MANIFEST_PATH)
    runtime_manifest = read_json(root, RUNTIME_MANIFEST_PATH)
    game_resource_manifest = read_json(root, GAME_RESOURCE_MANIFEST_PATH)

    archive_members, source_groups = validate_source_archive(root, source_audio)
    reference_sfx = validate_reference_game_sfx(
        root, reference_game_sfx_manifest, archive_members
    )
    runtime_sfx = validate_runtime_sfx(root, runtime_sfx_manifest)
    music = validate_music(root, music_manifest)
    validate_runtime_manifest(root, runtime_manifest, runtime_sfx, music)
    validate_game_resource_manifest(
        root, game_resource_manifest, reference_sfx, runtime_sfx, music
    )

    return {
        "source_wavs": sum(source_groups.values()),
        "reference_game_wavs": len(reference_sfx),
        "runtime_sfx": len(runtime_sfx),
        "music_tracks": len(music),
        "non_4096_game_icons": len(EXPECTED_GAMES - {"4096"}),
    }


def main(root: Path = ROOT) -> int:
    summary = validate_repository(root)
    print(
        "Verified game audio resources: "
        f"{summary['source_wavs']} source WAVs, "
        f"{summary['reference_game_wavs']} reference-only game WAVs, "
        f"{summary['runtime_sfx']} curated runtime OGG effects, "
        f"{summary['music_tracks']} integrated CC0 soundtracks and "
        f"{summary['non_4096_game_icons']} non-4096 game icons. "
        "Archive membership, source/runtime copies, hashes, provenance, formats "
        "and cross-manifest mappings all match."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
