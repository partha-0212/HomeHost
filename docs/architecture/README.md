# Architecture notes

## Current source boundaries

- `android/`: native Android host, foreground service, Firebase runtime, WebRTC transport, shared-storage access and notification history.
- `web/`: browser companion, authentication, remote file UI, notification history and browser call UI.
- `config/`: checked-in templates only; runtime credentials and provider secrets must not be committed.
- `scripts/`: static source validation.

## Planned evolution

The next architecture work will establish a game-first application shell, shared visual theme system, six independent game modules, nested Android-style settings, and a protected device-control area. The two-device account/pairing model, durable message synchronisation, calls and home-monitoring service will be designed as separate capabilities rather than mixed into the launcher or game code.

No future capability should be described as implemented until its code, permission flow, automated checks and real-device acceptance tests exist.
