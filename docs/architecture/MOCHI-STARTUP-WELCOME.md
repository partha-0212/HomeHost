# Mochi's randomized startup welcome

**Status:** Five-second delayed-reveal refinement merged to `main`; final Android CI passed. Owner real-device review remains pending. This is a standalone arcade-shell polish pass and does not advance or begin Goal 06.

## Behaviour

- A full-screen startup interstitial appears only when the arcade Activity is created as a fresh launch.
- The first **1,500ms** are deliberately blank: only the Soft Arcade background is visible. Mochi, the wordmark, decorative sparkle and speech bubble are all hidden, and the random phrase is not selected until this quiet loading interval has elapsed.
- At the 1.5-second mark, Mochi appears already winking at the same moment as the random speech bubble. Both pop into view together; Mochi gets a pronounced entrance bounce and the wink is held for **1,350ms** before the open-eye expression returns.
- The full greeting composition remains readable for **3,500ms after reveal**, then the animated path fades into the arcade home over **400ms**. Total animated launch-to-home time is approximately **5,400ms**.
- Reduced Motion and disabled system animator scale preserve the 1,500ms blank interval and the same 5,400ms total duration. The greeting and wink appear together as a static composition, with no movement or exit fade.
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
- Android's reduced-motion preference and a disabled system animator scale suppress movement. The blank loading interval is preserved; the greeting appears as a static winking composition and remains for the same full startup duration.
- The bubble text is exposed to accessibility services as Mochi's spoken line; the mascot artwork and decorative tail remain decorative.
- The welcome uses the existing Soft Arcade palette and original mascot artwork. The wink is a matching vector expression rather than a generic emoji or unrelated illustration.

## Verification

- Phrase count, uniqueness, forbidden-topic screening, no-consecutive-repeat selection and first-launch index bounds are covered by JVM tests.
- `MochiWelcomeTimingTest` verifies the 1,500ms blank phase, 1,350ms wink hold, 3,500ms readable greeting hold and at least 5,000ms total in both motion modes.
- The source validator parses both vector resources and repeats the static phrase/privacy checks.
- Final Android CI run [50549116902 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549116902) passed source validation, `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload on head `4832bc5f066eb6b9b0d5443a044111d7b81e3b90`.
- Timing refinement CI [50549935846 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549935846) passed source validation, `testDebugUnitTest`, `assembleDebug` and APK artifact upload on head `ce6a4a0df19abf132fb8b6d201f71edbd446034f`.
- Final PR CI [50551098070 — success](https://github.com/partha-0212/HomeHost/actions/runs/50551098070) passed source validation, `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload on validated head `985bdf677816c81e00279ff6fb760a47fa9504c5`.
- Real-device review of actual timing, visual balance, TalkBack announcement and reduced-motion presentation remains pending before owner acceptance.
