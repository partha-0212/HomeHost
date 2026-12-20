# Mochi Hub runtime audio contract

Game modules must use MochiAudioController rather than create their own SoundPool or MediaPlayer.

## Shared playback rules

- UI effects use Interface sounds volume.
- Game effects use global Game effects multiplied by that game's per-game effects_volume preference.
- Game music uses global Game music multiplied by that game's per-game music_volume preference.
- Global mute overrides all app audio.
- One soundtrack plays at a time. It starts only after an implemented game route opens, loops, fades on route/lifecycle changes, respects Android audio focus, and pauses when the app backgrounds.
- Do not stack generic UI taps over distinct gameplay effects or route app sounds into Android OS notification channels.

## 4096 merge voice

After a successful merge call MochiAudioController.play4096Merge(context, engine.lastMergedValue()). lastMergedValue() is the greatest tile produced during that move, so smaller simultaneous merges cannot mask the most rewarding merge.

For a merged tile value v = 2^n, v >= 4:

- Doubling steps d = n - 2.
- Playback rate = min(1.65, 0.82 + 0.075d).
- Intensity multiplier = min(1.0, 0.70 + 0.030d).
- Use the light merge sample below 256 and the heavier merge sample from 256 upward.

The rising rate gives every merge value its own voice. Bounded gain adds weight without exceeding full-scale output. Invalid/non-merge values are ignored.

## Six-game event APIs

| Game | Event methods |
|---|---|
| 4096 | play4096Slide, play4096Merge, play4096Undo, play4096Victory, play4096NoMoves |
| Maze | playMazeBlocked, playMazeStep, playMazeGoalReached |
| Tetris | playTetrisBlockLand, playTetrisLineClear, playTetrisLevelUp |
| Snake | playSnakeFoodPickup, playSnakeGrowth, playSnakeWallBump |
| Sudoku | playSudokuCellSelect, playSudokuInvalid, playSudokuSolved |
| Minesweeper | playMinesweeperReveal, playMinesweeperFlag, playMinesweeperMineHit, playMinesweeperBoardCleared |

The queued games' event APIs and samples are preloaded, not gameplay-integrated. Call them only from matching events in the future game modules.

## Music routing

The controller resolves game ids 4096, maze, tetris, snake and minesweeper to their distinct selected tracks. Sudoku intentionally has no runtime track until Quiet Hours is acquired or a replacement is approved. Current route playback is enabled only for the playable 4096 and Maze screens; queued placeholders remain silent.

## Asset provenance and acceptance

Source hashes and runtime copies are recorded in assets/audio/music/manifest.json, assets/audio/games/manifest.json and assets/audio/runtime-manifest.json. No paid source archive is committed.

CI validates signatures, resources, event mappings and merge profiles. It cannot verify perceptual quality. Device acceptance must listen to the 4096 merge ladder, active game balance, loop seams, focus interruption/resume, mute and volume overrides, speakers and headphones.
