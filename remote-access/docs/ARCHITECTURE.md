# Remote Access Architecture

**Status:** foundation direction selected; integration and device validation pending.

## 1. System topology

Three endpoints:
- Android A and Android B: same Firebase account, distinct stable device IDs, independent local permissions and separate hardware-backed signing keys.
- Third phone: browser-only controller, same Firebase account, session-scoped login, able to select either Android device.
- Firebase: authentication, presence, pairing metadata, capability advertisements and WebRTC signalling.
- Cloudflare Worker: verifies Firebase ID tokens and creates short-lived TURN credentials.
- Cloudflare Realtime TURN: encrypted packet relay only when a direct ICE path is unavailable.

No new account provider, custom media server, SFU, VPS or paid networking vendor is required.

| Plane | Components | Allowed data |
|---|---|---|
| Identity | Firebase Authentication | Account UID and sign-in state |
| Device trust | Android Keystore, mutual pairing, pinned public keys | Public keys, pairing state, signed challenges |
| Signalling | Firebase Realtime Database | SDP, ICE candidates, session state, presence, capability metadata |
| Transport | WebRTC | DTLS-SRTP media and DTLS/SCTP DataChannels |
| Relay | Cloudflare TURN | Encrypted WebRTC packets plus connection metadata |
| Credential service | Cloudflare Worker | Firebase token validation, short-lived ICE credentials, usage guard |
| Local execution | Android capability policy and services | Permission-checked file/camera/device operations |

Firebase must never carry file bytes, video frames or microphone audio. A Worker must never proxy the media or file payload. The selected WebRTC route carries payload directly between peers or through TURN as encrypted packets.

## 2. Normal P2P and relay fallback

1. Client authenticates with existing Firebase account and selects the exact target device.
2. Client obtains its Firebase ID token from the Firebase SDK and requests TURN ICE config from the Worker over HTTPS.
3. Worker validates the JWT signature, issuer, audience, expiry, issue time and subject; then verifies the account's current TURN usage before creating short-lived credentials.
4. Offer/answer and ICE candidates continue through the existing Firebase signalling path.
5. Both STUN and TURN candidates are included from the first offer, with ICE policy all. ICE checks direct and relay candidate pairs. A viable direct route wins; otherwise ICE can choose TURN without waiting for a second manual handshake.
6. After DTLS and DataChannel establishment, peers complete the signed session challenge and exchange capability manifests.
7. The app reports the selected route based on WebRTC stats: Direct P2P, Cloudflare TURN relay, route unresolved or failed.

If ICE reaches failed:
- Pause new transfer writes and preserve the last durable checkpoint.
- Fetch fresh TURN credentials from the Worker.
- Change ICE policy to relay and perform one bounded ICE restart using the existing authenticated session and a new negotiation generation.
- Confirm a relay candidate pair is selected before reporting recovery.
- If TURN issuance is blocked by the usage guard or relay negotiation also fails, report a real failure and preserve resumable state.

Treat disconnected as potentially transient and allow a grace interval. Do not launch repeated relay restarts on brief Wi-Fi/cellular changes.

The relay candidates are gathered from the beginning deliberately. Waiting until direct failure to request TURN can cause a second delay and leaves the initial ICE checklist without relay candidates.

## 3. Device identity and mutual pairing

Each Android installation retains its stable random device ID and generates a non-exportable P-256 signing key using Android Keystore (hardware-backed where the device supports it). The current isolated implementation uses a versioned alias, SHA-256 ECDSA and a SHA-256 fingerprint of the X.509 SubjectPublicKeyInfo public key. Incoming peer keys are strictly checked against the secp256r1/P-256 curve parameters; P-384/P-521 or other EC keys are rejected before transcript verification. The private key is never serialised into QR, Firebase, preferences or logs.

The one-time QR payload is versioned and size-bounded. It contains the account UID, initiator device ID, public key, key fingerprint, 256-bit cryptographic nonce and a three-minute expiry. The QR is an invitation, not approval.

Pairing flow:
1. Owner opens Pair Device on phone A. It generates a secure random nonce and a QR invitation.
2. Phone B scans the QR, validates the version, size, fingerprint, key encoding and expiry, then displays the initiating phone identity/fingerprint.
3. The owner explicitly approves on phone B. The responder public key and both devices' fingerprints form one canonical, domain-separated pairing transcript.
4. Phone B signs the transcript and sends its public key plus signature through the authenticated Firebase signalling record.
5. Phone A verifies the responder signature against the public key/fingerprint in the transcript, displays the responder identity, and requires local owner approval.
6. Phone A signs the same transcript. Both sides verify both proofs, exchange a final acknowledgement and only then promote the trust record from pending to paired.
7. The invitation nonce is consumed. Revocation invalidates the trust record and closes active sessions on both devices.

The wire signature is fixed as 64-byte P-256 IEEE P1363 `r || s`. Java's Android/JCA provider commonly emits ASN.1 DER; `P256SignatureCodec` converts it to/from the same P1363 form emitted by browser WebCrypto. The protocol must never compare or forward provider-native signature bytes without this conversion.

A short visual comparison code may help the owner check the QR exchange, but it is not the cryptographic key. Never store a permanent six-digit pairing secret. The isolated code now includes a transport-independent mutual handshake state machine. It rejects out-of-order messages, wrong-account invites, expired QR payloads, tampered signatures and either device's refusal. It does not yet persist trust records or exchange these messages through Firebase; those adapters are the next integration step.

## 4. Third-phone controller

The browser is a controller session, not another Android host:
- Reuse Firebase Authentication with browser-session persistence.
- Generate a per-session non-extractable P-256 WebCrypto signing key.
- Keep the private key only in memory; reload/sign-out ends the controller session and requires a fresh handshake.
- Publish only the ephemeral public key, controller-session ID and expiry under the signed-in UID.
- Require reauthentication for pairing/revocation and high-impact account operations where supported.
- Preserve both Android device cards. Connect to one target at a time initially; switching closes the old session before opening the new one.
- Browser cannot grant Android permissions, start a dead camera foreground service, or access private phone storage directly.

## 5. Capability authority

The target device is the authority. Effective capability grants are the intersection of:

    requested by controller
    ∩ approved pairing/session grant
    ∩ target app's implemented capabilities
    ∩ local Android permissions and special access
    ∩ local owner-armed state
    ∩ active service and hardware availability

Each request is bound to account UID, target device ID, session ID, capability, operation ID, monotonically increasing sequence, timestamp, nonce and signature. The target checks the signature, pairing/session status, expiry, replay cache, operation allow-list, local permission and service state immediately before execution.

UI visibility is not authorization. No generic shell, root command, arbitrary reflection, arbitrary activity launch, app installation or permission-grant operation exists.

## 6. Files and storage

Preserve the intended broad shared-storage file-manager capability. Keep All files access where the core functionality and distribution policy justify it; add Storage Access Framework tree grants as an alternate scoped root and for supported removable storage.

Be exact about Android's boundary: MANAGE_EXTERNAL_STORAGE still does not grant other apps' private data under Android/data, protected Android/obb directories or system-private data. Do not bypass the OS sandbox or claim full filesystem/root access. The existing FileTreeAccess canonical path containment is a useful start; extend it for canonical re-resolution before open/rename, symlink handling, selected roots, storage removal and permission revocation.

Use reliable ordered DataChannels for control and file transfer. Use binary chunks, bounded in-flight bytes, DataChannel backpressure, per-chunk SHA-256, durable cumulative acknowledgements, persistent resume checkpoints and final whole-file SHA-256 verification. Finalise through same-volume atomic rename. Never overwrite without an explicit decision.

The current 32 KiB chunks and 1 MiB ACK window are sensible starting values; retain them until real device/network tests justify tuning. For large downloads the browser must stream to a file handle. If a browser lacks the save API, report that limitation rather than buffering a multi-GB Blob in RAM.

## 7. Camera and microphone monitoring

Owner arms the feature from a visible Android interaction. While the service is alive and permissions remain granted, remote sessions may view/use the armed media without a fresh local prompt for every session. Keep Android's persistent notification and OS privacy indicators visible.

The receiver checks camera and microphone separately: permission, owner arming, matching foreground-service type active, hardware availability and exclusive-capture state. Disarm stops tracks/capturers immediately.

Android's while-in-use restrictions mean camera/microphone foreground services generally cannot be newly started from the background. If process death, reboot, force-stop, permission revocation or OS restrictions make the service unavailable, the app reports unavailable and requires the permitted local re-arm flow. Do not claim hidden or guaranteed 24/7 capture.

## 8. Messages and notes

Live signalling is not durable messaging. Add encrypted local stores and an outbox/inbox sync protocol:
- stable message IDs and sender device IDs;
- encrypted message envelopes and integrity protection using paired-device keys;
- local outbox persisted before send;
- ACK cursor per peer and duplicate suppression;
- versioned edits and delete tombstones;
- explicit retention and deletion rules;
- attachments remain P2P transfers with sender outbox retained until confirmed.

No offline-delivery promise for data that exists only in memory.

## 9. TURN Worker and cost controls

The Worker accepts POST at /turn-credentials, validates a Firebase ID token and uses secrets for TURN key ID, TURN key secret and read-only Cloudflare Analytics token. It checks current UTC-month TURN egress before issuing credentials. It returns 10-minute ICE credentials with no-store headers and does not return its key or analytics secret.

The configured new-credential stop is 200 GB/month, below Cloudflare's published 1,000 GB free allowance. Credentials have a 10-minute lifetime and clients renew around minute 8 during ongoing sessions; once the issuance stop is reached, renewals stop and existing allocations expire rather than being held open indefinitely. If analytics cannot be verified, the Worker refuses new TURN credentials but direct STUN/P2P remains usable. Active allocations may continue until they expire or disconnect, so the threshold is a conservative issuance guard, not a hard instant billing kill switch. Configure Cloudflare account billing alerts too.

One-to-one remote access needs TURN, not an SFU. No end user needs a Cloudflare login; only the project owner configures the Worker.

## 10. Observability and logs

Keep safe metadata only: session ID, capability name, decision code, bytes, transfer ID, route type, state and coarse timing. Never log tokens, TURN credentials, SDP, file names/paths, file bytes, media, QR payloads or private keys.

Diagnostics should expose device IDs, paired-key fingerprints, session expiry, available capabilities, local permission/service status, monitoring armed state, selected ICE route, relay budget, transfer hash/checkpoint status and safe denial codes.

## 11. Migration

1. Add protocol adapters and policy beside existing host code.
2. Add Android Keystore device keys, QR pairing and revocation.
3. Deploy Worker secrets and verify Worker-issued TURN on Android and web; only then remove permanent provider secrets from Android.
4. Add bounded ICE restart and honest route reporting.
5. Upgrade file transfer with hashes and checkpoints while retaining existing list/upload/download compatibility.
6. Add symmetric phone-to-phone sessions and browser target switching.
7. Add durable messages/notes and owner-armed monitoring adapters.
8. Harden Firebase rules only after all existing database paths are inventoried and Firebase Emulator Suite tests cover every existing feature.

The old path is not removed until the replacement has equivalent tests and real-device acceptance.


## 12. Local trust persistence

After the mutual pairing state machine reaches PAIRED, each device may persist the immutable `VerifiedPairing` it produces. `PairingTrustStore` stores peer device ID, P-256 public key, public-key fingerprint, transcript ID, paired time and revocation time in an app-private AtomicFile encrypted with AES-256-GCM using a separate Android Keystore key. AAD binds the ciphertext to the Firebase UID and local device ID. It rejects malformed, over-sized, wrong-account, wrong-device and invalid-key records.

A Firebase `paired=true` field is never sufficient. The session receiver loads local trust, checks the pinned public key and revocation state, and verifies the fresh session challenge. Revoking a peer records a local tombstone and the integration layer must close active sessions immediately. Android Auto Backup is disabled in the current manifest; the store also fails closed if it cannot decrypt/validate.


## 13. Signed command transport and receiving-side verification

The DataChannel command path uses a signed fixed-binary envelope. The sender signs the SHA-256 digest of the exact payload bytes, rather than signing JSON after parser-specific re-serialization. This binds the exact file path/options/command payload while leaving the schema-specific parser free to reject invalid arguments.

The envelope binds:
- protocol version and a domain separator;
- account UID, controller ID and exact target device ID;
- active session ID and unique operation ID;
- capability and operation names;
- monotonic sequence, issued-at time and expiry;
- a 256-bit nonce; and
- SHA-256 of the exact payload bytes.

The binary string encoding is a 4-byte big-endian UTF-8 byte length followed by UTF-8 bytes. Integers are fixed-width big-endian. The signature is 64-byte P-256 P1363 `r || s`. The web helper and Java verifier use the same order and field formats.

The Android receiver authorizer checks the exact local account/device, the controller and session IDs from the active verified session, signature, payload digest, command lifetime, sequence, local capability policy and replay guard before returning an allow decision. Only then may the operation-specific adapter parse/execute the payload. A connected DataChannel is not itself permission to issue commands.

The replay guard is scoped to active sessions. It permits at most 32 active session windows and 4,096 accepted commands per session. It never evicts a live replay window to admit another session; at capacity, new commands/sessions fail closed until an active session is closed. A process/service restart invalidates active sessions, so the peers must establish a new signed session before issuing commands again.

The current command pipeline is an isolated, tested building block. The existing `WebRtcHost` and browser `app.js` are not yet wired to it; their current legacy command handler remains the live prototype until the dedicated integration stage.
