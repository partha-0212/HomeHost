# Sudoku and Minesweeper — paired source drafts

**Branch:** `feature/complete-arcade-layer-current-main`

This branch carries the two completed native puzzle modules on top of the newer `main`, preserving the Snake milestone. Both screens are registered with the existing arcade route stack and Activity lifecycle/state handling. The existing six-tile home and route identities are retained.

| Area | Sudoku | Minesweeper |
|---|---|---|
| Rules | Unique-solution 9×9 puzzle, notes, hints and checks | Deferred mines, safe opening, flood fill, flags and chording |
| Presets | Beginner / Medium / Hard / Expert | Beginner / Intermediate / Expert |
| Persistence | Board, notes and elapsed time | Mine layout, reveals, flags and elapsed time |
| Records | Best solve time by difficulty | Best clear time and win count by difficulty |
| Audio | Existing staged SFX; music acquisition pending | Existing selected music and staged SFX |
| Source screen | `SudokuGameScreen.java` | `MinesweeperGameScreen.java` |
| Pure model | `SudokuEngine.java` | `MinesweeperEngine.java` |
| Store | `SudokuStore.java` | `MinesweeperStore.java` |

## Shared boundaries

- Android-only rendering and persistence are kept outside the pure-Java rules engines.
- Both games respect the existing Auto Save and haptic preferences.
- Both game screens expose lifecycle, route-pause, save and shutdown methods for a later integration pass.
- The staged audio event methods are reused rather than introducing a second sound path.
- No third-party code, paid music archives, secrets or network dependency were introduced.

## Integration and acceptance

The source now includes per-game Settings descriptions, a separate Sudoku CC0 soundtrack, updated music/effects manifests, six minimal vector game marks and source-validation coverage. JVM tests, full source/resource validation and target-device review are the remaining verification gates.

The standard repository CI workflow builds a debug APK on matching pushes and pull requests. This feature branch is outside the workflow's push branch filters. Do not open a pull request until an APK build is intentionally authorised; a pull request would trigger the existing APK workflow.
