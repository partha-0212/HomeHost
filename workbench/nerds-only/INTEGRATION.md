# Nerds Only integration — production wiring

The Nerds Only gate and both theme libraries are now integrated into the production HomeHost Android application. The disposable workbench preview remains separate and is not packaged into the production APK.

## Production module graph

```text
android/app
├── :nerds-only-access     local passcode, theme chooser, theme-specific entry transitions
├── :nerds-only-jarvis     J.A.R.V.I.S. presentation and six workspaces
├── :nerds-only-mochi      Mochi presentation and the same six workspaces
└── :device-status         immutable shared telemetry and read-only Notes contracts
```

The production project includes the reusable libraries from the workbench:

```kotlin
include(":app", ":device-status", ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi")
project(":device-status").projectDir = file("../workbench/nerds-only/device-status")
project(":nerds-only-access").projectDir = file("../workbench/nerds-only/feature")
project(":nerds-only-jarvis").projectDir = file("../workbench/nerds-only/jarvis-theme")
project(":nerds-only-mochi").projectDir = file("../workbench/nerds-only/cute-theme")
```

The app depends on all four modules. The preview module is intentionally excluded.

## Entry and access flow

The last row in ordinary Settings invokes `NerdsOnlyAccess.bindToSettingsRow(...)`. It does not navigate to a placeholder page.

1. First use: create and confirm a local six-digit numeric passcode.
2. Later use: verify the same passcode. Five consecutive failures trigger a 30-second local cooldown.
3. After successful verification, choose **J.A.R.V.I.S.** or **Mochi Mode**.
4. The selected theme is stored in its own device-private preference file.
5. J.A.R.V.I.S. plays its restrained power-core boot visual; Mochi plays its own warm animated sparkle entrance.
6. The corresponding non-exported dashboard Activity opens.

There is no in-app reset or recovery path. Clearing app data or reinstalling resets this local convenience gate; it does not recover an old passcode. The selected theme and gate preferences do not touch ordinary game saves, Firebase credentials or device identity.

### Passcode security boundary

The passcode verifier uses PBKDF2-HMAC-SHA256 with a random 16-byte salt and 210,000 iterations. Plaintext is not stored. This is a **local convenience gate, not strong authentication**. It is not the security boundary for remote actions, camera, microphone, files, calls or account data. Each sensitive capability must still enforce Firebase account authorization, host-side policy, current Android permissions and service state.

## Shared route and theme contract

Both dashboard Activities expose the same six workspaces in the same order:

| Route | J.A.R.V.I.S. | Mochi Mode |
|---|---|---|
| CORE | Fleet overview, live readiness and shortcuts | Friendly fleet overview and workspace shortcuts |
| NODES | Device identity, freshness and session topology | The same device inventory and reported identity |
| DATA | Measured storage, actual transfer state and boundaries | Shared shelf with measured storage and actual transfer state |
| NOTES | Owner-selected, read-only text notes | The same Notes source, metadata and on-demand reader |
| COMMS | Call/permission/session readiness; messaging boundary | The same call/permission/session readiness |
| SYSTEMS | Diagnostics and capability matrix | Diagnostics, privacy boundary and capability matrix |

The themes only change presentation. They do not have separate telemetry stores, Firebase subscriptions, permission decisions or invented operational state. The same page names and order are kept in both navigation bars.

## Live device status

The plain-Java `:device-status` module is the single source of truth. The host-side `FirebaseDeviceStatusSource` observes only:

```
/users/{authenticatedUid}/deviceStatus/{deviceId}
```

It does not subscribe to the large WebRTC signalling/session subtree. Auth state changes replace the source for the new UID; sign-out clears the device and Notes registries. `ArcadeActivity` starts the process-scoped runtime on launch and resume.

The report contract preserves the difference between:

- current report;
- stale report;
- unknown or missing value;
- not-authorized;
- unavailable;
- error.

A stale device is not displayed as live. A missing field is not converted to zero. The themes do not claim successful file transfer, current connection, full messaging, screen sharing or remote input unless the host reports/implements it.

## Read-only Notes

Both Android themes and the existing third-device J.A.R.V.I.S. dashboard consume the same process-scoped `NotesAccessRegistry` and host-side `SafNotesSource`.

The owner explicitly selects document folders through Android's Storage Access Framework. Persisted **read** permission is used only for those selected trees. The index supports exposed text documents (plain text, Markdown, CSV, RTF and listed text extensions); metadata is indexed and note content is read on demand, with a 256 KB read cap. The Android dashboard and web portal do not write, edit or delete notes.

This does **not** mean universal access to arbitrary Notes apps. A built-in or third-party Notes app is supported only if it exports or exposes readable documents. Android app-private databases, encrypted note stores and protected Android/data or Android/obb locations remain inaccessible. No root, sandbox bypass or decryption is attempted.

## Theme visual and interaction standards

- J.A.R.V.I.S. keeps the original midnight-blue, cyan/ice and restrained amber instrumentation, Orbitron type, animated core and thin HUD reticles.
- Mochi keeps the warm cream, rose, mint and lilac palette, Fredoka/Nunito typography and original Mochi/Pip art.
- Both have the same six routes, clear empty/stale/error states, 48 dp navigation/action targets and selectable read-only note content.
- Theme entry motion is independent: power-core sequence for J.A.R.V.I.S.; warm sparkle sequence for Mochi. Both respect the reduced-motion preference.
- The visual preview is not authenticated and must show unavailable/unknown telemetry. A drawn dashboard is not proof of a paired or reachable device.

## Build and verify

From the repo root:

```bash
python3 scripts/validate-source.py
python3 scripts/validate-game-assets.py
gradle -p android --no-daemon \
  :device-status:test \
  :nerds-only-access:testDebugUnitTest \
  :app:testDebugUnitTest \
  :app:assembleDebug
```

The separate workbench CI also verifies the access gate and both theme libraries:

```bash
gradle -p workbench/nerds-only --no-daemon \
  :device-status:test \
  :feature:testDebugUnitTest \
  :feature:assembleDebug \
  :cute-theme:assembleDebug \
  :jarvis-theme:assembleDebug \
  :preview:assembleDebug
```

## Explicitly outside Goals 12–14

These workspaces report or label capability readiness; their existence does not implement the later services. Symmetric device pairing/approval, durable messaging, screen sharing, remote input, fully resumable transfer, home monitoring and complete third-phone control remain later roadmap work. Full messaging, screen sharing and remote input are visibly marked **NOT IMPLEMENTED**.

Theme sound packs are also a separate external-asset gate. The approved full J.A.R.V.I.S. and Mochi packs are paid and were not purchased or added to the repository. Do not bundle sample downloads until each acquired file has its source, licence and checksum recorded in the asset register. The visual transitions are implemented; theme-specific sound playback is not yet claimed complete.
