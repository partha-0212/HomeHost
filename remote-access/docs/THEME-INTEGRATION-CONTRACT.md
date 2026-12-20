# Nerds Only Theme Integration Contract

**Purpose:** complete the existing J.A.R.V.I.S. and Mochi dashboards over one shared remote-access backend. Preserve their visual identities, navigation and motion; do not build a third dashboard or put transport/security logic in a theme.

## Source of truth reviewed

The access gate, both themes and the shared status contract are already merged into `main`:

- [PR #25 — Nerds Only access gate and theme picker](https://github.com/partha-0212/HomeHost/pull/25): merged. `NerdsOnlyAccess`, first-use six-digit PIN creation/confirmation, salted PBKDF2-HMAC-SHA256 verifier, five-failure cooldown, theme chooser, per-install theme preference and separate theme entry transitions.
- [PR #27 — Mochi Mode](https://github.com/partha-0212/HomeHost/pull/27): merged. Native Mochi dashboard and its warm cream/oat/blush/lilac/mint visual language, Fredoka headings, Nunito body copy, rounded semantic controls, and Mochi/Pip artwork used selectively.
- [PR #29 — J.A.R.V.I.S. visual theme](https://github.com/partha-0212/HomeHost/pull/29): merged. Native J.A.R.V.I.S. dashboard with midnight-blue surfaces, cyan/ice signals, restrained amber, Orbitron display typography, mono telemetry, reticles, segmented meters and its original core visual.
- [PR #30 — Shared device-status contract](https://github.com/partha-0212/HomeHost/pull/30): merged. Shared immutable `DeviceStatusSnapshot`, `DeviceStatusSource` and `DeviceStatusRegistry`, with explicit current/stale/unavailable/not-authorized/unknown/error states.

Production wiring is present in `android/settings.gradle.kts`, `android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java`, and `workbench/nerds-only/INTEGRATION.md`. The Nerds Only Settings row calls `NerdsOnlyAccess.bindToSettingsRow(...)`; the selected theme launches its native non-exported `JarvisDashboardActivity` or `MochiDashboardActivity`. The isolated `preview` app is a visual harness and is not the production app.

## Existing six-workspace structure — preserve it

Both production dashboard Activities use the same six semantic routes in the same order:

| Shared route | J.A.R.V.I.S. presentation | Mochi presentation |
|---|---|---|
| CORE | System overview, fleet metrics, active work and shortcuts | Home, friendly fleet overview and shortcuts |
| NODES | Node identity, freshness, session topology and target selection | Devices, phone inventory, readiness and target selection |
| DATA | Storage, file operations, transfer queue and integrity | Shared Shelf, folders, transfers and progress |
| NOTES | Selected note sources, note state and reading/editing actions when implemented | Notes, same source and same operations |
| COMMS | Camera, microphone, calls, messages and notification activity | Connect, the same communication and sensor capabilities |
| SYSTEMS | Diagnostics, network route, permission and privacy matrix | Systems, clear readiness, privacy and diagnostics |

The enum on both dashboards is CORE, NODES, DATA, NOTES, COMMS, SYSTEMS. Do not regress either theme to the older four-card mock layout. The user-facing labels can differ; the route identity, capability meaning, results, errors and permissions must not.

## What is already implemented — and what is not

**Already present**
- The local six-digit Nerds Only entry gate and saved theme choice.
- Both native dashboard Activities and their six-route navigation.
- A process-scoped authenticated device-status feed: `DeviceStatusRuntime` installs `FirebaseDeviceStatusSource`; it reads `/users/{uid}/deviceStatus`, not WebRTC signalling.
- Read-only Notes discovery through user-selected Android Storage Access Framework folders, with note contents opened on demand.

**Not provided by those theme/status modules**
- A command API, remote-device controller, bidirectional phone-to-phone sessions, production file browser/transfer controls, resumable transfer orchestration, live media commands, durable messaging, or editable/synchronised notes.
- A read-only status snapshot is not an action backend. A dashboard card or preview button is not proof that a remote capability works.

Keep this distinction visible in the UI until each action is actually connected and tested.

## Product identity and access flow

1. Create one HomeHost Firebase email/password account. Sign into that same account on both Android installations and, when used, the third-phone browser.
2. Bundle the app's public Firebase project configuration into the build. The user should not be asked to enter Firebase API key/project/app IDs during normal setup.
3. Firebase Authentication persists the native signed-in session. The web portal uses persistent Firebase Auth (local persistence), not browser-session-only persistence. Passwords are never stored by HomeHost.
4. Each installation keeps its existing stable `FirebaseRuntime.deviceId()` and automatically registers under `/users/{uid}/devices/{deviceId}`. The same authenticated UID is the account/ownership boundary. Both devices appear without QR codes, invitations, scanning, manual approvals, or per-device accounts.
5. The existing six-digit PIN is created locally on each installation the first time Nerds Only is opened. It protects entry into the theme area; it is not the Firebase password, device identity, pairing secret or authorisation for remote commands. Do not ask for the Firebase password again when reopening the dashboard.
6. Keep the selected theme stored locally. Theme choice changes presentation only, not data access or capability grants.

**No QR-based pairing is part of this product.** A generated per-installation Android Keystore key may be used automatically to sign session proofs, but it is generated as part of setup and never shown as a pairing ceremony. The existing QR/pairing files in the remote-access foundation are isolated experimental primitives only; do not wire them into onboarding or the product UI.

The common account intentionally grants account-level visibility to every client signed in with those credentials. A shared password is therefore the account boundary; anyone who obtains it can potentially enroll another client. Explain this plainly, keep sign-out available, and apply receiver-side session/capability checks to every operation.

## One backend, two native skins and one browser client

Implement one app-owned runtime/gateway behind both theme Activities and the existing browser portal. Its responsibilities are:

- **AccountSessionManager:** persistent Firebase Auth state, UID, token freshness and local sign-out.
- **RemoteDeviceRepository:** same-UID device registration, heartbeat, model/app metadata, presence freshness and selected target.
- **RemoteAccessRuntime / RemoteAccessGateway:** session setup, WebRTC peer lifecycle, signed control commands, capability policy, typed operation results and teardown.
- **RemoteFileService:** directory listing, upload/download, progress, pause/resume/cancel, checksum and atomic completion.
- **RemoteMediaService:** camera view, listen-only microphone, two-way audio/video calls and stop/cleanup.
- **MessagingNotesService:** persistent messages, offline outbox, note revisions and conflict-preserving sync when those stages are implemented.
- **DeviceStatusRegistry:** read-only telemetry fan-out. It never executes commands.

Expose UI-neutral snapshots and typed actions to the theme Activities. A route may call an action through the gateway and observe the resulting snapshot. No theme Activity, custom View or theme module may connect to Firebase directly, create a WebRTC peer, inspect Android permissions, open camera/microphone, or write shared storage.

The Android and browser clients share owner/device/session/capability semantics and the same versioned wire protocol. Their presentation and platform adapters differ; the backend must not fork by theme.

Both Android installations are symmetric: each runs a receiver/host and can also initiate a controller session to the other. The browser is a third controller and can choose either device. Switching target must completely close the old peer, data channel, listeners, transfers, pending operations and media tracks before the new target becomes active.

## Capability mapping for each workspace

| Workspace | Required real behaviour |
|---|---|
| CORE / Home | Account/device summary, online versus stale heartbeat, current sessions, transfer/media alerts and shortcuts. No synthetic health score or invented activity. |
| NODES / Devices | Both authenticated installations, actual device identity/model, last-seen, connection freshness, permissions/service readiness, target selection, connect/disconnect and session details. |
| DATA / Shared Shelf | Target-bound folder browser, breadcrumbs, upload/download in both directions, active/history queue, progress, pause/resume/cancel, collision handling, hash verification and completion receipt. |
| NOTES | Existing read-only SAF source list remains honest. Add durable shared notes and revision/conflict handling as a separate service; never scrape private note-app databases. |
| COMMS / Connect | Explicit View camera, Listen, two-way audio/video Call, durable messages and supported notification history. Sensor permission, sensor readiness and active sensor use are distinct states. |
| SYSTEMS | Actual battery/storage/network/ICE route, service lifecycle, permissions, relay budget, diagnostics, privacy state, recent safe events and unavailable reasons. |

Every primary control must invoke a typed gateway operation. If the underlying stage is not implemented, show a clear unavailable/not-yet-implemented state rather than a tappable fake.

## Camera and microphone — included without a standby toggle

- Camera and microphone are first-class remote-access capabilities on both phones. Request Android's standard CAMERA and RECORD_AUDIO permissions as part of the normal initial setup/permission flow. There is no separate eight-hour call-standby or camera-arm switch.
- Start the camera/microphone-capable foreground host service from a visible HomeHost Activity after the OS grants permissions. Keep a truthful persistent notification while the service is running.
- Granted permissions and a sensor-capable service mean **ready**, not recording. Camera and/or microphone open only after an explicit user action from the controller (View camera, Listen or Call), and only for the required session. No sensor starts on sign-in, app launch, theme selection, idle host start or background wake.
- No extra in-app confirmation is required on every remote session. The receiving device still validates the shared account, signed target-bound session, capability, permission, current service eligibility, hardware availability and exclusive-use state.
- Keep Android's own camera/microphone privacy indicators visible. The target's persistent notification reports remote-session/sensor use. Provide a local emergency stop that terminates active media and cannot be overridden by the controller.
- Release camera/audio tracks immediately on remote stop, session loss, host stop, permission revocation or process teardown.
- Android restricts camera/microphone foreground-service creation from the background. Following reboot, force-stop or a process state that destroys the sensor-capable service, the owner may need to open HomeHost again before remote sensor use is available. This is an OS boundary, not a second product opt-in. Sources: [background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) and [foreground-service type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required).

## Telemetry contract

Keep `DeviceStatusSnapshot` immutable and explicitly represent CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN and ERROR. Migrate the legacy `callStandbyEnabled` field to separate facts:

- camera permission granted;
- microphone permission granted;
- sensor-capable foreground service ready;
- camera currently in use;
- microphone currently in use;
- active media-session count.

A permission grant is not hardware availability; service readiness is not active capture; an old online heartbeat is not live reachability. Every value retains its source and observation time. A missing field stays unknown and a stale report is never promoted to current.

## Acceptance tests

- The same account signs into both Android devices and the browser; each device appears once, with stable ID and correct current/stale status. No QR or manual pairing action exists.
- The same source snapshots and gateway results have matching semantics in both themes.
- All six workspaces in both themes invoke the same gateway for their primary actions; no theme-specific backend or mock production data.
- Device A can control B and B can control A. The browser can select either. Rapid switching and sign-out cannot leak commands, callbacks, files or media to the prior target.
- Camera, microphone and calls work after one-time OS permission/setup while the host service is eligible; active sessions show Android privacy indicators and stop correctly.
- File operations, messages and notes are shown as complete only after their real service result is persisted/verified.
- Run backend parity tests on Samsung Galaxy M06 5G and Redmi Pad, plus the third-phone browser where the API is supported.

