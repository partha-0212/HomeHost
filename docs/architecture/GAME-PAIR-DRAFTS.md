# Sudoku and Minesweeper — paired source drafts

**Branch:** `goal-10-11-sudoku-minesweeper-drafts`

This branch holds initial end-to-end native source drafts for both puzzle games. The work is intentionally isolated from `main`; neither screen is registered with `ArcadeActivity` yet. The existing six-tile home and route identities are preserved without pretending these games are integrated.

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

## Review gate before integration

The source needs JVM execution and full source/resource validation in the repository environment, followed by device testing. The two XML colour families have been placed in a separate resource file to keep the design tokens isolated. Screen integration, launcher routing, Settings controls, saved-instance wiring and release acceptance remain deliberately out of scope for this draft turn.

The standard repository CI workflow builds a debug APK on matching pushes and pull requests. This feature branch is outside the workflow's push branch filters. Do not open a pull request until an APK build is intentionally authorised; a pull request would trigger the existing APK workflow.
