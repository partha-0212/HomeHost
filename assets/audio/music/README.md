# Selected game background music

**Status:** Six individually selected CC0 tracks are bundled as Android runtime resources and mapped by the shared controller. Every game has a different creator/source and musical identity. Music starts only inside its own active game route.

## Files

| Game | Track | Runtime file | Source / licence |
|---|---|---|---|
| 4096 | Quiet Gears | Android `res/raw/music_4096_quiet_gears.ogg` | [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), CC0 1.0 |
| Maze | Moonwell Glade | [maze/moonwell_glade.ogg](maze/moonwell_glade.ogg); Android `res/raw/music_maze_moonwell_glade.ogg` | [Rune Halls — Sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0 |
| Tetris | Peak Performance | [tetris/peak_performance_loopable.mp3](tetris/peak_performance_loopable.mp3); Android `res/raw/music_tetris_peak_performance.mp3` | [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0 |
| Snake | Harmony in the Mists | [snake/harmony_in_the_mists_loop.mp3](snake/harmony_in_the_mists_loop.mp3); Android `res/raw/music_snake_harmony_in_the_mists.mp3` | [OpenGameArt — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists), CC0 1.0 |
| Sudoku | Slow Stride | [sudoku/slow_stride_loop.ogg](sudoku/slow_stride_loop.ogg); Android `res/raw/music_sudoku_slow_stride.ogg` | [OpenGameArt — isaiah658](https://opengameart.org/content/slow-stride), CC0 1.0 |
| Minesweeper | Dark Woods Loop | [minesweeper/dark_woods_in_game.ogg](minesweeper/dark_woods_in_game.ogg); Android `res/raw/music_minesweeper_dark_woods.ogg` | [OpenGameArt — beardalaxy](https://opengameart.org/content/dark-woods-loop), CC0 1.0 |

Only the individually selected tracks are committed. Original third-party source archives, unused tracks and unrelated pack contents are not bundled.

## Sudoku — CC0 source selection

*Slow Stride* by **isaiah658** is listed on OpenGameArt as a slow, smooth, chill song loop and is included in the site's CC0 calm/relaxing music collection. Its individual asset page declares CC0 1.0; creator credit is appreciated but not required. The OGG file is 1,980,087 bytes.

The source copy and Android runtime copy are byte-identical. SHA-256: `0f2a2217a950f79eb8f41322ecc78e0cf339004968d9f8ebd308a666dc8ca946`.

## Compression notes

- *Peak Performance* was converted from its exact 44.1 kHz stereo WAV source to 96 kbps stereo MP3.
- *Harmony in the Mists* was decoded from its 48 kHz stereo FLAC source and encoded as 96 kbps stereo MP3.
- The other selected tracks are stored as their original OGG assets; exact sizes and hashes are recorded in [manifest.json](manifest.json).

## Integration boundary

- The shared controller starts only the soundtrack assigned to the active game. The arcade home never autoplays music.
- Global mute, Interface sounds, Game music, Game effects and per-game music/effects volumes remain independent. Music uses asynchronous MediaPlayer preparation, looping, fades, audio focus and app lifecycle pause/resume.
- All six route IDs now resolve to a game-specific track. Physical loop-seam, perceived-loudness and target-device audition remains a separate acceptance check.
- See [manifest.json](manifest.json) for exact byte sizes and SHA-256 hashes, and [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for provenance and credit guidance.
