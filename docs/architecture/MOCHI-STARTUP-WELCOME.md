# Mochi's randomized startup welcome

**Status:** Shared typewriter refinement merged to `main` in PR #13; Android CI passed; owner device review pending.  
**Applies to:** Fresh launcher Activity creation only. Returning from Settings or moving between game routes does not replay it.

## Choreography · approximately 11.3–12.05 seconds

| Time | What the player sees | What the app prepares |
|---:|---|---|
| 0.0–3.2s | Mochi is already visible, open-eyed, beside the Mochi Hub wordmark. A small, quiet preparation indicator sits below. No greeting text is shown yet. | A worker thread reads local UI/accessibility/save defaults, touches the Settings/game catalog and reads only local 4096 best-score metadata. |
| 3.2s onward · 1.0–1.75s | The local greeting types into the speech bubble one character at a time, with a slim caret. The rate is **25ms per character**. Mochi remains open-eyed. | No model or network request is made; the phrase is selected from the existing local 280-line bank. |
| After final character · 4.8s | The completed greeting remains fully visible for the full **4.8-second** reading window. | The home is already composed underneath. No blocking task runs on the UI thread. |
| Then · 0.8s | The speech bubble clears; Mochi holds eye contact for **0.8 seconds**. | No new work is required for the visual pause. |
| Then · 0.9s | Mochi gives one deliberate **0.9-second wink**. | The app is ready to reveal the arcade home. |
| Final · 0.6s | The splash fades away over **0.6 seconds**, revealing the home screen underneath. | The Activity continues normally. |

The line is typed before its reading window begins. Mochi is open-eyed during both preparation and the complete reading window; the wink is the final character beat immediately before the home transition. Total elapsed time is 3.2s preparation + phrase-length-dependent typing + 4.8s reading + 0.8s look pause + 0.9s wink + 0.6s fade: approximately **11.3–12.05 seconds** for the current 40–70 character bank.

## Motion and reduced-motion behaviour

- Standard motion uses the shared 25ms-per-character typewriter, a tiny scale response on the character, a 0.9-second wink hold and a 0.6-second exit fade.
- Reduced Motion or a zero system animator scale removes the character-by-character typing and alpha/scale/rotation effects. The full sentence appears immediately, but the same phrase-length-dependent typing interval is reserved before the 4.8-second reading window. It then preserves the order: open-eyed preparation, readable line, quiet look pause, static wink expression, then home reveal at the end of the reserved fade slot.
- The splash is shown only for a fresh Activity launch. Activity recreation restores the existing route and does not replay the welcome.
- The underlying home is built before the interstitial is shown and remains inaccessible to TalkBack until the splash is removed.
- The typewriter never exposes per-character announcements. TalkBack receives the complete sentence once after the line finishes; Mochi and decorative sparkles remain non-verbal artwork.

## Phrase and privacy rules

- The speech bubble selects one line from the existing bank of **280 distinct phrases**.
- A separate local preference prevents immediate repetition across fresh launches.
- The phrase bank remains limited to general cute/flirty greetings and light references to the six games. It does not mention communications, camera/microphone, files, notifications, pairing, remote access, monitoring, accounts or Nerds Only.
- Phrase selection is local and offline.

## Startup preparation contract

ArcadeStartupPreparation runs on a named worker thread during the first 3.2 seconds. The current safe tasks are deliberately modest:

1. Read local text-size, reduced-motion, haptics, autosave and offline-play preferences.
2. Touch the Settings category, game list and 4096 preference catalog.
3. Read the locally stored 4096 best-score value.
4. Warm the static greeting-bank metadata without selecting the line early.

This is preparation, not a service-start command. It does **not** initialize Firebase or any network session, request permissions, inspect shared storage, start HostService, start camera/microphone capture, or start notification-history access.

Future Android-only startup tasks may be registered only when their own feature has explicit saved opt-in, current permissions, OS lifecycle eligibility and any required foreground-service notification. They must be idempotent, bounded, non-blocking and safe to defer. Splash time never bypasses Android permission prompts or background-start restrictions. Optional preparation failures are logged and ignored; they cannot crash the app or trap the user on the splash.

## Verification

- MochiWelcomeTimingTest checks the 3.2s preparation, 25ms-per-character typing slot, 4.8s reading window, 0.8s look pause, 0.9s wink, 0.6s fade and the 11.3–12.05s range in both motion modes.
- Static validation checks the preparation worker, local-only task boundary, accessibility gating, shared typewriter hookup and phrase-bank privacy rules.
- PR [#12](https://github.com/partha-0212/HomeHost/pull/12) and post-merge main CI [50554906166 — success](https://github.com/partha-0212/HomeHost/actions/runs/50554906166) passed source validation, JVM tests, debug APK assembly and artifact upload.
- The verified debug APK SHA-256 for the preceding 10.3-second startup build was `33f9e14d4ff26a66f9306b5d70c29834cc2acce650614bf883019a196b5bd663`.
- The companion/typewriter refinement CI [50558139277 — success](https://github.com/partha-0212/HomeHost/actions/runs/50558139277) passed all 94 source checks, JVM tests, debug APK assembly and artifact upload. Artifact SHA-256: `6fba41a6e4df19bf5acaa5004ac948f52ed5422b7e70fb6b90ee41e181e5ee87`.
- Real-device checks remain necessary for actual animation cadence, TalkBack announcement timing and visual balance.



## Shared game companion connection

The startup greeting and in-game companion share the same `MochiTypewriter` implementation. The cross-game behaviour, board-relative sizing, local event pools, message cadence and per-game placement contracts are specified in [Mochi's cross-game companion](MOCHI-COMPANION.md).
