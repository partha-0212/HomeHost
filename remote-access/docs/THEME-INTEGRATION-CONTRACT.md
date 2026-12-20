# Nerds Only Theme Integration Contract

**Purpose:** make the existing J.A.R.V.I.S. and Mochi workbenches fully functional over one shared remote-access backend without changing their visual identity or giving either theme ownership of transport/security state.

## Existing source work reviewed

The following work is already present in stacked, still-open draft PRs:

- [PR #25 — Nerds Only access gate and theme picker](https://github.com/partha-0212/HomeHost/pull/25), branch feature/nerds-only-access-gate. The reusable NerdsOnlyAccess entry point owns the first-use/returning six-digit passcode dialog, PBKDF2-HMAC-SHA256 verifier, five-failure/30-second cooldown, warp transition, theme choice and device-local theme preference.
- [PR #27 — Mochi Mode](https://github.com/partha-0212/HomeHost/pull/27), branch feature/mochi-cute-theme. Four pages: Home, Devices, Shared Shelf and Connect. Design contract: warm ivory/cream, oat, blush, lilac and mint surfaces; cocoa-dark text; Fredoka headings; Nunito body text; rounded semantic controls; Mochi and Pip only in hero/selected empty states; restrained decoration.
- [PR #29 — J.A.R.V.I.S.](https://github.com/partha-0212/HomeHost/pull/29), branch feature/jarvis-theme. Four pages: Core, Nodes, Data and Comms. Design contract: midnight canvas, cyan/ice data accents, amber caution, Orbitron display type, mono telemetry, thin reticles, segmented meters, original core visual and task-focused panels.
- [PR #30 — Shared device-status contract](https://github.com/partha-0212/HomeHost/pull/30), branch feature/device-status-contract. Shared immutable DeviceStatusSnapshot, DeviceStatusSource, and DeviceStatusRegistry; both dashboard Activities subscribe only while visible. The app adapter reads /users/{uid}/deviceStatus, not WebRTC signalling payloads.

These PRs are stacked and not yet merged into main. Rebase/retarget after the stack is integrated; do not copy stale duplicate screen code into the production app.

## Product access and enrollment

1. Create one HomeHost Firebase email/password account once. Sign into that exact account on the two Android installations and the third-phone browser.
2. Preserve Firebase's native signed-in session. Browser uses persistent Firebase auth rather than session-only persistence.
3. Each Android installation retains its own stable installation ID and auto-registers idempotently under /users/{uid}/devices/{deviceId}. The authenticated UID is the owner boundary and the device ID distinguishes installations.
4. No QR pairing, invitation code, manual mutual approval or per-device account is part of this product flow.
5. The Nerds Only six-digit passcode is created locally per device on first entry. It gates the workspace and theme selection; it is not the Firebase password, not a device-pairing secret and not authorization for remote commands. The account stays signed in until the user explicitly signs out or revokes that session.
6. After unlocking, the user selects J.A.R.V.I.S. or Mochi. Keep the selection stored locally as the current workbench already does.

## Shared backend / presentation separation

Implement a shared app-owned service layer with contracts equivalent to:

- AccountSessionManager: persistent Firebase authentication, current UID, sign-out and token freshness.
- RemoteDeviceRepository: account-scoped device registry, heartbeat, metadata, online/stale state and target selection.
- RemoteAccessGateway: typed operations, receiver authorization, session lifecycle and explicit result/error states.
- RemoteControlSession: one target-bound session; owns WebRTC PeerConnection, DataChannel, remote command sequence and cleanup.
- RemoteFileService: authenticated list, upload/download, progress, pause/resume/cancel and verified completion.
- RemoteMediaService: camera view, listen-only audio and two-way call creation/stop; uses the host's real permission/service/hardware checks.
- MessagingNotesService: durable messages, note revisions, sync status and conflict resolution (only after Stage 5 exists).
- DeviceStatusRegistry: read-only telemetry distribution to all theme observers. It never executes a command.

The status snapshot and action gateway must remain separate. A read-only DeviceStatusSnapshot proves what the provider measured; it does not authorise or execute an action. The theme calls the gateway, receives a typed result, and then renders the updated status. Do not let a theme Activity or View connect to Firebase, create WebRTC peers, read Android permissions, open the camera or write shared storage directly.

Android and the third-phone browser use the same owner/device/session/capability semantics and Firebase paths. Their presentation adapters differ, not their security or command behaviour.

## Theme screen-to-capability mapping

| Theme / page | Real capabilities once wired |
|---|---|
| Mochi — Home | Overview of both registered phones, heartbeat freshness, active sessions/transfers/calls, alerts and shortcuts. Calm summary; no invented health score. |
| Mochi — Devices | Actual device list, per-device model/online/stale state, last seen, permissions/readiness, target selection and connect/disconnect. |
| Mochi — Shared Shelf | Live file/folder browse after an authenticated WebRTC response; bidirectional upload/download; transfer progress, pause/resume/cancel, checksum verification and final completion. |
| Mochi — Connect | Home Watch, live camera, listen-only microphone, two-way calls, durable messages and notes. Each action is wired to one service; unavailable services are explicitly marked until implemented. |
| J.A.R.V.I.S. — Core | Live system overview, alerts, heartbeat, real battery/storage/network/session state and current work. Diagnostic panels must derive from actual measurements. |
| J.A.R.V.I.S. — Nodes | Both phone nodes, actual identity/model/state, target switching, capabilities, permission/service readiness and active session details. |
| J.A.R.V.I.S. — Data | Storage telemetry, real file browser, transfer queue/history, byte progress, integrity and resume status. |
| J.A.R.V.I.S. — Comms | Camera, microphone, calls, Home Watch, messages and notes. Sensor availability and active sensor use must be shown separately. |

The same service result must have equivalent semantic meaning in both skins. Theme-specific colours, typography, iconography, animation and layout may differ.

## Camera and microphone are first-class remote capabilities

- Request standard Android CAMERA and RECORD_AUDIO permissions during the normal HomeHost setup, along with notification permission. Do not add a second “enable calls for eight hours” setup screen or per-call in-app opt-in.
- Start the camera/microphone-capable foreground service while the app is visibly foregrounded and permissions are granted. Keep the foreground notification truthful.
- A granted permission and a running service indicate capability readiness only. They do not mean a sensor is active.
- A remote user must explicitly press View camera, Listen or Call. The receiving phone validates account/session/capability, OS permission and service eligibility before opening sensor hardware. Open only the sensor required by that action; stop tracks and release hardware at session end.
- Keep Android's camera/microphone privacy indicators and the persistent notification visible while sensors are active. Include a local emergency stop/pause control.
- No capture starts on sign-in, dashboard open, idle host start or background wake.
- Android 12+ restricts background foreground-service starts; Android 14+ enforces while-in-use camera/microphone permission checks at service creation. Start the sensor-capable service while HomeHost is visibly open. Following reboot/process death, the owner may need to reopen HomeHost before remote sensor use resumes. This is an OS requirement, not a separate product opt-in. Sources: [background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) and [foreground-service type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required).

## Truthful status model

Keep the shared status contract's explicit CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN and ERROR availability states.

Extend/migrate the current call-standby-shaped fields into sensor lifecycle facts:
- cameraPermissionGranted
- microphonePermissionGranted
- sensorForegroundServiceReady
- cameraInUse
- microphoneInUse
- activeMediaSessionCount

Do not collapse these into one “camera online” boolean. A device can have permissions but no eligible foreground service; it can be ready but idle; a sensor can be active for one explicit session. Missing data remains unknown. Preserve report timestamps, sources and stale semantics.

The current PR #30 model includes camera/microphone permission reports, active-call state and the older callStandbyEnabled report. Keep compatibility while the publishing/runtime migration is made; do not mislabel the old standby flag as camera readiness.

## Functional completion gates

- Each visual primary action is attached to an actual gateway operation. No inert preview button is counted as delivered.
- A target switch disposes the previous device's listeners, command channel, pending transfers, media tracks and callback scope before binding the next target.
- Device A can control B and B can control A under the same account; the browser can control either.
- Sign-out clears the account-scoped status source and closes active sessions on that client.
- File list empty state appears only after the target returns a valid empty listResult; a missing response is not an empty folder.
- Message and note surfaces remain unavailable until durable services exist.
- All displayed numbers have a real source and timestamp, or render as unknown/stale/unavailable.
- Both themes pass identical backend acceptance tests on the Galaxy M06 5G and Redmi Pad. The browser passes the same command/capability tests where the browser API permits.

## Stacking / integration order

Integrate the existing workbench stack in dependency order: PR #25 (access gate) → PR #27 (Mochi) → PR #29 (J.A.R.V.I.S.) → PR #30 (shared status contract). Keep the preview app out of production. Then integrate this remote service/gateway behind both theme modules and the browser portal. Do not merge the workbench's sample preview data into production.
