# Integrated runtime sound effects

The Android application uses 33 individually selected PlinkFX OGG effects. The complete source pack is not bundled.

- 12 shared interface cues.
- Six 4096 events, including the existing value-aware merge progression.
- Maze, Tetris, Snake, Sudoku and Minesweeper each have event-specific cues.

All selected files are Ogg Vorbis, mono, 48 kHz. Their original source path, CC0 status, duration, sample characteristics, exact byte count, SHA-256 and Git blob checksum are recorded in manifest.json.

Source: [PlinkFX by Maximilian Feix](https://github.com/maximilianfeix/plinkfx), via the curated [Free SFX Library](https://github.com/Robj1925/free-sfx-library). License: CC0 1.0; see ../licenses/plinkfx/LICENSE-SOUNDS.txt.

The Android R.raw resource IDs have not changed. The previous WAV payloads were replaced by these OGG files; MochiAudioController continues to manage loading, per-game/global volumes, mute and event playback. The startup puff and six background tracks are separate and unchanged.
