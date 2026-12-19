# Architecture notes

## Current source boundaries

- `android/`: native Android host, foreground service, Firebase runtime, WebRTC transport, shared-storage access and notification history.
- `web/`: browser companion, authentication, remote file UI, notification history and browser call UI.
- `config/`: checked-in templates only; runtime credentials and provider secrets must not be committed.
- `scripts/`: static source validation.

## Design foundations

- [Arcade design system](ARCADE-DESIGN-SYSTEM.md) — Soft Arcade tokens, component and layout rules, motion, typography and accessibility.
- Android resource tokens under `android/app/src/main/res/values/` define semantic colours, dimensions and motion durations. They remain inactive until the arcade shell is introduced as a complete UI.
- [Sound asset register](../audio/SOUND-ASSET-REGISTER.md) and [haptic/motion map](../audio/HAPTIC-AND-MOTION-MAP.md) define interaction-feedback semantics and asset provenance.

## Planned evolution

The game-first application shell, six independent game modules, nested Android-style settings and protected device-control area will be introduced in separate accepted goals. The two-device account/pairing model, durable message synchronisation, calls and home-monitoring service will remain distinct capabilities rather than being mixed into the launcher or game code.

No future capability should be described as implemented until its code, permission flow, automated checks and real-device acceptance tests exist.
