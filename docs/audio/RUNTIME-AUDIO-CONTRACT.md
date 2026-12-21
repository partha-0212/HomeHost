# Mochi Hub runtime audio contract

All public arcade UI and game audio must use `MochiAudioController`. Game screens must not create their own `SoundPool` or `MediaPlayer` instances.

## Shared playback rules

- Shared UI effects use the **Interface sounds** volume.
- Gameplay effects use **Game effects** multiplied by the current game's `effects_volume` preference.
- Background music uses **Game music** multiplied by the current game's `music_volume` preference.
- Global mute overrides every in-app audio bus.
- Only one game soundtrack plays at a time. It starts when a playable game route opens, loops, fades during route changes, respects Android audio focus, and pauses when the Activity backgrounds.
- No music autoplays on the arcade home screen.
- Do not stack generic UI taps over a distinct gameplay effect or route in-app effects into Android OS notification channels.

## Runtime asset families

The shared controller uses two independent four-stream `SoundPool` instances for short UI and gameplay effects. The runtime SFX selection is **33 individually curated PlinkFX OGG files**, all CC0 1.0, mono 48 kHz. The full upstream pack is not bundled. Exact source paths, file sizes, SHA-256 hashes, upstream Git blob identities, durations and format details are recorded in `assets/audio/runtime-sfx/manifest.json`.

| Runtime family | Coverage |
|---|---|
| Shared Soft Arcade UI | 12 short cues: tap, select, toggle on/off, confirm, cancel, invalid, panel open/close, swipe, notification and success |
| 4096 | Tile slide, small/large merge, undo, victory and no-moves |
| Maze | Step and goal reached |
| Tetris | Piece lock, line clear and level up |
| Snake | Food pickup, growth and wall collision |
| Sudoku | Cell selection, invalid entry and solved |
| Minesweeper | Reveal, flag, mine hit and board cleared |
| Mochi startup | Separate original Mochi Hub CC0 startup puff WAV |

The 15 first-pass procedural game-effect WAVs and the 70-file source archive remain preserved as reference/staging assets. They are not loaded as parallel runtime effects.

## 4096 merge voice

After a successful merge call `MochiAudioController.play4096Merge(context, engine.lastMergedValue())`. `lastMergedValue()` is the greatest tile produced during that move, so smaller simultaneous merges cannot mask the most rewarding merge.

For a merged tile value `v = 2^n`, `v >= 4`:

- Doubling steps: `d = n - 2`.
- Playback rate: `min(1.65, 0.82 + 0.075d)`.
- Intensity multiplier: `min(1.0, 0.70 + 0.030d)`.
- Use the light merge sample below 256 and the heavier merge sample from 256 upward.

Every doubling gets its own rising voice until the bounded cap. The gain remains within SoundPool limits. Invalid/non-merge values are ignored.

## Six-game event integration

All event methods below are connected to the corresponding gameplay paths, rather than merely preloaded.

| Game | Live event methods |
|---|---|
| 4096 | `play4096Slide`, `play4096Merge`, `play4096Undo`, `play4096Victory`, `play4096NoMoves` |
| Maze | `playMazeBlocked`, `playMazeStep`, `playMazeGoalReached` |
| Tetris | `playTetrisBlockLand`, `playTetrisLineClear`, `playTetrisLevelUp` |
| Snake | `playSnakeFoodPickup`, `playSnakeGrowth`, `playSnakeWallBump` |
| Sudoku | `playSudokuCellSelect`, `playSudokuInvalid`, `playSudokuSolved` |
| Minesweeper | `playMinesweeperReveal`, `playMinesweeperFlag`, `playMinesweeperMineHit`, `playMinesweeperBoardCleared` |

## Music routing

Six distinct CC0 soundtracks are mapped to their own playable game routes:

| Game | Track |
|---|---|
| 4096 | Quiet Gears |
| Maze | Moonwell Glade |
| Tetris | Peak Performance |
| Snake | Harmony in the Mists |
| Sudoku | Slow Stride |
| Minesweeper | Dark Woods Loop |

The soundtrack mapping and source provenance are recorded in `assets/audio/music/manifest.json`. The Sudoku track is the selected CC0 *Slow Stride* loop; no paid pack is required. Track selection is not inferred from the game title and each game retains its own source/creator.

## Validation and acceptance

CI validates the SFX manifest's unique 33-file inventory, CC0/source paths, hashes, Git blob identities, OGG signatures, music files, game-event wiring, merge-profile bounds, volume composition and controller lifecycle hooks.

CI cannot assess subjective sound quality or physical speaker behaviour. Owner acceptance must still audition all six music loops, the event families and 4096's doubling ladder on the Galaxy M06 5G and Redmi Pad speakers/headphones. Check low/normal volume, global mute, per-game overrides, loop seams, audio-focus interruptions and background/resume behaviour. Record any hardware-specific issues before marking the arcade fully accepted.


## Nerds Only theme audio

The protected themes have a deliberately separate audio path from the public Soft Arcade/game controller. Each dashboard owns a short-effect SoundPool for its own click responses. The feature module starts each entry cue from the corresponding transition dialog, before the dashboard Activity takes over.

| Theme | Touch response | Entry sequence |
|---|---|---|
| J.A.R.V.I.S. | A soft sci-fi tick for ordinary controls and a distinct digital two-tone response for workspace/navigation selection. | A dedicated boot-up phrase starts with Warp Drive. |
| Cute Mode | A tiny rounded mouth-pop for cards, navigation and actions. | Music-box welcome followed by a bright bell/sparkle finish with the Mochi entry animation. |

These theme paths read the existing device-local mochi_hub_settings preferences. master_mute is the master override; nerds_feedback is the protected-area feedback level (default 40%). No public arcade music/game-effects preference is reused as a substitute for the theme volume. The theme modules do not depend on the public-arcade MochiAudioController.

The entry clips are bundled in the feature module so they can play at the start of the existing animations, before either dashboard Activity is launched. Each theme's touch cues are bundled in its own module. All six files play from local resources without network access. Exact source metadata, byte sizes and Git blob SHA-1 identities are in assets/audio/theme-sfx/manifest.json; courtesy credits and the boot cue's underlying CC-BY attribution are in assets/audio/theme-sfx/THIRD-PARTY-NOTICES.md.

Touch audio is emitted only from actual click listeners, not from view invalidation, status-feed updates or animation callbacks. Repeated rapid taps are throttled. Theme SoundPools stop active streams when their dashboard Activity leaves the foreground. The process-scoped transition pool allows an entry cue to finish naturally across the transition-to-dashboard handoff.


### Theme sound output routing (2026-12-21 correction)

The six protected-theme cues use `AudioAttributes.USAGE_GAME` with `CONTENT_TYPE_SONIFICATION`. This intentionally routes the sound-effects path to Android's media/game volume rather than the system-sound stream used by `USAGE_ASSISTANCE_SONIFICATION`. Android's audio-attribute mapping distinguishes those streams; on devices where system sounds are muted or set very low, the prior usage could make theme audio inaudible even while media volume was raised. See the [Android AudioAttributes reference](https://developer.android.com/reference/android/media/AudioAttributes) and [AOSP audio-attribute routing table](https://source.android.com/docs/core/audio/attributes).

The Nerds Only entry point and both theme dashboards set the Activity volume-control stream to `STREAM_MUSIC`, so the hardware volume keys adjust the stream the sounds actually use. The dedicated `nerds_feedback` preference remains the app-level gain control, and global mute remains the master override. Relative sample gains are raised to a more audible mix while retaining the user's own feedback slider.
