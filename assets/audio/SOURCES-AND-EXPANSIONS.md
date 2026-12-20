# External sound-source index and expansion candidates

This is a provenance index. The original procedural SFX masters are in `SFX-Library-CC0.zip`; four selected third-party CC0 game-music tracks are separately staged in `assets/audio/music/` with exact hashes. Third-party source archives are not represented as bundled.

## Open CC0 effects found during acquisition research

| Source | What it contains | Licence / terms checked | Repository status |
|---|---|---|---|
| [PlinkFX — Maximilian Feix](https://github.com/maximilianfeix/plinkfx) (curated via [Free SFX Library](https://github.com/Robj1925/free-sfx-library)) | 2,192 game/app effects including UI, merge/combo, pickups, piece locks, line clears, level-ups, puzzle solved, impacts and explosions; OGG + WAV | CC0 1.0 for sound files; no attribution required; licence file checked and copied into this repository. | **33 individual OGG effects integrated** into Android `res/raw`; whole pack not bundled. |
| [Pocket Blips — Sheetwise Studio](https://sheetwise.itch.io/pocket-blips-sfx) | 100 short UI/game SFX across click, confirm, error, notification, toggle, pickup, jump, hit, power-up and transition categories; WAV + OGG; about 5.4 MB | CC0 1.0; creator states commercial/non-commercial use, editing and redistribution; no attribution required. Page states sounds are synthesised rather than sampled. | Source recorded; third-party ZIP not bundled. |
| [Cartoon SFX: Pops, Bubbles, Boings & Slide Whistles — Qvantor](https://qvantor.itch.io/cartoon-sfx-pops-bubbles-boings-slide-whistles) | 30 effects including pops, eye blink/wink, bubbles, boings, slide whistles, falls, squeaky toy and clown horn; WAV 48 kHz/24-bit stereo + OGG; ZIP about 12 MB | CC0 1.0; free for commercial use, edits and shipping; credit optional. Creator states presets are rendered by the Chisper synth; no recordings. | Source recorded; third-party ZIP not bundled. |
| [800 Free Game Sound Effects — untamedpixels](https://untamedpixels.itch.io/gamesoundeffects) | Broad 800-effect library including UI, impacts, pickups, environment and machinery; 48 kHz/16-bit stereo WAV; ZIP about 252 MB | CC0 1.0 Universal; source says redistribution is allowed and includes a `LICENSES.txt` identifying source contributors. | Not bundled: very large and broader than this app's curated requirements. |

## Music sources already approved in the project sound register

- **4096 — Quiet Gears:** [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), CC0, pack reserved for 4096.
- **Maze — Moonwell Glade:** [Rune Halls — sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0.
- **Tetris — Peak Performance:** [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0.
- **Snake — Harmony in the Mists:** [Tsorthan Grove / OpenGameArt](https://opengameart.org/content/harmony-in-the-mists), CC0; source offers a 23.4 MB loop FLAC.
- **Sudoku — Reading track:** [Quiet Hours — CSAF](https://csaf.itch.io/quiet-hours), approved source is paid; do not copy its paid pack into the repository. Exact track/stem remains an acquisition-time choice.
- **Minesweeper — Dark Woods Loop:** [beardalaxy / OpenGameArt](https://opengameart.org/content/dark-woods-loop), CC0; source offers a 686.7 KB OGG loop.

## Separate paid theme-pack sources — not bundled

- **J.A.R.V.I.S.:** [Sci-Fi UI & Hologram SFX — Lowbit Lab](https://lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds). Owner-approved source in the sound register; paid pack and its raw archive are not copied here.
- **Cute Mode:** [Bubble Mallet UI SFX — Eight Lanes Co.](https://eightlanesco.itch.io/bubble-mallet-ui-sfx). Owner-approved source in the sound register; paid pack and its raw archive are not copied here.

The public repository must not include paid source archives or preview files without the creator's redistribution permission. When later acquired for runtime use, select only the permitted individual files, retain their notices and hashes, and record the exact licence/version.


## Individually staged game background tracks

The four selected music files (Maze, Tetris, Snake and Minesweeper) are committed individually under [`music/`](music/README.md), not as source archives. Their creator, source URL, licence, source filename, final repository path and SHA-256 are recorded in [`music/manifest.json`](music/manifest.json). Sudoku's approved *Quiet Hours* pack is paid and remains external until purchase is explicitly authorised.


## Integrated game/UI SFX — PlinkFX

The shared UI and six game modules now use 33 individually selected PlinkFX OGG effects from the CC0 sound library above. Only those runtime-ready files are copied into Android resources. The curated files, exact upstream paths, SHA-256 values, Git blob checksums, byte counts and durations are in [`runtime-sfx/manifest.json`](runtime-sfx/manifest.json); the corresponding source licence is in [`licenses/plinkfx/LICENSE-SOUNDS.txt`](licenses/plinkfx/LICENSE-SOUNDS.txt). This replaces the previous first-pass runtime WAV sounds, not the six separately selected background tracks or the independent paid J.A.R.V.I.S./Cute Mode sources.
