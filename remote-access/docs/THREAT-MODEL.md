# Remote Access Threat Model

## Assets and trust boundaries

Assets include Firebase credentials/tokens, per-installation signing keys, storage contents, notification history, messages/notes, camera/microphone streams, transfer checkpoints and device/session metadata.

The selected ownership boundary is one shared Firebase email/password account. Both Android installations and the third-phone browser sign into the same UID; any client with those credentials can enrol under that account and potentially control its devices. The six-digit Nerds Only PIN is a local workspace convenience gate, not a second factor or a remote authorisation credential.

Firebase Realtime Database currently has a broad owner-level grant at `users/{uid}`. Child rules cannot override that parent grant. The receiver must still validate every signed session and operation; Stage 8 will replace the broad rule only after complete path inventory and Emulator Suite coverage.

The Android OS is authoritative for shared-storage, camera and microphone availability. The browser cannot grant Android permissions or bypass foreground-service restrictions. WebRTC DTLS encrypts media/data end-to-end between peers; TURN is an untrusted encrypted-packet forwarder.

## Threats and required controls

| Threat | Required mitigation |
|---|---|
| Firebase account/password stolen | Clear shared-account trust model, persistent session sign-out, account recovery/password rotation, optional Firebase MFA where configured, short-lived signed sessions and receiver-side capability checks |
| Unwanted client enrols with shared credentials | Treat this as account compromise, surface newly seen device metadata/last-seen, provide account/session sign-out and owner-side device removal where supported; do not pretend QR pairing exists |
| Forged or replayed offer/command | Signed session challenge, high-entropy session ID, timestamp, nonce, monotonic sequence and replay cache |
| Signalling tampering or target confusion | Bind signature to exact UID, source/controller ID, target device ID and session; tear down old target before switching |
| Controller overreach | Default-deny capability catalogue, per-operation allow-list and target-side policy |
| Camera/microphone request without readiness | Check account/session/capability, OS permission, camera/microphone foreground-service eligibility, hardware and active-session limits immediately before capture |
| Hidden or unintended sensor activity | Sensors start only on explicit View camera / Listen / Call action; visible Android foreground notification, OS privacy indicators, target-side activity state and local emergency stop |
| Background camera start bypass | Do not attempt it; Android foreground-service and while-in-use restrictions are hard boundaries |
| Path traversal or symlink escape | Canonical root containment, reject absolute/parent paths, re-resolve before each open/rename |
| Partial/corrupt transfer | Per-chunk digest, durable ACK, checkpoint, final whole-file SHA-256 and atomic rename |
| Duplicate/replayed chunks | Transfer ID, chunk index/offset, idempotent digest check, expected-size bounds |
| Memory exhaustion | Chunk caps, DataChannel backpressure, bounded queues, max transfers and idle timeouts |
| TURN key leaked from APK/web | Worker-only secret, short-lived issued credentials, key rotation |
| Relay costs exceed allowance | Analytics pre-issuance guard, conservative threshold, reserve for active sessions and billing alerts |
| XSS steals browser session | CSP, strict input/schema validation, safe DOM rendering, ephemeral in-memory controller signing key, persistent Auth only for the account session |
| Browser/native app controls wrong phone | Signed target device binding and full teardown on switching/sign-out |
| Logs leak private data | Metadata-only logs and redaction tests |

## Security invariants

- A Firebase UID match identifies the owner account but every operation still requires an exact signed session and receiver-side capability decision.
- No QR pairing or manual device approval is used by the product flow.
- The local six-digit passcode never authorises a remote action and is never sent to Firebase.
- Receiving device makes the final execution decision.
- Every operation is bound to exact account, source device/controller, target device, session, capability, operation ID and sequence.
- Android permissions and sensor-service readiness are read from Android APIs, never controller claims.
- Camera/microphone start only on an explicit remote View/Listen/Call request, not simply because a device signs in or a file session connects.
- Active sensor sessions remain visible through Android's foreground notification and OS privacy indicators.
- OS storage boundaries are never bypassed.
- Permanent TURN keys remain server-side.
- Firebase never carries media or large file payloads.
- Relay route is never labelled P2P unless WebRTC stats show a direct candidate pair.
- TURN budget failure disables new relay issuance, not direct STUN/P2P.
- Transfer is complete only after durable size and hash verification.

## Residual risks

The shared account is a deliberate single ownership boundary. Anyone with its credentials can sign in as an owner client; a local six-digit PIN cannot protect against that. Use a strong unique password, keep sign-out available on untrusted browsers/devices and configure stronger Firebase account protections where available.

Android may kill the host service or restrict sensor access after process death/reboot. Camera/microphone access may require the owner to reopen HomeHost so the sensor-capable foreground service can be started while the app is visible. Guaranteed hidden or uninterrupted 24/7 capture is not promised.

Carrier-grade NAT, VPNs or restrictive firewalls may block both direct ICE and TURN. No design can guarantee connectivity on every network.

Browser file-save API support varies. Unsupported browsers must report the limitation, not silently fall back to unbounded in-memory downloads.
