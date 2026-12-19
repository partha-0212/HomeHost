# Validation status — HomeHost Release 2.1.2

Validation performed in the current build environment (24/24 offline static checks pass):

- Browser JavaScript parsed successfully with Node.js `node --check`.
- All `document.getElementById` references found in `web/app.js` resolve to IDs present in `web/index.html`.
- Android manifest XML parsed successfully.
- Android Gradle files and Firebase configuration/rules JSON parsed successfully where applicable.
- Workflow YAML parsed successfully.
- Required Android 14 foreground-service declarations and Notification Listener binding permission are present in the manifest.
- Cloudflare TURN usage logic fails closed on API/query errors and applies a 250,000,000,000-byte monthly egress cutoff.
- The app's notification-history store encrypts entries with AES-GCM using an Android Keystore key and applies 30-day / 3,000-record retention.

Not verified here:

- No Android SDK or Gradle executable is installed in this environment, so `assembleDebug` was not run.
- No APK was produced or installed.
- No Firebase project credentials, Cloudflare TURN key, Account Analytics token, Airtel AirFiber session, or Redmi Pad hardware session were available for integration testing.
- Camera, microphone, notification-listener behaviour, Android 14 foreground-service transitions, Xiaomi background management, TURN billing analytics, direct/relayed WebRTC paths, and 3 GB file transfers have not been exercised on the target device.

The GitHub Actions workflow in `.github/workflows/homehost-build.yml` is the next compilation gate. A green build still needs the Release Acceptance checklist in `RELEASE-SCOPE.md`. Do not treat this package as production-proven or guaranteed 24/7 until real-device tests pass.


## Release 2.1.2 storage-access update

- Replaces the single-folder Storage Access Framework root with an owner-granted `MANAGE_EXTERNAL_STORAGE` permission and shared-internal-storage root.
- The app checks `Environment.isExternalStorageManager()` before starting the host.
- Remote path resolution canonicalizes paths and rejects traversal outside the shared-storage root.
- Protected `Android/data` and `Android/obb` paths are explicitly excluded; this is not root access.
- This source change has not yet been compiled or tested on the Redmi Pad. A successful GitHub Actions build and real-device permissions/file-transfer tests are still required.

## CI compiler correction — 2026-12-19

The first GitHub Actions compile of Release 2.1.2 reached Java compilation and exposed one checked-exception issue: `FileTreeAccess(Context)` declared `throws IOException`, while `WebRtcHost` constructs it without catching or declaring that checked exception. The constructor now catches the `IOException` from canonical-path initialization and rethrows it as an `IllegalStateException` with a clear message. This resolves the specific compiler diagnostic shown by GitHub Actions.

After this correction, the offline source validation script reports 24/24 checks passing. These are static checks only; the corrected archive still requires a fresh GitHub Actions build and a real-device test. No successful rebuild is claimed yet.
