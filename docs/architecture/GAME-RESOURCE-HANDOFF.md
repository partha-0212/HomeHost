# Queued-game resource handoff

**Date:** 2026-12-20  
**Status:** All six games now have selected, licensed runtime music and event effects connected to the shared Android audio layer. This document preserves the original asset-selection and handoff reasoning; current file states and hashes are authoritative in the manifests. Target-device playback audition remains pending.  
**Original staging branch:** `chore/stage-remaining-game-resources`

This file began as a pre-implementation resource handoff for the five queued games. All six native game modules are now present on `main`; the rows below describe the current integrated resource state while the earlier acquisition notes preserve the path taken. It does not authorize new game implementation work.

## Resource coverage

| Game | Icon | Dedicated runtime effects | Music | Status / acceptance |
|---|---|---|---|---|
| 4096 | Existing vector drawable | 6 curated PlinkFX OGG effects | *Quiet Gears* OGG | Runtime wired; physical audition pending |
| Maze | Existing vector drawable | 2 dedicated PlinkFX OGG effects plus shared blocked-action cue | *Moonwell Glade* OGG | Runtime wired; physical audition pending |
| Tetris | Existing vector drawable | 3 curated PlinkFX OGG effects | *Peak Performance* MP3 | Runtime wired; physical audition pending |
| Snake | Existing vector drawable | 3 curated PlinkFX OGG effects | *Harmony in the Mists* MP3 | Runtime wired; physical audition pending |
| Sudoku | Existing vector drawable | 3 curated PlinkFX OGG effects | *Slow Stride* OGG | Runtime wired; physical audition pending |
| Minesweeper | Existing vector drawable | 4 curated PlinkFX OGG effects | *Dark Woods Loop* OGG | Runtime wired; physical audition pending |

### Implemented game audio

- **4096:** six curated PlinkFX runtime OGG effects and *Quiet Gears* OGG are installed as Android raw resources and called from the 4096 game-event paths.
- **Maze:** `maze_step.ogg` and `maze_goal_reached.ogg` are the dedicated PlinkFX runtime effects; shared `ui_invalid_soft.ogg` is routed for a blocked-arrow action. *Moonwell Glade* OGG is the route soundtrack.
- **Tetris:** `tetris_block_land.ogg`, `tetris_line_clear.ogg` and `tetris_level_up.ogg` are wired to piece-lock, line-clear and level-up events.
- **Snake:** `snake_food_pickup.ogg`, `snake_growth.ogg` and `snake_wall_bump.ogg` are wired to food, growth and wall-collision events.
- **Sudoku:** three curated PlinkFX OGG cues cover cell selection, invalid entry and puzzle solved; *Slow Stride* is integrated CC0 game music, not the former paid *Quiet Hours* proposal.
- **Minesweeper:** four curated PlinkFX OGG cues cover reveal, flag, mine hit and board cleared.
- Short effects use separate bounded UI/game SoundPools; six game soundtracks use the shared looping MediaPlayer with game-only routing, fades, audio focus and lifecycle pause/resume.

The 70-file procedural CC0 WAV archive is source/staging-only. Its 15 extracted per-game WAVs are preserved for reference and provenance; they are not loaded as parallel runtime game effects. The 33 runtime SFX files are the curated PlinkFX OGG set recorded in `assets/audio/runtime-sfx/manifest.json`. The six soundtrack routes are recorded in `assets/audio/music/manifest.json` and `assets/audio/runtime-manifest.json`.

## Maze source and art

- Icon: `android/app/src/main/res/drawable/ic_game_maze.xml`.
- First-pass WAV references: `assets/audio/games/maze/maze_step.wav` and `maze_goal_reached.wav`; these are preserved source/reference files, not runtime playback resources. Runtime event paths are the OGG resources in `assets/audio/runtime-sfx/manifest.json`; *Moonwell Glade* runtime mapping is in `assets/audio/music/manifest.json`.
- Source: Sheetwise Studio, *Rune Halls*, track *Moonwell Glade*, CC0 1.0. The source describes a 25.3-second, 76 BPM, E Dorian seamless eight-bar forest/overworld loop at 44.1 kHz stereo.
- Later visual work can draw maze walls, corridors, entry/exit and path highlights with native/vector primitives. No level or sprite pack is required.

### Tetris

- Icon: `android/app/src/main/res/drawable/ic_game_tetris.xml`.
- First-pass reference WAVs: `tetris_block_land.wav`, `tetris_line_clear.wav`, `tetris_level_up.wav`. Runtime event cues are their curated PlinkFX OGG set (`tetris_block_land.ogg`, `tetris_line_clear.ogg`, `tetris_level_up.ogg`) listed in `assets/audio/runtime-sfx/manifest.json`.
- Music: `assets/audio/music/tetris/peak_performance_loopable.mp3`.
- Source: Not Jam, *Not Jam Music Pack 2*, CC0 1.0. The exact loopable source file is staged; only this track is retained.
- Tetromino geometry, board cells, ghost piece and clear effects can be represented by native/vector drawing; no sprite pack or game engine is required.

### Snake

- Icon: `android/app/src/main/res/drawable/ic_game_snake.xml`.
- First-pass reference WAVs: `snake_food_pickup.wav`, `snake_growth.wav`, `snake_wall_bump.wav`. Runtime event cues are the curated PlinkFX OGG files listed in `assets/audio/runtime-sfx/manifest.json`.
- Music: `assets/audio/music/snake/harmony_in_the_mists_loop.mp3`.
- Source: Tsorthan Grove, *Harmony in the Mists*, CC0 1.0.
- The grid, segmented snake body, apple, directional face and collision state are rendered with native Canvas primitives. The selected 48 kHz stereo FLAC master is retained; its complete 96 kbps stereo MP3 derivative is now integrated and hash-verified.

### Sudoku

- Icon: `android/app/src/main/res/drawable/ic_game_sudoku.xml`.
- Effects: `sudoku_cell_select.wav`, `sudoku_entry_invalid.wav`, `sudoku_puzzle_solved.wav`.
- Music: *Slow Stride* by isaiah658 (OpenGameArt), CC0 1.0, is integrated as the Sudoku soundtrack. Its source/runtime paths and hashes are recorded in `assets/audio/music/manifest.json`.
- The earlier paid *Quiet Hours* proposal was superseded; it was not purchased or bundled. Three first-pass procedural WAV extracts remain reference files; the three PlinkFX OGG runtime cues are listed in `assets/audio/runtime-sfx/manifest.json`. Puzzle grids, digits, pencil marks and error highlights are native text/vector elements; no third-party puzzle or art pack is needed.

### Minesweeper

- Icon: `android/app/src/main/res/drawable/ic_game_minesweeper.xml`.
- First-pass reference WAVs: `minesweeper_reveal.wav`, `minesweeper_flag_place.wav`, `minesweeper_mine_hit.wav`, `minesweeper_board_cleared.wav`. Four curated PlinkFX OGGs are used at runtime and listed in `assets/audio/runtime-sfx/manifest.json`.
- Music: `assets/audio/music/minesweeper/dark_woods_in_game.ogg`.
- Source: beardalaxy, *Dark Woods Loop*, CC0 1.0.
- Covered/revealed cells, number glyphs, flag, mine and board state can be drawn natively; no third-party sprite pack is required.

## Shared resources reused

- Five vector icons were already committed under Android `res/drawable`; no icon pack was duplicated.
- The original procedural 70-effect CC0 library remains in `assets/audio/SFX-Library-CC0.zip` and is marked source/staging-only in `assets/audio/manifest.json`.
- Fifteen first-pass game-only procedural WAV extracts remain under `assets/audio/games/` as source/reference material. They are mono 24 kHz, 16-bit PCM WAV and have exact per-file SHA-256 entries in `assets/audio/games/manifest.json`; they are not the runtime effect inventory.
- Thirty-three individually selected PlinkFX OGG effects are the runtime SFX family (12 shared UI plus game events). Their exact source/licence/path/hash/blob identity and audio metadata are in `assets/audio/runtime-sfx/manifest.json`.
- The selected third-party music files are separate from the SFX archive and have individual hashes in `assets/audio/music/manifest.json`.
- No external runtime engine, Gradle dependency, level/puzzle data pack or bitmap/sprite pack is required for these rule systems. Game geometry and generated puzzles/boards remain implementation work, not downloaded assets.

## Resource and implementation boundary

The original staging pass added data files only. Goals 08–11 subsequently added all six native game modules, local stores, tests and gameplay audio. This handoff does **not**:
- activate the future Nerds Only theme audio packs;
- claim that tracks have been auditioned on the Redmi Pad, Samsung Galaxy M06 5G, other phones or headphones.

No queued-game music or event-effect assets remain; future Nerds Only theme sound families are separate and remain staged.
