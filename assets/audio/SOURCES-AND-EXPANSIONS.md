# External sound-source index and expansion candidates

This is a provenance index. The original procedural SFX masters are in `SFX-Library-CC0.zip`; selected community CC0 game effects and six individually selected CC0 game tracks are recorded in the asset manifests. Third-party source archives are not represented as bundled.

## Open CC0 effects found during acquisition research

| Source | What it contains | Licence / terms checked | Repository status |
|---|---|---|---|
| [Pocket Blips — Sheetwise Studio](https://sheetwise.itch.io/pocket-blips-sfx) | 100 short UI/game SFX across click, confirm, error, notification, toggle, pickup, jump, hit, power-up and transition categories; WAV + OGG; about 5.4 MB | CC0 1.0; creator states commercial/non-commercial use, editing and redistribution; no attribution required. Page states sounds are synthesised rather than sampled. | Source recorded; third-party ZIP not bundled. |
| [Cartoon SFX: Pops, Bubbles, Boings & Slide Whistles — Qvantor](https://qvantor.itch.io/cartoon-sfx-pops-bubbles-boings-slide-whistles) | 30 effects including pops, eye blink/wink, bubbles, boings, slide whistles, falls, squeaky toy and clown horn; WAV 48 kHz/24-bit stereo + OGG; ZIP about 12 MB | CC0 1.0; free for commercial use, edits and shipping; credit optional. Creator states presets are rendered by the Chisper synth; no recordings. | Source recorded; third-party ZIP not bundled. |
| [800 Free Game Sound Effects — untamedpixels](https://untamedpixels.itch.io/gamesoundeffects) | Broad 800-effect library including UI, impacts, pickups, environment and machinery; 48 kHz/16-bit stereo WAV; ZIP about 252 MB | CC0 1.0 Universal; source says redistribution is allowed and includes a `LICENSES.txt` identifying source contributors. | Not bundled: very large and broader than this app's curated requirements. |

## Music sources already integrated in the six-game runtime

- **4096 — Quiet Gears:** [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), CC0, pack reserved for 4096.
- **Maze — Moonwell Glade:** [Rune Halls — sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0.
- **Tetris — Peak Performance:** [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0.
- **Snake — Harmony in the Mists:** [Tsorthan Grove / OpenGameArt](https://opengameart.org/content/harmony-in-the-mists), CC0; source offers a 23.4 MB loop FLAC.
- **Sudoku — Puzzle Pieces:** [Three Red Hearts Chiptune — Abstraction / Tallbeard Studios](https://tallbeard.itch.io/three-red-hearts-prepare-to-dev), CC0 1.0; the selected OGG is bundled individually. The previously considered paid Quiet Hours pack was never purchased or copied.
- **Minesweeper — Dark Woods Loop:** [beardalaxy / OpenGameArt](https://opengameart.org/content/dark-woods-loop), CC0; source offers a 686.7 KB OGG loop.

## Separate paid theme-pack sources — not bundled

- **J.A.R.V.I.S.:** [Sci-Fi UI & Hologram SFX — Lowbit Lab](https://lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds). Owner-approved source in the sound register; paid pack and its raw archive are not copied here.
- **Cute Mode:** [Bubble Mallet UI SFX — Eight Lanes Co.](https://eightlanesco.itch.io/bubble-mallet-ui-sfx). Owner-approved source in the sound register; paid pack and its raw archive are not copied here.

The public repository must not include paid source archives or preview files without the creator's redistribution permission. When later acquired for runtime use, select only the permitted individual files, retain their notices and hashes, and record the exact licence/version.


## Individually staged game background tracks

The six selected music files are committed individually under [`music/`](music/README.md), not as source archives. Their creator, source URL, licence, source filename, final repository path and SHA-256 are recorded in [`music/manifest.json`](music/manifest.json).


## Community audio selected in the 2026-12-20 refresh

- **Game effects:** [200 Free SFX — Kronbits](https://kronbits.itch.io/freesfx), CC0 1.0, 4.8/5 from 64 ratings at research time. Thirteen individual 44.1 kHz WAVs are used for Tetris, Snake, Sudoku and Minesweeper. The 98 MB source archive is not included.
- **Sudoku music:** [Three Red Hearts Chiptune — Abstraction / Tallbeard Studios](https://tallbeard.itch.io/three-red-hearts-prepare-to-dev), CC0, 4.9/5 from 125 ratings at research time. Only Puzzle Pieces is bundled; the 44 MB pack is not included.
- **Reviewed, not activated:** [Interface SFX Pack 1 — ObsydianX](https://obsydianx.itch.io/interface-sfx-pack-1), CC0, 4.9/5 from 62 ratings. The inspected OGG cursor/confirm/back/error files each lasted six seconds and were too long for frequent UI taps, so the original short Soft Arcade cues remain.
- **Future music candidate, not activated:** [High Quality 16-bit RPG Music — HydroGene](https://hydrogene.itch.io/high-quality-16-bit-music), CC0, 5.0/5 from 44 ratings. The existing five non-Sudoku game tracks were retained because no more suitable track-by-track replacement was established in this pass.

The exact selected event/file mapping and selection rationale are in [Community Game and Audio Research](../../docs/audio/COMMUNITY-ASSET-RESEARCH.md).
