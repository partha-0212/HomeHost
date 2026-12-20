# Sudoku — native game draft

**Status:** Native game module integrated on `feature/complete-arcade-layer-current-main`; automated checks are being run. Real-device visual, audio and accessibility acceptance remains pending.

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

## Screen draft

`SudokuGameScreen` contains the board renderer, numeric pad, notes toggle, Erase, Hint, Check and new-puzzle flow. It pauses the timer on lifecycle/route changes and exposes save/restore entry points for the future activity integration.

The game uses the dedicated CC0 *Slow Stride* loop by isaiah658 (OpenGameArt). Its source and byte-identical Android runtime copies are listed in `assets/audio/music/manifest.json`. The three original Mochi Hub CC0 Sudoku SFX are used for cell selection, invalid input and puzzle completion.

## Remaining acceptance work

1. Run the Sudoku JVM test suite and the full source/resource validators in CI.
2. Review puzzle-generation time and worst-case clue counts on low-memory Android devices; move expensive generation off the UI thread if profiling justifies it.
3. Complete device visual/accessibility review on phone and tablet, including large text and TalkBack.
4. Audition the selected track and three gameplay effects on target devices.
5. Verify lifecycle, saved-instance restoration, Auto Save on/off, timer accuracy and best-time persistence on device.

This draft does not modify the home launcher, game navigation, settings catalog or build workflow.
