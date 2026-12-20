# Nerds Only access-gate workbench

This is a self-contained Android workbench for the first slice of the future Nerds Only area. It is deliberately separate from the production HomeHost Android project so it can be reviewed, tested, changed, and later merged without repeatedly disturbing the arcade or ordinary Settings.

## Current scope

1. An ordinary-looking **Nerds Only** row at the bottom of a representative Settings screen.
2. A centered six-digit passcode dialog. The normal Settings screen remains visible behind a translucent dim layer.
3. On first use, the user creates a six-digit passcode and confirms it in the same dialog.
4. On every later use, the dialog asks for the saved passcode. It does not offer a reset or recovery route.
5. A correct passcode launches a short forward-facing warp-drive animation: a central vanishing point, star trails accelerating outward past the viewer.
6. The next screen asks the user to choose **J.A.R.V.I.S.** or **Mochi Mode**.
7. The selection is saved locally. In the workbench preview, choosing a theme opens its own visual-only screen tour.
8. Both themes are separate Android library modules. The skins consume one shared, read-only device-status snapshot; the live provider is installed by the host app and does not give the UI direct Firebase or device-control access.

**The visual dashboards are data-driven, not mock dashboards.** They display only reported device, permission, connection, storage, browser-session, TURN and transfer state. They are read-only; file browsing, messages, camera and call actions still require their respective live service flows and authorization.

## Folder layout

    workbench/nerds-only/
    ├── settings.gradle.kts
    ├── build.gradle.kts
    ├── gradle.properties
    ├── feature/                         # reusable Android library module
    │   ├── build.gradle.kts
    │   └── src/
    │       ├── main/java/com/homehost/nerdsonly/
    │       │   ├── NerdsOnlyAccess.java
    │       │   ├── AccessCodeDialog.java
    │       │   ├── PasscodeStore.java
    │       │   ├── PinVerifier.java
    │       │   ├── PinAttemptLimiter.java
    │       │   ├── WarpDriveDialog.java
    │       │   ├── WarpDriveView.java
    │       │   ├── ThemeChoiceDialog.java
    │       │   ├── NerdsOnlyTheme.java
    │       │   └── ThemePreferenceStore.java
    │       └── test/java/.../PinVerifierTest.java
    ├── preview/                         # disposable Settings-like preview app
    │   └── src/main/java/.../WorkbenchActivity.java

The reusable feature is in feature/; preview/ is only a harness for reviewing the screen flow. The workbench has its own Gradle settings. The plain-Java `:device-status` contract is now also included by the production Android project so the model has one shared definition.

## First-use passcode

The first time the user taps Nerds Only, the translucent dialog asks them to create a six-digit numeric passcode, then confirm it. Only after both entries match is the passcode saved. The app stores a per-install random salt and PBKDF2-HMAC-SHA256 verifier (210,000 iterations) in app-private preferences; it never stores the plaintext passcode.

Every later entry shows a normal passcode prompt. Five consecutive incorrect attempts trigger a 30-second local cooldown. There is no forgot-passcode, recovery, or in-app reset option. If the passcode is forgotten, the protected area stays locked; clearing app data or reinstalling erases local app data and starts first-use setup again, rather than recovering the old passcode.

## Build and test the workbench

The repo CI uses Gradle 8.11.1, JDK 17, Android SDK Platform 35 and Build Tools 35.0.0.

    gradle -p workbench/nerds-only --no-daemon \
      :device-status:test \
      :feature:testDebugUnitTest \
      :feature:assembleDebug \
      :cute-theme:assembleDebug \
      :jarvis-theme:assembleDebug \
      :preview:assembleDebug

To install the isolated preview on a device:

    gradle -p workbench/nerds-only --no-daemon :preview:assembleDebug

Preview APK output:
workbench/nerds-only/preview/build/outputs/apk/debug/preview-debug.apk

CI also uploads this isolated preview APK as the short-lived artifact
nerds-only-visual-workbench-preview. It is only a visual harness with the
passcode gate and unavailable-state theme dashboards, not the merged HomeHost production APK.

The preview APK is a disposable UI harness, **not** the merged HomeHost release APK. The separate release/build workflow requested for the eventual combined project is intentionally deferred until the workbench feature is integrated and the rest of the app is ready.

## Access model and limitations

This is a **developer/beta convenience gate**, not strong authentication. A six-digit local passcode can be attacked by someone with control of the device or extracted app data. Do not treat this screen as the security boundary for camera, microphone, storage, messages, file transfer, calls, or remote-device actions. Every future sensitive capability must also enforce account authorization, device-side checks, and real Android permission/service state. Wider beta or production distribution should use a server-backed tester entitlement or authenticated allowlist.

## Theme name

The cute option is named **Mochi Mode**. It is original to this product's existing Mochi mascot identity rather than reusing the Bubu & Dudu characters or their brand.

## Integration handoff

See INTEGRATION.md for the exact later steps to add the feature library to android/, connect the existing Settings row, and read the selected theme. Do not copy the preview app into the production project.

## Cute theme — Mochi Mode

The first visual skin is being built as a separate cute-theme Android library, not mixed into the access-gate code. It uses two original mascots only: **Mochi**, a cream mochi companion, and **Pip**, a small cocoa bear. The palette stays warm and pastel, but text remains dark and readable; mascot art is reserved for the welcome hero and selected empty states.

- Fredoka Variable is used for short headings; Nunito Variable for body text and controls.
- The dashboard includes Home, Devices, Shared Shelf and Connect screens. Device counts, session counts, battery, storage and transfer progress come from the shared status snapshot; missing values are shown as unavailable or unknown.
- The preview harness is not authenticated to HomeHost and therefore shows an explicit unavailable state. The production theme consumes the same status snapshot as J.A.R.V.I.S.; it never draws sample folders, fake file rows or invented progress.
- Future feature screens should supply real state and actions to these presentation components. The skin must never determine whether an underlying service or permission is available.

See cute-theme/DESIGN.md for the visual rules and cute-theme/ for the reusable library.


## J.A.R.V.I.S. theme

The J.A.R.V.I.S. skin lives in the separate jarvis-theme/ Android library. Its direction is a compact mobile control room: midnight surfaces, electric cyan and ice-blue instrumentation, restrained amber state accents, thin corner-reticle panels, an original concentric core visualisation, segmented meters and a consistent technical icon language.

- Core: live device, session and transfer counts with shortcuts to the live feature areas.
- Nodes: registered devices, heartbeat freshness, permissions and reported relay status.
- Data: measured shared-storage capacity, actual transfer progress and last confirmed transfer. File rows appear only after a live authenticated file-list response.
- Comms: real call/permission/session state. Message history is explicitly absent until a real messaging service supplies it.

The dashboard consumes the shared device-status snapshot and does not create a parallel source of truth. Device cards, session counts, storage and transfer state are derived from real host reports. The isolated preview APK has no account session, so all live telemetry is displayed as unavailable. No camera is opened, no device is paired, no messages are sent and no files are transferred by the preview.

The module includes the unchanged Orbitron Variable font under SIL Open Font License 1.1 and Lucide-derived Android vector icons under the ISC license. Their notices and source provenance are kept with the module. It does not include Marvel film stills, logos, character artwork, copied movie UI, proprietary soundtrack or dialogue.

See jarvis-theme/DESIGN.md for the reference study, the implementation choices and asset provenance.


### Notes access boundary

The shared device-status module also defines `NotesSource`, `NotesSnapshot` and `NotesAccessRegistry`. The production app installs `SafNotesSource` when the authenticated HomeHost runtime starts. J.A.R.V.I.S. and the third-device WebRTC dashboard use that same note index.

The host offers **Add folder** using Android's Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`). Only a folder the owner explicitly selects, for which Android grants and retains `READ` permission, is indexed. The index is limited to supported text documents (plain text, Markdown, CSV, RTF and matching text extensions), with bounded folder depth and result count. The note's metadata is listed first; its UTF-8 body is fetched only after the user opens that note. The preview reader caps a single body at 256 KB.

The note index and note contents are not uploaded to Firebase. The selected tree URI grants remain in app-private preferences and are checked against Android's persisted URI permissions. The third-device dashboard receives the metadata list and requested note body over the existing encrypted WebRTC data channel. The Notes APIs expose no create, edit or delete operation.

This does **not** provide universal access to every notes app's private database. A built-in or third-party notes app can be used only if it exposes a readable document/provider or lets the owner export/share the note into an owner-selected document folder. Android app-private databases, encrypted stores and protected `Android/data` or `Android/obb` locations remain inaccessible. An unsupported source must appear as unavailable rather than being inferred to be empty.

On sign-out or account replacement, `DeviceStatusRuntime` clears both the device-status and Notes registries and closes their source subscriptions. Re-authentication creates a fresh Notes source.
