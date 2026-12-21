# Mochi Hub Remote Access Foundation

**Status:** staged delivery plan defined; current security primitives remain isolated and runtime integration is pending.

**Delivery sequence:** Stage 0 baseline inventory is complete. Stage 1 is same-account sign-in and automatic device enrolment; QR pairing and mutual approval are not part of the product flow. Each stage has a separate implementation and acceptance gate in [IMPLEMENTATION-PLAN.md](docs/IMPLEMENTATION-PLAN.md).

This folder is the separately maintained foundation for Goals 15–20: automatic same-account device enrolment, symmetric two-phone access, browser and native theme control, direct P2P, Cloudflare TURN fallback, file streaming/resume, camera and calls, durable messages/notes, permission-aware device capabilities.

## Non-negotiable outcome

No intended user capability is removed to make security easier:
- Two separately identified Android phones under one existing Firebase account.
- Either enrolled phone under the same authenticated Firebase account can initiate an allowed session.
- A third phone's browser can sign in once, see both phones, select either and switch between them.
- User-approved broad shared-storage access within Android's actual platform limits, with bidirectional large-file streaming and resumable transfers.
- Camera/microphone and calls are first-class remote-access capabilities after one-time Android permission grants and foreground-service setup; sensors open only on an authenticated remote action, with Android privacy indicators visible. There is no separate eight-hour call-standby toggle.
- Durable messages and notes that synchronise after reconnect.
- WebRTC direct P2P first, with Cloudflare TURN relay fallback when direct routes cannot connect.
- No extra end-user account, VPS, paid networking vendor, SFU or separate signalling service.

Security is enforced by the receiving Android device. Firebase sign-in or a visible browser control never grants camera, microphone, file-write/delete or device-control operations by itself.

## Existing prototype to preserve

Android: HostService.java, WebRtcHost.java, CloudflareTurnManager.java, FileTreeAccess.java, FirebaseRuntime.java and SecretStore.java.

Browser: web/app.js, web/index.html and web/styles.css.

Firebase Authentication and Realtime Database remain the identity/signalling base. Existing tested feature paths are the compatibility baseline, not code to discard.

## Architecture decisions
13. The native in-app remote-control surface is the already-merged Nerds Only area: the same six workspaces in the J.A.R.V.I.S. and Mochi dashboard Activities. Extend those Activities through one shared action gateway; do not create a new dashboard or wrap the browser portal in a WebView.

1. Firebase Authentication remains the only account identity.
2. Firebase Realtime Database carries identity metadata, presence, device metadata and WebRTC signalling only. No file bytes, audio or video go through Firebase.
3. Existing WebRTC PeerConnections and DataChannels remain the transport. Use ICE policy all with STUN and short-lived TURN credentials available in the first negotiation. ICE selects the best viable direct route; TURN is there when NAT/firewall conditions block direct connectivity.
4. If initial ICE fails, preserve transfer state, fetch fresh TURN credentials and perform one bounded relay-only ICE restart. Do not retry forever or silently use an unknown paid relay.
5. A Cloudflare Worker verifies Firebase ID tokens and issues short-lived TURN credentials. Permanent TURN key and Analytics token stay in Worker secrets, never in APK or browser code.
6. The Worker checks monthly TURN egress and stops issuing new relay credentials at a conservative threshold. Analytics failure is fail-closed for TURN issuance; direct P2P/STUN remains available.
7. Each Android device has a stable installation ID and may use a non-exportable P-256 signing key in Android Keystore. It enrols automatically beneath the authenticated Firebase UID; no QR scan or mutual pairing ceremony is required. The shared account is the owner boundary.
8. The browser is a same-account controller, not a separately paired device. It uses persistent Firebase browser authentication and an ephemeral WebCrypto session key. The browser cannot grant local Android permissions.
9. Every remote operation is a signed, replay-resistant capability request. The receiver intersects requested capabilities with account/device/session grants, implemented features, local permissions, sensor foreground-service readiness and hardware availability.
10. File transfers use bounded binary chunks, backpressure, chunk hashes, durable ACKs, resumable checkpoints, final SHA-256 verification and atomic destination commit.
11. Camera/microphone are part of the normal remote-access capability after one-time OS permission grants. Start the sensor-capable foreground service while HomeHost is visibly open. A remote action opens sensors only for that session; notification and privacy indicators remain visible. Android 12+/14+ background-start restrictions mean process death/reboot may require the owner to reopen HomeHost before sensor access is available again.
12. Keep all new files here until automated tests and integration gates pass. Then integrate in a dedicated branch without mixing in UI redesign or game work.

## Contents

- docs/ARCHITECTURE.md — end-to-end topology, connection and fallback lifecycle.
- docs/THREAT-MODEL.md — trust boundaries, attacks and controls.
- docs/PROTOCOL.md — signed session envelope, capabilities and file transfer protocol.
- docs/IMPLEMENTATION-PLAN.md — ordered implementation and acceptance gates.
- docs/THEME-INTEGRATION-CONTRACT.md — maps the existing Nerds Only, Mochi, J.A.R.V.I.S. and device-status workbenches onto the shared remote service layer.
- shared/capabilities.json — canonical capability catalogue.
- shared/protocol-v1-contract.properties — machine-readable protocol-v1 limits, Java/JavaScript capability-operation mappings and TURN Worker HTTP/response contract.
- android/RemoteCapabilityPolicy.java — UI-independent receiving-side authorization primitive; sensor start requires OS permission, eligible foreground service and hardware, while signed stop remains available after readiness loss.
- android/RemoteCapabilityPolicyTest.java — executable plain-Java policy tests.
- android/RemoteCommandAuthorizer.java and RemoteCommandReplayGuard.java — fail-closed receiver pipeline with account/target/controller/session binding, session-expiry clamp, signature and payload checks, capability policy, bounded sequence/nonce/operation-ID replay state.
- android/RemoteAccessContractTest.java — checks the shared protocol fixture against Java enum and authorization-policy behaviour.
- android/TurnWorkerContract.java and TurnWorkerHttpRequest.java — shared native TURN limits, HTTP/error status mapping and exact bodyless HTTPS request contract; the matching tests run in the standalone Java policy script.
- tests/stubs/org/webrtc/PeerConnection.java — compile-only surface stub used solely to compile-check WorkerTurnClient against Android's org.json API in CI; production uses the real google-webrtc dependency.
- android/RemoteDeviceKeyStore.java — Android Keystore P-256 signing identity.
- android/P256SignatureCodec.java and P256SignatureCodecTest.java — strict DER/P1363 adapter and malformed/non-canonical encoding tests.
- android/ResumableFileReceiver.java and ResumableFileSender.java — isolated durable transfer primitives with per-transfer OS locks, atomic checkpoints/manifests, crash-tail truncation, canonical chunk layout, source/manifest verification and collision-safe finalization.
- android/ResumableFileReceiverTest.java and ResumableFileSenderTest.java — process-halt crash tests, unacknowledged-tail recovery, duplicate/concurrent transfer lock tests, failed-checkpoint rollback, destination collision races and final receipt recovery before/after atomic rename.
- android/P256InteroperabilityTest.java plus web/p256-interoperability.test.js — shared protocol-v1 browser/Java signature vector; test-only fixture is under tests/fixtures/.
- PairingTranscript.java and PairingQrPayload.java — isolated experimental QR/pairing primitives retained in the foundation folder only; they are not used by the product flow.
- PairingTranscriptTest.java and PairingQrPayloadTest.java — tests for those isolated experimental primitives, not product-flow acceptance tests.
- web/controller-session-crypto.js — ephemeral browser controller signing identity and P1363 proof.
- web/controller-session-crypto.test.js — Node/WebCrypto interoperability and TURN adapter request/response-bound checks.
- web/signed-command.js — browser command encoder and exported protocol-v1 allow-list metadata.
- web/protocol-contract.test.js — cross-checks the canonical catalogue, browser signer, Java source contract and Worker configuration.
- cloudflare/worker — Firebase-token-checked TURN credential issuer and usage guard.
- tests/run-policy-tests.sh — isolated authorization tests.

## Deployment truth

The Worker is source only; it is not deployed and has no secrets configured. The current app still contains the legacy CloudflareTurnManager path. That path must be migrated to Worker-issued credentials before release. Do not use placeholder secrets or commit provider credentials.

Cloudflare currently publishes free/unlimited STUN and 1,000 GB/month of Realtime TURN egress before the published $0.05/GB rate. The Worker is scoped to the owner's Firebase UID, issues 10-minute TURN credentials and stops new issuance at 200 GB; clients should renew around minute 8 during long sessions. This is a conservative issuance/expiry guard rather than an instantaneous absolute billing cap, so account billing alerts and usage monitoring remain required.

## Test

Run from repository root:

    sh remote-access/tests/run-policy-tests.sh
    node remote-access/web/signed-command.test.js
    node remote-access/web/protocol-contract.test.js

The CI Android API step also compiles WorkerTurnClient against the platform org.json API and a compile-only WebRTC surface stub. The optional two-way P-256 CI step also runs the browser/Java protocol vector. CI prepares a WebCrypto P1363 signature, Java verifies it and signs the same exact transcript, and WebCrypto verifies Java's signature. The fixed private key in that vector is test-only public fixture material.

The command-authorizer suite exercises binding, signature, payload, clock, active-session expiry, capability/permission/service/hardware denials, sequence rollback, duplicate nonce/operation ID and stop-after-readiness-loss behavior. Transfer tests also launch child JVMs that terminate with `Runtime.halt()` to verify process-death recovery rather than merely orderly close/reopen. Receiver finalization markers are retained until the adapter successfully delivers the signed final receipt and calls `acknowledgeReceiptDelivered()`. Directory fsync is best-effort on Android storage providers; individual files are synced before atomic replacement. These isolated tests do not prove production Android/WebRTC integration. Real-device acceptance remains mandatory for NAT traversal, forced TURN, file resume, camera lifecycle and browser compatibility.


## Consolidated repository status

This foundation is stored beside the main HomeHost application but remains **separate from the production runtime**. The standalone two-phone UI experiment lives under remote-control-lab/; it is not a production dashboard and does not share the production app's package/data store.

The optional remote-access/prototypes/DurableCommunicationStore.java file is retained for design/implementation evaluation only. It is not wired into the app, is not included in the Android app module build and is not evidence that durable messages or note synchronisation are shipped.

The production app's existing Firebase/WebRTC/file/notification/call paths remain the compatibility baseline. The staged primitives in this folder are intended to be integrated behind a single receiving-side authorization gateway after their policy, protocol, Worker deployment and real-device acceptance gates pass.

**Do not infer from source presence:** the Worker is not deployed, production secrets are not configured, and the production app has not migrated to Worker-issued TURN credentials. Remote file resume, mutual device approval, durable messages/notes, transparent monitoring and robust third-phone NEXUS control remain incomplete workstreams.
