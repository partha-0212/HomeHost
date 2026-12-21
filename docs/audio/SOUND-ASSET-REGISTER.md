# Mochi Hub — Sound Asset Register

**Status:** Six distinct CC0 game soundtracks and game-specific CC0 effects are integrated through the shared runtime audio controller; J.A.R.V.I.S./Cute Mode theme packs remain staged for their separate future milestone.  
**Last reviewed:** 2026-12-20  
**Verification boundary:** Runtime files, provenance hashes and shared-controller integration are recorded. Real-device loudness, loop-seam and speaker/headphone playback acceptance remains pending.  
**Policy:** Prefer a small coherent sound family with clear licensing. A high star score is a useful signal, not a substitute for listening and testing.

## 1. Sound system rules

Sound is a layer of interaction feedback, not a soundtrack.

- Use sound for meaningful state changes, not every frame or every touch.
- Keep common navigation feedback subtle; reserve brighter cues for confirmation and success.
- No auto-playing ambience on the arcade home screen.
- Do not let UI sound overlap or compete with calls, speech or important notifications.
- Provide global mute and separate UI/game/notification volume controls.
- Respect silent mode, audio focus and Android user settings.
- The same event must have the same meaning in both Nerds Only themes, even if its sound character differs.
- Only owner-approved and provenance-checked samples are connected. Physical device listening, levels and fit remain a separate acceptance step; a successful build is not an audio-quality pass.

## 2. Rating-led candidate shortlist

The following items are from GameAudio's Freesound pack **Game Audio - UI SFX**. The pack contains buttons, clicks, pings, blips and short interface effects. Ratings below are a snapshot of the Freesound ratings visible during research on 2026-12-19; they can change. Per-sound technical details and licence labels were checked on each sound page.

| Candidate | Rating snapshot | Source metadata | Potential role | Status |
|---|---:|---|---|---|
| [Beep Space Button](https://freesound.org/people/GameAudio/sounds/220206/) | 4.8/5, 34 ratings | WAV, 0.500s, 44.1kHz, 16-bit, stereo, 87.4KB; CC0 1.0 | Short confirm/selected action | Listen required |
| [Teleport Casual](https://freesound.org/people/GameAudio/sounds/220202/) | 4.9/5, 46 ratings | WAV, 1.001s, 44.1kHz, 16-bit, stereo, 173.7KB; CC0 1.0 | Deliberate navigation/entry transition | Listen required; likely trim if tail is too long |
| [Bonk Click w/deny feel](https://freesound.org/people/GameAudio/sounds/220210/) | 4.9/5, 30 ratings | WAV, 0.999s, 44.1kHz, 16-bit, stereo, 173.3KB; CC0 1.0 | Rejection/error candidate | Listen required; may be too comic or punchy for the product |
| [Ping Bing](https://freesound.org/people/GameAudio/sounds/220212/) | 4.6/5, 52 ratings | WAV, 1.000s, 44.1kHz, 16-bit, stereo, 173.4KB; CC0 1.0 | Success/attention candidate | Listen required; tail may be too long for frequent UI |
| [Teleport — darker](https://freesound.org/people/GameAudio/sounds/220205/) | 4.5/5, 13 ratings | WAV, 0.499s, 44.1kHz, 16-bit, stereo, 87.2KB; CC0 1.0 | Possible later Nerds Only/J.A.R.V.I.S. cue | Listen required; not an arcade-default sound |

The pack and individual source pages are linked above. Rating data is not treated as proof of sonic suitability. The owner responded positively to this shortlist (“Nice sound effects.”) on 2026-12-20. Retain the family as the shared Soft Arcade UI/game-effects shortlist; final per-event file choices and playback levels are made when the common sound layer is implemented. The “Bonk Click” candidate is not part of the default event map: its comic/punchy character may conflict with the restrained product identity, so keep it excluded unless explicitly selected later.

### Licence position

Each listed Freesound candidate displays **Creative Commons Zero 1.0 (CC0)** on its individual source page. CC0 permits copying, modification and redistribution, including commercial use, without requiring permission or attribution. We will still credit the creator and preserve source/license records as good provenance practice. Re-check the individual page and retain a copy of its licence text when the final file is downloaded.

The Freesound pack listing is a rating discovery aid, not a substitute for the individual asset page. Do not assume every sound in the pack has the same licence without checking its own page.

## 3. Candidate choice policy

Selection order:
1. Verify individual page, creator, licence and download provenance.
2. Listen to the original at normal volume and low volume.
3. Reject clicks, clipping, harsh high frequencies, muddy bass, abrupt tails, overlong decay or sounds that become irritating when repeated.
4. Check that the sound communicates the intended action without resembling an error/notification in the wrong context.
5. Test on phone speaker, tablet speaker and headphones.
6. Match perceived loudness across the selected family; do not simply normalise every file to the same peak.
7. Trim silence/tail only when the edit preserves the character; keep original source and record a checksum for both original and processed versions.
8. Keep the installed set small. Do not ship an entire pack just because it is licensed.

## 4. Audio implementation direction

For short preloaded UI/game effects, use Android `SoundPool.Builder` with explicit audio attributes:
- UI-only cues: `USAGE_ASSISTANCE_SONIFICATION`
- Game-only cues: `USAGE_GAME`
- small bounded stream count; UI and game buses remain independently controllable
- load short samples and wait for the load-complete callback before playback
- release the pool with the owning lifecycle; pause or silence it when backgrounded
- do not decode or load files on the main thread
- no loops or continuous ambience in the shared UI layer

Keep sound categories independent:
- UI feedback volume
- game sound volume
- notification volume
- global mute

Do not route call audio through the UI sound layer. Calls use their own audio session and focus policy.

The Android SoundPool API is designed for short preloaded samples and supports an explicit maximum stream count. The Android AudioAttributes usage constants distinguish UI sonification from game audio.

## 5. Playback acceptance — downstream of runtime integration

The owner has approved the current source/pack direction recorded in this register. That approval closes the creative shortlist decision for Goal 02; it does not claim that source binaries have been acquired, bundled or tested in the running app. The matrix below becomes an implementation acceptance test when the corresponding samples are wired into the real sound layer and can be played through the actual devices.

| Candidate | Redmi Pad / tablet speaker | Second Android phone speaker | Headphones | Runtime result |
|---|---|---|---|---|
| Beep Space Button — normal / low volume | Deferred | Deferred | Deferred | Verify on integration |
| Teleport Casual — normal / low volume | Deferred | Deferred | Deferred | Verify on integration |
| Bonk Click — normal / low volume | Excluded from default map | Excluded from default map | Excluded from default map | Not selected |
| Ping Bing — normal / low volume | Deferred | Deferred | Deferred | Verify on integration |
| Teleport — darker — normal / low volume | Deferred | Deferred | Deferred | Verify if later used in Nerds Only |

At implementation time, check audible quality, fatigue, perceived loudness, tonal fit and repeatability on tablet speaker, phone speaker and headphones. The owner’s source selection is recorded; these physical playback checks cannot honestly be marked complete before the assets and controls exist.

## 6. Asset-level provenance to complete at acquisition

When an individually selected sound is legally acquired for runtime use, record:
- final asset key and exact usage event
- original title, creator and direct source URL
- exact licence and licence URL, including any pack-specific restrictions
- downloaded filename, file size, duration, format, sample rate, bit depth and channels
- original SHA-256 and processed SHA-256
- edit notes (trim, fades, gain, format conversion)
- target-device playback notes and the implementation acceptance date
- source/attribution notice included with the app where required or appropriate

This table records an earlier research shortlist. Those individual Freesound candidates are not the current selected runtime family; the later PlinkFX selection in Section 12 supersedes the initial shortlist for public UI/game effects. An asset is not **runtime-verified** until its exact file provenance and playback checks are complete.

## 7. Game-specific background music — six different musical identities

### Direction

Every game gets its own soundtrack from a **different source/creator and a genuinely different musical palette**. A tempo change or a different track title inside one near-identical synthesized pack is not enough. The initial *Tiny Puzzle BGM Loops Vol.1* pack is reserved for **4096 only**; none of its other tracks will be assigned to Maze, Tetris, Snake, Sudoku or Minesweeper.

The broad target is polished, soothing casual-game music: warm, memorable, gently propulsive, and comfortable over long sessions. Do not copy Candy Crush melodies, motifs, arrangements, branding or distinctive sounds.

- One individually selected track/source per game; one asset pack must not supply the whole six-game soundtrack.
- Differentiate instrumentation, arrangement, harmony, rhythm and texture—not merely BPM.
- No soundtrack autoplay on the arcade home screen. Start only after entering a game.
- Give Music its own volume control, separate from UI sounds, game effects and notifications. Global mute overrides all app audio.
- Prefer seamless loops; where a good track is a long-form composition rather than a seamless loop, use intentional fade/crossfade or a track rotation instead of forcing an audible loop seam.
- Fade in on game entry/resume and fade down on pause, exit, app backgrounding or audio-focus interruption.
- Follow Android audio-focus behaviour; pause or duck music when it must not compete with speech, calls or important notifications.
- Keep music playback separate from SoundPool, which remains for short effects. Select and test a dedicated streaming/looping playback path when the game runtime is implemented.

### Owner-approved one-source-per-game source mapping

| Game | Source and candidate | Musical identity | License / technical notes | Status |
|---|---|---|---|---|
| **4096** | [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), **Quiet Gears** | Gentle synthesized clockwork-puzzle palette: sine pads, FM bells, plucked strings, marimba and light percussion. This pack is reserved for 4096 only. | CC0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. | **Integrated runtime** |
| **Maze** | [Rune Halls — sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), **Moonwell Glade** | Fantasy exploration: bowed strings, harp, choir-like pads, bells and hand drums; the creator labels this loop as forest/overworld. | CC0 1.0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. | **Integrated runtime** |
| **Tetris** | [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), **Peak Performance** | Distinct classic Game Boy/NES-style chiptune palette, with pulse-wave character rather than the other games' ambient/orchestral textures. | CC0 1.0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. | **Integrated runtime** |
| **Snake** | [Harmony in the Mists — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists) | Meditative, nature-led ambient composition; the source description evokes a quiet misty mountain and cherry-blossom setting. | CC0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. | **Integrated runtime** |
| **Sudoku** | [Slow Stride — isaiah658](https://opengameart.org/content/slow-stride) | Slow, smooth, calm loop selected for long concentration sessions; its chilled texture contrasts with the clockwork puzzle, fantasy exploration, chiptune and woodland palettes. | CC0 1.0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. Credit is appreciated but not required. | **Integrated runtime** |
| **Minesweeper** | [Dark Woods Loop — beardalaxy](https://opengameart.org/content/dark-woods-loop) | Restrained woodland mystery / intrigue, deliberately darker than the other five without becoming a horror alarm. | CC0; exact source/runtime sizes and SHA-256 are in `assets/audio/music/manifest.json`. Credit appreciated but not required. | **Integrated runtime** |

The six games now have six distinct source creators, each with a different arrangement/instrumental identity. The Tiny Puzzle pack remains exclusive to 4096. Sudoku uses the individually licensed CC0 *Slow Stride* loop; the previously considered paid Quiet Hours pack was not purchased or bundled.

### Runtime music integration and device acceptance

All six source selections now have runtime copies and route-specific playback through the shared controller. Device audition remains pending: verify the acquired files on the Redmi Pad, the second Android phone and headphones. Check that each game really sounds distinct in play, that long sessions remain comfortable, that the loop boundary is clean, and that music fades and respects pause/background/audio-focus behaviour.

| Approved game/source mapping | Redmi Pad / tablet speaker | Second Android phone speaker | Headphones | Runtime result |
|---|---|---|---|---|
| Quiet Gears — 4096 | Integrated in current runtime | Pending | Pending | Owner playback review of the combined Goals 06–09 build |
| Moonwell Glade — Maze | Integrated in current runtime | Pending | Pending | Owner playback review of the combined Goals 06–09 build |
| Peak Performance — Tetris | Integrated in current runtime | Pending | Pending | Owner playback review of the combined Goals 06–09 build |
| Harmony in the Mists — Snake | Integrated in current runtime | Pending | Pending | Owner playback review of the combined Goals 06–09 build |
| Slow Stride — Sudoku | Integrated in runtime | Pending | Pending | Verify the OGG loop and per-game volume on device |
| Dark Woods Loop — Minesweeper | Integrated in runtime | Pending | Pending | Verify the OGG loop and per-game volume on device |

At acquisition, recheck individual license terms and technical details, record source/creator, exact filename, duration, format, sample rate, channels, file size and SHA-256, and test the loop/fade in the actual playback implementation. Do not bundle whole asset packs when only selected tracks/stems are needed.

## 8. Owner approval and downstream acceptance boundary

- **Soft Arcade short UI/game effects:** the owner gave positive feedback (“Nice sound effects.”) on the Freesound shortlist. The family remains the approved direction for the shared short-effect layer; the deliberately excluded “Bonk Click” is not in the default mapping. Exact per-event variants and perceived levels are selected during runtime integration.
- **Game background music:** on 2026-12-20 the owner approved the corrected six-source mapping in Section 7. Each game has its own creator/source and musical identity; Tiny Puzzle is reserved for 4096 only. The older same-pack-across-six mapping is superseded.
- **Nerds Only theme sound:** on 2026-12-20 the owner approved the two separate theme sound-pack sources in Section 9: Lowbit Lab for J.A.R.V.I.S. and Eight Lanes for Cute Mode.
- **What this approval means:** source/pack selection and sound identity were closed for Goal 02. Current runtime includes six CC0 game tracks and 33 curated PlinkFX OGG effects (12 shared UI plus event-specific game effects), with per-game/global volume routing. The 15 earlier procedural WAV extracts are retained as reference material, not the live runtime effects. No paid asset was purchased; device playback quality remains unaccepted until owner testing.
- **Repository and licensing boundary:** do not commit raw paid pack archives to this public repository. Acquire only selected runtime assets under their terms, preserve required credits/notices, and record exact files and hashes when integrating them.
- **Downstream checks:** real-device playback, loop/fade/audio-focus checks and exact file provenance are owned by the game/audio and theme integration goals, not a blocker to the design/curation milestone.

## 9. Owner-approved independent J.A.R.V.I.S. and Cute Mode sound packs

The Nerds Only themes use two independently sourced audio identities. The owner approved both source packs on 2026-12-20. They must never be reduced to one shared sound set with pitch, tempo, volume or colour changes.

| Theme | Touch / selection identity | Loading / startup identity | Owner-approved source pack and current acquisition notes |
|---|---|---|---|
| **J.A.R.V.I.S.** | Restrained digital ticks, precise relay clicks, clean confirmation chirps and controlled scanner/data accents. Low-fatigue and instrument-like rather than arcade-comic. | A short system wake / power-core sequence: quiet boot cue, rising charge/energy swell, scan/lock, then a clean ready confirmation. A sustained power-core loop is allowed only for genuinely long operations and must stop immediately when loading ends. | [Sci-Fi UI & Hologram SFX — Lowbit Lab Audio & FX](https://lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds). 118 sounds; boot/power, charge, access, hologram, data and scan families; WAV 48 kHz/24-bit mono + OGG. Royalty-free for commercial and non-commercial projects; attribution is not required (credit is appreciated); raw files must not be redistributed. Listing snapshot on 2026-12-20: USD 3.49 sale price (USD 4.99 regular), free sample approx. 2.4 MB. No purchase or download is recorded here. |
| **Cute Mode** | Soft rounded toy/wood clicks, bubbly pops, warm mallet/kalimba notes, tiny bell and music-box accents. Adorable and expressive without sounding like a baby's toy on every tap. | A tiny welcoming sequence: soft puff/pop, two-note upward mallet or music-box lift, then a sparkle/chime when ready. Use one short finite sequence per meaningful load; do not repeat it for every spinner frame. | [Bubble Mallet UI SFX — Eight Lanes Co.](https://eightlanesco.itch.io/bubble-mallet-ui-sfx). 364 sounds across 43 categories; buttons, menus, pops, bells, music-box chimes and sparkles; WAV 48 kHz/24-bit mono + OGG. Royalty-free for personal/commercial projects, no credit required; raw files must not be redistributed/resold. Listing snapshot on 2026-12-20: USD 2.79 sale price (USD 3.99 regular), free 24-sound sample approx. 2.1 MB. No purchase or download is recorded here. |

### Theme sound rules

- The owner-approved packs are separate sources; never share one source pack between the two themes.
- Their instruments, transients, envelopes, harmonics, rhythms and finite loading sequences must be recognizably different. Do not create the distinction by simple pitch-shifting.
- A loading cue is a **state transition**, not a spinner soundtrack. Play once at the beginning of a meaningful wait; a quiet loop is allowed only after a defined delay for a genuinely long operation; stop/fade immediately on completion, cancellation, failure or app backgrounding.
- Avoid an audible cue for every tiny redraw, progress percentage or repeated touch. Respect reduced-motion, mute and volume settings.
- Keep theme-specific sound volume independent from music, ordinary game effects and notifications. Global mute still wins.
- Select individual files/variants during Goals 13–14 when the actual theme controls and loading states are implemented. At acquisition, recheck the licence, record the exact filenames and hashes, preserve notices, and test the resulting sound on the target devices.
- Do not add raw paid pack archives to the public source tree. Include only the selected runtime assets that the licence permits the application to ship.


## 10. Staged SFX library — original procedural set

**Status:** The full original 70-file procedural source ZIP remains staged/source-only. Fifteen first-pass game WAV extracts are kept for reference and provenance. They are not loaded by the app as runtime effects; the live 33-effect UI/game set is the separately curated PlinkFX OGG family documented in Section 12 and `assets/audio/runtime-sfx/manifest.json`.  
**Location:** `assets/audio/`  
**Bundle:** `SFX-Library-CC0.zip`  
**Inventory:** 70 original, mono 24 kHz / 16-bit PCM WAV effects across 11 categories.

The archive provides first-pass cues for:
- shared Soft Arcade: tap, select, toggle, confirm, cancel, invalid input, panel open/close, swipe, notification and success
- Cute Mode: pop, boop, rubber boing, bonk, squeak, slide whistles, sparkle, reward, wink and comic punctuation
- J.A.R.V.I.S.: relay/focus ticks, access grant/deny, scan, power charge, ready, data and link states
- startup: Mochi puff/welcome and distinct J.A.R.V.I.S. boot sequence
- all six games: their common action/result events
- Nerds Only: pairing, camera/microphone status, message/call, file transfer, reconnection and security attention

These are original procedural sounds created for Mochi Hub from oscillators, pitch envelopes and generated noise. No third-party samples, sound fonts, recordings, voices, copyrighted themes or recognisable copied meme clips are used. They are dedicated under CC0 1.0; see `assets/audio/LICENSE-CC0-1.0.md`.

The bundle is an audition/staging library, not a final per-event mix decision. It must be auditioned at normal and low volume on the tablet, both phones and headphones. Match perceived loudness, fatigue, attack and tail before runtime mapping. Do not play every available alternative. Do not loop a finite notification or loading cue.

External CC0 libraries discovered during the same research are indexed in `assets/audio/SOURCES-AND-EXPANSIONS.md`; their third-party raw archives are not claimed as included. The existing six-track BGM mapping and paid theme-pack boundaries remain as recorded above. Background music is not in this SFX bundle. No new runtime playback code, manifest loading, SoundPool or notification-channel changes are included in this staging pass.


## 11. Queued-game resource acquisition update — 2026-12-20

Six CC0 game-BGM selections are recorded under [`assets/audio/music/`](../../assets/audio/music/README.md), including *Slow Stride* by isaiah658 for Sudoku. All six tracks are included as Android runtime resources and mapped to their own playable game routes. Exact source metadata, byte sizes and SHA-256 values are in [`assets/audio/music/manifest.json`](../../assets/audio/music/manifest.json).

Fifteen original CC0 game-specific effect WAVs remain preserved in `assets/audio/games/<game>/` as the first-pass reference set. The Android runtime now uses 33 individually selected PlinkFX CC0 OGG effects across the shared UI and all six games. Exact source paths, creator, licence, duration, byte count and SHA-256 are recorded in `assets/audio/runtime-sfx/manifest.json`.

**Runtime integration record (2026-12-20):** `MochiAudioController` keeps the existing four-stream UI and game SoundPools, event methods, gain controls, per-game volume settings and six independent soundtrack routes. Thirty-three selected PlinkFX CC0 OGG files replace the first-pass WAV payloads for the shared Soft Arcade and all six games. The original Mochi startup puff remains in place; J.A.R.V.I.S. and Cute Mode retain their separate future theme-pack requirements. All six tracks loop through asynchronous MediaPlayer preparation only while their corresponding game route is active. Music fades on entry/exit, pauses for app backgrounding/audio-focus loss, and respects global mute, UI volume, global game music/effects levels and per-game volume values. Android OS notification audio remains separate from SoundPool. The selected OGGs are 48 kHz mono and validated by upstream content hashes. Physical-device audition, perceived-loudness and loop-seam acceptance remain pending.


## 12. Curated PlinkFX runtime SFX refresh — 2026-12-20

**Status:** Integrated on `main`; 33 individual CC0 OGG files now occupy the existing Android raw-resource IDs. The app does not include the entire 2,192-file PlinkFX set or the 7,863-file mirror collection.

- Shared Soft Arcade UI: 12 cues for tap, select, toggles, confirm/cancel, invalid action, panel open/close, swipe, notification and success.
- 4096: six cues for tile movement, ordinary and higher-tier merge, undo, victory and terminal board state. The value-aware merge profile is unchanged.
- Maze: step and goal.
- Tetris: piece lock, line clear and level up.
- Snake: food pickup, growth and collision.
- Sudoku: cell select, invalid entry and puzzle solved.
- Minesweeper: reveal, flag, mine hit and board cleared.

**Source and terms:** PlinkFX sounds by Maximilian Feix, obtained from the curated Free SFX Library mirror at revision `813cc8a0956de622a273504a2d173e1462894e3b`. The mirrored source includes the PlinkFX sound licence, which dedicates rendered sound files under CC0 1.0, permits use in commercial and non-commercial projects, and requires no credit. The licence text is copied to `assets/audio/licenses/plinkfx/LICENSE-SOUNDS.txt`. Every selected file is recorded with its upstream path, SHA-256, Git blob checksum, byte length, duration and technical format in `assets/audio/runtime-sfx/manifest.json`.

The OGG files replace the earlier WAV resources under the same Android resource IDs, so no parallel audio system or event API was introduced. The separate Mochi startup puff and all six already-integrated CC0 music tracks are unchanged. No device playback/loop-seam acceptance is claimed until tested on the Redmi Pad and Samsung Galaxy M06 5G.


## 13. Nerds Only theme sound packs — verified source and acquisition boundary

The selected theme sound sources are separate from the shared Soft Arcade/game effects:

| Theme | Source | Licence / distribution notes | Acquisition state |
|---|---|---|---|
| J.A.R.V.I.S. | [Sci-Fi UI & Hologram — Lowbit Lab](https://lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds) | Royalty-free for commercial and non-commercial projects; credit appreciated but not required; raw pack cannot be resold or redistributed as-is. The listing offers a free 9-sound sample; the full 118-sound pack is paid. | Source selected; full pack not purchased; runtime files not acquired |
| Mochi Mode | [Bubble Mallet UI SFX — Eight Lanes Co.](https://eightlanesco.itch.io/bubble-mallet-ui-sfx) | Royalty-free for personal and commercial projects; no credit required; raw files may not be resold or redistributed. The listing offers a free 24-sound sample; the full 364-sound pack is paid. | Source selected; full pack not purchased; runtime files not acquired |

**Listing snapshot (2026-12-20):** Lowbit Lab listed the full pack at USD $4.99 regular (USD $3.49 sale shown at verification) and a 2.4 MB free sample. Eight Lanes listed the full pack at USD $3.99 regular (USD $2.79 sale shown at verification) and a 2.1 MB free sample. These are not purchases, and the repository does not contain either full pack.

Before adding any sample or paid sound file, acquire it from the creator's page, retain the included licence/readme, verify that the exact sample files are covered by the stated terms, select only the needed cues, record exact filenames and SHA-256 hashes, then connect independent theme sound controllers with separate volume/focus/lifecycle handling. The two themes must not share one sound family or merely pitch-shift the same files.

Until acquisition and playback work is complete, only the visual transition sequences are implemented. Theme-specific sound playback remains **pending**, not silently substituted with generic system tones.


## 14. Theme-specific runtime UI audio — curated CC0 selection (2026-12-21)

**Status:** Implemented in the protected J.A.R.V.I.S. and Cute Mode dashboards and their entry transitions. This replaces the earlier pending acquisition state in Sections 9 and 13: the Lowbit Lab and Eight Lanes paid packs remain unpurchased and are not bundled. Instead, six individually selected files provide the desired theme identities without requiring a paid pack.

| Theme | Runtime cue | Selection and fit | Source / licence |
|---|---|---|---|
| **J.A.R.V.I.S.** | Ordinary tap | Jummit's *Soft UI Button Click*: a very short, restrained soft sci-fi tick. The Freesound page describes it as a soft sci-fi button/hover cue; developers also repeatedly reuse it in interface projects. | [Freesound 528561](https://freesound.org/people/Jummit/sounds/528561/) — CC0 1.0 |
| **J.A.R.V.I.S.** | Workspace / navigation select | Kenney's *Two Tone 1* from Digital Audio: a small synthesized two-note interface response, clearly separate from the ordinary tap. Kenney's digital/interface packs are a recurring community recommendation for clean, permissively reusable UI feedback. | [Kenney Digital Audio](https://kenney.nl/assets/digital-audio) — CC0 1.0 |
| **J.A.R.V.I.S.** | Boot / entry | Pizzaiolo's *lovelyboot1*: a dedicated 4.02-second boot phrase, started with the existing Warp Drive entry animation rather than on dashboard redraw. | [Freesound 320664](https://freesound.org/people/pizzaiolo/sounds/320664/) — CC0 1.0; see additional attribution below |
| **Cute Mode** | Ordinary tap | benzix2's *UI Button Click*: a human-made, rounded mouth-pop lasting about 0.12 seconds. It has been reused by open-source game projects and is short enough for repeated touch feedback. | [Freesound 467951](https://freesound.org/people/benzix2/sounds/467951/) — CC0 1.0 |
| **Cute Mode** | Welcome | Qvantor's *Item Get*: a short music-box phrase ending on a held two-note chord. It begins the Mochi entry welcome. | [Freesound 878616](https://freesound.org/people/Qvantor/sounds/878616/) — CC0 1.0 |
| **Cute Mode** | Sparkle finish | Qvantor's *Sparkle Burst*: airy burst with scattered tiny bells and a bright echo; it finishes the Mochi entry sequence. | [Freesound 880771](https://freesound.org/people/Qvantor/sounds/880771/) — CC0 1.0 |

### Community and licence rationale

The selection follows two recurring practical recommendations in game/UI audio discussions: keep everyday interactions short and low-fatigue, and prefer established CC0 libraries such as Kenney's Interface Sounds / UI Audio / Digital Audio collections for dependable button, select and toggle responses. Freesound's Jummit and benzix2 clips are also reused in open-source projects, which provides a stronger real-world usage signal than a download count alone. The Cute entry cues use Qvantor's own named music-box and sparkle effects rather than generic synthetic system beeps.

All six exact source pages displayed CC0 1.0 at review. The six files are copied individually as local app resources; no complete pack, archive or unrelated library files are included. The selected boot recording's source chain also identifies “KorgStrings001.aif” by humphreyswill (Freesound 61109, CC BY 4.0); that attribution is retained in [assets/audio/theme-sfx/THIRD-PARTY-NOTICES.md](../../assets/audio/theme-sfx/THIRD-PARTY-NOTICES.md).

### Runtime and acceptance

- J.A.R.V.I.S. and Cute Mode each own their own touch SoundPool; they do not route through the public Soft Arcade/game sound controller.
- The feature module owns the two entry sequences so they start with the matching visual transition and can continue naturally across the transition-to-dashboard handoff.
- Both themes read the existing master mute and dedicated Nerds Only feedback volume (nerds_feedback, default 40%). No new volume slider or separate preference was added.
- Taps are throttled to prevent repeated rapid-fire sounds. No sound plays from animation redraw, feed refresh or progress percentage changes.
- Exact paths, sizes, source URLs, CC0 statements, upstream mirrors and Git blob identities are listed in [assets/audio/theme-sfx/manifest.json](../../assets/audio/theme-sfx/manifest.json).
- The code and resource packaging are CI-verifiable. Physical speaker/headphone audition, perceived loudness and entry timing still require acceptance on the Galaxy M06 5G and Redmi Pad.


## 15. Theme SFX output-volume routing correction — 2026-12-21

The first theme-audio build used `USAGE_ASSISTANCE_SONIFICATION`. Android maps that usage to the system-sound volume context, which can be muted independently from media volume. This made theme clips inaudible on configurations where media volume was up but system sounds were muted. The runtime now uses `USAGE_GAME` with sonification content for all six theme clips, aligning them with the app's media/game output path. The Settings-to-Nerds-Only entry and both theme Activities set hardware volume control to `STREAM_MUSIC`. Internal SoundPool gains were increased from the first quiet mix; the `nerds_feedback` setting still multiplies them and global mute still overrides playback. Source-level checks enforce this routing choice.
