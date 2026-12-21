# Minesweeper — native game module

**Status:** Implemented on `main`; source/resource/JVM validation and debug APK assembly pass. Physical-device visual, audio and accessibility acceptance remains pending.

## Player experience

- Standard presets: Beginner 9×9/10 mines, Intermediate 16×16/40 mines and Expert 16×30/99 mines.
- Mine placement is deferred until the first reveal. The tapped cell and its surrounding 3×3 area are excluded, giving a guaranteed empty first opening.
- Reveal and Flag are explicit modes. This avoids making the main action depend on long-press timing.
- Revealed numbers support chording when adjacent flag count matches the clue. Incorrect flags can still cause a mine hit, as in classic Minesweeper.
- Empty areas expand using iterative flood fill. A mine hit reveals the layout; opening every safe cell wins.
- The Expert board is horizontally scrollable and uses 42dp cells. Phones pan horizontally; larger tablets expose more columns at once.
- The clock starts with the first reveal. Best clear times and win counts are stored locally; Auto Save controls active-board persistence.

## Engine and persistence

`MinesweeperEngine` is pure Java and deterministic for a given seed and first-click location. It implements neighbour counting, iterative flood fill, flag counting, chording, win/loss, restart and versioned serialization.

Save format: `MNS1|difficulty|seed|rows|columns|mines|initialized|gameOver|won|firstClick|explodedIndex|safeRevealed|minesBits|revealedBits|flagsBits`. Restore checks preset dimensions, bitset lengths, mine totals and terminal-state consistency.

`MinesweeperStore` uses its own SharedPreferences file for the active board/time, fastest clear time and win count.

## Screen, route and sound integration

`MinesweeperGameScreen` is registered in `ArcadeActivity` and `ArcadeNavigator`. It provides reveal/flag modes, scroll/pan for Expert, custom accessibility actions and lifecycle-aware timer/save/shutdown handling. Its custom board view measures itself from the active grid dimensions and uses a software-rendering fallback scoped to that view; this addresses the reported blank playfield without changing the other games' HWUI path. The shared Mochi companion reacts to gameplay events.

The game uses the CC0 *Dark Woods Loop* by beardalaxy (OpenGameArt) and four curated PlinkFX OGG runtime effects by Maximilian Feix (CC0-1.0) for reveal, flag, mine hit and board cleared. The earlier procedural WAV extracts remain first-pass source/reference files and are not parallel runtime effects. Exact source/runtime paths, licences and hashes are recorded in `assets/audio/music/manifest.json` and `assets/audio/runtime-sfx/manifest.json`. The shared audio controller controls route playback, volume, focus and lifecycle.

## Physical-device acceptance

- Test each preset and first-click positions at edges/corners to confirm the 3×3 safe opening and flood fill.
- Review Expert board panning, touch accuracy, large text, TalkBack actions and focus order on phone/tablet.
- Verify timer, Auto Save on/off, saved-instance restoration and best-time/win records.
- Audition *Dark Woods Loop* and all four event effects at normal/low volume, including audio-focus and route transitions.
