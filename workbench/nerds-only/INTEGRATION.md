# Later integration handoff

This workbench is isolated by design. When the rest of the app is ready, integrate only the reusable `feature/` module and leave the preview app behind.

## 1. Include the library module

In `android/settings.gradle.kts`, add:

```kotlin
include(":nerds-only-access")
project(":nerds-only-access").projectDir =
    file("../workbench/nerds-only/feature")
```

In `android/app/build.gradle.kts`, add:

```kotlin
dependencies {
    implementation(project(":nerds-only-access"))
}
```

Keep the existing dependencies. The feature library uses native Android APIs and adds no third-party runtime dependency.

## 2. Supply the private verifier

Enable `buildConfig` in the host app and inject the private Gradle properties:

```kotlin
val nerdsOnlyPinSalt = providers.gradleProperty("nerdsOnlyPinSalt")
    .orElse(providers.environmentVariable("NERDS_ONLY_PIN_SALT"))
    .getOrElse("")
val nerdsOnlyPinHash = providers.gradleProperty("nerdsOnlyPinHash")
    .orElse(providers.environmentVariable("NERDS_ONLY_PIN_HASH"))
    .getOrElse("")

android {
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("String", "NERDS_ONLY_PIN_SALT", "\"$nerdsOnlyPinSalt\"")
        buildConfigField("String", "NERDS_ONLY_PIN_HASH", "\"$nerdsOnlyPinHash\"")
    }
}
```

Do not check in the local Gradle properties or configure a public fallback PIN. Provision private values with `tools/setup_pin.py` on local builds or GitHub Actions secrets for a private build.

## 3. Bind the existing row

In the existing `SettingsActivity.buildNerdsRow()`, keep the ordinary row styling and existing title. Replace the old click handler that navigates to the placeholder Nerds handoff page with:

```java
NerdsOnlyAccess.bindToSettingsRow(
    this,
    row,
    BuildConfig.NERDS_ONLY_PIN_SALT,
    BuildConfig.NERDS_ONLY_PIN_HASH,
    SettingsStore.reducedMotion(this),
    theme -> {
        // Theme choice is already saved in the Nerds Only private preferences.
        // Future theme goals will open the chosen internal workspace here.
    }
);
```

Change the ordinary subtitle to a neutral description such as **Advanced tools and device diagnostics**. Do not add “secret”, “hidden”, “unlock”, “password-protected”, or developer-only hints to the Settings row itself. The developer/beta wording belongs only inside the access prompt.

## 4. Read the chosen theme

```java
NerdsOnlyTheme theme = ThemePreferenceStore.getSelectedTheme(context);
if (theme == NerdsOnlyTheme.JARVIS) {
    // Later J.A.R.V.I.S. theme implementation
} else if (theme == NerdsOnlyTheme.MOCHI) {
    // Later Mochi Mode theme implementation
}
```

The selected theme is stored in its own app-private preference file. It does not touch ordinary Settings, Firebase credentials, device identity, host-service state, or game saves.

## 5. Leave this out of the integration

- Do not copy `preview/` or its launcher Activity into the HomeHost app.
- Do not add internal device-control destinations yet; this milestone ends after theme selection.
- Do not move the staged fonts/icons from `assets/themes/` into app resources merely because the module is integrated. Adopt only what the later theme implementation actually uses, with notices and provenance.
- Do not add a production APK build workflow yet. The eventual combined app should receive a separate release/build workflow after the integration and full-project acceptance criteria are agreed.
