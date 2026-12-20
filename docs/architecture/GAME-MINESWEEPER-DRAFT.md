# Minesweeper — native game module

**Status:** Implemented on `main`; source/resource/JVM validation and debug APK assembly pass. Physical-device visual, audio and accessibility acceptance remains pending.

## Player experience

- Beginner 9×9/10 mines, Intermediate 16×16/40 mines and Expert 16×30/99 mines.
- The board begins without a mine layout. The first reveal creates a deterministic board with the tapped cell and its surrounding 3×3 area excluded from mine placement, guaranteeing an empty opening.
- Reveal and Flag are explicit modes, so the same touch interaction is discoverable and works without relying on long-press timing.
- Revealed numbers support chording when the number of adjacent flags matches the clue. Incorrect flags can still cause a mine hit, as in classic Minesweeper.
- Empty regions expand through iterative flood fill. Mine hit reveals the mine layout; opening all safe cells wins.
- The Expert 16×30 board is horizontally scrollable and uses 42dp cells to maintain a usable hit area; phones pan horizontally, while larger tablets expose more columns at once. Accessibility actions describe row/column and covered/revealed/flagged state.
- The clock starts with the first reveal. Best times and win counts are stored locally; Auto Save controls active-board persistence.

## Engine contract

`MinesweeperEngine` is pure Java and deterministic for a given seed and first-click location. Mine placement is deferred until that first reveal. It implements neighbour counting, iterative flood fill, flag counting, chording, win/loss, restart and versioned serialization.

Save format: `MNS1|difficulty|seed|rows|columns|mines|initialized|gameOver|won|firstClick|explodedIndex|safeRevealed|minesBits|revealedBits|flagsBits`. The restore method checks preset dimensions, bitset lengths, mine totals and terminal-state consistency.

`MinesweeperStore` uses its own SharedPreferences file for active board/time, fastest clear time and win count.

## Audio and visual resources

The game uses the dedicated CC0 *Dark Woods Loop* by beardalaxy (OpenGameArt), plus its four original Mochi Hub CC0 event effects for reveal, flag, mine-hit and board-cleared feedback. Music and effects are routed through the shared `MochiAudioController` and obey global/per-game levels.

## Remaining physical-device acceptance

- Test all presets and first-click positions, including edges/corners; confirm the 3×3 safe-opening rule and flood fill on both devices.
- Review Expert-board horizontal panning, screen density, large text, TalkBack actions and focus order.
- Verify timer, Auto Save on/off, saved-instance restoration and best-time/win records.
- Audition *Dark Woods Loop* and all four event effects at normal/low volume, including audio-focus and route transitions.

The implementation, launcher route, per-game Settings and shared audio integration are already present on `main`.
