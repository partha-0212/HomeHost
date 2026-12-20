# Mochi Hub — staged sound-effects library

**Status:** The original 70-effect Mochi Hub ZIP remains a source/staging archive. The runtime combines the original Soft Arcade UI cues, 4096/Maze effects and selected community CC0 game effects from Kronbits. Thirteen Kronbits WAVs are installed for Tetris, Snake, Sudoku and Minesweeper; two Maze effects and the six 4096 merge/game cues remain original Mochi Hub assets. J.A.R.V.I.S., Cute Mode and other Nerds Only sound families remain staged for their later theme/functionality goals.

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

The original 70-effect ZIP is preserved as a source/staging archive and is not loaded directly by the app. The 70 WAVs inside that archive were created from simple oscillators, pitch envelopes and generated noise for this project. They are dedicated under **CC0 1.0**; see [LICENSE-CC0-1.0.md](LICENSE-CC0-1.0.md). Separate selected community assets are identified individually in the game-effects and music manifests; they are not represented as original Mochi Hub creations.

The `SOURCES-AND-EXPANSIONS.md` file records additional external CC0 packs and previously owner-approved music/theme sources. Those third-party binaries are not represented as bundled here unless explicitly listed in the manifest.

## Important boundaries

- The bundle is a curated **source/staging library**, not the runtime playback map. Selected effects are installed separately; unused cues remain optional alternatives and are not loaded just because they are present.
- No automatic looping or autoplay is implied. Incoming calls/OS notifications must use Android notification-channel policies, not an arbitrary app SoundPool loop.
- Background music is not included in this SFX ZIP. The six-game music source mapping remains in the sound asset register; paid pack archives are not copied into this public repository.
- The source ZIP is not loaded by the app. Selected runtime copies and event roles are listed in `runtime-manifest.json`. The 13 Kronbits game-effect WAVs are individual CC0 extracts, not the full 98 MB archive. The selected Tallbeard *Puzzle Pieces* OGG replaces Sudoku's previous *Slow Stride* track. Nerds Only theme/functionality sounds remain staged until those goals.


## Selected game music masters

Six distinct CC0 game-specific tracks are listed under [`music/`](music/README.md), copied into Android `res/raw` and mapped to their own playable game routes: 4096 (*Quiet Gears*), Maze (*Moonwell Glade*), Tetris (*Peak Performance*), Snake (*Harmony in the Mists*), Sudoku (*Puzzle Pieces*) and Minesweeper (*Dark Woods Loop*).


## Community audio refresh

The 13 game-event effects selected from Kronbits' [200 Free SFX](https://kronbits.itch.io/freesfx) pack are CC0 1.0 and are listed with their precise source filenames and hashes. Sudoku's *Puzzle Pieces* track is selected from Abstraction / Tallbeard Studios' [Three Red Hearts Chiptune](https://tallbeard.itch.io/three-red-hearts-prepare-to-dev), also CC0 1.0. The full third-party packs are not included. See [community research](../../docs/audio/COMMUNITY-ASSET-RESEARCH.md) and [selected extracts](community/README.md).
