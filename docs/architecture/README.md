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
- [Mochi startup welcome](MOCHI-STARTUP-WELCOME.md) — staged open-eyed greeting, live typewriter reveal, final wink, local warm-up and Android service-start boundaries.
- [Mochi cross-game companion](MOCHI-COMPANION.md) — shared local reaction bank, floating buddy, board-relative sizing and placement/trigger contract for all six games.
- Android resource tokens under `android/app/src/main/res/values/` define semantic colours, dimensions and motion durations. They remain inactive until the arcade shell is introduced as a complete UI.
- [Sound asset register](../audio/SOUND-ASSET-REGISTER.md) and [haptic/motion map](../audio/HAPTIC-AND-MOTION-MAP.md) define interaction-feedback semantics and asset provenance. The original CC0 SFX bundle lives under [assets/audio](../../assets/audio/README.md); selected effects for 4096, Maze, Tetris and Snake are wired to actual gameplay events.
- [J.A.R.V.I.S. web control portal](WEB-CONTROL-PORTAL.md) records how the third-phone browser client builds on the existing Firebase/WebRTC architecture.

## Planned evolution

The game-first application shell and nested Android-style Settings are implemented. The 4096, Maze, Tetris and Snake modules are implemented; Sudoku and Minesweeper remain separate queued game goals. The protected device-control area will be introduced in later accepted goals. The two-device account/pairing model, durable message synchronisation, calls and home-monitoring service will remain distinct capabilities rather than being mixed into the launcher or game code. The future third-phone browser portal will reuse the current Firebase authentication/signalling and WebRTC paths, not replace them.

No future capability should be described as implemented until its code, permission flow, automated checks and real-device acceptance tests exist.

- [Queued-game resource handoff](GAME-RESOURCE-HANDOFF.md) — the selected icons, effects and music sources for the six-game library. Goals 06–09 have integrated four game modules; Sudoku and Minesweeper remain queued.
