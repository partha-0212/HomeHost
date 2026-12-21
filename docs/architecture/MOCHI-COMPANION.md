# Mochi's cross-game companion

**Status:** Shared companion foundation and runtime event producers for 4096, Maze, Tetris and Snake are implemented; automated CI and owner device review pending.  
**Applies to:** All six games in the Mochi Hub launch library.  
**Implementation boundary:** The companion uses curated offline phrases selected from game events. The live text animation imitates token streaming; it is not an LLM, does not call a model, and does not use the network.

## Product intent

Mochi should feel like a tiny floating friend who joins the play surface, notices meaningful moments and says something encouraging. It is an in-game layer anchored to a reserved companion region, not an Android system overlay and not a notification. It must never cover the playable board, steal a swipe, hide a control or reduce the game's board dimensions to make room for itself.

The design takes inspiration from a small desktop companion: light, present when useful, expressive, and easy to ignore while concentrating. It should not become a second dashboard or a noisy tutorial.

## Shared visual and interaction contract

- **Entry:** Mochi begins hidden. One second after the game screen is entered, the companion slides into its reserved region over approximately 420ms. The speech bubble appears with its first sentence at entry.
- **Avatar scale:** The avatar is 25% of the shorter side of that game's playable board. The shared sizing helper clamps it to 64–120dp so it remains visible without becoming oversized on tiny phones or huge tablets.
- **Placement:** On wide screens, use a side rail only when the game explicitly opts into one and the complete avatar and gap fit beside the unchanged board. Otherwise use a right-aligned lower dock below the board. Number Garden always uses the lower dock. Game-specific placements are defined below.
- **Speech bubble:** Rounded Soft Arcade surface with a small tail pointing toward Mochi. Text is above the character's head, not a persistent static banner.
- **Live-generation illusion:** Reveal one character every 25ms and show a thin caret while the line is being written. The final sentence replaces the caret cleanly. Text comes from the local event bank.
- **Natural cadence:** Ordinary lines are throttled by a 1.9-second cooldown. A line already being typed is not interrupted by another ordinary event. High-priority events (victory, game over, major milestones) may replace the current line.
- **Repeat control:** The next selection avoids repeating the immediately previous line when the pool offers alternatives.
- **Expression:** Mochi uses the open-eye artwork by default and can wink briefly on high-priority moments. No continuous idle animation or decorative particle loop.
- **Reduced motion:** Disable the slide, bounce, wink movement and character-by-character reveal. Show the completed sentence immediately while preserving sensible event cadence.
- **Accessibility:** Do not announce partial characters. Once the full line is ready, expose and announce the complete sentence once. The avatar has a useful label; the speech tail and sparkle are decorative.
- **Game integrity:** All hit targets, board gestures, score displays, previews and number pads remain unobstructed. The companion lives in its own reserved layout region.

## Game-specific behaviour and placement

| Game | Placement contract | Meaningful events and example reaction direction |
|---|---|---|
| **4096 · Mochi's Number Garden** | All widths: right-aligned dock below the 4×4 board. Number Garden prioritises the largest practical board and never shares its width with Mochi. Never overlay a numbered cell or direction pad. | New 2 or 4 spawned; small/large merge; new highest tile; board becomes crowded; undo; fresh board; 4096 reached; game over; continue. A 4 should prompt a specific line about the lucky new four; larger merges and milestones get more excited copy. |
| **Amaze-style Maze** | Tablet: rail beside the maze. Phone: compact corner/dock adjacent to level status, outside the maze grid and movement controls. Never cover a corridor or the player's marker. | A promising path opens; dead end; player nears the exit; exit reached. Mochi encourages exploration without declaring a route correct before the game state confirms it. |
| **Tetris** | Tablet: side of the well, ideally near the next-piece/score information. Phone: reserved corner near the status strip, never over the falling piece, stack, hold or next-piece preview. | Piece lands; line clears; four-line Tetris; stack gets high; level/speed increases; game over. Big-clears and level-ups are high-priority celebrations; high stacks get calm, useful encouragement. |
| **Snake** | Near the score/status corner, away from the snake's current path, food location and directional controls. Prefer a reserved corner over an overlay across the playfield. | Food eaten; snake reaches a length milestone; wall danger; speed increase; game over. Safety cues are triggered only from actual proximity/state checks, never from a guess based on appearance. |
| **Sudoku** | Tablet: rail beside the 9×9 grid. Phone: compact dock below the grid or beside the number pad if the available width supports it. Never cover cells, notes, candidate marks or input keys. | Correct entry; row/column/box completed; only a few cells remain; hint used; puzzle solved. Praise reasoning and patience; do not reveal a solution or spoil a candidate. |
| **Minesweeper** | Beside the board and counter/status area, or in a reserved far corner. Never cover hidden cells, revealed clues, flags or touch targets. | Safe reveal; numbered clue appears; flag placed; only a few mines remain; mine hit; field cleared. Celebrate deductions and frame a mine hit kindly without implying the player made an unintelligent move. |

The phrase bank already contains distinct local pools for all six game identities and their planned event categories. The five unbuilt games do not yet have runtime event producers; their future game goals must connect the relevant engine transitions to these shared events rather than showing simulated reactions.

## Architecture

- `MochiCompanionBrain` maps a game identity and confirmed event to a small local set of authored sentences, selects one without an immediate repeat, and marks high-priority events.
- `MochiCompanionSizing` computes board-relative avatar size and whether a side rail can fit without shrinking the board.
- `MochiCompanionView` owns the in-game bubble, tail, mascot, delayed entry, movement, event cadence, expression changes and lifecycle cancellation.
- `MochiTypewriter` is shared by game messages and the cold-start greeting, so the token-by-token reveal has one implementation and one timing rule.
- `MochiTypingTiming` defines the 25ms-per-character beat and gives the startup timing tests a deterministic duration.
- `Game4096Engine` exposes transient, read-only last-move metadata (spawn value, largest merged value and highest tile). These signals are deliberately excluded from the save format and reset on restore/undo; game rules and persisted state remain unchanged.

No analytics, network request, account data or remote service is needed to produce a line. This is a controlled presentation effect, not a claim that a language model is running inside the app.

## Startup typewriter

The launcher uses the same `MochiTypewriter` as the game companion. Local preparation still takes 3.2 seconds. The selected 280-bank greeting is then typed at 25ms per character; only after the last character appears does the full 4.8-second reading window begin. The look pause, wink and fade remain unchanged.

For the existing 40–70-character phrase range, typing takes 1.0–1.75 seconds, making the complete fresh-launch sequence approximately **11.3–12.05 seconds**. Reduced Motion displays the full line immediately but reserves the equivalent typing interval so the later reading, look and wink beats retain their order and timing.

## Implementation status and acceptance boundary

- The shared copy banks, view, responsive sizing, typewriter and timing helpers are implemented.
- 4096, Maze, Tetris and Snake have runtime event producers and use the shared view; Snake reports confirmed food, length milestones, speed changes, near-wall danger and run completion.
- Sudoku and Minesweeper retain defined copy/placement contracts but their playable modules and event producers have not been implemented. They will adopt the shared view from their respective game goals. No non-existent game screen is presented as integrated.
- The feature is not accepted until source validation, JVM tests and Android CI pass, followed by owner review on a phone and a wider-screen device.

### Acceptance checks

1. The avatar measures approximately one quarter of the playable board's shorter side within the 64–120dp safety bounds.
2. Companion entry begins one second after opening a game and never blocks the first game interaction.
3. A normal game event produces one relevant line; repeated low-value events do not flood the player.
4. The speech bubble types at the documented rate and resolves to the correct full sentence.
5. Board gestures, hit targets, score/preview panels and game-specific input remain accessible and unobscured.
6. Reduced Motion, font scaling, TalkBack and Activity/game exit cancel or simplify animation without stale callbacks.
7. The phrase selector is offline and game-aware; it does not mention or expose Nerds Only or private device-control features.
8. Game state, save schema, score, randomness and win/loss rules are unchanged by companion presentation.


## Game-invasion sessions (Goal 26)

A new native game route creates one `MochiGameSessionController` and consumes the existing one-use home invitation.

- **Invited:** `onGameOpened()` returns `ENTER_INVITED`; Mochi enters immediately with `INVITED_ENTRANCE` dialogue and one of nine excited profiles.
- **Uninvited:** `onGameOpened()` returns `WAIT_FOR_FIRST_MOVE`; Mochi remains invisible and excluded from accessibility. Only an accepted, board-changing input calls `onAcceptedMove()`, which can trigger exactly one `UNINVITED_ENTRANCE` and one of nine mock-offended variants. Rejected/no-op input never triggers it.
- All six games use the same session controller and companion view. The existing `LOWER_DOCK` placement remains mandatory so Mochi never overlays active board input.
- Session tone remains fixed for the round and chooses invited/uninvited win/loss copy. Tone and entrance progress are saved with the active game route so Activity recreation does not consume the bell again or replay a completed entrance.
- A new board/reset within the open screen is not a new game session. Leaving the route ends the session; the next route consumes the next invitation.
- Every animation obeys the existing Reduced Motion and per-game animation setting. With motion disabled, Mochi appears at her final dock position without animated transforms.


## Offline Kiki voice clips (Goal 27)

The native home and six game screens use the fixed prewritten dialogue bank. A build-time generator extracts the exact current text from `MochiCompanionBrain`, `MochiHomeContent` and `MochiWelcomePhrases`, then converts each distinct line into a local pre-generated Kitten TTS Mini 0.8 **Kiki · Playful** Ogg/Opus clip. Dynamic 4096 `{value}` lines are materialised for the supported tile values. Identical text is stored once and referenced by a stable SHA-256-derived asset name.

The native player uses `MediaPlayer` and local Android assets only. The welcome uses UI volume, home tap-to-hear/game comments use game-effects volume, and master mute silences output. Major game events are spoken; ordinary game lines use a controlled two-in-five cadence. The home comment card remains a silent thought unless tapped. No live TTS inference, LLM, microphone, speech recognition or network speech request runs in the native home/game area. The 80 MB TTS model is a build-time dependency and is not intended to ship inside the APK.

See [MOCHI-KIKI-VOICE.md](MOCHI-KIKI-VOICE.md) for the selected model, browser tests, generator, build steps and acceptance boundary.
