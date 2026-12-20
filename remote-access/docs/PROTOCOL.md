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

Use RFC 8785 JSON Canonicalization Scheme or one fixed, documented canonical serializer. Do not sign arbitrary JSON after unspecified parse/re-serialization. The target rejects unknown versions/types, oversized messages, wrong UID/target/session, invalid signature, expired/revoked session, stale timestamp, duplicate ID, sequence rollback and ungranted capability.

## 2. Session handshake

1. session.request: controller public key, target device, requested capabilities, fresh client nonce and expiry.
2. session.challenge: target nonce, target device key version and signed transcript digest.
3. session.proof: controller signature over the full transcript.
4. session.accepted: target signature, granted capabilities, expiry and capability availability.
5. capabilities.update: signed changes when permission, service or hardware availability changes.
6. session.close: signed close reason; peers stop media and close channels.

Pairing and high-impact capability changes use their own message types, never a generic command escape hatch.

## 3. Commands

Each command includes capability, operation name, operation ID, bounded arguments and deadline. Responses include the same operation ID, status and stable safe error code.

Allowed operations include file list/download/upload/mkdir/rename/delete; camera and microphone open/close; notification-history read; device status; message/note sync; and call start/end. Each operation is independently gated.

There is no shell.exec, root.exec, arbitrary activity launch, arbitrary file path, app install, permission grant or stealth-capture operation.

## 4. File transfer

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

## 5. Flow control and limits

Use ordered/reliable DataChannel. Pause when bufferedAmount crosses the high-water mark; resume on bufferedamountlow. Keep one large transfer per peer initially, a bounded receiver queue, an initial 1 MiB ACK window, and finite offer/ACK/idle/hash/completion deadlines. Real device tests determine later tuning.

Network interruption means paused/retryable, not complete. Corrupt chunk, policy denial or hash mismatch means failed. No success state before receiver durable final receipt.

## 6. Versioning

Version 1 maps the current list/upload/download semantics through an adapter. During migration, old and new handlers can coexist only after explicit protocol negotiation. Unknown operation names are rejected; breaking protocol changes increment the version.
