# Remote Control Lab — Vipanchi / Galaxy M06 test build

This branch contains one standalone Android APK. Install the same APK on both phones. Each phone can share its screen or control the other.

## Quick setup

1. On the Galaxy M06, install the APK and open Remote Control Lab.
2. Choose **Create temporary test account** and use an email/password created only for this test. Do not reuse a personal HomeHost password.
3. Share that temporary test login with the controller phone owner. Install the same APK there and sign in with the same test account.
4. On the Galaxy M06, open **Enable / check remote touch access** → Android Settings → Accessibility → Installed apps / Downloaded apps → Remote Control Lab → turn it on. This service can dispatch touch gestures but does not read screen text, app content or keystrokes.
5. Return to the app and press **Start full-screen sharing**. Allow notifications when requested, then approve Android's full-display screen-capture dialog. Keep the persistent sharing notification visible.
6. Read the six-digit Share code to the controller phone owner.
7. On the controller phone, select the Galaxy M06 under **Control the other phone**, enter the share code and connect.
8. The remote screen fills the controller display. Tap, swipe and long-press directly on the mirrored screen; use **Back** or **Disconnect** in the bottom strip.

The Galaxy M06 5G has a 720 × 1600 HD+ display. The app reads the target device's real display geometry and maps touches from the downscaled video back to that full display. <https://www.samsung.com/in/smartphones/galaxy-m/galaxy-m06-5g-green-64gb-sm-m066blgdins/>

## Permissions requested on the target

- Android's full-display MediaProjection consent, freshly approved by the device owner for each new sharing session.
- The gesture-only Accessibility service, enabled explicitly by the device owner.
- Notifications, to keep the active screen-sharing foreground-service notification visible.
- Internet and network-state permissions for Firebase signalling and WebRTC.

No camera, microphone, storage, contacts, SMS, notification listener, overlay or device-admin permissions are requested.

On Android 14+, the capture request explicitly asks for the **default full display** rather than an app-only window. The app starts its media-projection foreground service only after the owner approves the system capture prompt. Android's persistent notification and screen-capture indicator remain visible. See the Android MediaProjection requirements: https://developer.android.com/media/grow/media-projection and https://developer.android.com/about/versions/14/changes/fgs-types-required.

## Firebase account model

The app is preconfigured with the existing HomeHost Firebase project. Firebase client config is public project metadata; all database access still requires Firebase Authentication and the project's Security Rules. Both phones must sign in to the same temporary test account because the current test project's rules are scoped to one authenticated owner UID.

Firebase Realtime Database carries presence and WebRTC signalling metadata only. Video and remote-touch commands travel over the WebRTC peer connection.

## Network caveat

This test build uses public STUN servers for direct peer-to-peer connectivity and does not yet include a TURN relay. Try both phones on the same Wi-Fi first. Then try the Galaxy M06 on mobile data and the controller on Wi-Fi. Some carrier NAT/firewall combinations will require a TURN relay; if the ICE state remains failed or disconnected across different networks, that is the known missing relay layer, not a screen-capture permission issue.

## Build

```sh
gradle -p remote-control-lab --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

Output: `remote-control-lab/app/build/outputs/apk/debug/app-debug.apk`

Do not treat a successful CI build as physical acceptance. Confirm screen video, tap, swipe, long-press, Back, reconnect, stop-sharing notification and both-role reversal on the actual phones.
