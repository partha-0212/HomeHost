# Mochi Hub — Sound Asset Register

**Status:** SFX shortlist received positive owner feedback; BGM shortlist mapped; no sound binary approved for shipping  
**Last checked:** 2026-12-20  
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
- No sound plays until its sample has passed provenance, technical and listening review.

## 2. Rating-led candidate shortlist

The following items are from GameAudio's Freesound pack **Game Audio - UI SFX**. The pack contains buttons, clicks, pings, blips and short interface effects. Ratings below are a snapshot of the Freesound ratings visible during research on 2026-12-19; they can change. Per-sound technical details and licence labels were checked on each sound page.

| Candidate | Rating snapshot | Source metadata | Potential role | Status |
|---|---:|---|---|---|
| [Beep Space Button](https://freesound.org/people/GameAudio/sounds/220206/) | 4.8/5, 34 ratings | WAV, 0.500s, 44.1kHz, 16-bit, stereo, 87.4KB; CC0 1.0 | Short confirm/selected action | Listen required |
| [Teleport Casual](https://freesound.org/people/GameAudio/sounds/220202/) | 4.9/5, 46 ratings | WAV, 1.001s, 44.1kHz, 16-bit, stereo, 173.7KB; CC0 1.0 | Deliberate navigation/entry transition | Listen required; likely trim if tail is too long |
| [Bonk Click w/deny feel](https://freesound.org/people/GameAudio/sounds/220210/) | 4.9/5, 30 ratings | WAV, 0.999s, 44.1kHz, 16-bit, stereo, 173.3KB; CC0 1.0 | Rejection/error candidate | Listen required; may be too comic or punchy for the product |
| [Ping Bing](https://freesound.org/people/GameAudio/sounds/220212/) | 4.6/5, 52 ratings | WAV, 1.000s, 44.1kHz, 16-bit, stereo, 173.4KB; CC0 1.0 | Success/attention candidate | Listen required; tail may be too long for frequent UI |
| [Teleport — darker](https://freesound.org/people/GameAudio/sounds/220205/) | 4.5/5, 13 ratings | WAV, 0.499s, 44.1kHz, 16-bit, stereo, 87.2KB; CC0 1.0 | Possible later Nerds Only/J.A.R.V.I.S. cue | Listen required; not an arcade-default sound |

The pack and individual source pages are linked above. Rating data is not treated as proof of sonic suitability. On 2026-12-20 the owner responded positively to the SFX shortlist (“Nice sound effects.”); that is recorded as positive feedback, not as proof that the device-specific matrix below has been completed. The higher-rated “Bonk” entry is intentionally not pre-approved: its descriptive tone may be too comic for the restrained product identity.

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

## 5. Audition record — required before approval

No audio file has been added to the APK or repository yet. This is deliberate: the owner has responded positively to the short-effect shortlist, but the device-specific matrix below remains unverified and the new music candidates still require audition.

| Test | Redmi Pad / tablet speaker | Second phone speaker | Headphones | Result |
|---|---|---|---|---|
| Beep Space Button — normal / low volume | Pending | Pending | Pending | Not approved |
| Teleport Casual — normal / low volume | Pending | Pending | Pending | Not approved |
| Bonk Click — normal / low volume | Pending | Pending | Pending | Not approved |
| Ping Bing — normal / low volume | Pending | Pending | Pending | Not approved |
| Teleport — darker — normal / low volume | Pending | Pending | Pending | Not approved |

The owner should listen to the linked preview pages on the actual tablet/phone speakers. Final integration waits until the short list is narrowed and audible quality, fatigue, perceived loudness and tonal fit have been checked. A visual mock or metadata check cannot replace this test.

## 6. Asset provenance fields

When an asset is approved, add:
- final asset key and usage event
- original title, creator and direct source URL
- exact licence and licence URL
- downloaded filename, file size, duration, format, sample rate, bit depth, channels
- original SHA-256 and processed SHA-256
- edit notes (trim, fades, gain, format conversion)
- target-device audition notes and owner approval date
- source/attribution notice included in the project

No asset is marked **Approved** until every field and audition is complete.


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

### Provisional one-source-per-game shortlist

| Game | Source and candidate | Musical identity | License / technical notes | Status |
|---|---|---|---|---|
| **4096** | [Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1), **Quiet Gears** | The pack's gentle synthesized clockwork-puzzle palette: sine pads, FM bells, plucked strings, marimba and light percussion. This pack is used by 4096 only. | CC0; creator lists 44.1 kHz/16-bit stereo WAV + OGG; eight-bar seamless loops. OGG-only pack listed as 7.5 MB. No samples or generative-audio model. | Listen required |
| **Maze** | [Rune Halls — sheetwise](https://sheetwise.itch.io/rune-halls-bgm-loops), **Moonwell Glade** | Fantasy exploration: bowed strings, harp, choir-like pads, bells and hand drums; the creator labels this loop as forest/overworld. | CC0 1.0; OGG pack listed as 3 MB, WAV also supplied; 44.1 kHz stereo; 25.3-second seamless eight-bar loop at 76 BPM. | Listen required |
| **Tetris** | [Not Jam Music Pack 2 — Not Jam](https://not-jam.itch.io/not-jam-music-pack-2), **Peak Performance** | Distinct classic Game Boy/NES-style chiptune palette, with pulse-wave character rather than the other games' ambient/orchestral textures. | CC0 1.0; OGG pack listed as 31 MB and WAV also supplied. The source lists a loopable file named `peak_performance_loopable.wav`. | Listen required |
| **Snake** | [Harmony in the Mists — Tsorthan Grove](https://opengameart.org/content/harmony-in-the-mists) | Meditative, nature-led ambient composition; the source description evokes a quiet misty mountain and cherry-blossom setting. | CC0; FLAC source. The creator listing describes a 2:53 track and a shorter looping edit. Check sample rate/file size and convert only if needed. | Listen required |
| **Sudoku** | [Quiet Hours — CSAF / Core Systems Asset Factory](https://csaf.itch.io/quiet-hours), **Reading-screen drumless variant** | A separate lo-fi / soft-jazz language with piano, electric piano, vibraphone, nylon guitar and kalimba; use the drumless reading variant to keep concentration clear. | Royalty-free for commercial games, no attribution; raw asset resale prohibited. Full pack is paid (USD 5.59 minimum shown when checked); four full-track previews are free. 36 long loops plus 8 cues, OGG + MIDI; loops at least 96 seconds. | Preview / license review required |
| **Minesweeper** | [Dark Woods Loop — beardalaxy](https://opengameart.org/content/dark-woods-loop) | Restrained woodland mystery / intrigue, deliberately darker than the other five without becoming a horror alarm. | CC0; OGG; 686.7 KB on the OpenGameArt listing. Credit appreciated but not required. | Listen required |

The sources above are six different creators/assets. For every game, only the final chosen file from its assigned source is considered; unused pack tracks remain unassigned. The Sudoku pack is a paid candidate, not an automatic purchase.

### Music audition and acceptance

The source pages and free previews are listening entry points where available. Track descriptions and written metadata are screening signals, not proof of musical quality. Reject any track that feels grating, melodically repetitive, emotionally wrong for the game, too busy, or fatiguing after extended play.

| Candidate | Redmi Pad / tablet speaker | Second phone speaker | Headphones | Result |
|---|---|---|---|---|
| Quiet Gears — 4096 | Pending | Pending | Pending | Not approved |
| Moonwell Glade — Maze | Pending | Pending | Pending | Not approved |
| Peak Performance — Tetris | Pending | Pending | Pending | Not approved |
| Harmony in the Mists — Snake | Pending | Pending | Pending | Not approved |
| Quiet Hours reading / drumless — Sudoku | Pending | Pending | Pending | Not approved |
| Dark Woods Loop — Minesweeper | Pending | Pending | Pending | Not approved |

Before adding any music file, verify the exact download's licence text, record its source/creator, format, sample rate, channels, duration, size and SHA-256, and test loop boundaries/fades. Normalize perceived loudness across the six choices without flattening their dynamics. Do not bundle entire asset packs when only one track is selected.

## 8. Owner feedback and approval boundary

- **Short UI/game effect shortlist:** positive owner feedback received on 2026-12-20. The device-specific checks in Section 5 remain pending unless separately recorded.
- **Game background music:** the first six-title mapping from the Tiny Puzzle pack has been superseded after owner feedback. That pack is now reserved for 4096 only; five other games now have candidates from five separate creators/sources. All six remain provisional and unauditioned.
- **Shipping/integration:** no audio binary has been added to the app or APK. Approval of a candidate list is not the same as integration or device acceptance.


## 9. Independent J.A.R.V.I.S. and Cute Mode sound identities

The Nerds Only themes need separate sound design, not the same effects with different pitch, volume or colour. Their event meaning remains equivalent, but each theme has its own audio vocabulary, touch feedback and loading signature.

| Theme | Touch / selection identity | Loading / startup identity | Candidate source |
|---|---|---|---|
| **J.A.R.V.I.S.** | Restrained digital ticks, precise relay clicks, clean confirmation chirps and controlled scanner/data accents. Low-fatigue, instrument-like rather than arcade-comic. | A short system wake / power-core sequence: quiet boot cue, rising charge/energy swell, scan/lock, then a clean ready confirmation. A sustained power-core loop is allowed only for genuinely long operations and must stop immediately when loading ends. | [Sci-Fi UI & Hologram SFX — Lowbit Lab Audio & FX](https://lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds). 118 sounds; boot/power, charge, access, hologram, data and scan families; WAV 48 kHz/24-bit mono + OGG; creator reports measured loudness and click-free loops. Royalty-free for commercial and non-commercial projects, no credit required; do not redistribute raw files. Paid pack (USD 4.99 minimum shown in the current listing checked 2026-12-20); free sample and preview available. |
| **Cute Mode** | Soft rounded toy/wood clicks, bubbly pops, warm mallet/kalimba notes, tiny bell and music-box accents. Adorable and expressive without sounding like a baby's toy on every tap. | A tiny welcoming sequence: soft puff/pop, two-note upward mallet or music-box lift, then a sparkle/chime when ready. Use one short finite sequence per meaningful load; do not repeat it for every spinner frame. | [Bubble Mallet UI SFX — Eight Lanes Co.](https://eightlanesco.itch.io/bubble-mallet-ui-sfx). 364 sounds across 43 categories, 6–12 audibly different variants each; buttons, menus, pops, bells, music-box chimes and sparkles; WAV 48 kHz/24-bit mono + OGG. Royalty-free for personal/commercial projects, no credit required; do not redistribute raw files. Paid pack (USD 3.99 minimum shown in the current listing checked 2026-12-20); free 24-sound sample and preview available. |

### Theme sound rules

- Do not reuse the same source pack for both themes.
- Do not make one theme sound like the other with simple pitch-shifting. Their instruments, transients, envelopes, harmonics, rhythms and loading sequences must be recognizably different.
- The loading cue is a **state transition**, not a spinner soundtrack. Play once at the beginning of a meaningful wait; optionally use a quiet loop only after a defined duration; stop/fade immediately on completion, cancellation or failure.
- Avoid an audible cue for every tiny redraw, progress percentage or repeated touch. Respect reduced-motion, mute and volume settings.
- Keep theme-specific sound volume independent from music, ordinary game effects and notifications. Global mute still wins.
- Both packs are candidates, not approved assets. Audition their free samples and paid previews before choosing individual files. Record final filenames, creator, exact licence, edit history, hashes and device results.

## 10. Owner feedback and approval boundary

- **Short UI/game effect shortlist:** positive owner feedback received on 2026-12-20. The per-device checks in Section 5 remain pending unless separately recorded.
- **Game background music:** the corrected six-source mapping is provisional and has not been auditioned or approved.
- **Nerds Only theme effects:** the separate J.A.R.V.I.S. and Cute Mode source packs are candidates only; neither theme's touch/loading cues are approved.
- **Shipping/integration:** no audio binary has been added to the app or APK. Approval of a candidate list is not the same as integration or device acceptance.
