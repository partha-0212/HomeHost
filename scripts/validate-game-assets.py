#!/usr/bin/env python3
"""Verify staged resources and integrated soundtracks for Mochi Hub games."""

from __future__ import annotations

import hashlib
import json
import sys
import wave
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
AUDIO_ROOT = ROOT / "assets" / "audio"
SFX_ARCHIVE = AUDIO_ROOT / "SFX-Library-CC0.zip"


def fail(message: str) -> None:
    raise SystemExit(f"GAME RESOURCE CHECK FAILED: {message}")


def read_json(relative: str) -> dict:
    path = ROOT / relative
    if not path.is_file():
        fail(f"missing manifest: {relative}")
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        fail(f"cannot read {relative}: {exc}")


def verify_hash(relative: str, expected_bytes: int, expected_sha: str) -> bytes:
    path = ROOT / relative
    if not path.is_file():
        fail(f"missing resource: {relative}")
    data = path.read_bytes()
    actual_sha = hashlib.sha256(data).hexdigest()
    if len(data) != expected_bytes:
        fail(f"{relative}: expected {expected_bytes} bytes, got {len(data)}")
    if actual_sha != expected_sha:
        fail(f"{relative}: SHA-256 mismatch ({actual_sha})")
    return data


def verify_wave(relative: str, data: bytes, *, game_sfx: bool = False) -> None:
    if len(data) < 12 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        fail(f"{relative}: not a RIFF/WAVE file")
    try:
        with wave.open(str(ROOT / relative), "rb") as wav:
            if game_sfx and (
                wav.getnchannels() != 1
                or wav.getsampwidth() != 2
                or wav.getframerate() != 24000
            ):
                fail(
                    f"{relative}: expected mono 24 kHz / 16-bit PCM; "
                    f"got {wav.getnchannels()} ch, {wav.getframerate()} Hz, "
                    f"{wav.getsampwidth() * 8}-bit"
                )
    except (wave.Error, OSError) as exc:
        fail(f"{relative}: invalid WAV header: {exc}")


def main() -> int:
    game_manifest = read_json("assets/games/resource-manifest.json")
    sfx_manifest = read_json("assets/audio/games/manifest.json")
    music_manifest = read_json("assets/audio/music/manifest.json")

    expected_games = {"maze", "tetris", "snake", "sudoku", "minesweeper"}
    games = game_manifest.get("games", [])
    game_names = {entry.get("game") for entry in games}
    if game_names != expected_games or len(games) != len(expected_games):
        fail(f"expected exactly five queued games, got {sorted(game_names)}")

    if not SFX_ARCHIVE.is_file():
        fail("missing original SFX master archive")
    try:
        with zipfile.ZipFile(SFX_ARCHIVE) as archive:
            damaged = archive.testzip()
            if damaged:
                fail(f"SFX master archive has a damaged member: {damaged}")
            archive_names = set(archive.namelist())
            for effect in sfx_manifest.get("effects", []):
                relative = effect["path"]
                data = verify_hash(relative, effect["bytes"], effect["sha256"])
                verify_wave(relative, data, game_sfx=True)
                game = effect["game"]
                member = f"games/{game}/{Path(relative).name}"
                if member not in archive_names:
                    fail(f"{relative}: source member missing from SFX master archive")
                if archive.read(member) != data:
                    fail(f"{relative}: extracted file differs from the CC0 master")
    except (OSError, zipfile.BadZipFile, KeyError) as exc:
        fail(f"cannot validate SFX master archive: {exc}")

    sfx_by_path = {entry["path"]: entry for entry in sfx_manifest.get("effects", [])}
    music_by_game = {
        entry["game"]: entry for entry in music_manifest.get("tracks", [])
    }
    if len(sfx_by_path) != 15:
        fail(f"expected 15 individual game effects, found {len(sfx_by_path)}")

    staged_music = 0
    integrated_music = 0
    runtime_ready_music = 0
    for track in music_manifest.get("tracks", []):
        status = track.get("status")
        game = track.get("game")
        if game == "sudoku" and status == "PENDING_PAID_ACQUISITION":
            if track.get("path"):
                fail("Sudoku pending paid music must not point to a bundled file")
            continue

        if status == "RUNTIME_READY":
            source_data = verify_hash(track["path"], track["bytes"], track["sha256"])
            runtime_path = track.get("runtimePath", track["path"])
            runtime_bytes = track.get("runtimeBytes", track["bytes"])
            runtime_sha = track.get("runtimeSha256", track["sha256"])
            runtime_data = verify_hash(runtime_path, runtime_bytes, runtime_sha)
            if runtime_data != source_data:
                fail(f"{game}: runtime soundtrack differs from its selected source file")
            suffix = Path(runtime_path).suffix.lower()
            if suffix == ".ogg":
                if not runtime_data.startswith(b"OggS"):
                    fail(f"{runtime_path}: invalid Ogg container signature")
            elif suffix == ".mp3":
                is_mpeg_frame = (
                    len(runtime_data) >= 2
                    and runtime_data[0] == 0xFF
                    and (runtime_data[1] & 0xE0) == 0xE0
                )
                if not runtime_data.startswith(b"ID3") and not is_mpeg_frame:
                    fail(f"{runtime_path}: invalid MP3 frame signature")
            elif suffix == ".wav":
                verify_wave(runtime_path, runtime_data)
            else:
                fail(f"unsupported runtime-ready music format: {runtime_path}")
            runtime_ready_music += 1
            continue

        if status == "INTEGRATED_RUNTIME":
            if game not in {"4096", "maze", "tetris", "snake"}:
                fail(f"unexpected runtime music integration: {game}")
            source_data = verify_hash(track["path"], track["bytes"], track["sha256"])
            runtime_path = track.get("runtimePath", track["path"])
            runtime_bytes = track.get("runtimeBytes", track["bytes"])
            runtime_sha = track.get("runtimeSha256", track["sha256"])
            runtime_data = verify_hash(runtime_path, runtime_bytes, runtime_sha)
            if runtime_data != source_data:
                fail(f"{game}: runtime soundtrack differs from its selected source file")
            suffix = Path(runtime_path).suffix.lower()
            if suffix == ".ogg":
                if not runtime_data.startswith(b"OggS"):
                    fail(f"{runtime_path}: invalid Ogg container signature")
            elif suffix == ".mp3":
                is_mpeg_frame = (
                    len(runtime_data) >= 2
                    and runtime_data[0] == 0xFF
                    and (runtime_data[1] & 0xE0) == 0xE0
                )
                if not runtime_data.startswith(b"ID3") and not is_mpeg_frame:
                    fail(f"{runtime_path}: invalid MP3 frame signature")
            else:
                fail(f"unsupported integrated music format: {runtime_path}")
            integrated_music += 1
            continue

        if status != "STAGED":
            fail(f"unexpected music acquisition status: {game}")
        data = verify_hash(track["path"], track["bytes"], track["sha256"])
        suffix = Path(track["path"]).suffix.lower()
        if suffix == ".ogg":
            if not data.startswith(b"OggS"):
                fail(f"{track['path']}: invalid Ogg container signature")
        elif suffix == ".flac":
            if not data.startswith(b"fLaC"):
                fail(f"{track['path']}: invalid FLAC signature")
        elif suffix == ".wav":
            verify_wave(track["path"], data)
        elif suffix == ".mp3":
            is_mpeg_frame = (
                len(data) >= 2
                and data[0] == 0xFF
                and (data[1] & 0xE0) == 0xE0
            )
            if not data.startswith(b"ID3") and not is_mpeg_frame:
                fail(f"{track['path']}: invalid MP3 frame signature")
        else:
            fail(f"unsupported staged music format: {track['path']}")
        staged_music += 1

    if staged_music != 0 or integrated_music != 4 or runtime_ready_music != 1 or "sudoku" not in music_by_game:
        fail(
            "expected four integrated tracks, one runtime-ready track and one Sudoku pending entry; "
            f"got runtime_ready={runtime_ready_music}, staged={staged_music}, integrated={integrated_music}"
        )

    for game in games:
        icon = ROOT / game["icon"]
        if not icon.is_file():
            fail(f"missing existing game icon: {game['icon']}")
        paths = game.get("gameEffects", [])
        if not paths:
            fail(f"{game['game']}: no game SFX listed")
        for relative in paths:
            if relative not in sfx_by_path:
                fail(f"{game['game']}: effect absent from SFX manifest: {relative}")
        music_path = game.get("backgroundMusic")
        status = game.get("backgroundMusicStatus")
        if game["game"] == "sudoku":
            if music_path is not None or status != "PENDING_PAID_ACQUISITION":
                fail("Sudoku must remain explicitly pending its paid music source")
        elif not music_path or music_by_game[game["game"]].get("path") != music_path:
            fail(f"{game['game']}: resource and music manifests disagree")

    print(
        "Verified staged and runtime-ready assets: "
        f"{len(sfx_by_path)} game SFX WAVs, {integrated_music} integrated music tracks, {runtime_ready_music} future-game runtime-ready music masters, "
        f"{len(games)} existing game icons; "
        "source ZIP copies, sizes, hashes and format signatures all match. "
        "Sudoku paid BGM correctly remains pending."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
