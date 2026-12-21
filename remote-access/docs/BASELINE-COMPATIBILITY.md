# Live Remote-Access Baseline and Compatibility Contract

**Inventory date:** 2026-12-20  
**Branch under review:** `feature/remote-access-foundation-review`  
**Purpose:** freeze what already works before replacing its trust/transport internals.

This inventory is based on the current `main` source. The isolated `remote-access/` primitives in PR #26 are preparatory code and are not yet connected to these live runtime classes.

## Existing live Android path

| Concern | Current implementation | Compatibility rule |
|---|---|---|
| Firebase config/auth | `FirebaseRuntime.java`, `MainActivity.java`, Firebase Auth | Keep the existing Firebase account. Do not introduce another account provider or require a second login. |
| Stable local device ID | `FirebaseRuntime.deviceId()` stores a random per-install ID in app preferences | Preserve existing IDs during migration. Never silently regenerate an ID for an installation that already has one. |
| Host lifecycle | `HostService.java` starts/stops `WebRtcHost` and maintains the foreground notification | Do not bypass the service or create a second untracked host process. |
| Device presence | `WebRtcHost.start()` publishes `users/{uid}/devices/{deviceId}` metadata including name, platform, app version, last-seen, online/offline and call-standby state | Keep the existing device-list fields readable by the browser while adding versioned identity metadata. |
| WebRTC signalling | `WebRtcHost` accepts child sessions under `users/{uid}/devices/{deviceId}/sessions/{sessionId}`; offer, answer, ICE candidates, status and errors are stored as signalling metadata | Do not move SDP/ICE into a new signalling vendor or send media/file bytes through Firebase. |
| DataChannel | Browser creates `homehost-file-v1`; ordered DataChannel carries JSON controls and binary file chunks | Keep the label during the compatibility migration. Add a versioned protocol handshake before changing message formats. |
| Storage scope | `FileTreeAccess.java` resolves the user-approved shared internal-storage root and excludes protected `Android/data` and `Android/obb` | Preserve supported shared-storage access. Never claim access to another app's private sandbox. |
| Notifications | `NotificationHistoryService.java` and `NotificationHistoryStore.java`; browser requests `notificationHistory` | Keep Notification Access optional and report unavailable truthfully. |
| Calls/media | A session with `kind = call` follows a separate offer path; local call standby, camera/microphone permissions and existing foreground service state are checked | Preserve the distinct call flow; do not turn on camera/microphone merely because a file-control session connected. |
| TURN | `CloudflareTurnManager.java` currently holds the legacy Cloudflare TURN key/Analytics credentials on the Android side and publishes ICE/usage status | Keep existing connection working during cutover; remove client-held permanent provider secrets only after Worker migration is tested on both clients. |

## Existing browser path

| Concern | Current implementation | Compatibility rule |
|---|---|---|
| Sign-in | `web/app.js` uses Firebase Auth with browser-session persistence | One browser login remains sufficient for both Android devices. |
| Device list | Browser observes `users/{uid}/devices` and renders available devices | Both devices remain visible in one session. |
| Target session | `connectDevice(deviceId, name)` first tears down the old remote session, then opens a new session under the selected device | Preserve complete teardown when switching; no old DataChannel, media track or listener may remain bound to the previous target. |
| File browser | `list`, `download`, `uploadStart`, `uploadEnd`, `cancelTransfer` and binary chunks | Preserve list/upload/download/cancel behaviour while the new transfer protocol is introduced. |
| Flow control | Current download ACKs are cumulative byte offsets; upload ACKs are handled separately | Translate old ACK semantics in a compatibility adapter until durable chunk ACK/resume is accepted. |
| Notifications | `notificationHistory` and `notificationHistoryResult` | Preserve existing notification-history UX and optional permission semantics. |
| Call flow | Browser maintains a separate call peer/session and listens to the tablet's call standby state | Preserve independent call teardown and avoid cross-binding call/file peer connections. |
| ICE status | Browser reads `iceServers` and `turnStatus`; selected route is reported from WebRTC stats | Status must describe the actual selected candidate pair, never infer direct-vs-relay from configuration alone. |

## Current DataChannel message inventory

The live Android host currently handles these request/control types:

- `list`
- `download`
- `uploadStart`
- `uploadEnd`
- `cancelTransfer`
- `notificationHistory`
- `downloadAck` (cumulative byte acknowledgement)

The host emits the corresponding result/control types including:

- `listResult`
- `fileStart`, `fileEnd`
- `uploadReady`, `uploadAck`, `uploadComplete`
- `notificationHistoryResult`
- `error`

The call path is initiated through a separate Firebase session with `kind = call`, not as an ordinary file command. The media track lifecycle remains separate.

This list is a compatibility floor, not a ceiling. New versioned capabilities can be added only after their receiver-side policy and tests exist.

## Existing Firebase path and security boundary

The existing live app uses the owner-scoped path:

`users/{uid}/devices/{deviceId}`

The host publishes device presence/status and ICE/relay metadata there. Session signalling is nested at:

`users/{uid}/devices/{deviceId}/sessions/{sessionId}`

with child records such as `offer`, `answer`, `hostCandidates`, `browserCandidates`, `status`, `error` and session `kind`.

The current `database.rules.json` grants read/write to the authenticated owner at `users/{uid}`. This is broad owner access. Do not claim that child records are individually protected today. Because Realtime Database rules cascade, adding restrictive child rules under this parent will not revoke the existing parent grant. Rule migration is a separate audited stage after all current paths have been enumerated and Firebase Emulator tests exist.

## Confirmed gaps

1. A stable installation ID exists, but the live runtime does not yet create or validate a per-device signing identity.
2. The live runtime currently trusts owner-authenticated Firebase signalling metadata to create sessions; it does not yet require a mutual cryptographic pairing proof or pinned peer key.
3. Live DataChannel commands are legacy JSON controls and are not yet passed through the isolated signed-command authorizer.
4. The browser already switches targets by disconnecting the old session first, but there is no end-to-end test proving two devices cannot cross-bind during rapid switching.
5. TURN credentials are currently generated by the legacy client-held-secret path; the Cloudflare Worker scaffold is not deployed or wired.
6. The current file protocol has byte ACKs and cancellation but lacks the new sender/receiver durable resume journal and signed final receipt.
7. Durable cross-device chat/notes are not part of the live control path.
8. Call support exists; persistent owner-armed home-monitoring lifecycle and full revocation/reboot handling still require a dedicated stage.
9. J.A.R.V.I.S./Mochi theme screens must be bound to these actual status APIs later; decorative/mock metrics are not accepted as shipped device status.

## Freeze rule

Until the relevant stage passes its acceptance gate, keep current working behaviours and routes. Any replacement must have a compatibility test demonstrating that the old operation still works through the new security layer. Do not delete legacy code merely because a replacement class exists in the isolated foundation.
