# Remote Control Lab

A standalone Android test app for one feature only: remote screen viewing and remote touch control between two Android phones.

Both phones install the **same APK**. Either phone can share its own screen or control the other. This project is intentionally isolated under `remote-control-lab/`; it does not modify HomeHost's production Android app, browser portal, games, themes or Nerds Only modules.

## What is implemented

- One application ID and one APK for both roles.
- Existing HomeHost Firebase project/account for sign-in and device discovery.
- Each installation registers under the signed-in owner's `users/{uid}/remoteControlLab/devices/{deviceId}` path.
- The target phone starts a foreground MediaProjection service only after the owner approves Android's screen-capture dialog.
- The controller connects through Firebase offer/answer/ICE signalling and a WebRTC peer connection.
- H.264 screen video is streamed directly over the WebRTC media path; tap/swipe/back commands travel over an ordered WebRTC data channel.
- The target checks a short-lived six-digit session code before accepting a controller.
- Both roles are available on both devices. Stop sharing on one and start it on the other to reverse roles.
- Controller video occupies its own area. Its button dock is a separate layout sibling below/beside the video, not a floating overlay covering the remote screen.

## Required setup

1. Configure both phones with the same existing HomeHost Firebase project values: Web API key, project ID, Realtime Database URL and Android app ID.
2. Sign in to the same Firebase email/password account on both phones.
3. On each phone, open Android Settings → Accessibility → Remote Control Lab input access and enable it. This is required on every device that might be remotely controlled.
4. On the phone to be controlled, press **Start screen sharing** and approve Android's system screen-capture prompt. When Android offers a choice, choose **entire screen** (not a single app) to allow control across apps. Keep the ongoing notification visible. Read the six-digit code shown in the app.
5. On the other phone, select the sharing device, enter that code, and connect. Touch or drag on the live video, or use the separate dock.

The first launch may ask for notification permission. Screen sharing can still be started if notification permission is denied, but Android may hide the foreground-service notification from the notification drawer; the system's active-app/task controls remain available.

## Permission model

The manifest intentionally requests only:

- `INTERNET` and `ACCESS_NETWORK_STATE` for Firebase signalling and WebRTC.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` for the user-started, persistent screen-sharing service.
- `POST_NOTIFICATIONS` so the foreground-service notification can be visible on Android 13+.
- The system-bound Accessibility service, configured with `canPerformGestures=true`, for user-authorised touch dispatch.

It does **not** request camera, microphone, storage, contacts, SMS, notification-listener, overlay, device-admin or battery-optimisation exemption permissions.

### Android consent and lifecycle

- Android's screen-capture approval is requested on the target phone, in the foreground, each time a new share session starts. Choose the whole-display option when prompted. Do not cache/reuse the projection result.
- The share-session code remains valid until the owner stops sharing or Android stops projection. If only the controller disconnects, it can reconnect using the same code while the sharing session remains active.
- The capture service is promoted to the `mediaProjection` foreground-service type before the WebRTC screen capturer obtains the projection.
- The user can stop sharing from the app or the persistent notification.
- Closing the controller does not stop the target phone's foreground screen-sharing service.
- The system can stop projection; the service observes the stop callback, closes sessions and withdraws its sharing state.

### Accessibility boundary

The input bridge is deliberately gesture-only. It declares no window-content retrieval capability, does not inspect accessibility nodes, does not read text, does not log keystrokes and does not capture credentials. It can send taps/swipes and the Back global action only while an authenticated test session is active. The owner can disable it at any time in Android Settings.

Accessibility is a powerful system capability. This is a sideloaded development/test app, not a Play Store release. Any distribution plan requires a separate policy and safety review.

## Network limitations in this first test slice

The current peer configuration uses public STUN servers and direct WebRTC connectivity. There is no TURN relay in this testbench commit. Same-Wi-Fi and many ordinary internet paths should be testable, but symmetric NAT, strict carrier-grade NAT or restrictive firewalls can prevent a direct connection. A TURN relay is the next networking improvement if real-device tests show that direct ICE is insufficient; no claim of universal cross-network connectivity is made yet.

Firebase Realtime Database carries only device presence and WebRTC signalling metadata. Screen video and touch commands travel through the peer connection, not through Firebase.

The controller registers an on-disconnect cleanup for its Firebase session so an abruptly lost controller connection is removed and the host releases its peer.

The six-digit code is a short-lived lab-session gate, not production-grade end-to-end authentication. The existing HomeHost owner-level Firebase database rules allow the same signed-in owner account to read and write its own subtree. This testbench must remain limited to trusted devices and test accounts until the remote-session protocol receives a security review.

## Build

From the repository root:

```sh
gradle -p remote-control-lab --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

APK output:

`remote-control-lab/app/build/outputs/apk/debug/app-debug.apk`

## Acceptance checklist

- Install the exact same APK on two physical Android devices.
- Sign in to the same Firebase account from both.
- Enable the gesture-only Accessibility service on both.
- Start screen share on device A and approve MediaProjection.
- Connect from device B using the displayed one-time code.
- Verify live H.264 video, video coordinate mapping, tap, swipe and Back.
- Close the controller Activity; verify device A continues sharing and the service notification remains.
- Reopen controller and reconnect with a fresh code/session.
- Stop sharing from the target notification and verify the remote session closes.
- Reverse roles and repeat.
- Repeat on Wi-Fi/Wi-Fi and Wi-Fi/mobile data. Record any ICE failures for TURN follow-up.

CI proves compilation and unit-test success; it cannot replace these two-device acceptance tests.
