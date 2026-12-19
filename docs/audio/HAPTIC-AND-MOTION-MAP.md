# Mochi Hub — Haptic and Motion Interaction Map

**Status:** Goal 02 interaction specification complete; physical haptic verification deferred until real controls exist (Goal 04 and applicable game/theme implementation goals)  
**Applies to:** Arcade and ordinary Settings. Nerds Only may use distinct visual/sound expression but must preserve event semantics.

## 1. Shared event vocabulary

The UI, sound and haptic layers must refer to the same semantic events. A control must not produce three different feedback patterns in three different parts of the app.

| Event | Visual response | Sound | Haptic |
|---|---|---|---|
| Tap / select | Immediate pressed state | Optional very soft short tick; off by default for dense lists | System context-click only when enabled |
| Open a destination | Short, clear transition | No sound by default; optional quiet navigation cue | One light context-click |
| Toggle setting | State changes immediately | Muted switch tick, optional | Light context-click |
| Confirm a meaningful action | Clear state/result change | Short positive cue | Confirm on supported Android versions |
| Reject / invalid action | Inline error and focus on correction | Quiet neutral low cue, never a loud buzz | Reject on supported versions; otherwise no extra haptic |
| Game success | Game-specific animation/result | Short success motif | One clear confirm or game-defined pattern |
| Game failure | Clear retry/result state | Subtle low cue; not a punitive alarm | Optional subtle reject |
| Slider/drag snap | Small visual snap | No repeated audio | Light tick only at meaningful detents |
| Incoming message/call | In-app status and OS notification policy | Notification channel sound, not UI SoundPool | Notification channel haptic policy |

Do not play sound and vibration for every repeated movement, scroll frame or key repeat. Respect user preferences and Android system settings.

## 2. Android haptics strategy

Prefer `View.performHapticFeedback(HapticFeedbackConstants...)` for ordinary control feedback. Android documents that this route does not require the `VIBRATE` permission and respects the system's touch-feedback preference.

Initial mapping:
- standard action/toggle: `CONTEXT_CLICK`
- keypad-like input: retain the platform's normal keyboard behaviour rather than adding another buzz
- success confirmation: `CONFIRM` where the API level supports it
- rejected action: `REJECT` where the API level supports it
- slider/selection detent: `CLOCK_TICK` only when the detent is meaningful and not on every pixel of movement

Rules:
- Use predefined action semantics before custom waveforms.
- No long one-shot vibration for a routine tap.
- If the device does not support a clear effect, do not substitute a harsh buzzing effect.
- Haptic feedback has independent app preferences, but disabling Android touch feedback must be respected.
- No `VIBRATE` permission is planned for this shared UI foundation. Revisit only if a later feature proves that custom haptic effects are necessary and the owner approves the permission rationale.

These rules follow Android's haptics guidance: use action-oriented constants, keep effects proportional to importance/frequency, and prefer no effect over a buzzy effect.

**Goal 02 boundary:** the semantic events, Android API choice and motion timing are specified here. Physical actuator feel cannot be validated in this documentation/resource-only milestone because no arcade controls exist yet. Verify the shared arcade events on real controls during Goal 04 and game modules; verify the distinct Nerds Only theme expressions when Goals 13–14 create those controls. This is a scheduled downstream test, not an uncompleted Goal 02 design decision.

## 3. Motion timing and synchronisation

The semantic timing tokens are in `android/app/src/main/res/values/integers.xml`.

- Press/selection feedback: 100–150ms.
- Local state/control transition: 150–200ms.
- Card/content transformation: 200–250ms.
- Page/sheet transition: 250–300ms.
- One emphasized transition: up to 350ms, used sparingly.

Animation, sound and haptics must agree on the event's timing. A haptic that occurs after its visual state change feels broken. Sound should be short enough to end before the next repeated interaction; long effects should not overlap themselves.

Respect system animation scale and reduced-motion preferences. Never delay the user's action until an animation finishes.

## 4. Settings and accessibility requirements

The future Settings area must expose:
- UI sounds: on/off and volume
- game sounds: on/off and volume
- notification sounds: use Android notification channels/settings
- haptics: on/off (while still respecting Android system haptic settings)
- global mute
- reduced motion / system animation preference

Do not add multiple master switches that contradict one another. Show the effective state clearly if global mute overrides per-category volume.

## 5. Verification checklist for implementation

When the feedback layer is implemented:
- [ ] no audio is played before samples are loaded
- [ ] no sound load/decode occurs on the main thread
- [ ] SoundPool stream count is bounded
- [ ] sound is silent when global mute or the category setting is off
- [ ] audio focus and active calls are respected
- [ ] audio stops/pauses appropriately when the app backgrounds
- [ ] no haptic is issued when haptics are disabled
- [ ] Android system touch-feedback preference is respected
- [ ] unsupported haptic constants are not invoked below their API level
- [ ] repeated taps do not stack noisy sound or vibration
- [ ] reduced-motion mode removes non-essential animation
- [ ] target-device checks cover both the tablet and second phone

## References

- [Android haptics design principles](https://developer.android.com/develop/ui/views/haptics/haptics-principles)
- [Android haptic feedback APIs](https://developer.android.com/develop/ui/views/haptics/haptics-apis)
- [Android SoundPool API](https://developer.android.com/reference/android/media/SoundPool)
- [Android AudioAttributes API](https://developer.android.com/reference/android/media/AudioAttributes)
- [Material Components Android motion system](https://github.com/material-components/material-components-android/blob/master/docs/theming/Motion.md)
- [Android property animation](https://developer.android.com/develop/ui/views/animations/prop-animation)


## 5. Theme-specific Nerds Only touch and loading sounds

J.A.R.V.I.S. and Cute Mode share event semantics, but their sound identities must be independently designed. They are not skins of one another and must not share a generic touch/loading sound with only pitch, tempo or volume changes.

**J.A.R.V.I.S.**
- Touch: precise, restrained digital ticks / relay confirmations, clean high-tech chirps for meaningful success and deliberate low electronic acknowledgement for state changes.
- Loading: a deliberate boot / power-core wake sequence that rises like a system charging, adds a scan/lock accent, then resolves into a clear ready tone.
- Keep it cinematic but short. No sirens, harsh alarms or continuous sci-fi noise bed for ordinary navigation.

**Cute Mode**
- Touch: warm, rounded pop or toy/wood click, with soft bubbly and bell-like confirmation.
- Loading: a brief adorable welcome sequence — soft puff, gentle upward music-box/mallet notes and a sparkle when ready.
- Avoid squeaky voices, cartoonish overacting or a repetitive jingle that becomes tiring.

**Shared loading rules**
- Play a loading cue once when a meaningful wait begins, not on every spinner redraw or percentage tick.
- For a genuinely long process, a very quiet theme-specific loop may be used after a delay; it must stop/fade immediately on success, failure, cancellation or app backgrounding.
- Do not play loading sounds for instant operations.
- Theme feedback volume is independently adjustable from game music, game effects and notifications; global mute overrides all.
- Loading sound duration must not delay an operation or announce success before the operation has succeeded.
- Keep these profiles separate from the six game soundtracks and the arcade's shared Soft Arcade SFX family.

See [the sound register](SOUND-ASSET-REGISTER.md) for the separate candidate source packs and licence details.
