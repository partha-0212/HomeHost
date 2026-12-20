# Mochi Hub — staged sound-effects library

**Status:** The original 70-effect ZIP remains a source/staging archive and is not wired directly to playback (the ZIP itself is not loaded by the app). Selected shared Soft Arcade cues, the Mochi startup puff, 4096 effects and Maze effects are installed as Android raw resources and used by `MochiAudioController`. Effects for Tetris, Snake, Sudoku and Minesweeper are also copied into Android raw resources and preloaded with event APIs; they remain dormant until their respective game modules exist. J.A.R.V.I.S., Cute Mode and other Nerds Only sound families remain staged for their later theme/functionality goals.

## Included

`SFX-Library-CC0.zip` is the original, procedurally synthesised SFX collection. It contains 70 short WAV assets, grouped by semantic family:

- `soft-arcade/`: 12 sounds
- `cute-mode/`: 12 sounds
- `jarvis/`: 11 sounds
- `loading/`: 3 sounds
- `games/4096/`: 6 sounds
- `games/maze/`: 2 sounds
- `games/tetris/`: 3 sounds
- `games/snake/`: 3 sounds
- `games/sudoku/`: 3 sounds
- `games/minesweeper/`: 4 sounds
- `nerds-only/`: 11 sounds

Technical format: mono, 24 kHz, 16-bit PCM WAV. These are compact integration masters; they can later be listened to, gain-matched, trimmed and converted to OGG for runtime packaging.

## Sound identity

- **Soft Arcade:** subtle everyday taps, selects, toggles, open/close, confirmation and non-urgent status.
- **Cute Mode:** warm pops, boops, mallet-like confirms, sparkles, Mochi wink, rubber boings and original comic stingers. The comic effects are generic procedural cues, not ripped movie/TV/meme clips.
- **J.A.R.V.I.S.:** restrained relay clicks, scanner sweeps, access states, charge, boot, ready and data cues. It is not a pitch-shifted Cute Mode set.
- **Loading:** finite startup accents for the existing Mochi welcome and a distinct J.A.R.V.I.S. boot sequence.
- **Game effects:** event-level cues for 4096, Maze, Tetris, Snake, Sudoku and Minesweeper.
- **Nerds Only:** pairing, camera/mic state, message, call pulse, transfers, connection and security events.

## Licence and authorship

The included WAVs were created from simple oscillators, pitch envelopes and generated noise for this project. No samples, sound fonts, third-party recordings, voices, recognisable copyrighted melodies or generative-audio model outputs were used. The included original sounds are dedicated under **CC0 1.0**; see [LICENSE-CC0-1.0.md](LICENSE-CC0-1.0.md).

The `SOURCES-AND-EXPANSIONS.md` file records additional external CC0 packs and previously owner-approved music/theme sources. Those third-party binaries are not represented as bundled here unless explicitly listed in the manifest.

## Important boundaries

- The bundle is a curated **staging library**, not the final selected playback map. Some cues are intentionally alternatives; the owner should audition them on the tablet, phones and headphones before integration.
- No automatic looping or autoplay is implied. Incoming calls/OS notifications must use Android notification-channel policies, not an arbitrary app SoundPool loop.
- Background music is not included in this SFX ZIP. The six-game music source mapping remains in the sound asset register; paid pack archives are not copied into this public repository.
- The source ZIP is not loaded by the app. Selected runtime copies are listed in `runtime-manifest.json`. Future-game effect copies are bundled and preloaded but do not play until their gameplay modules exist; Nerds Only theme/functionality sounds remain staged until those goals.


## Selected game music masters

Five selected CC0 game-specific tracks are listed under [`music/`](music/README.md) and copied into Android `res/raw`. Current playable music is active for 4096 (*Quiet Gears*) and Maze (*Moonwell Glade*); Tetris (*Peak Performance*), Snake (*Harmony in the Mists*) and Minesweeper (*Dark Woods Loop*) are bundled and mapped, ready for their future game modules. Sudoku's paid track remains pending acquisition.
