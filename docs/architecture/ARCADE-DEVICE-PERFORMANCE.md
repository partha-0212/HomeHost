# Arcade device-performance profile

**Status:** Source-level optimisations and Android CI verification are in place; physical-device profiling and playback acceptance remain pending.  
**Date:** 2026-12-20

## Target hardware envelope

The game layer is tuned for the lowest-memory configurations of the two intended devices, not only their higher-storage/RAM variants.

| Device | Processor | Display | Memory variants used as design envelope |
|---|---|---|---|
| Samsung Galaxy M06 5G | MediaTek Dimensity 6300 | 720 × 1600 HD+, up to 90 Hz | 4 GB baseline; 6 GB variant |
| Original Xiaomi Redmi Pad | MediaTek Helio G99 | 2000 × 1200, 10.61 in, up to 90 Hz | 3 GB baseline; 4 GB / 6 GB variants |

Sources: [Samsung Galaxy M06 5G specifications](https://www.samsung.com/in/smartphones/galaxy-m/galaxy-m06-5g-black-128gb-sm-m066bzkgins/), [Samsung launch specification](https://news.samsung.com/in/samsung-launches-galaxy-m16-5g-and-galaxy-m06-5g-in-india-with-refreshed-design-and-monster-performance), [Xiaomi Redmi Pad specifications](https://www.mi.com/in/product/redmi-pad/specs/).

## Runtime rules

- Keep the six games as lightweight native Android View/Canvas modules. No game-engine dependency or background rendering loop is required.
- Use Android's normal hardware-accelerated Canvas/HWUI path by default. The Minesweeper board is a deliberate exception: its bounded custom grid view uses a local `LAYER_TYPE_SOFTWARE` fallback to avoid the blank playfield reported on the Redmi Pad. Do not apply that fallback to other game screens.
- Do not set `largeHeap`. The game layer should remain within the normal app heap and coexist with the existing HomeHost host/transport code.
- Redraw boards only on input, game-state changes or intentional short animations. Sudoku and Minesweeper clocks update once per second; Snake and Tetris use difficulty/level-specific game ticks rather than a continuous animation loop.
- Sudoku puzzle creation (solution fill plus uniqueness-preserving clue removal) runs on a single cancellable background worker at Android background priority. The UI thread only receives the finished model; lifecycle/route changes interrupt the search.
- Keep per-frame/per-cell rendering allocation-free where practical. Tetris and Snake use Canvas float-coordinate overloads instead of allocating a new `RectF` for every rendered cell. Maze keeps one reusable arrow-head `Path` per board view.
- Cache `Paint`, `RectF` and `Path` objects as view fields where they are reused. Avoid bitmap snapshots or full-screen software caches for simple vector boards.
- Keep the existing shared audio design: bounded UI/game `SoundPool` streams, asynchronous `MediaPlayer` preparation for one active game soundtrack, audio-focus handling and lifecycle pause/release.
- Preserve reduced-motion, large-text, accessibility and touch-size behaviour. Performance tuning must not remove TalkBack actions, visible focus, safe touch targets, autosave, or phone/tablet layouts.

## Device-specific presentation

- The M06's 720p display is the narrow/low-resolution layout baseline. Keep essential game controls above the fold where possible and scale Canvas boards from measured view bounds and density rather than raw pixels.
- The Redmi Pad's 2000×1200 panel should use the existing adaptive wide-screen layout and avoid expanding every game board or text size solely because there is more physical space.
- Minesweeper Expert remains a scrollable 16×30 grid. Its 42dp cells preserve a usable hit area; narrow phones scroll horizontally, while the tablet naturally exposes more columns at once.
- Do not lock either device to 90 Hz. Android's display refresh policy remains user/system controlled; game loops stay tied to game-state timing.

## Automated release gates

1. `scripts/validate-source.py` checks the hardware-accelerated rendering baseline and prevents reintroduction of per-cell `RectF` allocations in Tetris/Snake and per-draw Maze `Path` allocation.
2. `scripts/validate-game-assets.py` checks provenance, source/runtime byte identity, hashes and audio media signatures.
3. `gradle -p android --no-daemon testDebugUnitTest assembleDebug` runs the JVM tests, compiles app/test code and assembles the real debug APK in CI.

## Acceptance boundary

CI confirms code/resource consistency, JVM logic and APK assembly. It does not measure frame pacing, thermal behaviour, battery drain, touch latency, speaker/headphone loudness or real TalkBack navigation. Those need hands-on testing on the Galaxy M06 5G and original Redmi Pad; no hardware benchmark is claimed here.
