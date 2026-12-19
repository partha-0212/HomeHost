# Mochi Hub — Sound Asset Register

**Status:** Candidate curation only; no sound has been approved for shipping  
**Last checked:** 2026-12-19  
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

The pack and individual source pages are linked above. Rating data is not treated as proof of sonic suitability. The higher-rated “Bonk” entry is intentionally not pre-approved: its descriptive tone may be too comic for the restrained product identity.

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

No audio file has been added to the APK or repository yet. This is deliberate: the available web metadata confirms rating, format and licence, but does not prove how the sample sounds on the target devices.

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
