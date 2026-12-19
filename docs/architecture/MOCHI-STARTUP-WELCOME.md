# Mochi's randomized startup welcome

**Status:** Implemented as a small arcade-shell polish pass. It does not advance or begin Goal 06.

## Behaviour

- A short, full-screen greeting appears only when the arcade Activity is created as a fresh launch.
- Mochi pops into view, performs one wink approximately one second after launch, then returns to the normal open-eye expression after a 750ms wink hold.
- The speech bubble remains fully visible for at least 3,000ms. The animated path then fades into the arcade home over 300ms (about 3.3 seconds from launch to the home screen). The Reduced Motion/static path keeps the greeting visible for the same 3,000ms without movement.
- A speech bubble above Mochi shows one line selected at random from a bank of **280 distinct phrases**.
- The bank contains general cute/flirty welcomes and a small set of playful references to the six arcade games.
- A separate local preference stores only the previous phrase index. The next launch chooses from the other 279 entries, so the same line cannot repeat immediately.
- Phrase selection and the animation are fully offline. No request is sent and no user, account or device data is read.
- The original home-screen layout remains underneath the welcome and is unchanged once the overlay leaves.

## Copy and privacy boundary

Mochi speaks only in a playful mascot voice. The phrase bank is limited to greetings, harmless compliments, light mischief and optional jokes about the arcade games. It does not advertise, hint at, name or imply the existence of messaging, calls, camera, microphone, files, notifications, pairing, remote access, monitoring, account/security workflows or any destination inside **Nerds Only**.

The phrase bank is a standalone local class with no dependency on the comms or protected-area code. Static checks and unit tests reject the relevant private/control vocabulary so future edits cannot quietly turn the welcome into a feature teaser.

## Accessibility and lifecycle

- The greeting is a short cold-start overlay; returning from Settings or navigating between arcade destinations does not replay it.
- Android's reduced-motion preference and a disabled system animator scale suppress movement. The static greeting remains visible for the full three-second minimum before the home appears.
- The bubble text is exposed to accessibility services as Mochi's spoken line; the mascot artwork and decorative tail remain decorative.
- The welcome uses the existing Soft Arcade palette and original mascot artwork. The wink is a matching vector expression rather than a generic emoji or unrelated illustration.

## Verification

- Phrase count, uniqueness, forbidden-topic screening, no-consecutive-repeat selection and first-launch index bounds are covered by JVM tests.
- The source validator parses both vector resources and repeats the static phrase/privacy checks.
- Final Android CI run [50549116902 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549116902) passed source validation, `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload on head `4832bc5f066eb6b9b0d5443a044111d7b81e3b90`.
- Timing refinement CI [50549935846 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549935846) passed source validation, `testDebugUnitTest`, `assembleDebug` and APK artifact upload on head `ce6a4a0df19abf132fb8b6d201f71edbd446034f`.
- Actual animation timing, visual balance, TalkBack announcement and reduced-motion presentation should still be reviewed on the installed phone build.
