# Sudoku and Minesweeper — implementation summary

**Canonical branch:** `main`  
**Implementation state:** Both games are integrated in the six-game arcade and no longer exist only as drafts.

This branch carries the two completed native puzzle modules on top of the newer `main`, preserving the Snake milestone. Both screens are registered with the existing arcade route stack and Activity lifecycle/state handling. The existing six-tile home and route identities are retained.

| Area | Sudoku | Minesweeper |
|---|---|---|
| Rules | Unique-solution 9×9 puzzle, notes, hints and checks | Deferred mines, safe opening, flood fill, flags and chording |
| Presets | Beginner / Medium / Hard / Expert | Beginner / Intermediate / Expert |
| Persistence | Board, notes and elapsed time | Mine layout, reveals, flags and elapsed time |
| Records | Best solve time by difficulty | Best clear time and win count by difficulty |
| Audio | CC0 soundtrack and 3 event SFX integrated | CC0 soundtrack and 4 event SFX integrated |
| Source screen | `SudokuGameScreen.java` | `MinesweeperGameScreen.java` |
| Pure model | `SudokuEngine.java` | `MinesweeperEngine.java` |
| Store | `SudokuStore.java` | `MinesweeperStore.java` |

## Shared boundaries

- Android-only rendering and persistence are kept outside the pure-Java rules engines.
- Both games respect the existing Auto Save and haptic preferences.
- Both game screens expose lifecycle, route-pause, save and shutdown methods for a later integration pass.
- The staged audio event methods are reused rather than introducing a second sound path.
- No third-party code, paid music archives, secrets or network dependency were introduced.

## Current integration and verification

Both engines are pure Java and are registered in `ArcadeActivity` / `ArcadeNavigator`, with Activity saved-state handling, route-exit pause/save/shutdown, per-game Settings, local stores, the shared Mochi companion and dedicated CC0 audio. See [Sudoku](GAME-SUDOKU.md) and [Minesweeper](GAME-MINESWEEPER.md) for the authoritative per-game contracts.

Source validation, runtime-resource hash/signature validation, JVM tests, Java compilation and a baseline debug APK build have passed. The final device acceptance gate is touch, layout, TalkBack, saved-state/autosave, reduced motion, audio focus and physical playback on the Galaxy M06 5G and Redmi Pad.
