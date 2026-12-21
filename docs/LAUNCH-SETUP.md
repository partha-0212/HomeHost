# Mochi Hub — first-run and launch setup

**Purpose:** the shortest supported path from a fresh install to an authenticated Android host and the existing third-phone browser client. This guide describes the current implementation; it does not treat planned features as shipped.

## What is already in the app

The Android app includes the six-game arcade, the protected Nerds Only area, J.A.R.V.I.S. and Cute Mode dashboards, a shared device-status feed, read-only access to explicitly selected text-note folders, and an Android host that can register a device under the signed-in Firebase account.

The existing browser client can sign in to the same Firebase account, list registered devices, connect to one device at a time, browse/upload/download shared files, read supported selected-folder notes, retrieve notification history and place a browser-to-device call when the host has explicitly enabled call standby.

This is not yet the complete product charter. Mutual device approval/revocation, durable chat, automatic resume of interrupted transfers, continuous home monitoring, screen sharing, remote input and the final mobile-first J.A.R.V.I.S. browser redesign are not implemented. Do not rely on those capabilities yet.

## 1. One-time Firebase project setup

Use the Firebase project already associated with this repository, or configure another project consistently on every client.

1. In Firebase Console, enable **Authentication → Email/Password**.
2. Create a **Realtime Database**. Keep it in locked mode.
3. Publish the rules from `database.rules.json`. They scope read/write access to the authenticated user's own `users/{uid}` record; do not change them to public access.
4. Register an Android app with package name `com.homehost.redmipad`. Copy the **Android App ID** from Project settings. Do not use the Web app ID in that field.
5. Register a Firebase Web app if one does not already exist. The public client values belong in `web/firebase-config.js`. That file is already populated for the repository's current Firebase project; it is public browser configuration, not an account password or service credential.

The Android client asks for four values: Firebase Web API key, project ID, Realtime Database URL and the Android App ID. These are client configuration values, not your Firebase password. They are saved locally on each Android installation. Do not put account passwords, Cloudflare secrets or service-account keys in Git.

## 2. First Android device

1. Install the latest successful `HomeHost-debug-APK` artifact from the Android CI run on `main`.
2. Open the arcade and go to **Settings → Nerds Only**. Pass the local access gate, choose either J.A.R.V.I.S. or Cute Mode, then open its **Systems / System diagnostics** page.
3. Tap **Set up this device**.
4. Enter the four Firebase client values above and save the configuration.
5. Create your HomeHost email/password account once, or sign in to an account you already created. The password must be at least eight characters. Use this same account on your second Android device and in the browser.
6. After successful sign-in, HomeHost checks whether Android's shared-storage permission is already enabled. If not, it explains why the permission is needed and opens Android's **Manage all files** settings when you choose Continue. Grant the permission, then return to HomeHost. The pending setup resumes and requests host startup automatically.
7. On Android 13 and later, approve the notification permission so Android can show the host's required ongoing foreground-service notification. Keep that notification visible while hosting.

The shared-storage permission is broad: it allows access to ordinary shared files, not other apps' private databases or protected `Android/data` and `Android/obb` folders. Android owns this permission and you must grant it yourself.

On Xiaomi devices, allow HomeHost Auto-start where available and set its battery use to **No restrictions**. Overnight screen-off availability must still be field-tested; it is not guaranteed by the setting alone.

## 3. Second Android device

Repeat the same setup on the second phone: enter the same Firebase project configuration and sign in with the same HomeHost account. Each installation automatically creates its own device ID and registers separately.

Important security boundary: the current product uses same-account device registration. The planned bilateral approval/revocation flow is not yet implemented. Anyone who can sign in to the same Firebase account can currently see that account's registered device records; use a strong unique password and do not share the account.

## 4. Optional capabilities

- **Notification history:** enable HomeHost under Android's Notification Access settings. Only notifications received after access is granted can be recorded. This is not a full messaging API or an import of private chat databases.
- **Calls:** while the host app is visible, choose **Enable remote camera and calls** and approve camera/microphone access. This is a deliberate, time-limited standby window (up to eight hours). Camera and microphone are opened for an actual call, not continuously merely because the host is running.
- **TURN relay:** direct WebRTC uses STUN by default. Cloudflare TURN is optional and is only needed when network restrictions prevent a direct connection. If configured, keep the permanent TURN key and analytics token on the Android host; they are stored encrypted locally. Do not put these secrets in GitHub.
- **Notes:** in the protected Notes workspace, grant read access to supported folders through Android's document picker. The current Notes integration is read-only and does not bypass app sandboxing.

## 5. Third-phone browser

1. Deploy the repository's `web/` folder through the configured GitHub Pages workflow and open the published Pages URL on the third phone.
2. Sign in with the same HomeHost account.
3. Select a registered device. The existing browser connection supports one selected target at a time; return to the device list to switch.
4. Test a small file upload/download first. Use notification history and calls only after their respective host permissions/standby are enabled.

The browser config in `web/firebase-config.js` must match the Firebase project used by both Android devices. Firebase Database rules and Email/Password sign-in must be configured in Firebase Console before the first login.



## APK signing and safe upgrades

The current GitHub Actions workflow creates a debug APK with the runner's default Android debug key. Different CI runs have produced different signing certificates. I compared the APK installed for the working theme-audio build with the new `main` artifact: **their signing certificates do not match**, so Android will reject the new APK as an in-place update.

- The current CI APK can be installed fresh on a device that does not already have this package.
- **Do not uninstall an existing HomeHost installation just to apply this build** unless you are prepared to lose app-local game saves, preferences, selected-folder grants and locally encrypted TURN settings.
- Seamless upgrades require one stable release keystore and its passwords to be configured as protected GitHub Actions secrets. The same key must sign every subsequent release. Never commit the keystore or passwords to the public repository.
- Until that signing setup exists, treat the CI APK as a fresh-install/test build, not an update package.

## What must still be finished before calling this a complete release

The setup route removes the hidden first-run configuration problem; it does not complete every product requirement. The remaining implementation and acceptance work includes bilateral device trust and revocation, durable message storage/sync, robust resumable transfers, monitoring within Android's foreground-service limits, the final browser portal design and complete capability coverage, plus regression/security/accessibility/performance tests on the actual devices and networks. A green CI run proves that source validation, tests and APK packaging pass; it does not prove real-world availability, multi-network connectivity or overnight reliability.
