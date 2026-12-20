# Community Game and Audio Research

**Reviewed:** 2026-12-20  
**Purpose:** Benchmark mature community implementations and replace project audio only when a specific free, compatible, better-fitting asset has a clear role.  
**Licensing rule:** Selected binaries must be freely obtainable and licensed for at least personal-project use. For inclusion in the public repository and Android application, the refresh prefers CC0 files whose licence explicitly permits modification and redistribution.

## 1. Community game references

These repositories were reviewed as design/quality references. No gameplay code, UI code, sprites, sound files or other binaries were copied from them into Mochi Hub.

| Game | Community project | Licence / public signal | Design ideas worth benchmarking |
|---|---|---|---|
| 4096 / 2048 | [uberspot/2048-android](https://github.com/uberspot/2048-android) | MIT; established Android implementation | Offline-first play, clear board feedback, simple score/progression and quick restart. |
| Tetris | [rohitneel123/jetpack-compose-tetris](https://github.com/rohitneel123/jetpack-compose-tetris) | MIT | Modern native UI architecture, animated board feedback, compact preview/hold information and cohesive retro presentation. |
| Snake | [mukeshsolanki/snake-game-android](https://github.com/mukeshsolanki/snake-game-android) | MIT | Readable grid, deliberate turn controls, classic rule clarity and mobile-first touch handling. |
| Sudoku | [kaajjo/LibreSudoku](https://github.com/kaajjo/LibreSudoku) | GPL-3.0; open source, but copyleft obligations apply to derivative redistribution | Pencil marks, candidate visibility, logical hints, undo/redo, difficulty and customisation. Reference only; no GPL code copied. |
| Minesweeper | [F-Droid: Minesweeper by joeld](https://f-droid.org/packages/com.joeld.minesweeper/) | Apache-2.0 listing | No-guess mode, custom boards, saved progress/statistics and configurable interaction. |
| Minesweeper | [lucasnlm/antimine-android](https://github.com/lucasnlm/antimine-android) | GPL-3.0 | No-guess board generation, alternate control styles and robust classic-game options. Reference only; no GPL code copied. |
| Maze | [mediamonks/tilt-game-android](https://github.com/mediamonks/tilt-game-android) | MIT; older tilt/physics example, not a direct arrow-clearance equivalent | Lightweight native input and board feedback. It is not a direct match for the current Amaze-style rules. |

The closest high-quality puzzle references are LibreSudoku and Antimine; their GPL licences are fine for studying ideas, but this refresh does not import their code. The native Java game engines and current UI remain the project's own implementation. The Maze search did not establish a clearly better, licence-verified implementation of the same line-of-sight arrow-clearance rules, so the existing Maze stays unchanged.

## 2. Audio sources: reputation, rights and fit

Ratings are snapshots from the source pages viewed on 2026-12-20. They are community signals, not proof of audible quality on Mochi Hub's target devices.

### Selected: Kronbits — 200 Free SFX

- Source: [Kronbits — 200 Free SFX](https://kronbits.itch.io/freesfx)
- Public listing: 223 WAV files across 41 categories; 4.8/5 from 64 ratings at review time.
- Rights: the pack declares CC0 1.0 and permits personal and commercial project use; attribution is not required.
- Download: free zero-price option; the 98 MB pack itself is not committed.
- Selection: 13 individual 44.1 kHz / 16-bit PCM WAVs, copied byte-for-byte into the source asset tree and Android raw resources. The 15-effect project inventory is now 13 Kronbits effects plus the two original Maze effects. 4096's six-event family remains untouched because its merge samples are dynamically pitched and scaled according to the greatest tile merged.

| Game | Runtime event | Selected source filename | Duration |
|---|---|---|---:|
| Tetris | Piece lands | Retro Impact Punch 07.wav | 0.287 s |
| Tetris | Line clear | Retro PowerUP 09.wav | 1.000 s |
| Tetris | Level up | Retro Ascending Short 20.wav | 1.967 s |
| Snake | Food pickup | Retro PickUp Coin 04.wav | 0.284 s |
| Snake | Growth / level milestone | Retro PowerUP StereoUP 05.wav | 0.997 s |
| Snake | Wall collision | Retro Impact Punch Hurt 01.wav | 0.337 s |
| Sudoku | Cell select | Retro Blop 07.wav | 0.360 s |
| Sudoku | Invalid entry | Retro Event Wrong Simple 03.wav | 0.682 s |
| Sudoku | Puzzle solved | Retro Success Melody 04 - electric piano 2.wav | 1.846 s |
| Minesweeper | Safe reveal | Retro Blop 18.wav | 0.605 s |
| Minesweeper | Flag placement | Retro PickUp Coin 07.wav | 0.478 s |
| Minesweeper | Mine hit | Retro Negative Short 23.wav | 0.672 s |
| Minesweeper | Board cleared | Retro Success Melody 02 - choir soprano.wav | 1.846 s |

All 13 source/runtime pairs have byte counts, SHA-256 values, channels, sample rates, bit depth, duration and source-file names recorded in `assets/audio/games/manifest.json`. The asset validator verifies the WAV header/format, metadata, hash and Android runtime-copy equality.

### Selected: Abstraction / Tallbeard Studios — Three Red Hearts Chiptune

- Source: [Three Red Hearts — Prepare to Dev](https://tallbeard.itch.io/three-red-hearts-prepare-to-dev)
- Public listing: 21 OGG chiptune tracks; 4.9/5 from 125 ratings at review time.
- Rights: CC0 public domain; the included licence expressly permits commercial and non-commercial use and modification. Only one selected track is shipped.
- Sudoku replacement: **Puzzle Pieces** — a puzzle-themed, 91.2105-second OGG Vorbis loop, 44.1 kHz stereo, 2,465,171 bytes.
- SHA-256: `118f04c06a472e976fe133324e16f09d4cf060527cfe9fefa6ab187195b54adc`.
- Runtime: `android/app/src/main/res/raw/music_sudoku_puzzle_pieces.ogg`; source: `assets/audio/music/sudoku/puzzle_pieces.ogg`.
- The previous *Slow Stride* track is replaced; there is still exactly one distinct soundtrack source per game.

### Evaluated but not activated: ObsydianX — Interface SFX Pack 1

- Source: [Interface SFX Pack 1](https://obsydianx.itch.io/interface-sfx-pack-1)
- Public listing: 223 OGG interface cues in confirm, back, cursor and error families; 4.9/5 from 62 ratings at review time.
- Rights: CC0; free zero-price download.
- The selected cursor/confirm/back/error variants inspected were each 6 seconds long. That duration is too long for ordinary, frequently repeated tap, select, back and invalid-entry feedback. They were therefore not installed as active UI sounds. The existing short Soft Arcade cues remain; this avoids replacing short feedback with long jingles purely because the pack is well-rated.

### Evaluated but not selected for a replacement: HydroGene — High Quality 16-bit RPG Music

- Source: [High Quality 16-bit RPG Music](https://hydrogene.itch.io/high-quality-16-bit-music)
- Public listing: 28 original 16-bit tracks, 5.0/5 from 44 ratings at review time; CC0 and seamless-loop claims.
- It is a strong future candidate, but the current non-Sudoku tracks already have individual licensed identities and no track-by-track advantage was established over them during this pass. The larger archive was not downloaded or added.

### Existing tracks retained

- 4096 — *Quiet Gears*, CC0, Tiny Puzzle BGM Loops Vol.1.
- Maze — *Moonwell Glade*, CC0, Rune Halls.
- Tetris — *Peak Performance*, CC0, Not Jam Music Pack 2.
- Snake — *Harmony in the Mists*, CC0, Tsorthan Grove / OpenGameArt.
- Minesweeper — *Dark Woods Loop*, CC0, beardalaxy / OpenGameArt.

These are still separate sources/creators. This pass changes Sudoku only. The existing six game routes still own six different tracks.

## 3. Licence and repository handling

- Only selected individual CC0 files are included. The full 98 MB Kronbits pack and 44 MB Tallbeard Chiptune archive are not redistributed.
- Kronbits and Tallbeard source URLs, creator names, exact source filenames, file formats and hashes are recorded in the manifests and notices.
- The original 70-effect Mochi Hub CC0 source ZIP remains untouched. It continues to provide the legacy Soft Arcade, 4096 and Maze effects and unused theme resources.
- The existing 4096 merge profile is not altered: each merge still derives pitch/intensity from the highest tile merged. Maze event sounds are also retained because no clearer same-role improvement was identified.
- The six-second ObsydianX candidate family is not used at runtime; the measured individual cues are exactly six seconds. No community archive is included merely for reference.
- No GPL game code has been copied. MIT/Apache/GPL projects are linked as design references only.

## 4. Acceptance boundary

Automated checks establish file signatures, source/runtime equality, declared metadata, hashes, licences and Android compilation. They do not establish perceived quality, repeat-play fatigue, loop seams or speaker/headphone balance. The updated sounds and Sudoku track still require listening on the Redmi Pad, Samsung Galaxy M06 5G and headphones. No physical audition is claimed by this research.
