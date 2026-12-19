# HomeHost Release 2.1.2 — beginner setup guide

This guide is written for doing the setup from an Android tablet. You do not need Android Studio or a PC. GitHub Actions performs the Android compilation online. **Do not install anything until the GitHub build finishes successfully.** This ZIP is source code, not a prebuilt APK.

HomeHost is for one owner and devices you personally control. The browser phone uses a temporary signed-in session. Keep all passwords and Cloudflare secrets private.

## Before starting

You need:

- A Google account.
- A GitHub account.
- Your Redmi Pad (22081283G, Android 14) and Airtel AirFiber.
- A second phone for testing; current Chrome for Android is recommended.
- A file manager that can extract ZIP archives and a text editor.

Do not send anyone your Firebase password, HomeHost password, Cloudflare TURN secret, Cloudflare API token, or screenshots showing those secrets. Do not put secrets in the GitHub repository.

---

## Part 1 — prepare the project files

1. Download `HomeHost-Release2.1.2.zip` and save it in Downloads.
2. Open the tablet's file manager, find the ZIP, and choose **Extract**.
3. Extract the updated `HomeHost-Release2.1.2.zip` into a new folder named `HomeHost-Release2.1.2`. Open that folder; it should directly contain `android`, `web`, `homehost-build.yml`, and `homehost-pages.yml`. Do not use the older Release 2 ZIP, whose archive nesting did not match the original build workflow.
4. Keep this extracted folder. You will need its `homehost-build.yml` and `homehost-pages.yml` files later. When upgrading the already-configured 2.1.1 repository, keep the existing `HomeHost-Release2.1.1.zip` in the repository until Pages is deployed; the updated Pages workflow reads your already-edited Web config from that archive.

## Part 2 — create a free Firebase project

1. Open https://console.firebase.google.com/ and create a project, for example `homehost-personal`. Turn Google Analytics off; HomeHost does not use it.
2. Open **Build → Authentication → Get started → Sign-in method**. Enable **Email/Password** and save.
3. Open **Build → Realtime Database → Create database**. Choose a nearby region and start in **locked mode**. Copy the database URL exactly as shown; do not construct it yourself.
4. Open **Project settings → General**.
5. Under **Your apps**, add an Android app. The Android package name must be exactly:

   `com.homehost.redmipad`

   Register the app. Copy its **Android App ID**. You do not need to download `google-services.json` for this project.
6. Still under **Your apps**, add a Web app called `HomeHost Web`. Copy its Firebase configuration values: `apiKey`, `authDomain`, `projectId`, `databaseURL`, and `appId`. The Web app ID is used by the browser dashboard; the Android App ID from the previous step is entered in the tablet app.
7. In Realtime Database, open the **Rules** tab and replace the rules with the following JSON, then tap **Publish**:

```json
{
  "rules": {
    ".read": false,
    ".write": false,
    "users": {
      "$uid": {
        ".read": "auth != null && auth.uid === $uid",
        ".write": "auth != null && auth.uid === $uid"
      }
    }
  }
}
```

Do not switch the rules to public read/write. The supplied rules allow a signed-in account to access only its own user record.

8. Keep the project on the free **Spark** plan. Do not upgrade to a paid plan or enable Cloud Functions. HomeHost does not need them.

## Part 3 — prepare the browser configuration

1. For a brand-new repository, open `homehost-firebase-config.js` in a text editor. For an upgrade from the earlier configured repository, preserve the original 2.1.1 archive so the Pages workflow can reuse the Web config already saved there.
2. Replace the five `REPLACE_...` values with the matching Web app configuration copied in Part 2. Keep the quote marks and commas. Example structure:

```js
window.HOMEHOST_FIREBASE_CONFIG = {
  apiKey: "your-web-api-key",
  authDomain: "your-project.firebaseapp.com",
  databaseURL: "https://your-database-url-from-firebase",
  projectId: "your-project-id",
  appId: "your-web-app-id"
};
```

3. Save the file. This is public browser configuration, not a password. Do not place any Cloudflare key or password in this file.

## Part 4 — create a GitHub repository and enable the build

The easiest free way to host the dashboard is GitHub Pages from a **public repository**. The source code is therefore visible to everyone, but it contains no user files, notification history, passwords, or Cloudflare secrets. If you do not want the source code public, stop here and ask before choosing a different hosting route.

1. Open https://github.com/ and create a new repository named `HomeHost`. Choose **Public** and initialise it with a README.
2. Open the new repository. For a brand-new setup, upload these four files from the extracted folder to the repository root. For an existing 2.1.1 setup, add the new 2.1.2 archive and update the build workflow; keep the old archive until dashboard deployment is complete:
   - `HomeHost-Release2.1.2.zip`
   - `homehost-firebase-config.js`
   - `homehost-build.yml`
   - `homehost-pages.yml`

   (For an existing repository, do not re-upload or overwrite the configured 2.1.1 archive yet.) You can use **Add file → Upload files**.
3. Create the Android build workflow: choose **Add file → Create new file**. In the filename box enter exactly:

   `.github/workflows/homehost-build.yml`

   Open the `homehost-build.yml` in your extracted folder, copy all its text, paste it into GitHub's editor, then commit the new file to `main`.
4. Create the dashboard deployment workflow the same way. Choose **Add file → Create new file**, enter:

   `.github/workflows/homehost-pages.yml`

   Copy all text from the extracted `homehost-pages.yml`, paste it, and commit to `main`.
5. Open the repository's **Settings → Pages**. Under **Build and deployment**, choose **Deploy from a branch** only if the page offers no Actions setting; otherwise choose **GitHub Actions**. This workflow uses GitHub Actions to publish Pages.
6. The Android build workflow should run when the archive is committed. Open the **Actions** tab and do not install an APK from a red/failed run. The Pages workflow can be added later when you are ready to publish the dashboard. Do not install an APK from a red/failed run.
7. When the Android workflow succeeds, open its run, scroll to **Artifacts**, and download `HomeHost-Release2.1.2-debug-APK`. Extract the downloaded artifact ZIP; it contains `app-debug.apk`.
8. When the Pages workflow succeeds, open **Settings → Pages** and copy the published site URL. It will look like `https://your-account.github.io/HomeHost/`.

If a workflow fails, open the failed run and save the complete log. Do not randomly change Gradle or SDK versions. Share the error section (with any tokens/credentials removed) so the exact cause can be fixed.

## Part 5 — install and configure HomeHost on the Redmi Pad

1. Install `app-debug.apk` that came from the successful GitHub Actions artifact. Try installing it over the existing HomeHost app first. If Android reports a signature or package conflict, do not uninstall the existing app; stop and resolve signing continuity first. If Android asks whether the browser/file manager may install apps, allow it only for that app.
2. Open HomeHost. Enter:
   - **Web API key** — from the Firebase Web app config.
   - **Project ID** — from the same Firebase project.
   - **Realtime Database URL** — copied from the Realtime Database page.
   - **Android App ID** — from the Android app registration (not the Web app ID).
3. Tap **Save Firebase configuration**.
4. Enter your HomeHost email and a long unique password (at least 8 characters). Tap **Create my account** once. Use **Sign in** on later launches.
5. Tap **Grant access to all shared storage**. Android opens HomeHost's special **All files access** settings page. Enable **Allow access to manage all files**, then return to HomeHost. The app should show **All-files access: enabled**. This exposes shared internal storage, not other apps' private data.

   **Important boundary:** Android still blocks protected `Android/data` and `Android/obb` app-private folders. This permission is not root access. It gives HomeHost broad read/write access to ordinary shared files, so only enable it because this is your own trusted tablet and you intend to use HomeHost as a remote file manager.
6. Enable Android **Notification Access** for HomeHost from the button in the app. Android opens its system settings. Turn HomeHost on and return to HomeHost.
7. Tap **Start HomeHost** and allow its ongoing notification. Keep it running.
8. On the Redmi Pad's Xiaomi settings, allow HomeHost Auto-start if the option exists. Set its battery use to **No restrictions** and keep the tablet plugged in. Do not force-stop or swipe HomeHost away from recent apps.

Notification history starts from the point Android grants access. It retains up to 30 days or 3,000 events. It captures notification text that each app chooses to show; it cannot import old private chat databases. Private notification content is redacted while the tablet is locked.

## Part 6 — optional Cloudflare TURN fallback (recommended if direct connection fails)

Direct WebRTC is attempted first and carries file/media data without a TURN relay when it succeeds. TURN is used only when the networks prevent direct peer-to-peer connectivity.

Cloudflare currently documents a 1,000 GB/month free Realtime egress allowance shared by TURN and SFU, with $0.05/GB beyond the free allowance. This HomeHost build has an application cutoff at 250 decimal GB/month. It queries Cloudflare TURN egress analytics once per minute and disables TURN if usage reaches the cutoff or the usage check cannot be verified. Cloudflare analytics may lag, so the 250 GB cutoff is a safety margin, not a mathematical provider-side billing cap. Use a dedicated Cloudflare account/key and do not use Realtime SFU or other TURN keys on the account. The free allowance is shared by TURN and SFU.

1. Create/sign in to a Cloudflare account. Open **Realtime → TURN** (the dashboard wording may change) and create one TURN key. Keep its key ID and secret private. The secret is used only on your tablet.
2. In Cloudflare, create an API token with **Account Analytics** permission for this account. This token is used for the read-only TURN usage query. Keep it private.
3. Copy the Cloudflare **Account ID**.
4. In HomeHost on the tablet, find **Optional Cloudflare TURN relay** and enter Account ID, TURN key ID, TURN key secret, and the Account Analytics token. Tap **Save encrypted TURN settings**.
5. Restart HomeHost using Stop HomeHost and then Start HomeHost. The app checks usage before publishing temporary TURN credentials. The permanent key and analytics token stay on the tablet; only short-lived TURN credentials are shared with the authenticated browser through Firebase signalling.
6. If Cloudflare asks you to add a payment method or upgrade, do not do so. Leave TURN unconfigured and use direct STUN-only mode until you decide otherwise. Do not enable any paid plan for this project.

The relay budget in the dashboard shows the latest verified account TURN egress and the 250 GB application cutoff. Because it checks periodically and provider analytics is not instantaneous, it can slightly exceed 250 GB before shutting down; the published free allowance is much larger, but other Cloudflare Realtime use on the same account would reduce that headroom.

## Part 7 — enable calls and notification history

1. Keep HomeHost open on the tablet and tap **Enable remote camera and calls (8 hours)**. Android will ask for Camera and Microphone permissions. Grant them only if you want this function.
2. The app starts a visible foreground-service notification indicating call standby. The camera and microphone are opened when you place a call, not continuously just because standby is enabled. Standby expires after 8 hours; enable it again locally when needed.
3. After reboot or a system restart, HomeHost can resume basic hosting, but it does not silently reactivate camera/microphone standby. Open HomeHost and enable it again.
4. You can disable it at any time using **Disable remote camera and calls**.

## Part 8 — test from the second phone

1. On the second phone, turn Wi-Fi off and use mobile data for the first off-home test.
2. Open the GitHub Pages URL in Chrome. Sign in using the same HomeHost email/password. The browser uses session persistence; sign out and close the tab before returning a borrowed phone.
3. Select the Redmi Pad. Wait for the connection status. It should report **Direct peer-to-peer** or **Cloudflare TURN relay**. If it says route unresolved, wait a few seconds and check again.
4. Test a small PDF download and an upload first. Open both files and compare their sizes.
5. If Chrome offers **Save** via the file picker, use it for large files. The implementation writes chunks to the chosen file rather than buffering the whole video in JavaScript memory. The File System Access API is not available in every Android browser; unsupported browsers should not be used for multi-GB downloads in this build.
6. Tap **Refresh** under Recent notifications to retrieve locally stored notification events.
7. Tap **Start video / audio call**. Allow the browser to use its microphone. The tablet's front camera video and two-way audio should connect. Tap **End call** when done.
8. Test a 3 GB file only after small file tests pass. For a direct route, it uses Airtel upload data and the second phone's download data. If relayed, the TURN egress is counted against the Cloudflare Realtime allowance.

## If something goes wrong

- **No tablet appears:** confirm the app is signed in, all-files access is enabled, HomeHost is started, and the same Firebase account is used on both devices.
- **Connected on home Wi-Fi but not on mobile data:** direct NAT traversal may be blocked. Configure TURN in Part 6. Check that the dashboard says TURN fallback enabled and shows verified usage.
- **TURN says unavailable or usage not verified:** it is intentionally failing closed. Check account ID, TURN key, secret, Account Analytics token and account permission; then restart HomeHost. Do not bypass the guard.
- **No notification history:** check Android Notification Access and send a new notification after enabling it.
- **Call is rejected:** call standby may be off/expired, permission may have been revoked, or a call is already active. Re-enable standby while HomeHost is visibly open.
- **Tablet goes offline after screen-off:** check Xiaomi Auto-start and battery restrictions. Do not call it reliable until it passes an overnight screen-off test.
- **Large-file transfer fails:** record the browser name/version, route type, file size, and visible error. Don't retry a 3 GB file repeatedly until the small-file route is stable.

## Known limitations — read before relying on it

- Release 2.1.2 storage-access changes have not yet been compiled or tested on the actual Redmi Pad. The GitHub Actions build and subsequent device tests are mandatory gates.
- Notification history is a notification event log, not a full chat-history export. It cannot bypass third-party app sandboxing.
- SMS, screen sharing and remote input are not included.
- Calls require local camera/microphone permissions and an active 8-hour standby window. Android 14 enforces foreground-service/while-in-use restrictions for these sensors.
- Large transfers are chunked and memory-bounded, but automatic resume after a disconnection is not implemented yet. Restart a failed transfer from the beginning.
- Direct peer-to-peer is preferred; TURN is a fallback. Airtel and mobile networks can vary, so reliability must be measured on your actual routes.
- There is no guarantee of 100% uptime. Android, Airtel, router power, browser lifecycle and third-party service availability are outside the app's control.
