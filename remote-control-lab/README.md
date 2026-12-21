# Remote Control Lab — Vipanchi / Galaxy M06 test build

This branch contains one standalone Android APK. Install the same APK on both phones. Each phone can share its screen or control the other.

## Quick setup — where the screen appears

Install the same APK on both phones. The app now has two large role choices after login:

- **SHARE THIS PHONE** — choose this on the phone whose screen should be watched/controlled (the Galaxy M06).
- **VIEW & CONTROL ANOTHER PHONE** — choose this on the phone you will hold as the controller. The live screen opens full-screen in this app.

1. On the Galaxy M06, open Remote Control Lab and choose **Create temporary test account**. Use a test-only email/password; do not reuse a personal password.
2. On the controller phone, install the same APK and sign into that same test account.
3. On the Galaxy M06, choose **SHARE THIS PHONE** → **Open Accessibility settings** → enable Remote Control Lab under Installed/Downloaded services. This is required only on the phone being controlled.
4. Return to the Galaxy M06 app and press **START SCREEN SHARING**. Approve Android's full-screen capture prompt. A six-digit code appears on the Share screen. Keep the persistent sharing notification visible.
5. On the controller phone, choose **VIEW & CONTROL ANOTHER PHONE**. Wait for the Galaxy M06 to appear under **PHONES SHARING NOW**.
6. Tap **VIEW SCREEN & CONTROL · Galaxy M06**, enter the six-digit code shown on the M06, then press Connect.
7. **You see the M06 screen inside the controller phone's Remote Control Lab viewer.** The video fills the large black area. There is no separate browser/dashboard URL for this test build.
8. **You control it by touching the mirrored picture itself:** tap to tap, swipe to swipe, and press-and-hold for a long press. Use **BACK** to send Android Back to the M06, and **DISCONNECT** to end the session.

The SHARE and VIEW roles are independent; use them on different phones for this test. The phone being controlled must start sharing before it can appear in the controller's device list. The controller phone does not need to enable Accessibility.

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
