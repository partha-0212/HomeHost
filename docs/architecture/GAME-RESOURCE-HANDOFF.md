# Queued-game resource handoff

**Date:** 2026-12-20  
**Status:** All six games now have selected, licensed runtime music and event effects connected to the shared Android audio layer. This document preserves the original asset-selection and handoff reasoning; current file states and hashes are authoritative in the manifests. Target-device playback audition remains pending.  
**Branch:** `chore/stage-remaining-game-resources`

This handoff prepares the resource files needed by the five unbuilt games while preserving the project rule that a queued game is not started until the owner explicitly says **Go**.

## Resource coverage

| Game | Icon | Individual game effects | Music | Remaining acquisition |
|---|---|---|---|---|
| Maze | Existing vector drawable | 2 WAVs integrated in `res/raw` | *Moonwell Glade* OGG integrated in `res/raw` | Runtime wired; device audition pending |
| Tetris | Existing vector drawable | 3 WAVs integrated in res/raw | *Peak Performance* 96 kbps MP3 integrated | Runtime wired; owner device audition pending |
| Snake | Existing vector drawable | 3 WAVs integrated in res/raw | *Harmony in the Mists* 96 kbps MP3 integrated | Goal 09 runtime wired; owner device audition pending |
| Sudoku | Existing vector drawable | 3 WAVs integrated in `res/raw` | *Slow Stride* OGG integrated | Runtime wired; target-device audition pending |
| Minesweeper | Existing vector drawable | 4 WAVs integrated in `res/raw` | *Dark Woods Loop* OGG integrated | Runtime wired; target-device audition pending |

### Implemented game audio

- **4096:** six effects (`game4096_tile_slide`, `game4096_merge_small`, `game4096_merge_large`, `game4096_undo`, `game4096_victory`, `game4096_no_moves`) and *Quiet Gears* OGG are installed as Android raw resources.
- **Maze:** `maze_step.wav`, `maze_goal_reached.wav` and *Moonwell Glade* OGG are installed as Android raw resources. The Maze module is implemented in Goal 07 and uses the shared audio controller.
- **Tetris:** three event-specific WAVs and *Peak Performance* MP3 are wired to actual piece-lock, line-clear and level-up events in Goal 08.
- **Snake:** three event-specific WAVs and *Harmony in the Mists* MP3 are wired to actual food, growth and wall-collision events in Goal 09.
- Short effects use two bounded SoundPools (UI and game effects); background tracks use a separate looping MediaPlayer with game-only routing, fades, audio focus and lifecycle pause/resume.

## Maze source and art

- Icon: `android/app/src/main/res/drawable/ic_game_maze.xml`.
- Staged source masters: `assets/audio/games/maze/maze_step.wav`, `maze_goal_reached.wav` and `assets/audio/music/maze/moonwell_glade.ogg`.
- Source: Sheetwise Studio, *Rune Halls*, track *Moonwell Glade*, CC0 1.0. The source describes a 25.3-second, 76 BPM, E Dorian seamless eight-bar forest/overworld loop at 44.1 kHz stereo.
- Later visual work can draw maze walls, corridors, entry/exit and path highlights with native/vector primitives. No level or sprite pack is required.

### Tetris

- Icon: `android/app/src/main/res/drawable/ic_game_tetris.xml`.
- Effects: `tetris_block_land.wav`, `tetris_line_clear.wav`, `tetris_level_up.wav`.
- Music: `assets/audio/music/tetris/peak_performance_loopable.mp3`.
- Source: Not Jam, *Not Jam Music Pack 2*, CC0 1.0. The exact loopable source file is staged; only this track is retained.
- Tetromino geometry, board cells, ghost piece and clear effects can be represented by native/vector drawing; no sprite pack or game engine is required.

### Snake

- Icon: `android/app/src/main/res/drawable/ic_game_snake.xml`.
- Effects: `snake_food_pickup.wav`, `snake_growth.wav`, `snake_wall_bump.wav`.
- Music: `assets/audio/music/snake/harmony_in_the_mists_loop.mp3`.
- Source: Tsorthan Grove, *Harmony in the Mists*, CC0 1.0.
- The grid, segmented snake body, apple, directional face and collision state are rendered with native Canvas primitives. The selected 48 kHz stereo FLAC master is retained; its complete 96 kbps stereo MP3 derivative is now integrated and hash-verified.

### Sudoku

- Icon: `android/app/src/main/res/drawable/ic_game_sudoku.xml`.
- Effects: `sudoku_cell_select.wav`, `sudoku_entry_invalid.wav`, `sudoku_puzzle_solved.wav`.
- Music: not present. The approved source is CSAF's *Quiet Hours* paid pack. Select one Reading family track and preferably the drumless stem after acquisition: *Homework on the Porch*, *Library Hours*, *Letters to Answer* or *One More Chapter*.
- No pack, preview or unlicensed track was copied. Do not purchase until explicitly authorised. Puzzle grids, digits, pencil marks and error highlights are native text/vector elements; no third-party puzzle or art pack is needed.

### Minesweeper

- Icon: `android/app/src/main/res/drawable/ic_game_minesweeper.xml`.
- Effects: `minesweeper_reveal.wav`, `minesweeper_flag_place.wav`, `minesweeper_mine_hit.wav`, `minesweeper_board_cleared.wav`.
- Music: `assets/audio/music/minesweeper/dark_woods_in_game.ogg`.
- Source: beardalaxy, *Dark Woods Loop*, CC0 1.0.
- Covered/revealed cells, number glyphs, flag, mine and board state can be drawn natively; no third-party sprite pack is required.

## Shared resources reused

- Five vector icons were already committed under Android `res/drawable`; no icon pack was duplicated.
- The original procedural 70-effect CC0 library remains in `assets/audio/SFX-Library-CC0.zip`. Fifteen game-only effects are now copied out into per-game directories for direct access, without removing the source archive.
- Sound effect masters are mono 24 kHz, 16-bit PCM WAV and have per-file SHA-256 entries in `assets/audio/games/manifest.json`.
- The selected third-party music files are separate from the SFX archive and have individual hashes in `assets/audio/music/manifest.json`.
- No external runtime engine, Gradle dependency, level/puzzle data pack or bitmap/sprite pack is required for these rule systems. Game geometry and generated puzzles/boards remain implementation work, not downloaded assets.

## Resource and implementation boundary

The original staging pass added data files only. Goals 08–11 subsequently added all six native game modules, local stores, tests and gameplay audio. This handoff does **not**:
- activate the future Nerds Only theme audio packs;
- claim that tracks have been auditioned on the Redmi Pad, Samsung Galaxy M06 5G, other phones or headphones.

Before accepting this integration on hardware, audition both tracks and all event cues at normal and low volume on the Redmi Pad, Samsung Galaxy M06 5G and headphones. Check loop seams, transitions, audio-focus interruption/resume, volume sliders, mute and backgrounding. Future-game resources remain staged until each game's implementation is authorised.
