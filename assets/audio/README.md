# Mochi Hub — staged sound-effects library

**Status:** Created and staged only. This library is not wired to playback: no runtime playback, SoundPool, notification channel or music player uses these files.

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
- Nothing in this folder is currently played by the app. Integration remains a separate, explicitly accepted goal.


## Selected game music masters

Four selected CC0 game-specific background tracks are staged separately under [`music/`](music/README.md). They are not part of the SFX ZIP and are not yet wired into playback. Sudoku's paid track remains pending acquisition.
