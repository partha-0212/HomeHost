# Goal 07 — Maze: Arrow Escape

**Status:** Native module implemented; automated and physical-device acceptance tracked separately  
**Route:** `ArcadeNavigator.GameId.MAZE`  
**Runtime:** Pure Java rules engine, native Canvas board and device-local SharedPreferences store  
**Dependencies:** No external game engine or runtime dependency

## Gameplay contract

This is the Amaze GO-style arrow-clearance puzzle, not a corridor-navigation maze.

- The board is a square grid of one-way arrows. Every arrow points up, down, left or right.
- An arrow can be cleared only when every cell between its head and the board edge is empty.
- Tapping a blocked arrow does not consume a move. The screen identifies the first blocking arrow.
- A legal arrow slides out of the board and its cell becomes empty. That may open a route for another arrow.
- The objective is to clear every arrow. A completed level records the number of successful clears; fewer moves is better.
- Restart restores the exact original layout. Next puzzle advances the level and produces a new deterministic seed.

## Difficulty and progression

| Difficulty | Initial board | Progression |
|---|---:|---|
| Calm | 5 × 5 | Adds one row/column every four levels, up to 9 × 9 |
| Standard | 6 × 6 | Adds one row/column every four levels, up to 9 × 9 |
| Tricky | 7 × 7 | Adds one row/column every four levels, up to 9 × 9 |

The board remains square and responsive, capped at 520dp on larger devices. It uses the existing Maze card palette and native vector-like Canvas drawing rather than shipping bitmap tiles.

## Level generation and correctness

The engine uses a seed to produce repeatable layouts. It tries multiple shuffled insertion orders and keeps a dense candidate. The board is constructed in reverse extraction order:

1. Add an arrow only when its path to the edge is clear of arrows already placed.
2. That new arrow may temporarily block arrows placed earlier; those arrows are scheduled to leave later.
3. Reversing the insertion order therefore gives a valid sequence that clears every generated arrow.
4. A separate solver simulation verifies the final board before the engine accepts it. A small deterministic fallback exists if a future generator change fails to produce a candidate.

The gameplay rule itself is also checked on every tap. The generator's known-solution property is not used as permission to remove blocked arrows.

## Input, feedback and accessibility

- The whole board is touch-controlled. There are no visible directional pads or extra arrow buttons.
- A blocked tap highlights the first blocker and explains which cell is in the way.
- A successful clear animates the arrow out in its pointing direction (190ms); the animation is skipped when Reduced Motion or Maze animations are disabled.
- The board exposes a custom accessibility action for every currently clear arrow, including its row, column and direction. The board description reports grid size and remaining-arrow count.
- Mochi uses the shared local companion system, with Maze-specific opening, blocked-arrow, arrow-cleared, board-opening and completion copy. It never references the protected private-feature area.
- Haptics use the existing preference-gated Android view feedback.

## State and records

- The save file is isolated in `mochi_maze_game`; it does not share the 4096 store, Firebase state, device-control data or credentials.
- The `MAZE1` save contains difficulty, level, grid size, seed, move count, arrow directions and active-cell mask.
- Restore validates metadata, direction codes, active flags, move-count consistency and whether the remaining board can still be cleared. Corrupt saves are discarded safely.
- The current board follows the global **Automatic saves** preference. Best-move records remain local per difficulty even when automatic saves are off.
- Activity recreation retains the exact game state independently of the autosave preference.

## Audio boundary

The original procedural files `assets/audio/games/maze/maze_step.wav` and `maze_goal_reached.wav` are preserved first-pass/reference WAVs extracted from the 70-file source archive. They are not the runtime playback files.

Runtime effects use the curated PlinkFX OGG set in `assets/audio/runtime-sfx/manifest.json`: `maze_step.ogg` and `maze_goal_reached.ogg`, with the shared `ui_invalid_soft.ogg` routed through the game-effects bus for a blocked-arrow action. The Maze screen calls the corresponding `MochiAudioController` event methods from the actual blocked, clear and goal paths. *Moonwell Glade* is the Maze soundtrack, mapped in `assets/audio/music/manifest.json` and `assets/audio/runtime-manifest.json`.

Audio playback is integrated for Goal 07. Playback is game-route-only, loops through the shared music player, fades on entry/exit and pauses for app backgrounding or audio-focus interruption. Global mute, global game-music/effects levels and Maze-specific volume controls apply. Device-speaker/headphone audition and loop-seam acceptance remain pending owner review.

## Open-source review and licensing decision

The source scan reviewed:

- [Arrow Escape — sidhant947/ArrowEscape](https://github.com/sidhant947/ArrowEscape), a current open-source arrow-clearance puzzle with procedural levels and offline play, published under **GPL-3.0**. It was treated as a mechanic/quality reference only; no source code, assets, level data or dependency were copied. Bringing GPL-3.0 code into this repository would require an explicit project-wide licensing decision that has not been made.
- [Eyeball Maze Game — andosgee/Eyeball-Maze-Game](https://github.com/andosgee/Eyeball-Maze-Game), a Java Android project under **MIT**, but its coloured-shape goal mechanic is materially different from the required arrow-exit puzzle.
- [Droid-Maze — smartgaddix/Droid-Maze](https://github.com/smartgaddix/Droid-Maze), under **Apache-2.0**, but built around an obsolete AndEngine dependency and conventional generated corridors.

The chosen Maze module is therefore an independently authored, native implementation of the agreed arrow-clearance rules. No third-party game code or engine has been imported. This keeps the app lightweight and avoids silently changing the repository's licence obligations.

## Automated acceptance

`MazeEngineTest` covers:

- Generated boards are solvable across Calm, Standard and Tricky.
- Blocked arrows report their first blocker and cannot be cleared.
- Successful clears increment moves exactly once.
- Versioned save/restore preserves the exact board and progress.
- Malformed, inconsistent and invalid-difficulty saves are rejected.
- Restart restores the original layout; next puzzle increments the level.
- Difficulty progression remains bounded at 9 × 9.

The source validator also checks the typed route, local save boundary, custom accessibility actions, settings preference use, companion integration and audio staging boundary.

## Scope boundary

Goal 07 adds only Maze; the subsequent audio integration pass wires the implemented 4096 and Maze modules. Tetris, Snake, Sudoku, Minesweeper, Nerds Only, device pairing, camera monitoring and the browser portal remain untouched. No Maze physical-device acceptance is claimed until the APK has been installed and reviewed on the actual devices.
