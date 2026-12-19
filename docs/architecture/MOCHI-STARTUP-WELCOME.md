# Mochi's randomized startup welcome

**Status:** 10.3-second staged sequence and local startup preparation — merged to `main`; automated verification passed; owner device review pending.  
**Applies to:** Fresh launcher Activity creation only. Returning from Settings or moving between game routes does not replay it.

## Choreography · 10.3 seconds minimum

| Time | What the player sees | What the app prepares |
|---:|---|---|
| 0.0–3.2s | Mochi is already visible, open-eyed, beside the Mochi Hub wordmark. A small, quiet preparation indicator sits below. No greeting text is shown yet. | A worker thread reads local UI/accessibility/save defaults, touches the Settings/game catalog and reads only local 4096 best-score metadata. |
| 3.2–8.0s | One random greeting appears in the speech bubble while Mochi remains open-eyed. The line receives a full **4.8-second** reading window. | The home is already composed underneath. No blocking task runs on the UI thread. |
| 8.0–8.8s | The speech bubble clears; Mochi holds eye contact for **0.8 seconds**. | No new work is required for the visual pause. |
| 8.8–9.7s | Mochi gives one deliberate **0.9-second wink**. | The app is ready to reveal the arcade home. |
| 9.7–10.3s | The splash fades away over **0.6 seconds**, revealing the home screen underneath. | The Activity continues normally. |

The line is therefore read before the wink begins. Mochi is open-eyed during both preparation and the complete reading window; the wink is the final character beat immediately before the home transition.

## Motion and reduced-motion behaviour

- Standard motion uses a restrained speech reveal, a tiny scale response on the character, a 0.9-second wink hold and a 0.6-second exit fade.
- Reduced Motion or a zero system animator scale removes the alpha/scale/rotation effects. It preserves the same order and minimum schedule: open-eyed preparation, readable line, quiet look pause, static wink expression, then immediate home reveal at the end of the reserved fade slot.
- The splash is shown only for a fresh Activity launch. Activity recreation restores the existing route and does not replay the welcome.
- The underlying home is built before the interstitial is shown and remains inaccessible to TalkBack until the splash is removed.
- The greeting becomes a polite live-region announcement only when it is revealed. Mochi and decorative sparkles remain non-verbal artwork.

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

- MochiWelcomeTimingTest checks the 3.2s preparation, 4.8s reading window, 0.8s look pause, 0.9s wink, 0.6s fade and the 10.0s total in both motion modes.
- Static validation checks the preparation worker, local-only task boundary, accessibility gating and phrase-bank privacy rules.
- PR [#12](https://github.com/partha-0212/HomeHost/pull/12) and post-merge main CI [50554906166 — success](https://github.com/partha-0212/HomeHost/actions/runs/50554906166) passed source validation, JVM tests, debug APK assembly and artifact upload.
- The verified debug APK SHA-256 is `33f9e14d4ff26a66f9306b5d70c29834cc2acce650614bf883019a196b5bd663`.
- Real-device checks remain necessary for actual animation cadence, TalkBack announcement timing and visual balance.

