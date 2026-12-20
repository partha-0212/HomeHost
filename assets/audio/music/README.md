# Selected game background music

**Status:** Six individually selected CC0 tracks are bundled as Android runtime resources and mapped by the shared controller. Every game has a different creator/source and musical identity. Music starts only inside its own active game route.

## Files

| Game | Track | Runtime file | Source / licence |
|---|---|---|---|
| 4096 | Quiet Gears | Android `res/raw/music_4096_quiet_gears.ogg` | [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), CC0 1.0 |
| Maze | Moonwell Glade | [maze/moonwell_glade.ogg](maze/moonwell_glade.ogg); Android `res/raw/music_maze_moonwell_glade.ogg` | [Rune Halls — Sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0 |
| Tetris | Peak Performance | [tetris/peak_performance_loopable.mp3](tetris/peak_performance_loopable.mp3); Android `res/raw/music_tetris_peak_performance.mp3` | [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0 |
| Snake | Harmony in the Mists | [snake/harmony_in_the_mists_loop.mp3](snake/harmony_in_the_mists_loop.mp3); Android `res/raw/music_snake_harmony_in_the_mists.mp3` | [OpenGameArt — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists), CC0 1.0 |
| Sudoku | Puzzle Pieces | [sudoku/puzzle_pieces.ogg](sudoku/puzzle_pieces.ogg); Android `res/raw/music_sudoku_puzzle_pieces.ogg` | [Three Red Hearts Chiptune — Abstraction / Tallbeard Studios](https://tallbeard.itch.io/three-red-hearts-prepare-to-dev), CC0 1.0 |
| Minesweeper | Dark Woods Loop | [minesweeper/dark_woods_in_game.ogg](minesweeper/dark_woods_in_game.ogg); Android `res/raw/music_minesweeper_dark_woods.ogg` | [OpenGameArt — beardalaxy](https://opengameart.org/content/dark-woods-loop), CC0 1.0 |

Only the individually selected tracks are committed. Original third-party source archives, unused tracks and unrelated pack contents are not bundled.

## Sudoku — CC0 source selection

*Puzzle Pieces* by **Abstraction / Tallbeard Studios** is from the *Three Red Hearts Chiptune* pack. The source page lists 21 original OGG tracks and a 4.9/5 rating snapshot from 125 ratings. The included licence is CC0 1.0 and expressly permits personal/commercial project use and modification.

The selected OGG is 2,465,171 bytes, 44.1 kHz stereo and approximately 91.21 seconds. The source copy and Android runtime copy are byte-identical. SHA-256: `118f04c06a472e976fe133324e16f09d4cf060527cfe9fefa6ab187195b54adc`.

## Compression notes

- *Peak Performance* was converted from its exact 44.1 kHz stereo WAV source to 96 kbps stereo MP3.
- *Harmony in the Mists* was decoded from its 48 kHz stereo FLAC source and encoded as 96 kbps stereo MP3.
- Maze and Minesweeper remain original OGG assets, Tetris and Snake remain approved MP3 derivatives, and Sudoku now uses the original OGG from the Tallbeard pack. Exact source/runtime sizes and hashes are recorded in [manifest.json](manifest.json).

## Integration boundary

- The shared controller starts only the soundtrack assigned to the active game. The arcade home never autoplays music.
- Global mute, Interface sounds, Game music, Game effects and per-game music/effects volumes remain independent. Music uses asynchronous MediaPlayer preparation, looping, fades, audio focus and app lifecycle pause/resume.
- All six route IDs now resolve to a game-specific track. Physical loop-seam, perceived-loudness and target-device audition remains a separate acceptance check.
- See [manifest.json](manifest.json) for exact byte sizes and SHA-256 hashes, and [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for provenance and credit guidance.
