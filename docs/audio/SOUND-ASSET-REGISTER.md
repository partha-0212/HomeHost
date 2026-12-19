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


## 7. Game-specific background music shortlist

### Direction

Give each game its own calm, memorable musical identity while keeping the six tracks inside one coherent casual-arcade sound world. The desired feeling is **soothing, lightly playful and gently propulsive**, in the broad spirit of a polished match/puzzle game such as Candy Crush — not a copy of its melodies, motifs, arrangement, branding or distinctive sounds.

- One unique loop per game; do not reuse the same track across the six launch games.
- Instrumental, non-intrusive music should sit below gameplay effects.
- No soundtrack autoplay on the arcade home screen. Start the relevant track only after a game becomes active.
- Provide a separate **Music** volume control, independent from UI sounds, game sound effects and notifications. Global mute overrides all app audio.
- Loop continuously without an audible seam; fade in on game entry/resume and fade down on pause, exit, app backgrounding or audio-focus interruption.
- Do not allow background music to compete with calls, speech or important notifications. Follow Android audio-focus behaviour; pause or duck when required.
- Keep the music player separate from SoundPool. SoundPool remains for short effects; choose and test a dedicated streaming/looping playback path when the game shell is implemented.

### Candidate source pack

**[Tiny Puzzle BGM Loops Vol.1 — yema7582](https://yema7582.itch.io/tiny-puzzle-bgm-vol1)**

- 10 short background-music loops intended for puzzle, cozy and casual games.
- Each loop is described by the creator as an eight-bar seamless loop, with note/reverb tails wrapped so the loop returns without a gap or click.
- Supplied as 44.1 kHz, 16-bit stereo WAV and OGG. The OGG-only archive is listed as 7.5 MB; the full WAV+OGG archive is 44 MB.
- The creator states the sounds are synthesized (sine pads, FM bells, plucked strings, marimba and simple drums), with no samples, sample libraries or generative-AI music models.
- Licence shown on the original listing: **CC0**. The listing permits commercial use and says attribution is not required. Mochi Hub will nevertheless retain the creator, source URL and licence record as provenance. The creator asks users not to register the loops with Content ID.
- The pack is a candidate source, not a quality guarantee. Track descriptions and BPM are taken from the creator's listing; they do not replace listening.

### Provisional one-track-per-game mapping

| Game | Candidate loop | BPM | Creator-described role | Why this is the first audition choice | Status |
|---|---|---:|---|---|---|
| 4096 | Quiet Gears | 84 | Clockwork puzzle | A measured puzzle bed to sit under tile planning | Listen required |
| Maze | Glass Maze | 100 | Bright level | A little more movement for exploration without reusing another game's cue | Listen required |
| Tetris | Last Piece | 104 | Final stage | The most forward-moving candidate for a faster, rhythmic game | Listen required |
| Snake | Moss Garden | 70 | Idle | The slowest, most relaxed candidate for unhurried play | Listen required |
| Sudoku | Rain Window | 80 | Focus | A focus-oriented bed for longer thinking sessions | Listen required |
| Minesweeper | Deep Library | 66 | Mystery | A quiet, restrained mystery mood for careful deduction | Listen required |

Four additional loops remain unassigned as alternates: Tide Pool (92 BPM, menu), Paper Lanterns (76 BPM, night), Star Chart (88 BPM, map screen) and Tea Time (96 BPM, shop). They are not approved defaults.

### Music audition and acceptance

The original pack listing is the listening/download entry point. Audition all six assigned loops before selecting the final set. Reject any loop that feels busy, repetitive, overly bright, emotionally tense, or fatiguing when played for an extended session.

| Candidate | Redmi Pad / tablet speaker | Second phone speaker | Headphones | Result |
|---|---|---|---|---|
| Quiet Gears — 4096 | Pending | Pending | Pending | Not approved |
| Glass Maze — Maze | Pending | Pending | Pending | Not approved |
| Last Piece — Tetris | Pending | Pending | Pending | Not approved |
| Moss Garden — Snake | Pending | Pending | Pending | Not approved |
| Rain Window — Sudoku | Pending | Pending | Pending | Not approved |
| Deep Library — Minesweeper | Pending | Pending | Pending | Not approved |

Do not copy all ten tracks into the APK by default. After audition, extract only the chosen six OGGs, record each file's duration, size and SHA-256, and test the actual loop boundary and perceived loudness on both Android devices. The pack's 7.5 MB archive size is not the installed size of the six selected tracks.

## 8. Owner feedback and approval boundary

- **Short UI/game effect shortlist:** positive owner feedback received on 2026-12-20. The device-specific checks in Section 5 remain pending unless separately recorded.
- **Game background music:** the six-track mapping above is provisional and has not been auditioned or approved.
- **Shipping/integration:** no audio binary has been added to the app or APK. Approval of a candidate list is not the same as integration or device acceptance.
