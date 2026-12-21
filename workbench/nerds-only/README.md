# Nerds Only — standalone companion plugin

Nerds Only is being separated from the HomeHost games app and packaged as an **independently installable Android companion**. The public HomeHost app remains the game-first product; this plugin owns the optional protected control-room experience.

## Deliverables

- `plugin/` — installable app, package `com.homehost.nerdsonly.plugin`, labelled **HomeHost Nerds Only**.
- `feature/` — six-digit local passcode gate, attempt limiter and J.A.R.V.I.S./Mochi theme chooser.
- `jarvis-theme/` — J.A.R.V.I.S. presentation and six workspaces.
- `cute-theme/` — Mochi presentation and the same six workspaces.
- `device-status/` — immutable read-only status and Notes contracts used by both themes.
- `preview/` — disposable Settings-like visual harness. It is not the installable product.
  
The plugin app has its own launcher icon, application ID, version, UI entry point and installation lifecycle. It contains no camera, microphone, notification-listener, broad-storage, boot receiver or foreground host-service permission. The six-digit passcode is a local convenience lock, not strong authentication.

## Host integration boundary

The plugin is a separate Android package. It does not link against or reach into HomeHost private Activities. The **HomeHost core** is responsible for:
1. Showing an optional-plugin row or tile in ordinary Settings.
2. Checking whether package `com.homehost.nerdsonly.plugin` is installed and launching its public launcher Intent when present.
3. Offering the plugin installation route when it is absent.
4. Publishing only explicitly permitted status/Notes metadata through the versioned, read-only provider described in [PLUGIN-CONTRACT.md](PLUGIN-CONTRACT.md).

The plugin-side read-only adapters are installed at application startup. They consume the v1 status/Notes JSON schema off the main thread and refresh on provider notifications. Until the host provider is implemented and signed compatibly, dashboards retain Unavailable/Not Authorized states. They never fabricate telemetry. The host-side provider and HomeHost Settings launcher belong in the separate core workstream, not in this project.

## Build and test

Requirements: JDK 17, Gradle 8.11.1, Android SDK Platform 35 and Build Tools 35.0.0.

```bash
python3 workbench/nerds-only/scripts/validate-plugin-boundary.py
gradle -p workbench/nerds-only --no-daemon \
  :device-status:test \
  :feature:testDebugUnitTest \
  :feature:assembleDebug \
  :cute-theme:assembleDebug \
  :jarvis-theme:assembleDebug \
  :plugin:testDebugUnitTest \
  :plugin:assembleDebug \
  :preview:assembleDebug
```

Installable plugin APK:

`workbench/nerds-only/plugin/build/outputs/apk/debug/plugin-debug.apk`

Visual preview APK:

`workbench/nerds-only/preview/build/outputs/apk/debug/preview-debug.apk`

CI uploads these as separate artifacts. Do not distribute the debug-signed plugin for a production host connection: the signature-protected bridge requires the plugin and HomeHost to be signed by the same trusted release certificate.

## Local access gate

First use asks the user to create and confirm a six-digit numeric passcode. The app stores a random salt and PBKDF2-HMAC-SHA256 verifier (210,000 iterations) in app-private preferences; it never stores plaintext. Five consecutive failures trigger a 30-second local cooldown. There is no reset/recovery route. Clearing app data or reinstalling resets this local convenience gate.

## Privacy and capability boundaries

The plugin does not grant permissions to HomeHost, bypass Android app sandboxes, start the host service, control sensors, or perform camera/call/file-transfer actions by itself. Account authentication, device identity, Android permissions and operational services remain the host app's responsibility. The shared dashboard modules render only explicit reports. A missing host bridge means Unavailable/Unknown, not zero devices, online devices or a successful connection.

Read [PLUGIN-CONTRACT.md](PLUGIN-CONTRACT.md) for package identity, launch behaviour, signature permission, provider endpoints and versioning.
