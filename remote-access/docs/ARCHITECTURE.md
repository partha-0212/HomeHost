# Remote Access Architecture

**Status:** account-based product model and theme contract defined; runtime integration and physical-device validation remain pending.

## 1. Product and identity model

HomeHost uses one Firebase email/password account across:
- Android device A;
- Android device B; and
- an optional third-phone browser controller.

Each Android installation retains its own stable random `deviceId`. After sign-in, it automatically registers under `/users/{uid}/devices/{deviceId}`. Both devices become visible to one another because they belong to the same authenticated UID. The browser signs into that same account and lists the same records.

There is no QR scan, invitation, mutual-approval or separate device-pairing flow. A non-exportable P-256 Android Keystore key may be generated silently per installation to sign session proofs; it is an implementation identity, not a user-facing pairing step. The browser may use an ephemeral WebCrypto controller key scoped to its live session.

Firebase Auth's native persistence is retained. Browser auth uses persistent local persistence, with explicit sign-out. Firebase's public project configuration is bundled into the app; ordinary users only install, grant OS permissions and sign in. The app does not ask them to paste Firebase project IDs or API keys.

The existing Nerds Only six-digit PIN remains a local workspace-entry gate. It is stored as a salted PBKDF2 verifier, is created/confirmed once per installation and prompts on later Nerds Only entry. It is not the Firebase password, is not synchronised as an account credential, and is not used to authorise remote commands.

**Account boundary consequence:** every client with the shared email/password has the account's device visibility and potential controller authority. The receiver still verifies each session and each capability. This design deliberately replaces per-device QR trust with same-account auto-enrolment; it does not claim that the PIN protects against an attacker who already has the Firebase credentials.

## 2. System topology

Three endpoints and two data planes:

- **Android A and Android B:** each runs the HomeHost host service and the same controller runtime. Each can accept a session or initiate one to the other.
- **Third-phone browser:** another authenticated controller; it can select either Android device and switch targets.
- **Firebase:** authentication, account-scoped device metadata, presence, telemetry and WebRTC signalling.
- **Cloudflare Worker:** validates Firebase ID tokens and issues short-lived TURN credentials.
- **Cloudflare Realtime TURN:** encrypted packet relay only when direct ICE cannot connect.

| Plane | Components | Allowed data |
|---|---|---|
| Identity | Firebase Authentication | Account UID and persisted sign-in state |
| Device registry | Realtime Database | Stable device IDs, labels, capability/service metadata and heartbeat |
| Signalling | Realtime Database | SDP, ICE candidates, session state and bounded capability metadata |
| Telemetry | `DeviceStatusRegistry` / `DeviceStatusSnapshot` | Immutable timestamped device/service reports |
| Control | Signed WebRTC DataChannel commands | Typed capability operations and results |
| Media/data | WebRTC DTLS-SRTP and DTLS/SCTP DataChannels | Live audio/video and file/control payloads |
| Relay | Cloudflare TURN | Encrypted WebRTC packets plus connection metadata |
| Credential service | Cloudflare Worker | Firebase token verification, short-lived ICE credentials, usage guard |
| Local execution | Android host/controller services | Permission-checked file, media, messaging and note operations |

Firebase must never carry file bytes, video frames or microphone audio. The Worker must never proxy media or file payloads. WebRTC carries payload directly or through TURN as encrypted packets.

No new account provider, VPS, SFU, media proxy or paid networking vendor is introduced.

## 3. Nerds Only is the native app's control surface

The production app already contains the six-digit gate, theme selector and two native dashboard Activities. `SettingsActivity` binds the Nerds Only row to `NerdsOnlyAccess`; the selected theme launches `JarvisDashboardActivity` or `MochiDashboardActivity`. The six routes in both dashboards are CORE, NODES, DATA, NOTES, COMMS and SYSTEMS.

Preserve the existing UI rather than wrapping the browser page in a WebView or creating a replacement dashboard. Add a shared app-owned remote-access runtime and typed action gateway underneath both themes. The third-phone browser remains the same product's other presentation client.

### Shared runtime responsibilities

- account session and Firebase token lifecycle;
- idempotent device enrolment, presence and target selection;
- outgoing and incoming WebRTC session lifecycle;
- signed command envelopes, replay protection and receiver-side capability policy;
- file operations and resumable transfer state;
- camera/microphone/call lifecycle;
- durable messages and note synchronisation;
- TURN credential renewal and actual selected-route reporting;
- typed results, errors and read-only telemetry.

The theme modules subscribe to immutable telemetry and call typed actions. They never connect to Firebase, instantiate WebRTC, read Android permission APIs, access the filesystem or open sensors directly. The existing `DeviceStatusSnapshot` remains read-only; add a separate command/action contract rather than turning telemetry into a command bus.

## 4. Six shared workspaces

| Route | Shared backend responsibility |
|---|---|
| CORE / Home | Account/device summary, online versus stale heartbeat, active sessions, transfer/media alerts and shortcuts |
| NODES / Devices | Both installations, stable identity, device info, freshness, capability/service readiness, target selection and session status |
| DATA / Shared Shelf | Authenticated folder browsing, bidirectional upload/download, transfer queue, pause/resume/cancel and verified completion |
| NOTES | Read-only user-selected SAF sources initially; durable cross-device notes and conflict-safe revisions after messaging/notes implementation |
| COMMS / Connect | Camera view, listen-only microphone, two-way calls, durable messages and supported notification history |
| SYSTEMS | Permission and service matrix, battery/storage/network, actual ICE route, TURN budget, safe diagnostics and privacy state |

J.A.R.V.I.S. and Mochi can use different colours, fonts, artwork and motion, but the same action and the same state must have identical meaning in both. A theme must never turn a stale/offline/unavailable value into a healthy-looking metric.

## 5. Automatic account enrolment and device sessions

1. App loads its bundled Firebase configuration and signs into the one HomeHost Firebase account.
2. Firebase Auth restores the signed-in user on later launches; no normal-reopen password entry is required.
3. The app obtains/preserves the installation's stable device ID and automatically publishes an idempotent device record under the authenticated UID.
4. It starts the host service after the user has granted required permissions while HomeHost is visibly open. The device publishes an actual heartbeat and capability state.
5. A controller selects an exact device ID. The controller creates a session under that device's existing Firebase signalling path; the receiver verifies UID, target, controller identity, challenge, expiry, signature and replay state.
6. Both phone installations implement the controller and receiver roles. The browser follows the same account/target/session semantics.
7. A target switch, sign-out, session expiry or device offline transition closes all target-bound listeners, peers, data channels, transfers and media tracks before any new target is bound.

The current broad `users/{uid}` Realtime Database rule is an owner-level grant. Child rules cannot override a parent grant. Keep the existing path behaviour during integration; Stage 8 replaces the broad rule only after a complete path audit and Firebase Emulator Suite coverage.

## 6. Signed session and command authority

A device key is generated automatically and bound to its own authenticated account/device record. The browser controller key is ephemeral and scoped to its active session. No QR or manually exchanged key is used.

The session handshake binds:
- account UID;
- source/controller device or browser-session ID;
- exact target device ID;
- target's local installation identity;
- high-entropy client and target nonces;
- session ID and negotiation generation;
- requested/granted capability set;
- expiry and protocol version.

Every operation has a strict type/capability allow-list, unique operation ID, monotonic sequence, expiry, nonce and signature. The receiver verifies the signed envelope and exact account/controller/target/session, applies replay protection, then intersects requested capability with implementation state, Android permissions, foreground-service eligibility, hardware availability and local safety stops. A DataChannel being open is not authority by itself.

Because the shared Firebase account is the selected trust boundary, another party who obtains its credentials can enrol a new client. There is no claim that a local six-digit PIN blocks that account-level access.

## 7. Normal P2P and TURN fallback

1. A client authenticates with Firebase and selects the exact target.
2. It obtains its Firebase ID token and requests ICE config from the Cloudflare Worker.
3. The Worker validates JWT signature, issuer, audience, expiry, issue time and subject; it verifies the account's current TURN usage before issuing short-lived credentials.
4. Offer/answer and ICE candidates continue through Firebase signalling.
5. STUN and TURN candidates are gathered in the first offer with ICE policy `all`. Direct P2P is preferred when viable; TURN is used when NAT/firewall conditions require it.
6. After DTLS/DataChannel establishment, peers complete the signed session challenge and exchange actual capability readiness.
7. The client reports the selected route from WebRTC stats: Direct P2P, Cloudflare TURN relay, unresolved or failed.

On ICE failure, pause new writes, preserve durable transfer state, fetch fresh TURN credentials and perform one bounded relay-only ICE restart. Do not retry forever or report a relay merely because TURN was configured. A usage-guard failure disables new relay issuance; direct P2P remains available.

## 8. Files and storage

Keep `FileTreeAccess` and the user-granted shared-storage boundary. Preserve canonical path containment and protected Android/data and Android/obb exclusions. Do not claim access to other apps' private sandboxes.

Use ordered/reliable DataChannels, bounded binary chunks, backpressure, per-chunk SHA-256, durable ACKs, persistent checkpoints, final whole-file SHA-256 and a receiver-signed completion receipt. Finalise by collision-safe same-volume atomic move; never silently overwrite. Resume is permitted only from a durable receiver checkpoint bound to the source, target and active session.

Large browser downloads must stream to a supported file handle. If the browser lacks that API, report the limitation rather than buffering multi-GB files in RAM.

## 9. Camera, microphone and calls

Camera, microphone and calls are normal remote-access capabilities; there is no separate eight-hour standby or arm switch.

- During initial setup, request Android CAMERA and RECORD_AUDIO through the OS permission UI. The permission grant is a one-time setup requirement, not a prompt on every remote view.
- Start the sensor-capable foreground service while HomeHost has a visible Activity and the permissions are granted. Keep the foreground notification truthful.
- A permission grant and ready foreground service mean the sensors are available; they do not mean capture is active.
- The controller must explicitly request View camera, Listen or Call. The receiver then checks account/session/capability, permission, eligible service, hardware and exclusive-use state. Only the requested sensor starts, and only for that session.
- Keep Android's privacy indicators and persistent notification visible. Stop/release tracks on stop, disconnect, revoke, permission loss, host teardown or process death. Provide a local emergency stop.
- Either Android device can be the viewer/caller or the sensor host. The browser can use the same media capability where browser APIs permit.

Android 12+ limits background foreground-service starts; Android 14+ applies while-in-use camera/microphone checks when the service is created. Start the camera/microphone service while the app is visibly open. After reboot, force-stop or process loss that destroys this service, HomeHost may need to be opened again before remote sensor access is available. Do not claim a six-digit PIN or background receiver can bypass this OS boundary.

Sources: [Android background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start), [Android 14 foreground-service types](https://developer.android.com/about/versions/14/changes/fgs-types-required).

## 10. Messaging and notes

WebRTC signalling is not durable messaging. Add an encrypted local message/note store and a persisted outbox:
- stable message IDs and sender device IDs;
- authenticated sender/target/session envelopes;
- idempotent acknowledgements and duplicate suppression;
- retry and reconciliation after offline periods;
- note revisions with parent IDs, delete tombstones and recoverable conflict branches;
- attachment references tied to verified Stage 4 transfer IDs and receipts.

Existing SAF Notes remains read-only unless the user explicitly grants a writable document source and the application implements safe conflict-aware writes. Never scrape private note-app databases or claim arbitrary third-party Notes sync.

## 11. TURN Worker and cost controls

The Worker accepts POST at `/turn-credentials`, validates a Firebase ID token, uses Worker secrets for the TURN key and Analytics token, and checks current UTC-month egress before issuing credentials. It returns short-lived ICE credentials with no-store headers and never returns permanent provider secrets.

The configured issuance stop is 200 GB/month, below Cloudflare's published 1,000 GB allowance. This is a conservative new-credential guard, not an instant hard billing kill switch; configure billing alerts too. If Analytics cannot be verified, new TURN issuance fails closed while direct STUN/P2P remains usable.

## 12. Observability and diagnostics

Keep metadata only: session ID, capability, safe decision code, byte counts, transfer ID, route type, state and coarse timing. Never log tokens, TURN credentials, SDP, file contents, file paths/names, audio/video, private keys or PINs.

Expose real device IDs, session expiry, capability state, local permission/service state, actual sensor use, actual ICE route, relay budget, transfer checkpoint/hash state, heartbeat age and safe denial reasons. Keep current/stale/unavailable/not-authorized/unknown/error distinct.

## 13. Migration sequence

1. Complete same-account onboarding, persistent sign-in and automatic device registration.
2. Integrate signed session challenges and the receiving-side authorizer into the current host/controller paths.
3. Make both Android installations symmetric controllers and receivers; preserve the browser controller and add native theme actions over the same gateway.
4. Migrate both Android and browser clients to Worker-issued TURN credentials; only then remove permanent TURN secrets from client configuration.
5. Integrate verified resumable transfer behind the existing file browse/upload/download experience.
6. Integrate first-class camera/microphone/calls and the visible foreground-service lifecycle.
7. Add durable messages/notes and finish all six workspaces in both themes.
8. Harden Firebase rules and browser security only after every existing path is inventoried and Emulator Suite tests cover the migration.

Existing prototype operations are not removed until replacement paths pass compatibility tests and real-device acceptance.

## 14. Experimental code boundary

The repository contains QR invitation, mutual-pairing and local pairing-trust primitives from an earlier proposal. They remain isolated experimental code for now and are **not part of the account-based product flow**. Do not import them into onboarding, the Settings UI, device discovery or session authorisation. The automatic device key and signed session components may be used independently of those experimental pairing classes.
