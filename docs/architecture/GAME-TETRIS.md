# Goal 08 — Tetris: Mochi Block Party

**Status:** Native module implemented and CI-verified in PR #22; owner device review pending.
**Route:** `ArcadeNavigator.GameId.TETRIS`  
**Runtime:** Pure-Java seven-bag rules engine, Canvas board, device-local SharedPreferences store.  
**Dependencies:** No external game engine, sprite pack or Gradle dependency.

## Gameplay contract

- Classic 10 × 20 well and all seven tetrominoes (I, O, T, S, Z, J, L).
- Seven-bag piece generation prevents long droughts and keeps each bag fair.
- Left/right movement, clockwise and counter-clockwise rotation, collision-safe wall kicks, soft drop, hard drop and one-piece hold.
- A ghost piece previews the landing position. The next queue previews upcoming pieces.
- Full rows clear together. Score follows the familiar 100/300/500/800 base for one through four lines, multiplied by the current level. Soft drop awards one point per cell; hard drop awards two.
- Every ten cleared lines raises the level and shortens the gravity interval. Chill, Standard and Fast are backed by the existing Tetris difficulty setting.
- The stack locks when a piece can no longer descend. Any new piece that cannot spawn ends the game.
- Pause/resume, restart and game-over/retry are real state transitions, not handoff placeholders.

## Controls and accessibility

- The board accepts tap-to-rotate and swipe left/right/down/up for movement, soft-drop and hard-drop.
- Visible focusable controls expose left/right, both rotations, hold, soft drop and hard drop with 48dp minimum targets.
- The board exposes matching TalkBack custom actions and a spoken summary of the stack, active piece and level.
- Reduced Motion and the existing Tetris Game animations preference suppress press/bounce and board-state motion while leaving rules and controls unchanged.
- Board and preview artwork are native Canvas drawing; no bitmaps or downloaded sprites are required.

## State and privacy

- Engine state is pure Java and serialized in a versioned `TETRIS1` format, including board, falling piece, rotation, hold, next queue, score, level, pause/game-over state and deterministic randomizer continuation.
- Active game state lives only in the private `mochi_tetris_game` preferences file and follows the global Automatic saves preference.
- Personal best scores are local per difficulty and remain saved even with automatic board saves disabled.
- Activity recreation retains the exact engine state through Android saved-instance state, independent of the autosave preference.
- No account access, network calls, cloud sync, analytics or device-control permission is used.

## Audio and companion

- `Peak Performance` is the selected CC0 loopable soundtrack. It starts only while the Tetris module is open and uses the existing global/game-specific music level, mute, audio-focus and lifecycle policy. Device acceptance must confirm the audible loop seam.
- `tetris_block_land.ogg`, `tetris_line_clear.ogg` and `tetris_level_up.ogg` are the curated PlinkFX runtime cues on the shared game-effects bus. The similarly named first-pass procedural WAV extracts remain under `assets/audio/games/tetris/` for provenance/reference only and are not parallel runtime effects.
- Mochi uses the dedicated Tetris copy bank for game start, piece landing, line clears, four-line clears, high-stack warnings and level-ups.

## Automated acceptance

`TetrisEngineTest` covers seven-bag fairness, movement bounds, rotations/wall kicks, soft/hard drop, hold limits, 1–4 line scoring, level/gravity progression, pause/resume, exact save/restore and malformed state rejection. The source validator checks route wiring, store/autosave boundaries, settings, accessible controls, sound events and docs.

CI runs source/resource validation, JVM tests and a fresh debug APK build. Real-device review remains necessary for board scale, touch feel, TalkBack actions, gravity cadence, soundtrack balance and lifecycle pause/resume.
