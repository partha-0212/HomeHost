# Goal 09 — Snake Garden

**Status:** Native gameplay module implemented; CI and owner device review pending.  
**Package:** com.homehost.redmipad  
**Runtime:** Android Views + Canvas; pure-Java rules engine; no external game-engine dependency.

## Design target

Snake is a polished, tactile take on the classic grid game rather than a thin demo. The board stays readable on a phone and a tablet, the snake has a recognisable head and continuous segmented body, and the apple has its own colour and leaf detail. Play controls stay outside the board so they do not obscure the next move. Mochi has a reserved dock below the playfield.

The run is deliberately focused: survive, eat, grow, and manage the increasing speed. There are no fake power-ups, cosmetic unlocks, network features or modes that the underlying game does not support.

## Rules and progression

- Board: 20 columns × 22 rows, with one cell per movement step.
- Starting snake: four connected segments, initially moving right; food is placed uniformly among unoccupied cells.
- Input: one queued 90-degree turn per grid step. Immediate reversal and additional turns before the next step are rejected to prevent a fast double-input from steering directly into the snake.
- Food: +10 points and one body segment per apple.
- Speed: every five apples increases the level and reduces the step interval. Difficulty presets are Slow, Standard and Fast; each has its own starting interval and lower speed bound.
- Collision: crossing the wall or entering the snake's body ends the run. Entering the cell occupied by the tail is allowed on a non-eating step because the tail vacates that cell during the same update. It is not allowed when the move eats food.
- Completion: filling all 440 cells is a win; no further food is spawned.

The rule engine is deterministic for a given seed. Food placement uses a bounded selection among currently empty cells rather than repeated random retries, so it remains efficient as the board fills.

## Screen and input

- Native Canvas rendering draws the grid, apple, smooth rounded snake segments, directional eyes, and pause/run-over/win states.
- Swipe gestures turn in the dominant direction. A visible four-direction pad provides 52dp controls with accessible labels and haptic-only directional feedback.
- A focused board also accepts keyboard arrows/WASD and Space/Enter for pause. TalkBack receives the board description plus custom directional actions.
- Score, local best score, current length, level, difficulty and board dimensions remain visible outside the touch surface.
- New run is confirmed before replacing the active run. Pause and resume stop/restart the timer and the game's music.
- Text scaling uses the shared Settings scale. Press motion respects Reduced Motion and the per-game animation preference.

## Local records and lifecycle

- Best score and longest length are stored locally per Slow / Standard / Fast difficulty.
- The active run follows the shared **Automatic saves** preference. When enabled, the versioned save contains the exact ordered body, direction, queued direction, food cell, score, food count, level, pause/game-over/win state and PRNG continuation. When disabled, the active run is not retained in persistent preferences.
- Activity recreation still uses Android's saved-instance state, independent of the optional preference.
- Leaving the route or backgrounding the Activity pauses movement, preserves the same board and requires an explicit Resume. The timer does not run invisibly in the background.
- Corrupt or inconsistent save strings are rejected and cleared by the store rather than partially restoring a board.

## Mochi and audio events

Snake uses its own offline phrase bank from MochiCompanionBrain.Game.SNAKE. Reactions come from actual engine events: game start, food, length milestones, speed-up, near-wall warning, and run completion. The companion remains below the playfield and does not take over the steering surface.

| Event | Runtime cue |
|---|---|
| Each apple | `snake_food_pickup.ogg` |
| Fifth-apple level-up / meaningful growth milestone | `snake_growth.ogg` |
| Actual wall collision | `snake_wall_bump.ogg` |
| Active gameplay | Harmony in the Mists loop, only while Snake is active |

The three runtime effects are individually selected PlinkFX OGG files by Maximilian Feix, CC0-1.0; their exact upstream paths, byte counts, SHA-256 values and Git blob identities are in `assets/audio/runtime-sfx/manifest.json`. The similarly named procedural WAV extracts under `assets/audio/games/snake/` are retained as first-pass source/reference material only. The distinct *Harmony in the Mists* soundtrack is by Tsorthan Grove (OpenGameArt), CC0 1.0; its MP3 source/runtime mapping and hashes are in `assets/audio/music/manifest.json`. The shared audio controller handles global mute, Game Music / Game Effects levels, Snake-specific volume, audio focus, fades, looping and Activity lifecycle. The public home screen never autoplays the track. No third-party game code or unlicensed art/audio is imported.

The shared audio controller retains responsibility for global mute, Game Music / Game Effects category levels, Snake-specific volume levels, audio focus, fades, looping and Activity lifecycle. The public home screen never autoplays the track.

## Automated acceptance

SnakeEngineTest covers initial placement and deterministic seeding, turn queue / reversal protection, food and score, speed progression, tail-vacating movement, wall collision, self collision, pause/resume, PRNG continuation and invalid-save rejection. scripts/validate-source.py checks screen/engine/audio integration and required assets; scripts/validate-game-assets.py verifies exact source/runtime file sizes, hashes and format signatures.

## Owner acceptance still required

Automated checks cannot establish feel or sound quality on hardware. Review on the Redmi Pad and Samsung Galaxy M06 5G: board fit, D-pad and swipe responsiveness, fast direction changes, speed progression, collision fairness, pause/resume, save on/off, app backgrounding, audio balance and the soundtrack loop seam. This implementation does not claim those physical checks have passed.
