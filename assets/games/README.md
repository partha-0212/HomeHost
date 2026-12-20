# Queued-game resource shelf

This folder records prepared assets for the five game modules that are still queued. It is **not** a game implementation.

| Game | Existing vector icon | Individual game SFX | Background music |
|---|---|---|---|
| Maze | `android/app/src/main/res/drawable/ic_game_maze.xml` | `assets/audio/games/maze/` (2 WAVs) | Moonwell Glade — staged |
| Tetris | `android/app/src/main/res/drawable/ic_game_tetris.xml` | `assets/audio/games/tetris/` (3 WAVs) | Peak Performance — staged |
| Snake | `android/app/src/main/res/drawable/ic_game_snake.xml` | `assets/audio/games/snake/` (3 WAVs) | Harmony in the Mists — staged |
| Sudoku | `android/app/src/main/res/drawable/ic_game_sudoku.xml` | `assets/audio/games/sudoku/` (3 WAVs) | Quiet Hours — paid acquisition pending |
| Minesweeper | `android/app/src/main/res/drawable/ic_game_minesweeper.xml` | `assets/audio/games/minesweeper/` (4 WAVs) | Dark Woods Loop — staged |

- The five game icons were already in Android drawable resources; they were reused, not duplicated.
- The 15 SFX are extracted copies of the original Mochi Hub CC0 masters in `assets/audio/SFX-Library-CC0.zip`, making each game folder independently usable later.
- Four game-specific music tracks are committed individually under `assets/audio/music/`; no source archive or unrelated soundtrack was added.
- Classic board/grid visual elements can be rendered from native/vector primitives at implementation time. No third-party sprite pack, game engine or runtime dependency was selected.
- Exact checksums and source metadata live in `assets/games/resource-manifest.json` and the audio sub-manifests.

See [the resource handoff](../../docs/architecture/GAME-RESOURCE-HANDOFF.md) for scope and integration boundaries.
