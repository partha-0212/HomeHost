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

## Cross-city TURN relay setup

This build supports a Metered Open Relay TURN fallback. It still attempts direct WebRTC first, then can relay encrypted WebRTC packets when carrier NAT or firewalls prevent a direct path.

1. Create a free account at [Metered](https://dashboard.metered.ca/).
2. In the Metered dashboard, create/open a TURN credential and copy its **TURN Credential API endpoint / credential API key**. Do not use the account Secret Key.
3. On each phone, sign into Remote Control Lab, open **Configure TURN relay**, and paste the complete HTTPS endpoint. It follows this pattern (replace the example app name and key with your own):
   `https://yourappname.metered.live/api/v1/turn/credentials?apiKey=YOUR_TURN_CREDENTIAL_API_KEY`
4. Repeat on both phones. The endpoint is stored only in that phone's private app preferences. The app fetches the temporary TURN username/password over HTTPS whenever it starts a connection.
5. The Galaxy M06 and controller can now use separate cities, carriers, Wi-Fi and mobile-data networks. For a proper cross-network test, put the M06 on mobile data and the controller on a different Wi-Fi or mobile network.

The provider documents 20 GB/month of free TURN relay traffic. If the relay endpoint is missing, invalid, out of quota, or unreachable, the app reports that and falls back to direct P2P; cross-city connection is then not guaranteed. See [Metered Open Relay setup](https://www.metered.ca/tools/openrelay/) and [TURN credential security](https://www.metered.ca/docs/turn-rest-api/).

TURN only relays the WebRTC transport. WebRTC media and DataChannel traffic remain DTLS-SRTP / DTLS encrypted between the two peers; the relay forwards encrypted packets and is not a screen-content viewer. See the [WebRTC security architecture](https://webrtc-security.github.io/).

## Build

```sh
gradle -p remote-control-lab --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

Output: `remote-control-lab/app/build/outputs/apk/debug/app-debug.apk`

Do not treat a successful CI build as physical acceptance. Confirm screen video, tap, swipe, long-press, Back, reconnect, stop-sharing notification and both-role reversal on the actual phones.
