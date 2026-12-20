# Remote Access Threat Model

## Assets and trust boundaries

Assets include Firebase credentials/tokens, device keys and pairing records, TURN keys, storage contents, notification history, messages/notes, camera/microphone streams, transfer checkpoints and device/session metadata.

Firebase Auth identifies the account but not a specific trusted Android installation. Firebase Realtime Database is currently owner-scoped with broad read/write access under the UID; any client holding the account credentials has that account-level database authority. The target device must additionally verify pairing, signatures, session scope and local permission state.

WebRTC DTLS encrypts media/data between the peers, including when TURN relays packets. TURN must be treated as an untrusted packet forwarder. Signalling still requires signed transcripts and pinned peer identity so an attacker able to alter signalling cannot substitute an endpoint identity.

The Android OS is authoritative for local storage and camera/microphone availability. The browser cannot grant Android permissions.

## Threats and required controls

| Threat | Required mitigation |
|---|---|
| Firebase account/session stolen | MFA where available, recent reauthentication for pairing/revocation, short-lived controller sessions, local monitoring arm |
| Unknown device joins the account | Mutual QR pairing, one-time nonce, both local approvals, pinned P-256 keys, revocation |
| Fake or replayed offer/command | Signed transcript, high-entropy session ID, timestamp, nonce, monotonic sequence and replay cache |
| Signalling tampering | Verify signed session transcript and DTLS fingerprints |
| Controller overreach | Default-deny capability catalogue, per-operation allow-list, target-side policy |
| Camera requested after disarm | Check local arm, runtime permission, foreground service and hardware immediately before capture |
| Background camera start bypass | Do not attempt it; Android FGS and while-in-use restrictions are hard boundaries |
| Path traversal or symlink escape | Canonical root containment, reject absolute/parent paths, re-resolve before each open/rename |
| Partial/corrupt transfer | Per-chunk digest, durable ACK, checkpoint, final whole-file SHA-256 and atomic rename |
| Duplicate/replayed chunks | Transfer ID, chunk index/offset, idempotent digest check, expected-size bounds |
| Memory exhaustion | Chunk caps, DataChannel backpressure, bounded queues, max transfers and idle timeouts |
| TURN key leaked from APK/web | Worker-only secret, short-lived issued credentials, key rotation |
| Relay costs exceed allowance | Analytics pre-issuance guard, conservative threshold, reserve for active sessions, billing alerts |
| XSS steals browser session | CSP, no inline JS, safe DOM sinks, non-extractable ephemeral key, session-only persistence |
| Browser controls wrong phone | Signed target device binding and teardown on switching/sign-out |
| Logs leak private data | Metadata-only logs and redaction tests |

## Security invariants

- UID match is necessary but insufficient for camera, microphone, write/delete and device-control actions.
- Receiving device makes the final authorisation decision.
- Every operation is bound to exact device/session/capability/operation ID/sequence.
- Local Android permissions and arming cannot be changed remotely.
- Camera never starts just because WebRTC connects.
- OS storage boundaries are never bypassed.
- Permanent TURN keys remain server-side.
- Firebase never carries media or large file payloads.
- Relay route is never labelled P2P.
- TURN budget failure disables new relay issuance, not direct STUN/P2P.
- Transfer is complete only after durable size and hash verification.

## Residual risks

If the Firebase account is compromised, an attacker may obtain account-level authority. Device pairing, local capability gates and MFA reduce but cannot eliminate root-account compromise.

TURN analytics are delayed and active allocations may continue after new credential issuance stops. The 200 GB gate is not an instant hard billing kill switch.

Carrier-grade NAT, VPNs or restrictive firewalls may block both direct ICE and TURN. No design can guarantee connectivity on every network.

Android may kill the monitoring service or restrict camera use. Guaranteed camera availability after process death/reboot is not promised.

Browser file-save API support varies. Unsupported browsers must report the limit, not silently fall back to an unbounded in-memory download.
