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

## 6. Leave this out of the integration

- Do not copy preview/ or its launcher Activity into the HomeHost app.
- Do not treat the theme preview sample screens as working feature destinations.
- Do not move staged fonts/icons from assets/themes/ into app resources merely because the module is integrated. Adopt only what the later theme implementation actually uses, with notices and provenance.
- Do not add a production APK build workflow yet. The eventual combined app should receive a separate release/build workflow after the integration and full-project acceptance criteria are agreed.

## Security boundary

This is a local developer/beta convenience gate, not strong authentication. A six-digit local passcode can be attacked by someone with control of the device or extracted app data. Do not treat this screen as the security boundary for camera, microphone, storage, messages, file transfer, calls, or remote-device actions. Every future sensitive capability must also enforce account authorization, device-side checks, and real Android permission/service state. Wider beta or production distribution should use a server-backed tester entitlement or authenticated allowlist.
