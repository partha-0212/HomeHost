# Remote Control and Transfer Protocol v1

The protocol is carried over the existing authenticated WebRTC DataChannel. Firebase carries signalling only. It is not a generic remote shell.

## 1. Signed control envelope

Every message includes:
- protocol version;
- type from a strict allow-list;
- Firebase account UID;
- exact target device ID and session ID;
- unique message/operation ID;
- monotonic session sequence;
- issued-at timestamp and fresh nonce;
- capability identifier when applicable;
- bounded type-specific payload;
- P-256 ECDSA signature over deterministic canonical serialization of all preceding fields.

Only secp256r1/P-256 keys are accepted. Curve parameters are checked rather than trusting a caller-supplied algorithm label. Wire signatures are 64-byte P1363 `r || s`. Java DER signatures must be converted at the Android boundary; browser WebCrypto already produces P1363. Product device keys are generated automatically and bound to the authenticated account/device record; no QR-pairing transcript is used. Do not sign a parsed and re-serialized object with unspecified property order.

The remote command envelope v1 below uses its fixed binary transcript; it must not be re-serialized as JSON. Other signed JSON control structures must use RFC 8785 JSON Canonicalization Scheme or another fixed, documented canonical serializer. Do not sign arbitrary JSON after unspecified parse/re-serialization. The target rejects unknown versions/types, oversized messages, wrong UID/target/session, invalid signature, expired/revoked session, stale timestamp, duplicate ID, sequence rollback and ungranted capability.

## 2. Automatic account/device enrollment

The product uses one Firebase email/password account across both Android installations and the optional third-phone browser. The authenticated Firebase UID is the account boundary. Each Android installation preserves its stable local device ID and automatically registers under `/users/{uid}/devices/{deviceId}` after sign-in. There is no QR invitation, scan, manual owner approval, per-device account or separate pairing channel.

An Android installation may generate a non-exportable P-256 signing key in Android Keystore as part of setup. It is bound automatically to that installation's authenticated device record and used for signed session proofs; the private key never leaves Keystore. The browser generates a session-scoped ephemeral P-256 key. Key creation is automatic and must not become a user-facing pairing wizard.

The common account model intentionally means any client with the account credentials can enrol. A local Nerds Only six-digit PIN only gates the native workspace; it does not establish remote device trust or replace Firebase Auth. The receiving device still validates the authenticated UID, exact source/controller ID, target ID, signed session challenge, expiry, capability and replay state.

The QR invitation, mutual-pairing and local pairing-trust classes retained in this repository are experimental leftovers from an earlier proposal. They are not part of product onboarding or the session protocol and must not be imported into runtime flows.

## 3. Session handshake

1. session.request: controller public key, target device, requested capabilities, fresh client nonce and expiry.
2. session.challenge: target nonce, target device key version and signed transcript digest.
3. session.proof: controller signature over the full transcript.
4. session.accepted: target signature, granted capabilities, expiry and capability availability.
5. capabilities.update: signed changes when permission, service or hardware availability changes.
6. session.close: signed close reason; peers stop media and close channels.

Account sign-in and automatic device enrollment happen before session negotiation. High-impact actions remain specific allow-listed operation types, never a generic command escape hatch.

## 4. Commands

Each command includes capability, operation name, operation ID, bounded arguments and deadline. Responses include the same operation ID, status and stable safe error code.

Allowed operations include file list/download/upload/mkdir/rename/delete; camera and microphone open/close; notification-history read; device status; message/note sync; and call start/end. Each operation is independently gated.

There is no shell.exec, root.exec, arbitrary activity launch, arbitrary file path, app install, permission grant or stealth-capture operation.

## 5. File transfer

Offer contains a random 128-bit transfer ID, direction, display name, receiver-local relative path, size, MIME hint, source fingerprint, negotiated chunk size and optional expected full SHA-256. MIME is a hint only. No-overwrite is the default.

Binary chunk frame, network byte order:
- 4-byte magic MHX1;
- 16-byte transfer ID;
- 8-byte chunk index;
- 8-byte byte offset;
- 4-byte payload length;
- 32-byte SHA-256 digest of payload;
- payload.

Hard cap is 64 KiB per chunk; default remains the prototype's 32 KiB. Receiver validates header, transfer identity, sequence/offset, exact length, expected size and digest before writing.

Receiver writes to a same-volume temporary file and checkpoints durable length before acknowledging a cumulative offset. Resume validates transfer ID, source fingerprint, total size, saved checkpoint and partial-file length. Duplicate chunks are accepted only when their stored digest matches; conflicting chunks abort.

Completion requires exact byte count, final SHA-256, fsync/close and atomic rename. Receiver sends a final receipt with size/hash/name; sender deletes its retained outbox only after verifying the receipt. Cancel deletes partial data only when the user explicitly cancels; disconnect pauses and retains a resumable checkpoint.

## 6. Flow control and limits

Use ordered/reliable DataChannel. Pause when bufferedAmount crosses the high-water mark; resume on bufferedamountlow. Keep one large transfer per peer initially, a bounded receiver queue, an initial 1 MiB ACK window, and finite offer/ACK/idle/hash/completion deadlines. Real device tests determine later tuning.

Network interruption means paused/retryable, not complete. Corrupt chunk, policy denial or hash mismatch means failed. No success state before receiver durable final receipt.

## 7. Versioning

Version 1 maps the current list/upload/download semantics through an adapter. During migration, old and new handlers can coexist only after explicit protocol negotiation. Unknown operation names are rejected; breaking protocol changes increment the version.


## 8. Signed remote command envelope v1

The signed metadata is encoded in a fixed binary order, not a JSON object. The signed bytes are:

1. ASCII domain separator `MOCHI-HUB-REMOTE-COMMAND-V1`.
2. 4-byte big-endian protocol version (1).
3. Seven strings in this order: owner UID, controller ID, target device ID, session ID, operation ID, capability enum, operation enum. Each is 4-byte big-endian UTF-8 byte length followed by bytes.
4. Sequence, issued-at milliseconds and expiry milliseconds, each 8-byte big-endian unsigned-compatible integer (the Java implementation rejects overflow values).
5. 4-byte nonce length (32), then the 256-bit nonce.
6. 4-byte payload digest length (32), then SHA-256 of the exact payload bytes.

The P-256 ECDSA signature is 64-byte P1363 `r || s`. Java/JCA DER signatures are converted at the Android boundary; WebCrypto emits P1363. Browser and Android must preserve the exact payload bytes from digest calculation through receiver verification. JSON may be parsed only after the digest and signature have been verified.

Bounds: payload <=64 KiB, command lifetime <=120 seconds, clock skew <=30 seconds, nonces exactly 32 bytes. IDs, capability and operation are allow-listed/bounded. The receiver requires the expected account, local target, active controller ID and session ID from trusted runtime state.

The receiving pipeline order is:
1. require a currently authenticated owner account and an active, verified, non-revoked session;
2. bind the signed owner UID, exact local target, expected controller ID and expected session ID to trusted receiver-side state;
3. require the command expiry to be no later than the active session expiry;
4. verify the 64-byte P1363 P-256 signature, command time window and SHA-256 of the exact bounded payload bytes;
5. build a capability request from receiver-owned permission/service/hardware facts and run the local default-deny policy;
6. atomically accept a strictly increasing sequence, unused 256-bit nonce and unique operation ID in the active-session replay guard;
7. pass the verified payload to the narrow operation-specific adapter.

Every failure is a stable denial, including malformed P1363 input; malformed signature encodings must not escape as an execution exception. Do not advance replay state for a command that failed account/session binding, signature, payload, time or capability policy. The replay guard is bounded at 32 active sessions and 4,096 accepted commands per session. Each replay window is pinned to its owner UID, controller ID and target device ID; it rejects sequence rollback, duplicate nonces and reused operation IDs. It does not evict active session history; when full, a new session is denied until an old one closes. Active sessions are invalidated on process/service restart.

The DER/P1363 adapter accepts only canonical short-form DER for P-256, rejects negative, zero, non-canonical, truncated or out-of-range scalars, and emits/accepts exactly 64-byte P1363 values. The Java and browser tests share the fixed test-only protocol vector in `tests/fixtures/p256-interoperability-v1.properties`. It pins the exact transcript bytes; CI has WebCrypto sign and Java verify them, then Java sign and WebCrypto verify the same transcript. The private key in that fixture is public test data and must never be reused outside automated tests.

Unknown capability and operation names are rejected. The protocol has no shell/root/arbitrary activity/permission-grant operations.


## 9. Resumable file receiver implementation

The isolated Android-independent receiver uses the `MHX1` frame in `FileTransferChunkCodec`: magic, 16-byte transfer ID, 64-bit chunk index, 64-bit byte offset, 32-bit payload length, 32-byte SHA-256 and binary payload. The frame and payload are size-bounded (64 KiB hard maximum; 32 KiB default).

`ResumableFileReceiver` writes only in a caller-supplied destination directory that must already have been resolved through the local approved storage scope. It writes a hidden per-transfer partial file and checkpoint metadata in that same directory. A cumulative ACK is generated only after `FileDescriptor.sync()` on the partial file and an atomic checkpoint update. A normal disconnect calls close/checkpoint and retains state; explicit user cancellation deletes it.

Each transfer ID is protected by an exclusive OS file lock. A second receiver/sender instance cannot open the same active transfer; the lock is released on orderly close and automatically by the operating system after process death. The small lock sentinel may remain after completion/cancel and is reused by the next attempt. Temporary checkpoint files left by a crashed writer are removed only after the new process acquires the transfer lock.

Resume requires exact transfer ID, destination name, declared size, chunk size, source fingerprint and mandatory expected SHA-256 manifest. It truncates any tail beyond the last durable ACK and requires canonical chunk index/offset/length alignment (except the shorter final chunk). Duplicate chunks are accepted only if their bytes exactly match the already written range. Non-canonical duplicate frames, out-of-order chunks and conflicting duplicates are rejected. A failed checkpoint replacement restores the in-memory durable offset; no ACK is emitted for an offset whose metadata rename did not complete.

The sender persists the highest frame boundary before returning a frame to the transport. On resume, it rewinds to the authenticated receiver's durable offset (never a controller-supplied offset), allowing safe retransmission where delivery/ACK status was uncertain. Sender manifest updates and receiver checkpoints use file sync plus same-directory atomic replacement; directory fsync is attempted where the platform permits directory channels. Some Android storage/document providers do not expose directory fsync, so this is not represented as a guarantee against every hardware/power-loss mode.

Resumable transfer v1 requires a whole-file SHA-256 manifest; it is not optional. Completion requires the exact declared file size and a matching full-file SHA-256. Before moving, the receiver persists a `finalizing` checkpoint containing the chosen collision-safe destination name and expected hash. It reserves the destination with an exclusive create, then performs a same-directory atomic move. A subsequent `completed` checkpoint records that the final path/hash is committed. If the process dies before the move, resume verifies the partial and completes the move; if it dies after the move but before the completed marker, resume verifies the committed destination and reconstructs completion.

The completed checkpoint is deliberately retained until the adapter has signed and delivered the final receipt over the active authenticated session. The adapter must call `acknowledgeReceiptDelivered()` only after receipt delivery succeeds; a recovered receiver exposes the same final file receipt until that acknowledgement removes the completion marker. Do not delete the sender outbox until it verifies this receipt. If atomic move is unsupported, the receiver fails closed, retains resumable state, and does not present the partial as complete. The sender-side `ResumableFileSender` keeps the original source file in place and writes an app-private durable outbox journal, avoiding a second copy of multi-GB files. It stores a source fingerprint and hash, the highest frame boundary emitted and the last durable receiver ACK. The source is revalidated on resume and before each read. A receiver resume offset must be aligned, at least as new as the sender's prior durable ACK, and no farther than the sender's persisted sent watermark.

After the receiver commits the file, it issues a P-256 signed `FileTransferReceipt` binding owner, sender/receiver devices, session, transfer ID, final filename, byte count, SHA-256 and completion time. The sender verifies this receipt against the registered target device public key and the expected active-session context. The sender outbox journal is removed only after this verification, matching the sender's persisted account/device/session binding, and a final source re-hash.

This isolated implementation does not yet connect to the existing WebRTC DataChannel. The adapter must source the receiver's resume offset and final receipt only from authenticated messages in the active signed session; caller-supplied offsets, unsigned ACKs or UI completion events are not trusted.


## 10. Authenticated final transfer receipt

Transfer completion is not established by a UI percentage or an unsigned DataChannel message. The receiving device creates a versioned signed receipt binding:
- owner UID and both device IDs;
- active signed session ID;
- random 128-bit transfer ID;
- final collision-safe filename;
- exact received byte count;
- full-file SHA-256;
- completion timestamp.

The receiver signs the fixed-order, domain-separated binary receipt with its P-256 device key. Sender verifies it against the registered receiver device public key and expected account, device, session, transfer ID, size and SHA-256. The sender outbox journal is removed only after the receipt becomes a verified immutable result and matches its source manifest. A receipt for another session, device, transfer, hash or expired time window is rejected.

## 11. Shared protocol-v1 conformance contract

`shared/protocol-v1-contract.properties` is the machine-readable source for limits and cross-language mappings used by the Java receiver, browser signer and TURN Worker/client adapters. A change to a capability ID, operation, signed-envelope field bound, TURN endpoint, response field, TTL, usage cutoff or size limit must update this fixture and all corresponding implementations in the same reviewed change.

The command contract pins protocol version 1, domain `MOCHI-HUB-REMOTE-COMMAND-V1`, a 64 KiB payload maximum, 120-second maximum command lifetime, 256-byte UTF-8 field maximum, 32-byte nonce, 64-byte P1363 signature and the JavaScript safe-integer maximum (`9007199254740991`). Java rejects sequence and timestamp values above that safe-integer boundary rather than accepting values that the browser cannot represent exactly. The lowercase dotted IDs and operation arrays in `shared/capabilities.json` map one-to-one to the uppercase Java/JavaScript enum names; the contract test exercises every capability/operation combination against the Java default-deny policy.

The TURN Worker contract is `POST /turn-credentials` with a zero-byte request body and Firebase bearer token. Success is no-store and includes `iceServers`, `ttlSeconds=600`, `expiresAt`, and relay usage metadata. It pins the Cloudflare provider identity, 200 GB issuance cutoff, 64 KiB maximum response, maximum ICE server/URL counts, URL length and credential-field lengths. Clients reject malformed, overlong or inconsistent responses and continue to use direct STUN when relay issuance is unavailable. The endpoint returns only temporary credentials; permanent TURN and Analytics secrets remain Worker-side.

The bodyless request is important: the Worker rejects any request body. Both native and browser adapters must therefore send POST with the Firebase bearer token and no JSON body or `Content-Type` header. This is covered by a pure-Java request test and browser fetch-contract tests.

CI runs `web/protocol-contract.test.js` and `RemoteAccessContractTest` alongside the browser command boundary tests, Java policy suite and mocked Worker tests. These checks prove that the staged protocol modules agree with the fixture; they do not imply that the production Android host/browser portal have integrated the adapters or that the Worker is deployed.
