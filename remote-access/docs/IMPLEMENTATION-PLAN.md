# Remote Access — Staged Delivery Plan

**Delivery mode:** one vertical slice at a time; one stage gets implemented, tested and accepted before the next begins.  
**Scope:** preserve the full two-phone, third-phone browser, storage, communications, media and monitoring feature set.  
**Current state:** Stage 0 inventory completed. Stages 1–8 are not yet runtime-complete. The isolated code in this folder is reusable foundation, not proof of an integrated feature.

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

## Stage 1 — Real device identity, mutual pairing and revocation

**Goal:** turn the two phones into distinct cryptographically trusted devices.

**Build**
- Preserve existing installation IDs; add stable device labels and a versioned non-exportable P-256 Android Keystore identity.
- Add QR create/scan UI under the protected Settings → Nerds Only device area.
- Implement the bounded three-minute invitation, account/device/key fingerprint binding, explicit approval on both phones, signed proof exchange and recoverable final commit.
- Persist each peer only through the encrypted local trust store; add paired-device list, rename and revoke actions.
- Define pending/pending-committed/paired/revoked states in Firebase as transport metadata only. Local cryptographic trust remains authoritative.
- Handle reinstall/key invalidation and stale invitations without silently trusting a regenerated key.

**Primary runtime touchpoints**
- `FirebaseRuntime.java`, new pairing coordinator/activity or Settings route, new Firebase pairing adapter, `WebRtcHost.java` session admission.
- Reuse `RemoteDeviceKeyStore`, `PairingQrPayload`, `MutualPairingHandshake` and `PairingTrustStore` after their isolated tests pass.

**Tests**
- Unit tests for expiry, cross-account invitation, mismatched key, wrong device, either-side rejection, replay, duplicate final receipt, interrupted final commit, key invalidation and revocation.
- Firebase Emulator tests for pairing metadata/pending-state transitions.
- Physical QR pairing between the Samsung Galaxy M06 5G and Redmi Pad.

**Acceptance gate**
- A cannot connect to B until both owners approve and both trust stores contain the same pairing transcript.
- QR scan alone, a Firebase `paired=true`, browser login or copied device ID cannot create trust.
- Revoked/unpaired devices are refused by the receiving phone.
- Existing Firebase sign-in, presence and current browser UI continue to work.

## Stage 2 — Signed sessions and receiver-side command authorization

**Goal:** make every remote operation prove who is requesting it, for which device and session, and under which local capability grant.

**Build**
- Add a fresh signed session challenge binding account UID, target device, controller public key, session ID, nonces, expiry and granted capabilities.
- Register the third-phone browser as an ephemeral session-scoped controller key; do not persist its private key in localStorage/IndexedDB.
- Integrate the receiving-side authorizer and monotonic replay guard into `WebRtcHost.PeerSession`.
- Route every existing command through a compatibility adapter: list, download, upload start/end/cancel, notification history and ACKs.
- Make local permission, storage scope, call standby, foreground-service state and hardware state come from Android APIs/preferences—not controller claims.
- Deny unknown command types and unsupported capabilities by default; preserve existing operations only when the receiver authorizes them.

**Tests**
- Wrong account/target/controller/session, unpaired key, stale expiry, replayed sequence/nonce, forged signature and missing local permission are denied.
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

## Stage 6 — Calls, camera, microphone and home monitoring

**Goal:** keep call behaviour and add reliable owner-armed monitoring within Android's lifecycle rules.

**Build**
- Separate call standby from home-monitoring arm state.
- Distinct camera and microphone grants, local owner confirmation and persistent foreground service notification.
- Integrate service state/permissions/hardware checks into Stage 2 receiver policy.
- Add session revoke/stop, process death, reboot and permission-loss paths. A restarted/rebooted device must not silently resume capture.
- Keep camera/mic streams on WebRTC media tracks; Firebase carries only signalling metadata.

**Tests**
- Arm locally, background, view remotely, stop, revoke, process kill, reboot, camera busy/unavailable, mic permission removal, notification denial and battery saver.
- Verify OS privacy indicators and foreground notification remain truthful.

**Acceptance gate**
- Camera/microphone never start without local arm + permission + active required service.
- Once properly armed and active, repeat remote views do not require a fresh prompt for each view.
- Stop/revoke/process death tears down tracks and prevents hidden restart.
- Existing calls remain functional.

## Stage 7 — Live third-phone control portal and truthful themes

**Goal:** make the existing browser portal the complete controller for both Android phones.

**Build**
- One browser login; both devices visible with distinct identity, online/presence, active session, actual ICE route, call standby, storage, notification and permission status.
- Fast switching between phones with teardown and target-binding guard.
- Wire J.A.R.V.I.S. and Mochi themes to the same real status models. No sample/mock readings in production cards.
- Clear unavailable/permission-denied/stale states; no invented percentages or dummy cards.
- Responsive mobile browser layout, keyboard/accessibility and secure-session state.

**Tests**
- Two phones connected in alternating order, fast repeated switching, one offline, permission revoked, one transfer pending, call active, stale presence, browser refresh and sign-out.

**Acceptance gate**
- Every displayed value has a real source, timestamp and unavailable state.
- No action can leak from the previously selected phone to the newly selected phone.
- Browser sign-out clears controller keys and all live sessions/tracks.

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

1. Stage 0 is complete as a source inventory. Stage 1 is the next and only implementation stage until its gate passes.
2. Each stage gets its own PR/small reviewable commit group and a dated progress entry.
3. Do not merge a later stage's UI or mock metrics as proof that the underlying device capability works.
4. Do not remove legacy code until a parity test proves the replacement path works.
5. CI success is necessary, not physical-device acceptance.
6. The feature list is preserved. The stages change delivery order, not the promised capabilities.
