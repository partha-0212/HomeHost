# Sudoku — native game module

**Status:** Implemented on `main`; source/resource/JVM validation and debug APK assembly pass. Physical-device visual, audio and accessibility acceptance remains pending.

## Player experience

- Native 9×9 board with heavy 3×3 box separators, related row/column/box tinting, same-number highlighting and a separate incorrect-entry state.
- Select a cell, enter 1–9, erase, use candidate pencil notes, request a single-cell hint, or check the current board.
- Four presets: Beginner, Medium, Hard and Expert. The generator retains a puzzle only when the bounded solver finds exactly one solution.
- Elapsed time, mistake count and best completion time are stored locally. Auto Save follows the app-wide setting.
- Fixed clues cannot be edited. Duplicate row/column/box entries are rejected, while a non-conflicting incorrect value is allowed so the Check action and mistake indicators remain meaningful.
- Cell-selection accessibility actions and ordinary accessible number controls are exposed to Android.

## Engine and persistence

`SudokuEngine` is pure Java. It generates a complete randomized solution using MRV backtracking, shuffles candidate clue removals, and accepts a removal only when the bounded solver still finds exactly one solution. The answer and original clue mask remain local, so hints and mistake indicators work offline.

Save format: `SDK1|difficulty|seed|solution81|givens81|values81|notesHex243`. Restore validates the solution grid, fixed clues, entry conflicts and note encoding before accepting state.

`SudokuStore` keeps the active game and elapsed seconds in a game-specific SharedPreferences file and records best completion times by difficulty. Disabling Auto Save clears the resume record but retains best times.

## Screen, route and sound integration

`SudokuGameScreen` is registered in `ArcadeActivity` and `ArcadeNavigator`. It has saved-instance restoration, route-exit pause/save/shutdown, lifecycle-aware timer handling and the shared Mochi companion.

The game uses the CC0 *Slow Stride* loop by isaiah658 (OpenGameArt), plus three curated PlinkFX OGG runtime effects by Maximilian Feix (CC0-1.0) for cell selection, invalid input and puzzle completion. The earlier procedural WAV extracts remain source/reference files, not runtime effects. Exact soundtrack and effect paths, licences and hashes are recorded in `assets/audio/music/manifest.json` and `assets/audio/runtime-sfx/manifest.json`. The shared audio controller handles game-only playback, global/per-game volume, audio focus and lifecycle transitions.

## Generation and low-end-device responsiveness

Puzzle construction and uniqueness checks run on a single cancellable background worker with Android background thread priority. The UI displays a preparation state rather than running backtracking on the main thread. When a player requests a replacement puzzle, the existing board remains in memory and in local storage until the new puzzle is successfully generated. Leaving the route, rotating/backgrounding the Activity or shutting down the screen cancels the in-flight search; a pending request is safely resumed when the screen is shown again. The solver checks interruption during recursive search so a cancelled request does not continue consuming CPU.

## Physical-device acceptance

- Check all four generation presets for responsiveness and layout on both target devices.
- Review board scaling, large text, TalkBack cell selection and number-pad focus.
- Verify timer accuracy, lifecycle restoration, Auto Save on/off, app backgrounding and process recreation.
- Audition *Slow Stride* and all three event effects at normal/low volume, including focus interruption and route exit.
