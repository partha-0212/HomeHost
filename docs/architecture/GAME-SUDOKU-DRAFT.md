# Sudoku — native game module

**Status:** Implemented on `main`; source/resource/JVM validation and debug APK assembly pass. Physical-device visual, audio and accessibility acceptance remains pending.

## Player experience

- 9×9 board with 3×3 box separators, related row/column/box tinting, same-number highlighting and a separate incorrect-entry state.
- Select a cell, enter 1–9, erase, use candidate notes, request a single-cell hint, or check the current board.
- Four presets: Beginner, Medium, Hard and Expert. The generator aims for progressively fewer clues and retains a puzzle only when its solution count is exactly one.
- Elapsed time, mistake count and best time are stored locally. Auto Save follows the app's shared setting.
- Fixed clues cannot be edited. The engine rejects row/column/box duplicates but permits a non-conflicting incorrect value so the Check action has meaningful feedback.
- Keyboard/accessibility actions are provided for cell selection; the numeric controls are ordinary accessible Android views.

## Engine contract

`SudokuEngine` is pure Java. It creates a complete randomized solution using MRV backtracking, then shuffles candidate clue-removals and keeps a removal only if a bounded solver still finds exactly one solution. The complete answer and original clue mask are retained in the local save so hints and mistake indicators do not require network access.

Save format: `SDK1|difficulty|seed|solution81|givens81|values81|notesHex243`. The restore path validates the answer grid, fixed clues, entry conflicts and note encoding before accepting the state.

`SudokuStore` holds the active game and elapsed seconds in a game-specific SharedPreferences file and records best completion times by difficulty. Disabling Auto Save clears the resume record; it does not delete best times.

## Native screen and integration

`SudokuGameScreen` contains the board renderer, numeric pad, notes toggle, Erase, Hint, Check and new-puzzle flow. It pauses the timer on lifecycle/route changes and exposes save/restore entry points for the future activity integration.

The screen is registered in `ArcadeActivity` and `ArcadeNavigator`, with Activity saved-state restoration, route-exit save/pause/shutdown, timer lifecycle handling and the shared Mochi companion. The game uses the dedicated CC0 *Slow Stride* loop by isaiah658 (OpenGameArt), plus three original Mochi Hub CC0 SFX for cell selection, invalid input and puzzle completion.

## Remaining physical-device acceptance

- Verify puzzle generation responsiveness across all four presets on both target devices.
- Review board scaling, large text, TalkBack cell selection and number-pad focus.
- Verify timer accuracy, lifecycle restoration, Auto Save on/off, app backgrounding and process recreation.
- Audition *Slow Stride* and all three event effects at normal/low volume, including audio-focus interruption and route exit.

The implementation, launcher route, per-game Settings and shared audio integration are already present on `main`.
