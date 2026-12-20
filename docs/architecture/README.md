# Architecture notes

## Current source boundaries

- `android/`: native Android host, foreground service, Firebase runtime, WebRTC transport, shared-storage access and notification history.
- `web/`: browser companion, authentication, multi-device discovery, remote file UI, notification history and browser call UI. The current client can select one registered Android device at a time; the planned J.A.R.V.I.S.-only portal goal will make access to both phones simpler and more polished.
- `config/`: checked-in templates only; runtime credentials and provider secrets must not be committed.
- `scripts/`: static source validation.

## Design foundations

- [Arcade design system](ARCADE-DESIGN-SYSTEM.md) — Soft Arcade tokens, component and layout rules, motion, typography and accessibility.
- [4096 game module](GAME-4096.md) — rules engine, local persistence, difficulty mapping, input and acceptance tests.
- [Maze game module](GAME-MAZE.md) — Amaze GO-style arrow-clearance rules, deterministic solvable level generation, native Canvas input, local persistence, accessibility and acceptance tests.
- [Tetris game module](GAME-TETRIS.md) — tetromino engine, seven-bag generation, rotation, wall kicks, scoring, speed progression, persistence and accessible controls.
- [Snake game module](GAME-SNAKE.md) — deterministic grid rules, collision semantics, speed progression, save validation, canvas controls, audio and companion events.
- [Sudoku game module](GAME-SUDOKU.md) — unique-solution puzzle generation, pencil notes, hints, mistake checks, local records and accessible board input.
- [Minesweeper game module](GAME-MINESWEEPER.md) — safe first reveal, flood fill, flags, chording, scrollable expert board, local records and accessible controls.
- [Arcade device-performance profile](ARCADE-DEVICE-PERFORMANCE.md) — low-memory phone/tablet baseline, hardware-accelerated drawing rules and release-verification boundaries.
- [Mochi startup welcome](MOCHI-STARTUP-WELCOME.md) — staged open-eyed greeting, live typewriter reveal, final wink, local warm-up and Android service-start boundaries.
- [Mochi cross-game companion](MOCHI-COMPANION.md) — shared local reaction bank, floating buddy, board-relative sizing and placement/trigger contract for all six games.
- Android resource tokens under `android/app/src/main/res/values/` define semantic colours, dimensions and motion durations. They are consumed by the current six-game arcade and ordinary Settings.
- [Sound asset register](../audio/SOUND-ASSET-REGISTER.md), [community game/audio research](../audio/COMMUNITY-ASSET-RESEARCH.md) and [haptic/motion map](../audio/HAPTIC-AND-MOTION-MAP.md) define interaction-feedback semantics and asset provenance. The original Mochi Hub CC0 SFX bundle is preserved under [assets/audio](../../assets/audio/README.md); selected Kronbits CC0 effects are integrated in Tetris, Snake, Sudoku and Minesweeper, while the original 4096 merge progression and Maze effects remain in place.
- [J.A.R.V.I.S. web control portal](WEB-CONTROL-PORTAL.md) records how the third-phone browser client builds on the existing Firebase/WebRTC architecture.

## Current game-layer state

The six public arcade games — 4096, Maze, Tetris, Snake, Sudoku and Minesweeper — are implemented on `main`, with navigation, local saves/records, per-game preferences, shared sound routing and gameplay tests. The protected Nerds Only device-control area, two-device pairing, durable messages/calls, home monitoring and the third-phone browser portal remain separate future milestones.

Automated source/resource/JVM validation and a debug APK build have passed. The 2026-12-20 community audio refresh changes 13 event SFX and Sudoku's CC0 music source; its file provenance and Android resource mapping are validated separately. Physical-device visual, touch, accessibility, thermal/battery and audio acceptance on the Redmi Pad and Samsung Galaxy M06 5G remains a real-device check; CI does not claim it.

- [Game resource handoff](GAME-RESOURCE-HANDOFF.md) — the selected icons, effects and music sources for the six-game library, with target-device playback acceptance still outstanding.
