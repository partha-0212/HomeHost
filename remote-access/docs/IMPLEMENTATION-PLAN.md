# Remote Access — Staged Delivery Plan

**Delivery mode:** one vertical slice at a time; one stage gets implemented, tested and accepted before the next begins.  
**Scope:** preserve the full two-phone, third-phone browser, storage, communications, media and monitoring feature set. Both Android phones and the browser sign in to the same Firebase email/password account; devices auto-enrol under that account without QR pairing.  
**Current state:** Stage 0 inventory completed. Stages 1–8 are not yet runtime-complete. The isolated code in this folder is reusable foundation, not proof of an integrated feature. The Nerds Only gate, both native theme dashboards and the shared telemetry contract are already merged into main; their backend integration contract is captured in THEME-INTEGRATION-CONTRACT.md.

## Stage 0 — Freeze the live baseline and compatibility contract

**Goal:** know exactly what already works, what must remain and where the runtime trust boundary sits.

**Included**
- Map the current Android host/service, browser controller, Firebase paths, DataChannel request/result types, file flow, notifications, call/media flow and TURN ownership.
- Record compatibility requirements before touching live classes.
- Keep existing app files and user data intact.

**Deliverables**
- `BASELINE-COMPATIBILITY.md`
- Feature parity checklist used by every later stage.

**Acceptance gate**
- Every existing live operation is named and has a preservation test.
- Firebase path inventory identifies the current broad owner-level rule.
- No live runtime code or user data is changed by the inventory.

**Status:** complete as a source-level inventory. Physical-device behaviour is not inferred from source review.

## Stage 1 — Shared-account sign-in, automatic device enrolment and Nerds Only entry

**Goal:** make both phones and the third-phone browser automatically recognise one another through the same existing Firebase account, with no QR scan, manual pairing ceremony or repeated password entry.

**Build**
- Create one HomeHost Firebase email/password account once. Sign in to that same account on both Android phones and the third-phone browser; do not create separate accounts for each device.
- Preserve Android FirebaseAuth's persisted signed-in session. Change browser persistence from session-only to persistent local persistence, with an obvious Sign out / remove-device-session action.
- Preserve the existing stable per-installation FirebaseRuntime.deviceId(). Each installation registers itself idempotently below /users/{uid}/devices/{deviceId} immediately after authentication and required setup permissions are complete. Publish a device label, actual model/platform/app version and heartbeat.
- Treat the authenticated Firebase UID as the ownership boundary. A device is automatically enrolled when it authenticates to that UID; there is no QR invitation, scan, manual mutual approval or user-managed peer key exchange.
- Retain a non-exportable per-installation Android Keystore identity as an automatic device identity/proof key if useful to signed session admission. It is generated silently during first authenticated setup and its public identity is bound to the account/device record; it is not presented as a pairing step.
- Reuse the six-digit Nerds Only first-use gate from PR #25. It creates/confirms a local device-only passcode on first entry and prompts for it on later entries. It opens the selected J.A.R.V.I.S./Mochi workspace; it is not the Firebase password, not a network credential and not a replacement for receiver-side authorization. Keep its PBKDF2 verifier and five-failure cooldown. Do not ask for the Firebase password whenever the workspace opens.
- Reuse NerdsOnlyAccess, ThemePreferenceStore and NerdsOnlyTheme from workbench/nerds-only/feature; preserve the current Settings row and warp-drive/theme-choice experience.
- Both phones must be able to act as a host and as a controller. The same user account's registered devices appear in both native workspaces and in the browser portal.

**Primary runtime touchpoints**
- FirebaseRuntime.java, HostService.java, WebRtcHost.java, Android sign-in/setup and the Nerds Only row.
- Browser web/app.js: use persistent Firebase Auth, retain the same signed-in UID, and load all devices for that UID.
- Reuse account-bound device identity primitives where they add value, but do not wire PairingQrPayload, MutualPairingHandshake or a manual pair/revoke UI into the product flow.

**Tests**
- Sign in the same account on two clean app installations and the browser; all three see the same two stable device records after each registers.
- Restart apps/browser, rotate process and reboot: signed-in account is restored where the platform allows; no password prompt on normal reopen.
- Sign out on one client affects only that client's authentication session; explicit account sign-out/revoke behaviour is tested.
- Wrong UID cannot read/list/control another owner's devices; duplicate registration is idempotent; stable device IDs survive app updates and process restarts.
- First-use PIN create/confirm, returning unlock, cooldown, selected-theme persistence and device-local separation tests pass.

**Acceptance gate**
- Both phones and the browser share one Firebase UID and automatically discover the registered devices.
- A new installation becomes visible after its first sign-in/setup; no QR or manual pairing step exists.
- The six-digit local code is requested only at the Nerds Only boundary, while Firebase remains signed in.
- No UI says “paired” when it means “signed in to the same owner account”; no fake device is inserted when a phone has not enrolled.
- Camera/microphone capabilities are not hidden behind a separate eight-hour call-standby toggle; their exact setup/runtime rules are Stage 6.

**Status:** design supersedes the earlier QR/mutual-pairing proposal. Runtime integration is pending.

## Stage 2 — Signed sessions and receiver-side command authorization

**Goal:** make every remote operation prove who is requesting it, for which device and session, and under which local capability grant.

**Build**
- Add a fresh signed session challenge binding account UID, target device, controller public key, session ID, nonces, expiry and granted capabilities.
- Register the third-phone browser as an ephemeral session-scoped controller key; do not persist its private key in localStorage/IndexedDB.
- Integrate the receiving-side authorizer and monotonic replay guard into `WebRtcHost.PeerSession`.
- Route every existing command through a compatibility adapter: list, download, upload start/end/cancel, notification history and ACKs.
- Make local permission, storage scope, camera/microphone permission, sensor-capable foreground-service readiness and hardware state come from Android APIs/preferences—not controller claims.
- Deny unknown command types and unsupported capabilities by default; preserve existing operations only when the receiver authorizes them.

**Tests**
- Wrong account/target/controller/session, unregistered device key, stale expiry, replayed sequence/nonce, forged signature and missing local permission are denied.
- Each existing operation has a positive compatibility test under a valid signed session.
- No DataChannel command reaches a file/media API before authorization.

**Acceptance gate**
- No unsigned legacy command can perform a remote action.
- Existing listed operations still pass through the secured adapter.
- Process restart or session close invalidates replay/session state and requires a new handshake.

## Stage 3 — Reliable P2P, TURN fallback and two-phone browser sessions

**Goal:** establish reliable connectivity without breaking the current direct path or exposing permanent relay secrets.

**Build**
- Migrate Android and browser to Worker-issued short-lived Cloudflare TURN credentials.
- Verify Firebase ID tokens on the Worker; bind issuance to the owner UID and exact allowed origin.
- Keep STUN/direct ICE available from the first negotiation; report the actually selected candidate pair.
- Add one bounded relay-only ICE restart after a failed direct checklist, plus safe renewal for long relay sessions.
- Preserve the existing single-login browser device list and prove target switching fully disposes old file/call peers, listeners, streams and pending operations.
- Once both clients are using the Worker, remove the permanent TURN/Analytics secret path from app preferences, settings UI and built bundles.

**External setup required**
- Configure Cloudflare Worker secrets/variables and deploy it. Never commit the values. A deployment is not claimed until verified against the live endpoint.

**Tests**
- Same Wi-Fi, Wi-Fi ↔ mobile data, hotspot/CGNAT, forced TURN, Worker deny paths, analytics unavailable, budget stop, expired credentials and repeated target switching.
- Confirm direct sessions do not restart merely because TURN credentials are renewed.

**Acceptance gate**
- Direct P2P wins when available; TURN is used only when the selected route is actually relayed.
- Invalid/expired token or budget guard never yields TURN credentials.
- Both phones are visible and selectable in one browser sign-in.
- No permanent Cloudflare secret remains in APK or browser bundle after cutover.

## Stage 4 — Bidirectional storage and verified resumable transfers

**Goal:** retain current folder browsing and upload/download behaviour while making large transfers safe to interrupt.

**Build**
- Keep `FileTreeAccess` and current relative-path restrictions as the storage boundary.
- Integrate MHX1 chunk framing, bounded DataChannel backpressure and per-chunk SHA-256.
- Connect sender outbox and receiver checkpoint engine; resume only from a durable, authenticated receiver offset.
- Require full-file SHA-256 and a receiver-signed completion receipt bound to account, both device IDs, session and transfer ID.
- Use collision-safe atomic destination finalisation; no silent overwrite; explicit cancel and permission-revocation behaviour.
- Browser uses streaming file handles where available and bounded fallback buffering where not.

**Tests**
- Both directions, multi-GB files, pause/reconnect/process death, duplicate/out-of-order/corrupt chunks, source changed, low storage, collision, cancellation and permission revoke.
- Memory remains bounded; every final file hash matches; sender retains source/outbox until signed receipt verifies.

**Acceptance gate**
- Old list/upload/download UX remains.
- A transfer only shows complete after final hash and signed receipt verification.
- Interrupted transfer resumes without corruption or silent data loss.

## Stage 5 — Durable messages and unified notes

**Goal:** add offline-safe device-to-device communication without losing edits.

**Build**
- Android Keystore-backed encrypted local message/note database.
- Persistent outbox, peer ACKs, idempotent message IDs and dedupe.
- Note revisions with parent IDs, tombstones and conflict branches rather than last-writer-wins overwrite.
- Attachment transfer references use Stage 4 transfer IDs and receipts.
- Add explicitly consented note-source adapters: user-selected SAF files/folders and share/export/import first; third-party apps only through documented public APIs/providers. Unsupported private app databases are reported, not scraped or bypassed.
- Browser renders messages/notes only from persisted device state, with freshness/source metadata.

**Tests**
- Offline send/reconnect, sender restart, duplicate ACK/message, concurrent edits, delete vs edit, attachment resume, storage full and corrupted encrypted store.

**Acceptance gate**
- No pending message is silently discarded.
- Concurrent note edits remain recoverable until an explicit resolution is saved.
- Source and freshness are visible; inaccessible third-party private notes are never falsely reported as synced.

## Stage 6 — First-class remote camera, microphone, calls and home monitoring

**Goal:** camera, microphone and calls are normal remote-access capabilities on both phones, not an optional eight-hour “call standby” feature or a separate paid/paired add-on.

**Build**
- During the normal device setup flow, request Android's standard CAMERA and RECORD_AUDIO runtime permissions, alongside the required notification permission. The user grants these once through Android's OS permission UI; do not create a separate in-app “enable calls / call standby” step.
- Remove the expiring eight-hour call-standby gate from the product model. A device with permissions and a valid live host session reports sensor capability as ready; this does not mean either sensor is recording.
- Start the combined foreground host service from a visible HomeHost activity with the required data-sync, camera and microphone service types. Keep an accurate persistent notification. Do not try to create a camera/microphone foreground service from a background boot receiver.
- Only open the camera and/or microphone after an explicit authenticated remote action (live camera view, listen-only audio, or call) is accepted by the receiving phone's capability policy. Do not continuously capture, record or stream just because permissions were granted or the service is running.
- Show clear live sensor use on both themes and in Android's persistent notification; respect Android's camera/microphone privacy indicators. Stop tracks and release hardware immediately on remote stop, call end, session loss, permission revocation, host stop or process teardown.
- Either Android phone can request a permitted camera/microphone view or call from the other phone. The third-phone browser retains the same capability using the same receiver authorization and WebRTC lifecycle.
- Provide a prominent local emergency stop/pause for active sensor sessions. This is a safety control, not an additional per-call opt-in.
- Separate sensor availability from sensor activity in telemetry: runtime permission granted, host service eligible/active, camera currently in use, microphone currently in use, and active media session are different facts.
- Reboot/process-death recovery is explicit: file/presence hosting may recover through the ordinary service path, but camera/microphone access must not be silently recreated from a background receiver. The owner must reopen HomeHost in the foreground to re-establish the sensor-capable foreground service after an OS restart or a state that destroys it.
- Preserve call audio routing and resource cleanup; support incoming/outgoing session roles rather than assuming only the Redmi Pad is ever the camera host.

**Platform constraint**
- Android 12+ restricts background foreground-service starts. Android 14+ additionally enforces while-in-use camera/microphone permissions when the service is created. Start the sensor-capable foreground service while HomeHost is visibly foregrounded and permissions are granted. See [Android foreground-service background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) and [required foreground-service types](https://developer.android.com/about/versions/14/changes/fgs-types-required). No architecture can bypass the OS privacy/runtime requirements; report sensor access as unavailable when Android prevents it.

**Tests**
- Grant/deny/revoke camera and microphone permissions during setup; accurately report readiness and fail closed.
- Open a remote camera view, listen-only stream and two-way call; verify camera/mic only activate for the selected action and stop immediately on end/disconnect/revoke.
- Test screen-off/background use after a foreground-started service, process kill, force-stop, reboot, notification denial, battery saver, camera busy, mic busy and permission revocation on both target phones.
- Confirm no remote command can start capture when the host service is absent/ineligible or OS permission is not currently usable.
- Confirm both phones can act as caller, viewer and sensor host; the browser can do the same where its platform APIs permit.

**Acceptance gate**
- No separate eight-hour call-standby setting exists in the user flow.
- After one-time Android permissions and visible service setup, an authenticated remote action can use the granted sensor capability without a new in-app confirmation every time, while Android's notification/privacy indicator remains visible.
- No camera/microphone stream starts on install, sign-in, idle hosting or dashboard open.
- Process death/reboot never silently restarts sensor capture; the UI shows the honest recovery requirement.
- Real device lifecycle tests pass on the Galaxy M06 5G and Redmi Pad.

## Stage 7 — Complete J.A.R.V.I.S. and Mochi workspaces plus the third-phone portal

**Goal:** finish the two existing Nerds Only theme workbenches as real control surfaces over one shared backend. The native app contains this as a separate Nerds Only feature; the existing browser portal remains available as a third-device client.

**Existing merged theme structure to preserve**
- PR #25 (merged into main): NerdsOnlyAccess, six-digit local passcode, five-failure cooldown, warp-drive transition, NerdsOnlyTheme and persistent theme choice.
- PR #27 (merged into main): Mochi Mode with the same six semantic workspaces—CORE/Home, NODES/Devices, DATA/Shared Shelf, NOTES, COMMS/Connect and SYSTEMS—using Mochi/Pip art, cream/oat/blush/lilac/mint surfaces, Fredoka headings, Nunito body typography and restrained rounded cards.
- PR #29 (merged into main): J.A.R.V.I.S. with the same six semantic workspaces—CORE, NODES, DATA, NOTES, COMMS and SYSTEMS—using the original cyan/ice/amber HUD, Orbitron display type, mono telemetry, node map, segmented meters and diagnostic panels.
- PR #30 (merged into main): shared immutable DeviceStatusSnapshot, DeviceStatusRegistry and DeviceStatusSource; both dashboards subscribe to the same lifecycle-scoped feed. Preserve explicit CURRENT/STALE/UNAVAILABLE/NOT_AUTHORIZED/UNKNOWN/ERROR states and never substitute sample values.

**Shared service architecture**
- Implement a UI-neutral RemoteAccessRuntime / RemoteAccessController layer. It owns Firebase Auth, device discovery, session negotiation, WebRTC/DataChannels, TURN renewal, authorization, file operations, media lifecycle, messages/notes and command outcomes.
- Keep DeviceStatusSnapshot read-only. It is the telemetry model, not the command API. Add a separate RemoteAccessGateway / typed operation interfaces with lifecycle-scoped subscriptions and explicit Result/capability-denied states.
- No theme Activity, View or custom component may connect directly to Firebase, create a WebRTC peer, inspect Android permissions or write files. Themes render snapshots and call typed gateway actions; the backend performs all platform/security checks.
- Wire the native Nerds Only feature to the existing theme chooser. Launch the selected native dashboard Activity inside the app; do not open an external browser or build a second login screen. The saved Firebase session is already authoritative.
- The third-phone web app uses the same Firebase owner account, device registry and signalling/operation protocol. It must preserve one login, list both devices, select either device and completely dispose old subscriptions/peers/tracks when switching.
- The two Android phones are symmetric endpoints: each can publish device status, accept authenticated incoming sessions, initiate outgoing sessions and control the other device. The browser is a third controller using the same capability model.

**Page-to-service contract**
| Theme | Page | Real capabilities/data |
|---|---|---|
| Mochi | CORE / Home | Friendly overview, both device summaries, current connection/transfer/call alerts and quick destinations from the shared status source |
| Mochi | NODES / Devices | Real account-enrolled device list, live/offline/stale states, target selection, connection and per-device capability readiness |
| Mochi | DATA / Shared Shelf | Authenticated folder browse, file metadata, bidirectional upload/download, transfer queue, pause/resume/cancel and verified completion |
| Mochi | NOTES | Existing owner-selected read-only notes plus later durable, conflict-safe shared notes; no private app database scraping |\n| Mochi | COMMS / Connect | Home Watch, live camera/microphone, two-way calls, durable messages and supported notification history; unavailable services remain honestly unavailable until their backend stage exists |
| J.A.R.V.I.S. | CORE | System overview, live health, alerts, network route and active work |
| J.A.R.V.I.S. | NODES | Both phone nodes, connection/session state, actual hardware/permission state, target switching and node-level actions |
| J.A.R.V.I.S. | DATA | Real shared-storage usage, live file browser, transfer queue/history, checksums and resume outcomes |
| J.A.R.V.I.S. | NOTES | Existing owner-selected read-only notes plus later durable, conflict-safe shared notes; no private app database scraping |\n| J.A.R.V.I.S. | COMMS | Camera, microphone, calls, Home Watch, messages and supported notification history with real availability and active-use state |

**Interaction and truth rules**
- Dashboard opening is not sensor consent: it may observe status but must not start camera/microphone. The explicit View camera, Listen, or Call operation starts a session if the receiver is eligible.
- File names/listings are returned only by an authenticated live file-list request; no sample filenames or mock progress reach production.
- Message history, notes, call history and monitoring events appear only after their actual persistence/service stages are connected.
- Every displayed fact has source/freshness or an honest unavailable state. Unknown is not zero; stale online is not reachable; a permission grant is not the same as hardware currently active.
- Theme-specific presentation may differ, but actions, authorization, error semantics and state transitions must be identical.
- Keep the visual modules presentation-only and preserve their existing design/asset licences; integrate the real action layer underneath them rather than redesigning their screens.

**Tests**
- Theme parity tests: the same source snapshot and operation result render equivalent semantic state in J.A.R.V.I.S. and Mochi.
- Each page's primary actions call the shared gateway; no inert decorative action remains in production.
- Account sign-in, first-use gate, theme switching, device selection and target switching survive Activity recreation and browser refresh.
- Fast switching, network loss, permission revocation, one device offline, active transfer/call and account sign-out cannot leak actions into a previously selected target.
- Run the same API acceptance scenarios from both Android themes and the third-phone browser.

**Acceptance gate**
- Both themes are integrated as selectable native Nerds Only workspaces and display real device facts.
- Every advertised action either works end-to-end or is explicitly unavailable and not presented as functional.
- The same account, device/session model and authorization rules power both skins and the browser; there are no theme-specific backends or fake preview services.
- All six shared workspaces in both themes pass action, lifecycle, telemetry-freshness and accessibility checks.

## Stage 8 — Firebase/browser security audit and release acceptance

**Goal:** harden the whole system only after all live paths are known.

**Build**
- Enumerate every old/new RTDB path; replace the current broad owner-level rules with validated path-specific rules in one tested migration.
- Use Firebase Emulator Suite to prove old paths still work and forbidden cross-user/session writes fail. Child rules alone cannot override the current parent grant.
- Browser CSP, XSS/schema validation, safe DOM rendering, secret scanning, dependency/licence review and metadata-only logs.
- Performance/battery tuning for the Galaxy M06 5G and Redmi Pad.
- Debug/release APK and web deployment; remove prototypes and obsolete secret storage only after all compatibility tests pass.

**Acceptance gate**
- No open critical/high security or data-loss bug.
- All stages' automated tests pass; both physical devices pass network, storage, media and lifecycle matrices.
- No permanent relay secret in binaries.
- APK/web build and install/deploy checks pass; release notes state platform limitations honestly.

## Execution rules

1. Stage 0 is complete as a source inventory. Stage 1 is shared-account auto-enrolment (not QR pairing) and is the next implementation stage until its gate passes.
2. Each stage gets its own PR/small reviewable commit group and a dated progress entry.
3. Do not merge a later stage's UI or mock metrics as proof that the underlying device capability works.
4. Do not remove legacy code until a parity test proves the replacement path works.
5. CI success is necessary, not physical-device acceptance.
6. The feature list is preserved. The stages change delivery order, not the promised capabilities.
