# Remote Access Implementation Plan

This sequence is limited to the remote-access feature family. The feature set is preserved; each stage adds security and reliability rather than removing functionality.

## Stage 0 — Inventory and protocol boundary
- Preserve all tested HomeHost host/browser behaviour.
- Map every current DataChannel message and capability into protocol v1.
- Inventory all Firebase data paths before any database-rule migration.
- Keep new code isolated under remote-access.
**Acceptance:** a feature-parity matrix covers existing file, notification and call operations; no current operation is dropped.

## Stage 1 — Identity, pairing and receiver policy
- Generate per-device P-256 signing keys in Android Keystore.
- Implement one-time QR pairing with both-phone approval, signature transcript, pinned keys and revocation.
- Implement the receiving-side capability gate and replay protection.
**Acceptance:** unpaired, wrong-target, forged, expired, replayed, revoked or locally unpermissioned requests are denied. Valid paired operations remain allowed.

## Stage 2 — Worker-based TURN credential issuance
- Create a Cloudflare Realtime TURN key, preferably a new k1 key.
- Set Firebase project ID, Cloudflare account ID and exact web origin as Worker variables.
- Store TURN key ID, TURN key secret and read-only Analytics token as Worker secrets.
- Verify Firebase ID tokens server-side. Never trust a UID supplied in the JSON body.
- Gate new TURN issuance on monthly usage; migrate Android and browser to Worker credentials.
- Remove permanent TURN/Analytics secrets from Android only after both clients are migrated.
**Acceptance:** APK and web bundle contain no permanent provider secret. Unauthenticated/invalid tokens, analytics failure and budget reached cannot obtain TURN. Direct STUN/P2P remains available.

## Stage 3 — Direct P2P plus bounded relay fallback
- Gather STUN and TURN candidates in the first offer using ICE policy all.
- Handle disconnected as transient and failed as terminal for the current checklist.
- Implement one relay-only ICE restart with fresh credentials.
- Refresh credentials safely for long sessions and report the selected route accurately.
**Acceptance:** same Wi-Fi, Wi-Fi-to-cellular, CGNAT/restrictive networks and forced relay are tested with honest route reporting.

## Stage 4 — Verified resumable file streaming
- Retain current list/upload/download semantics behind a compatibility adapter.
- Add chunk frames, per-chunk digest, durable ACK, checkpoint journal, resume and final full-file SHA-256.
- Add collision-safe filenames, explicit overwrite, cancel, interrupted-process recovery and permission-revocation behaviour.
- Keep browser memory bounded; use streaming file handles for large downloads.
**Acceptance:** bidirectional transfer, pause/reconnect/resume, process restart, duplicate/corrupt chunk, changed source, low storage, destination collision and cancellation. Every completed file hash matches.

## Stage 5 — Symmetric phones and browser switching
- Allow either paired phone to initiate allowed operations.
- Keep both devices visible in one browser session; connect to A, switch to B without signing out.
- Tear down the previous target's sessions, tracks, listeners and pending transfer handles before switching.
**Acceptance:** a real third Android browser uses both phones and never sends a request to the wrong target.

## Stage 6 — Media and home monitoring
- Gate camera and microphone separately.
- Owner-visible arm flow and foreground notification.
- Preserve no-per-view-prompt while armed and active.
- Handle process death, reboot, permission revocation, thermal/battery restrictions and no-camera hardware truthfully.
**Acceptance:** arm locally, background app, view remotely, stop, revoke, kill process and reboot tests. No hidden capture.

## Stage 7 — Durable messages and notes
- Encrypted local stores and paired-device sync envelopes.
- Persistent outbox, ACK cursors, idempotent IDs, duplicate suppression, edit versions and delete tombstones.
- Explicit offline retention and attachment semantics.
**Acceptance:** offline send/reconnect, duplicate sync, concurrent edit, delete, sender restart and attachment resume.

## Stage 8 — Firebase and browser hardening
- Enumerate every current RTDB path; then migrate broad owner-path rules to validated path-specific rules without breaking current settings/features.
- Test with Firebase Emulator Suite before deployment.
- Add CSP and browser XSS checks, schema/fuzz tests, replay tests, secret scanning and metadata-only logs.
**Acceptance:** complete old/new path coverage and no broad ancestor grant that accidentally overrides child restrictions.

## Stage 9 — Network/device release acceptance
Test both phones separately and together on same Wi-Fi, Wi-Fi/cellular, hotspot/CGNAT, VPN on/off, forced TURN, Wi-Fi loss/return, browser switch, long session, large files, low storage, battery saver, background/foreground and process recreation.

Release gate: no open critical/high issue; feature parity maintained; camera and file access tested on real Android devices; browser support clearly feature-detected; all completed transfers hash-verified. Compilation alone is not acceptance.
