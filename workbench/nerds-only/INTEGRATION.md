# Later integration handoff

This workbench is isolated by design. When the rest of the app is ready, integrate only the reusable feature module and leave the preview app behind.

## 1. Include the library module

In android/settings.gradle.kts, add:

    include(":nerds-only-access")
    project(":nerds-only-access").projectDir =
        file("../workbench/nerds-only/feature")

In android/app/build.gradle.kts, add:

    dependencies {
        implementation(project(":nerds-only-access"))
    }

Keep the existing dependencies. The feature library uses native Android APIs and adds no third-party runtime dependency.

## 2. Bind the existing row

In the existing SettingsActivity.buildNerdsRow(), keep the ordinary row styling and existing title. Replace the old click handler that navigates to the placeholder Nerds handoff page with:

    NerdsOnlyAccess.bindToSettingsRow(
        this,
        row,
        SettingsStore.reducedMotion(this),
        theme -> {
            // Theme choice is already saved in the Nerds Only private preferences.
            // Future theme goals will open the chosen internal workspace here.
        }
    );

Do not add "secret", "hidden", "unlock", "password-protected", or developer-only hints to the Settings row itself. The developer/beta wording belongs only inside the first-use and unlock prompts.

## 3. First-use passcode behaviour

- On first entry, the user creates a six-digit numeric passcode and confirms it in the same translucent dialog.
- The passcode is salted and hashed on-device with PBKDF2-HMAC-SHA256 (210,000 iterations). Only the salt and verifier are stored in app-private preferences.
- On every later entry, the dialog asks for that passcode. Five consecutive failed attempts trigger the existing 30-second local cooldown.
- There is intentionally no forgot-passcode, recovery, or in-app reset flow. If the passcode is forgotten, the protected area cannot be opened through the app. Clearing app data or reinstalling erases local app data and starts first-use setup again; it does not recover the old passcode.

## 4. Read the chosen theme

    NerdsOnlyTheme theme = ThemePreferenceStore.getSelectedTheme(context);
    if (theme == NerdsOnlyTheme.JARVIS) {
        // Later J.A.R.V.I.S. theme implementation
    } else if (theme == NerdsOnlyTheme.MOCHI) {
        // Later Mochi Mode theme implementation
    }

The selected theme is stored in its own app-private preference file. It does not touch ordinary Settings, Firebase credentials, device identity, host-service state, or game saves.

## 5. Add a theme module only when its visual slice is ready

The two theme modules are independent from the access gate. When the matching visual layer is approved for integration, include only the module needed by the chosen feature set:

    include(":nerds-only-jarvis")
    project(":nerds-only-jarvis").projectDir =
        file("../workbench/nerds-only/jarvis-theme")

    include(":nerds-only-mochi")
    project(":nerds-only-mochi").projectDir =
        file("../workbench/nerds-only/cute-theme")

Add the corresponding project dependencies in the Android app. Keep the preview app out of production. The existing feature/service layer must supply real device, permission, file, transfer, camera and communications state to these visual components; the theme must not invent it.

## 6. Shared live status contract

The single source of truth is the plain-Java `:device-status` module. The same immutable `DeviceStatusSnapshot` model is consumed by both skins; the skins do not maintain separate device state and do not connect to Firebase themselves.

In the production Android project:

    include(":device-status")
    project(":device-status").projectDir =
        file("../workbench/nerds-only/device-status")

    dependencies {
        implementation(project(":device-status"))
    }

The app-side `FirebaseDeviceStatusSource` is read-only and observes only:

    /users/{authenticatedUid}/deviceStatus/{deviceId}

It never subscribes to the large WebRTC signalling/session subtree. The existing database rules restrict each user to their own `users/{uid}` branch. The existing `/users/{uid}/devices/{deviceId}` record is retained for the web portal's current connection flow.

### Published facts and freshness

The tablet host publishes its actual Android model/manufacturer, Android release/API level, installed app version, online heartbeat, battery percentage and charging state, shared-storage capacity, file/storage access, camera/microphone permission state, notification-listener access, call-standby readiness, active call/session counts, TURN status and actual file-transfer progress. The heartbeat repeats every 30 seconds. An online report older than 90 seconds is marked **stale**, not treated as reachable. Active WebRTC browser sessions include their reported browser platform/model and connection state; if the browser withholds model data, the UI says so instead of guessing.

Transfer progress is written at meaningful byte boundaries (approximately each MiB), plus start/completion/failure. The UI must not display a percentage when the total size is unknown or zero. A missing field is `UNKNOWN`; a provider-confirmed empty device/transfer list is an empty list; no provider or denied access is a separate availability state.

### Skin contract

- Both themes render the same `DeviceStatusSnapshot`; only colors, typography, layout and mascot/HUD presentation differ.
- A skin is read-only. It may observe snapshots and render facts; it may not infer online state, default absent values to zero, or decide permission/service availability.
- File browsing remains a live, authenticated WebRTC data-channel request. It must show actual returned `listResult` rows only after the channel is open. A missing list response is not an empty folder.
- A camera preview or call exists only after the existing call/session API confirms it and the OS permissions/standby checks pass.
- Messages/call history are not shown as cards until a real service stores and returns those records. No fake message counts or notification totals.
- Every displayed metric should identify its source/freshness where useful. Unknown, stale, denied and unavailable are distinct visual states.
- A confirmed empty list is only an empty state if the published count and actual child records agree. Inconsistent counts are stale/incomplete, never silently rendered as zero.
- No fallback default may invent a battery, storage, relay cap, connection state or active-session count. Missing telemetry stays unknown.

The app starts the provider after Firebase configuration and observes Firebase Auth state:

    DeviceStatusRuntime.startIfAuthenticated(context);

A process-level `FirebaseAuth.AuthStateListener` installs one authenticated `FirebaseDeviceStatusSource` into `DeviceStatusRegistry`, replaces it when the account UID changes, and clears the feed immediately on sign-out. The listener is process-scoped; call `DeviceStatusRuntime.shutdown()` only when permanently shutting down its owner. Both theme Activities subscribe to the registry while visible and close their subscriptions when stopped.

The standalone visual preview is intentionally not signed in to Firebase, so it must show status as unavailable. It must not claim that the Galaxy M06 5G, Redmi Pad, or any other remote device is online merely because the design preview can draw a card.

### Read-only Notes access

The shared device-status module also defines `NotesSource`, `NotesSnapshot` and `NotesAccessRegistry`. The production app installs `SafNotesSource` when the authenticated HomeHost runtime starts. J.A.R.V.I.S. and the third-device WebRTC dashboard use that same note index.

The host offers **Add folder** using Android's Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`). Only a folder the owner explicitly selects, for which Android grants and retains `READ` permission, is indexed. The index is limited to supported text documents (plain text, Markdown, CSV, RTF and matching text extensions), with bounded folder depth and result count. The note's metadata is listed first; its UTF-8 body is fetched only after the user opens that note. The preview reader caps a single body at 256 KB.

The note index and note contents are not uploaded to Firebase. The selected tree URI grants remain in app-private preferences and are checked against Android's persisted URI permissions. The third-device dashboard receives the metadata list and requested note body over the existing encrypted WebRTC data channel. The Notes APIs expose no create, edit or delete operation.

This does **not** provide universal access to every notes app's private database. A built-in or third-party notes app can be used only if it exposes a readable document/provider or lets the owner export/share the note into an owner-selected document folder. Android app-private databases, encrypted stores and protected `Android/data` or `Android/obb` locations remain inaccessible. An unsupported source must appear as unavailable rather than being inferred to be empty.

On sign-out or account replacement, `DeviceStatusRuntime` clears both the device-status and Notes registries and closes their source subscriptions. Re-authentication creates a fresh Notes source.

## 7. Leave this out of the integration

- Do not copy preview/ or its launcher Activity into the HomeHost app.
- Do not treat the theme preview sample screens as working feature destinations.
- Do not move staged fonts/icons from assets/themes/ into app resources merely because the module is integrated. Adopt only what the later theme implementation actually uses, with notices and provenance.
- Do not add a production APK build workflow yet. The eventual combined app should receive a separate release/build workflow after the integration and full-project acceptance criteria are agreed.

## Security boundary

This is a local developer/beta convenience gate, not strong authentication. A six-digit local passcode can be attacked by someone with control of the device or extracted app data. Do not treat this screen as the security boundary for camera, microphone, storage, messages, file transfer, calls, or remote-device actions. Every future sensitive capability must also enforce account authorization, device-side checks, and real Android permission/service state. Wider beta or production distribution should use a server-backed tester entitlement or authenticated allowlist.
