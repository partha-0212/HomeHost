# Six-game acceptance and evidence matrix

**Scope:** source/specification/resource audit for the six native arcade games on `main`.
**Baseline audited:** `b540d092ff689cc877a6120f72238e9239523a39` (2026-12-21).
**Evidence type:** repository source and test inspection, manifests and validators. This matrix is not a claim that every scenario has been manually run on a device.
**Physical acceptance:** **NOT RUN** in this audit. Target devices are the Samsung Galaxy M06 5G and original Xiaomi Redmi Pad. Speaker/headphone playback, touch feel, thermal/performance and TalkBack acceptance must remain pending until owner testing.

## Status legend

- **Source/test evidence present:** a matching engine, store, screen, JVM test and/or validator check exists in the inspected main-branch tree.
- **Physical acceptance pending:** no hardware run is asserted by source-level evidence.
- **Not independently executed here:** source and test definitions were read, but a fresh CI or local Android test run was not performed as part of this documentation pass.

## Implementation traceability

| Game | Rules / engine evidence | Controls and screen evidence | Local persistence | Automated evidence present | Runtime audio evidence | Physical acceptance |
|---|---|---|---|---|---|---|
| 4096 | `Game4096Engine.java`: 4×4 directional compression, pairwise-only merges, no-op rejection, score, 4096 win pause/continue, game-over and one-step undo. Difficulty uses 20/10/5% four-tile chances. | `Game4096Screen.java`: swipe-first board; TalkBack exposes four directional custom actions; cell descriptions include coordinates and value. | `Game4096Store.java`, preferences `mochi_4096_game`; save version `4096v1`; global Auto Save boundary and best score. | `Game4096EngineTest.java`: pairwise/no-chain merge, vertical move, no-op, undo, save/restore, win/continue, difficulty and malformed tiles. `validate-source.py` contains 4096 navigation/store/settings/audio checks. | `play4096Slide/Merge/Undo/Victory/NoMoves`; six runtime PlinkFX OGG effects. Value-aware merge profile has separate `MergeAudioProfileTest.java`. | **NOT RUN** |
| Maze (Amaze-style arrow clearance) | `MazeEngine.java`: arrow visibility/clear path, first blocker, deterministic seed, bounded size progression, restart/next puzzle and solvability simulation. | `MazeGameScreen.java`: board touch; blocked-arrow feedback; accessibility actions for currently clear arrows; no visible directional pad. | `MazeStore.java`, preferences `mochi_maze_game`; save version `MAZE1`; difficulty, level, grid, seed, moves, directions and active cells. | `MazeEngineTest.java`: solvable generated boards at all difficulties, blocked arrows, move increments, exact save/restore, invalid saves, restart/progression and size bounds. | `playMazeBlocked/Step/GoalReached`; runtime events use dedicated Maze OGG cues plus shared `ui_invalid_soft.ogg` for blocked action. | **NOT RUN** |
| Tetris | `TetrisEngine.java`: 10×20 board, seven-bag randomizer, rotations and wall kicks, soft/hard drop, hold, ghost, score, line clears, gravity/level and pause/game-over state. | `TetrisGameScreen.java`: tap-to-rotate, swipe, visible controls and TalkBack custom actions. | `TetrisStore.java`, preferences `mochi_tetris_game`; save version `TETRIS1`; score and best-by-difficulty. | `TetrisEngineTest.java`: rotation/kicks, drop, hold limit, 1–4 line score, level/gravity and exact save/restore including queue/hold. | `playTetrisBlockLand/LineClear/LevelUp`; three PlinkFX OGG runtime effects and *Peak Performance* soundtrack. | **NOT RUN** |
| Snake | `SnakeEngine.java`: 20×22 grid, queued 90° direction, reverse protection, food/score/growth, level/speed, wall/self collision, tail-vacating rule and full-board win. | `SnakeGameScreen.java`: swipe, D-pad, keyboard and TalkBack directional actions; pause/resume and companion dock. | `SnakeStore.java`, preferences `mochi_snake_game`; save version `SNAKE1`; optional active run, best score/length. | `SnakeEngineTest.java`: deterministic starts, direction queue/reversal, food scoring/growth, tail-vacating, collision, save/restore, PRNG continuation, speed and full-board win. | `playSnakeFoodPickup/Growth/WallBump`; three PlinkFX OGG runtime effects and *Harmony in the Mists* soundtrack. | **NOT RUN** |
| Sudoku | `SudokuEngine.java`: 9×9/3×3 puzzle, seeded fill, bounded uniqueness check, fixed clues, notes, hint, mistakes/check; four documented difficulty presets. | `SudokuGameScreen.java`: cell selection, digit entry, pencil notes, hint/check, accessible board actions, cancellable generation screen and lifecycle timer. | `SudokuStore.java`, preferences `mochi_sudoku_game`; save version `SDK1`; active puzzle/elapsed time and best solve times. | `SudokuEngineTest.java`: unique generated puzzle, interrupted worker cancellation, fixed-clue/duplicate checks, notes, incorrect-entry marking, hint, restart and save/restore corruption. | `playSudokuCellSelect/Invalid/Solved`; three PlinkFX OGG effects and CC0 *Slow Stride* soundtrack. | **NOT RUN** |
| Minesweeper | `MinesweeperEngine.java`: Beginner 9×9/10, Intermediate 16×16/40, Expert 16×30/99; first-click safe 3×3, reveal/flag, chording, iterative flood fill and win/loss. | `MinesweeperGameScreen.java`: explicit Reveal/Flag modes, scroll/pan Expert board, accessibility actions. Board-scoped software-rendering fallback remains intentionally limited to Minesweeper. | `MinesweeperStore.java`, preferences `mochi_minesweeper_game`; save version `MNS1`; elapsed time, best clear times and win counts. | `MinesweeperEngineTest.java`: presets, safe first opening, flags, flood fill, save/restore, chording, mine hit and clear-all-safe win. | `playMinesweeperReveal/Flag/MineHit/BoardCleared`; four PlinkFX OGG runtime effects and *Dark Woods Loop* soundtrack. | **NOT RUN** |

## Resource inventory: keep these sets separate

| Set | Count | Status | Purpose / authority |
|---|---:|---|---|
| Original procedural `SFX-Library-CC0.zip` | 70 WAV files | `STAGING_ONLY_NOT_WIRED` | Source/audition archive; not bulk-loaded by the app. |
| First-pass per-game procedural WAV extracts | 15 WAV files | Reference/source only | Preserved under `assets/audio/games/`; exact source archive membership, format, bytes and hashes are checked by `scripts/validate-game-assets.py`. |
| Curated PlinkFX runtime effects | 33 OGG files | `INTEGRATED_RUNTIME` | 12 shared UI cues plus 6 4096, 2 Maze, 3 Tetris, 3 Snake, 3 Sudoku and 4 Minesweeper effects. Exact origin paths, CC0 terms, byte counts, SHA-256 and Git blob hashes are in `assets/audio/runtime-sfx/manifest.json`. |
| Game soundtracks | 6 tracks | `INTEGRATED_RUNTIME` | One track per game, all CC0, with source/runtime copies and matching hashes in `assets/audio/music/manifest.json`. |
| Mochi startup puff | 1 WAV | Runtime | Separate original CC0 startup sound; not part of the 33 PlinkFX count. |
| Nerds Only theme sounds | Separate set | Separate feature scope | Not part of the public Soft Arcade/game SFX count or this game's acceptance row. |

**Important:** the 15 source WAV extracts are not the live effects. The five-entry `assets/games/resource-manifest.json` lists only the five non-4096 game modules and now labels its WAV paths as reference-only; it maps each game's live OGG effects separately. The six-track music manifest intentionally covers all six games, including 4096.

## CI and manual-test boundary

The repository has these source-level gates:

1. `scripts/validate-source.py` checks game source/spec integration, route/store/settings boundaries and runtime audio APIs.
2. `scripts/validate-game-assets.py` checks the 70-file source archive, the 15 first-pass WAV extracts, the 33 curated PlinkFX OGG files, their provenance hashes and format signatures, and the six soundtrack source/runtime copies.
3. `android/app/src/test/java/com/homehost/redmipad/*EngineTest.java` contains the per-engine JVM tests; audio controller and merge progression have separate tests.
4. `.github/workflows/homehost-build.yml` is the full Android CI workflow. The game-layer workflow is a narrower asset/logic validation workflow.

This matrix records the checked-in evidence, not a fresh CI result. A workflow run must be inspected to claim a particular CI pass. CI cannot verify perceived loudness, loop seams, screen-reader navigation, tactile controls, thermal behaviour, battery use or frame pacing on actual hardware.

## Owner device acceptance checklist — pending

- [ ] Install a freshly built APK on the Samsung Galaxy M06 5G and the original Xiaomi Redmi Pad.
- [ ] Exercise every documented game rule, including the edge cases named in each spec and test class.
- [ ] Check phone/tablet layout, font scaling, 48dp targets, touch feel, rotation/landscape and TalkBack traversal/custom actions.
- [ ] Check Auto Save on/off, process recreation, route exit, background/resume and malformed local-state recovery.
- [ ] Audition all six music loops plus 33 SFX families at low and normal volume, with global mute/per-game levels, audio focus, route transitions and headphones.
- [ ] Confirm music loop seams, perceived level matching, no home-screen autoplay and no overlap with calls/important speech.
- [ ] Profile frame pacing, memory, battery and thermal behaviour on both target devices.

No checkbox in this section is marked complete by repository inspection alone.
