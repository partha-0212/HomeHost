# Selected game background music

**Status:** Five individually selected CC0 tracks are bundled as Android runtime resources and mapped by the shared controller. Music playback is active only in the two implemented game screens (4096 and Maze); Tetris, Snake and Minesweeper tracks are ready for their future game modules. Sudoku source remains pending paid acquisition.

## Files

| Game | Track | File | Source / licence |
|---|---|---|---|
| 4096 | Quiet Gears | Android `res/raw/music_4096_quiet_gears.ogg` | [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), CC0 1.0 |
| Maze | Moonwell Glade | [maze/moonwell_glade.ogg](maze/moonwell_glade.ogg); Android `res/raw/music_maze_moonwell_glade.ogg` | [Rune Halls — Sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0 |
| Tetris | Peak Performance | [tetris/peak_performance_loopable.mp3](tetris/peak_performance_loopable.mp3); Android `res/raw/music_tetris_peak_performance.mp3` | [Not Jam Music Pack 2](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0 |
| Snake | Harmony in the Mists | [snake/harmony_in_the_mists_loop.mp3](snake/harmony_in_the_mists_loop.mp3); Android `res/raw/music_snake_harmony_in_the_mists.mp3` | [OpenGameArt — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists), CC0 1.0 |
| Minesweeper | Dark Woods Loop | [minesweeper/dark_woods_in_game.ogg](minesweeper/dark_woods_in_game.ogg); Android `res/raw/music_minesweeper_dark_woods.ogg` | [OpenGameArt — beardalaxy](https://opengameart.org/content/dark-woods-loop), CC0 1.0 |
| Sudoku | Reading family | Not acquired | [Quiet Hours — CSAF](https://csaf.itch.io/quiet-hours), paid pack; see below |

Only the selected track from each approved source pack is committed. The original third-party archives and unrelated tracks are not included.

## Sudoku — acquisition still required

Quiet Hours is the owner-approved source, but it is a paid pack. No purchase was made and no free preview was copied into the repository. At acquisition, choose one of the Reading variants — *Homework on the Porch* (morning), *Library Hours* (afternoon), *Letters to Answer* (evening), or *One More Chapter* (night) — and preferably its drumless stem. The pack's terms permit royalty-free commercial game use, require no credit and prohibit raw asset resale. Add only the selected, licensed runtime file after the purchase is authorised.

## Compression notes

- *Peak Performance* was converted from its exact 44.1 kHz stereo WAV source to 96 kbps stereo MP3.
- *Harmony in the Mists* was decoded from its 48 kHz stereo FLAC source and encoded as 96 kbps stereo MP3.
- Both derivatives are CC0-compatible adaptations; source hashes and exact encoding settings are recorded in `manifest.json`.

## Integration boundary

- Tetris and Snake are 96 kbps stereo MP3 derivatives of the licensed source masters. Their original source formats, byte sizes and SHA-256 values are recorded in the manifest; the complete track durations are retained.
- Confirm sample metadata, loop boundaries and audible quality on actual target devices before accepting any runtime mapping. No listening/device test is claimed here.
- *Quiet Gears* and *Moonwell Glade* start only inside their respective implemented games; the arcade home never autoplays music. The shared controller applies global mute, category and per-game volume, asynchronous MediaPlayer preparation, looping, fades, audio focus and app lifecycle pause/resume. Other game tracks remain staged until their game modules are authorised.
- See [manifest.json](manifest.json) for exact byte sizes and SHA-256 hashes, and [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for provenance and credit guidance.
