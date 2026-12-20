# Minesweeper — native game draft

**Status:** Native game module integrated on `feature/complete-arcade-layer-current-main`; automated checks are being run. Real-device visual, audio and accessibility acceptance remains pending.

## Player experience

- Beginner 9×9/10 mines, Intermediate 16×16/40 mines and Expert 16×30/99 mines.
- The board begins without a mine layout. The first reveal creates a deterministic board with the tapped cell and its surrounding 3×3 area excluded from mine placement, guaranteeing an empty opening.
- Reveal and Flag are explicit modes, so the same touch interaction is discoverable and works without relying on long-press timing.
- Revealed numbers support chording when the number of adjacent flags matches the clue. Incorrect flags can still cause a mine hit, as in classic Minesweeper.
- Empty regions expand through iterative flood fill. Mine hit reveals the mine layout; opening all safe cells wins.
- The expert board is horizontally scrollable and each cell is 40dp; narrow displays can pan horizontally. Accessibility actions describe row/column and covered/revealed/flagged state.
- The clock starts with the first reveal. Best times and win counts are stored locally; Auto Save controls active-board persistence.

## Engine contract

`MinesweeperEngine` is pure Java and deterministic for a given seed and first-click location. Mine placement is deferred until that first reveal. It implements neighbour counting, iterative flood fill, flag counting, chording, win/loss, restart and versioned serialization.

Save format: `MNS1|difficulty|seed|rows|columns|mines|initialized|gameOver|won|firstClick|explodedIndex|safeRevealed|minesBits|revealedBits|flagsBits`. The restore method checks preset dimensions, bitset lengths, mine totals and terminal-state consistency.

`MinesweeperStore` uses its own SharedPreferences file for active board/time, fastest clear time and win count.

## Audio and visual resources

The existing Minesweeper music master and four event effects were already staged in the repository. The screen connects reveal, flag, mine-hit and board-cleared feedback to the shared `MochiAudioController`; no extra third-party assets were introduced.

## Remaining acceptance work

1. Integrate into `ArcadeActivity` with Activity saved-state handling and route-change pause/shutdown.
2. Test all presets and first-click positions, including edges/corners; confirm the safe-opening constraint and flood fill on real devices.
3. Review expert board panning, small screens, accessibility focus/actions and larger text.
4. Check touch-target comfort, visual density, timer accuracy and audio levels on supported phones/tablets.
5. Run JVM tests, repository source/resource validation and full functional/lifecycle/performance acceptance.

This draft does not modify the home launcher, game navigation, settings catalog or build workflow.
