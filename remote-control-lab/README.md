# Remote Control Lab — Vipanchi / Galaxy M06 test build

This branch contains one standalone Android APK. Install the same APK on both phones. Each phone can share its screen or control the other.

## Simple device-to-device access

Install the same APK on both phones. Sign in to the same HomeHost Firebase account on both; Firebase Authentication keeps each sign-in on that phone, and each installation has its own stable lab device ID. There is no pairing code or manual device pairing.

The two roles are independent and can be used on either phone:
- **Host:** turn on **Host Mode** in the app. This advertises the phone as available to the same-account controller, but it does not start screen capture.
- **Controller:** open **CONTROLLER MODE · YOUR DEVICES**. The app displays registered devices as **OFFLINE**, **ONLINE · HOST MODE OFF**, or **AVAILABLE · HOST MODE ON**. The **CONTROL** action is enabled only for an available host.

1. On each phone, open Remote Control Lab and sign in once using the same test account. Keep the app installed and signed in.
2. On the phone that may be controlled, switch **Host Mode** on. It only advertises availability; the screen is not captured yet. Enable **Remote Control Lab** once under Android **Settings → Accessibility → Installed/Downloaded apps** so approved remote taps, swipes, long-presses and Back can be dispatched. The service does not read screen contents or keystrokes.
3. On the controller phone, open **CONTROLLER MODE · YOUR DEVICES**. Wait until the target is shown as **AVAILABLE · HOST MODE ON**. Offline devices and devices with Host Mode off remain visible but cannot be controlled.
4. Tap **CONTROL** beside the available device. The controller opens a full-screen waiting view and sends an access request to the target phone.
5. The target phone shows an in-app **Allow remote access?** prompt (or a notification to open the app if it is backgrounded and the app process is still alive). The owner chooses **Allow** or **Decline**.
6. Whenever a new capture session is needed (including after reconnecting), Android shows its own full-screen capture consent prompt. The device owner must approve this system prompt. The app then starts screen capture and the controller view connects automatically.
7. The live screen appears inside the controller phone's Remote Control Lab viewer. Tap the picture to tap the other phone; swipe and press-and-hold to send gestures. Use **BACK** to send Android Back, or **DISCONNECT** to end the session. Turn Host Mode off to stop accepting new requests and stop any active host capture.

Each remote-control session requires the target owner to approve it. When the last controller disconnects (or the active peer fails), Remote Control Lab stops the screen-capture foreground service and releases its projection and encoder resources. A later reconnect therefore requires a fresh Android full-display screen-capture approval as well as the in-app Allow/Decline decision. The target can stop an active capture earlier using **Stop sharing** in Android's persistent Remote Control Lab notification.

### Data-only WebRTC connection test (RC-LAB-02)

The device list also has two separate diagnostic actions for the available host:

- **TEST DIRECT P2P · DATA ONLY** uses STUN servers only. TURN is deliberately excluded, so a successful connection demonstrates that the pair can establish a direct ICE path on that network.
- **TEST TURN RELAY · DATA ONLY** forces relay-only ICE. Configure the same Metered TURN credential endpoint in Remote Control Lab on **both phones** before starting this test. The controller button is disabled until TURN is configured locally; the host must also have working TURN credentials.

These probes still require the host owner to approve each request. The prompt explains that it is a data-only connection test. It does not need Accessibility permission, MediaProjection consent, screen capture, video encoding or remote input. After approval, both phones open a temporary test screen and exchange small ping/pong messages over an ordered WebRTC data channel. The controller displays round-trip time samples approximately every two seconds.

Run both network policies in both directions:

1. Enable Host Mode on both phones so each is available when acting as the target.
2. On phone A, choose **TEST DIRECT P2P · DATA ONLY** for phone B and approve the data-only request on B. Wait for **DATA LINK OPEN** and RTT samples, then disconnect on both sides.
3. Reverse the direction and repeat.
4. Configure the TURN credential endpoint on both devices. Repeat using **TEST TURN RELAY · DATA ONLY**, again in both directions.
5. Save the observed results and note which network each phone was using. A relay-only attempt should fail rather than silently use a direct path when valid TURN connectivity is unavailable.

A data-channel RTT is only a transport diagnostic. It does **not** measure screen input-to-visible-response latency, video FPS, encoder performance or full-screen remote-control reliability. The data-only result is a prerequisite for the later video work, not proof that the complete remote-control experience is accepted.

Requests expire after three minutes if not approved. Once approved, host-slot acquisition and ICE/data-channel setup are bounded to 35 seconds; a persistently disconnected ICE path is failed after a 10-second recovery window. A host allows only one data-only probe lease at a time. Disconnect, terminal failure or timeout releases the peer resources and host lease so a fresh probe can be started.

### Availability note

The request prompt is delivered through the target app's live Firebase Realtime Database listener and is active only while Host Mode is enabled. The target app must be signed in and running (foreground or background with its process alive). If Android force-stops or kills the app process, this test build cannot wake it by itself; its Firebase on-disconnect handler marks the device offline and host unavailable, and the owner must reopen the app. If Host Mode was left enabled, the saved preference is republished after Firebase reconnects; otherwise the owner must enable Host Mode again. Reliable wake-up after process death requires a push-notification sender/backend (for example Firebase Cloud Messaging plus a trusted server function), which is not part of this test build. Android's notification permission should be allowed so background requests can be surfaced.

The Galaxy M06 5G has a 720 × 1600 HD+ display. The app reads the target device's real display geometry and maps touches from the downscaled video back to that full display. <https://www.samsung.com/in/smartphones/galaxy-m/galaxy-m06-5g-green-64gb-sm-m066blgdins/>

## Encoder capability report (RC-LAB-00)

Before account sign-in, tap **Export encoder capability report** on the opening screen. The app reads the local Android MediaCodec inventory and the WebRTC encoder factories, then opens Android's share sheet with a plain-text report. This check does not start screen capture, contact Firebase, or require an account.

Run it separately on both phones and retain both reports. Compare the codec names/profiles supported by the two devices, plus the advertised portrait/landscape resolution and frame-rate checks. These are device declarations only; they do not prove that a codec can sustain the rate during a live remote-control session.

The currently pinned stock WebRTC hardware encoder rate-allocation path clamps its requested frame rate to 30 FPS. The current app's `startCapture(..., 18)` argument is ignored by `ScreenCapturerAndroid` and is not an 18-FPS guarantee. See [the pinned encoder feasibility note](docs/ENCODER-FEASIBILITY.md) before interpreting the report.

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

This build supports a Metered Open Relay TURN fallback for approved sessions. It still attempts direct WebRTC first, then can relay encrypted WebRTC packets when carrier NAT or firewalls prevent a direct path.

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


## Repository consolidation boundary

This Android project is stored under remote-control-lab/ as an isolated test application. It is not merged into the production HomeHost APK or its Firebase device records. It exists to test a narrow interaction loop: authenticated discovery, target-owner approval, Android screen-capture consent, full-screen viewing and explicit gesture dispatch.

The target must keep the application process alive for the current request listener. This prototype does not include a push service capable of waking a force-stopped process. No silent capture, hidden screen reader, keystroke collection, camera/microphone recording or storage scraping is part of this test app.

Physical acceptance is still required on both intended Android devices. Do not treat the project build/CI as proof that real carrier NAT, TURN fallback, screen-capture lifecycle or input mapping works on hardware.
