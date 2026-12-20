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

Only secp256r1/P-256 keys are accepted. Curve parameters are checked rather than trusting a caller-supplied algorithm label. Wire signatures are 64-byte P1363 `r || s`. Java DER signatures must be converted at the Android boundary; browser WebCrypto already produces P1363. Device pairing transcripts are encoded as a domain-separated, fixed-order, length-prefixed binary record that includes both device IDs, both key fingerprints, the one-time nonce and invitation times. Do not sign a parsed and re-serialized object with unspecified property order.

For JSON control envelopes use RFC 8785 JSON Canonicalization Scheme or one fixed, documented canonical serializer. Do not sign arbitrary JSON after unspecified parse/re-serialization. The target rejects unknown versions/types, oversized messages, wrong UID/target/session, invalid signature, expired/revoked session, stale timestamp, duplicate ID, sequence rollback and ungranted capability.

## 2. Mutual pairing handshake

The QR invitation is a one-time, three-minute bearer invitation, not an authorisation token. It transports the initiator account UID, device ID, X.509 EC public key, SHA-256 key fingerprint, 256-bit nonce and expiry in a size-bounded versioned binary payload.

1. Responder scans and validates the payload and displays the initiator identity/key fingerprint.
2. Responder owner explicitly approves locally.
3. Both sides construct the exact same fixed-field pairing transcript, binding UID, initiator/responder device IDs, both key fingerprints, nonce, issued time and expiry.
4. Responder signs the transcript and sends its public key/signature through the authenticated pairing channel.
5. Initiator verifies the signature against the QR-pinned key, presents the responder identity and requires local approval.
6. Initiator signs the same transcript; responder verifies and returns a final signed acknowledgement.
7. The two devices persist the versioned trust record only after the proof exchange; pending records remain unusable. The nonce is consumed and revocation deletes trust and closes sessions.

The isolated `MutualPairingHandshake` implements responder/initiator approvals, proof/commit phases and a final two-sided receipt; neither side becomes paired before receiving the other side's final state receipt. It rejects out-of-order proof messages. The Firebase transport/persistence adapter must store pending stage and cached proof IDs so a connection drop during final acknowledgement can safely resume; it must not silently mark one side fully paired.

## 3. Session handshake

1. session.request: controller public key, target device, requested capabilities, fresh client nonce and expiry.
2. session.challenge: target nonce, target device key version and signed transcript digest.
3. session.proof: controller signature over the full transcript.
4. session.accepted: target signature, granted capabilities, expiry and capability availability.
5. capabilities.update: signed changes when permission, service or hardware availability changes.
6. session.close: signed close reason; peers stop media and close channels.

Pairing and high-impact capability changes use their own message types, never a generic command escape hatch.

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
1. bind account, target, controller and session;
2. verify P-256 signature;
3. verify expiry/skew and payload SHA-256;
4. build a capability request and run the local default-deny policy;
5. atomically accept a strictly increasing sequence and unused nonce in the active-session replay guard;
6. pass the verified payload to the narrow operation-specific adapter.

Do not advance replay state for a command that failed signature, payload or capability policy. The replay guard is bounded at 32 active sessions and 4,096 accepted commands per session. It does not evict active session history; when full, a new session is denied until an old one closes. Active sessions are invalidated on process/service restart.

Unknown capability and operation names are rejected. The protocol has no shell/root/arbitrary activity/permission-grant operations.


## 9. Resumable file receiver implementation

The isolated Android-independent receiver uses the `MHX1` frame in `FileTransferChunkCodec`: magic, 16-byte transfer ID, 64-bit chunk index, 64-bit byte offset, 32-bit payload length, 32-byte SHA-256 and binary payload. The frame and payload are size-bounded (64 KiB hard maximum; 32 KiB default).

`ResumableFileReceiver` writes only in a caller-supplied destination directory that must already have been resolved through the local approved storage scope. It writes a hidden per-transfer partial file and checkpoint metadata in that same directory. A cumulative ACK is generated only after `FileDescriptor.sync()` on the partial file and an atomic checkpoint update. A normal disconnect calls close/checkpoint and retains state; explicit user cancellation deletes it.

Resume requires exact transfer ID, destination name, declared size, chunk size, source fingerprint and mandatory expected SHA-256 manifest. It truncates any tail beyond the last durable ACK and requires complete aligned chunks (except a completed final chunk). Duplicate chunks are accepted only if their bytes exactly match the already written range. Out-of-order chunks and conflicting duplicates are rejected.

Resumable transfer v1 requires a whole-file SHA-256 manifest; it is not optional. Completion requires the exact declared file size and a matching full-file SHA-256. The receiver then performs a same-directory atomic move into the first free collision-safe filename; if atomic move is not supported, it fails without presenting the partial as complete. The sender should retain its outbox until it receives the final receipt. The sender-side `ResumableFileSender` keeps the original source file in place and writes an app-private durable outbox journal, avoiding a second copy of multi-GB files. It stores a source fingerprint and hash, the highest frame boundary emitted and the last durable receiver ACK. The source is revalidated on resume and before each read. A receiver resume offset must be aligned, at least as new as the sender's prior durable ACK, and no farther than the sender's persisted sent watermark.

After the receiver commits the file, it issues a P-256 signed `FileTransferReceipt` binding owner, sender/receiver devices, session, transfer ID, final filename, byte count, SHA-256 and completion time. The sender verifies this receipt against the pinned target public key and the expected active-session context. The sender outbox journal is removed only after this verification, matching the sender's persisted account/device/session binding, and a final source re-hash.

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

The receiver signs the fixed-order, domain-separated binary receipt with its P-256 device key. Sender verifies it against the pinned receiver public key and expected account, device, session, transfer ID, size and SHA-256. The sender outbox journal is removed only after the receipt becomes a verified immutable result and matches its source manifest. A receipt for another session, device, transfer, hash or expired time window is rejected.
