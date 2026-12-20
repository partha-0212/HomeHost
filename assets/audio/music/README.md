# Selected game background music

**Status:** Four individually selected CC0 tracks staged; Sudoku source remains pending paid acquisition. **Nothing is connected to playback.**

## Files

| Game | Track | File | Source / licence |
|---|---|---|---|
| Maze | Moonwell Glade | [maze/moonwell_glade.ogg](maze/moonwell_glade.ogg) | [Rune Halls — Sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), CC0 1.0 |
| Tetris | Peak Performance | [tetris/peak_performance_loopable.wav](tetris/peak_performance_loopable.wav) | [Not Jam Music Pack 2](https://not-jam.itch.io/not-jam-music-pack-2), CC0 1.0 |
| Snake | Harmony in the Mists | [snake/harmony_in_the_mists_loop.flac](snake/harmony_in_the_mists_loop.flac) | [OpenGameArt — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists), CC0 1.0 |
| Minesweeper | Dark Woods Loop | [minesweeper/dark_woods_in_game.ogg](minesweeper/dark_woods_in_game.ogg) | [OpenGameArt — beardalaxy](https://opengameart.org/content/dark-woods-loop), CC0 1.0 |
| Sudoku | Reading family | Not acquired | [Quiet Hours — CSAF](https://csaf.itch.io/quiet-hours), paid pack; see below |

Only the selected track from each approved source pack is committed. The original third-party archives and unrelated tracks are not included.

## Sudoku — acquisition still required

Quiet Hours is the owner-approved source, but it is a paid pack. No purchase was made and no free preview was copied into the repository. At acquisition, choose one of the Reading variants — *Homework on the Porch* (morning), *Library Hours* (afternoon), *Letters to Answer* (evening), or *One More Chapter* (night) — and preferably its drumless stem. The pack's terms permit royalty-free commercial game use, require no credit and prohibit raw asset resale. Add only the selected, licensed runtime file after the purchase is authorised.

## Integration boundary

- These are source-format masters, not final Android playback encodings. Tetris remains WAV and Snake remains FLAC; assess the encoder/size trade-off when that game's integration goal begins.
- Confirm sample metadata, loop boundaries and audible quality on actual target devices before accepting any runtime mapping. No listening/device test is claimed here.
- Do not autoplay on the arcade home screen. Music should only start inside the relevant game and later receive an independent music-volume control; playback/audio-focus code belongs to the future audio integration task.
- See [manifest.json](manifest.json) for exact byte sizes and SHA-256 hashes, and [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for provenance and credit guidance.
