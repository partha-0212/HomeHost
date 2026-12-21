# HomeHost ↔ Nerds Only plugin integration

## Architecture

Nerds Only is a separately installable Android companion app. The repository keeps the visual themes and shared read-only status model reusable, but the plugin has its own application ID and APK:

```text
HomeHost games app                         HomeHost Nerds Only plugin
com.homehost.redmipad                       com.homehost.nerdsonly.plugin
        |                                               |
        |  optional Settings tile                       |  launcher Activity
        |  PackageManager launch Intent --------------> |  local passcode gate
        |                                               |  theme chooser
        |                                               |  J.A.R.V.I.S. / Mochi dashboard
        |                                               |
        +---- signature-protected, read-only provider -+
                 com.homehost.redmipad.nerdsonly.bridge
```

The plugin package depends on the reusable modules in this workbench. The production HomeHost app must not depend on the plugin application module or the theme modules. Removing its legacy direct dependency is a separate core-app change and is intentionally outside this workbench branch.

## Workbench modules

- `:plugin` — installable sidecar app (not a dynamic feature and not bundled into the games APK).
- `:feature` — passcode/access gate and theme chooser.
- `:jarvis-theme` — J.A.R.V.I.S. dashboard Activity and presentation.
- `:cute-theme` — Mochi dashboard Activity and presentation.
- `:device-status` — immutable status and read-only Notes interfaces/registries.
- `:preview` — disposable visual harness only.

The plugin has no host-service runtime and requests no camera, microphone, notification listener, all-files, boot or foreground-service permissions. Its only cross-package permission is the host-defined signature permission for reading status.

## Launch contract

The HomeHost game app should use the plugin's package identity rather than a private class name:

```java
Intent pluginLaunch = getPackageManager()
        .getLaunchIntentForPackage("com.homehost.nerdsonly.plugin");
if (pluginLaunch != null) {
    startActivity(pluginLaunch);
} else {
    // Show the trusted plugin installation path; do not silently download or install.
}
```

The plugin can open the host game app using its launcher package identity. It does not try to invoke HomeHost's non-exported setup Activity.

## Versioned, read-only host bridge (protocol v1)

Authority:

`com.homehost.redmipad.nerdsonly.bridge`

Host permission:

`com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS`

The host defines the permission with `android:protectionLevel="signature"` and exposes the provider with `android:exported="true"` and that permission as its `readPermission`. The plugin verifies the declared protection level and that Android granted the permission before it queries the capabilities endpoint. Provider writes must be rejected. Both release packages must be signed with the same trusted release certificate. CI debug signing is intentionally not sufficient for this cross-app boundary.

| Endpoint | Query result | Meaning |
|---|---|---|
| `/v1/capabilities` | One row: `protocol_version`, `account_state`, `status_state`, `notes_state` | Confirms provider and account/availability state |
| `/v1/status` | One row: `protocol_version`, `captured_at_ms`, `payload_json` | Immutable JSON representation of `DeviceStatusSnapshot` |
| `/v1/notes` | One row: `protocol_version`, `captured_at_ms`, `payload_json` | Read-only note metadata representation; no note bodies |
| `/v1/notes/{noteId}` | Read-only text response | On-demand content for a host-approved note ID |

The JSON payloads must preserve the source model's explicit availability values: `CURRENT`, `STALE`, `UNAVAILABLE`, `NOT_AUTHORIZED`, `UNKNOWN` and `ERROR`. Missing values must not be converted to zero or empty success. The provider must scope every query to the currently authenticated HomeHost account, return Not Authorized after sign-out, and expose no cross-account identifiers or data.

The plugin checks whether the expected host package/provider/permission and protocol are available. `NerdsOnlyPluginApplication` installs the plugin-side `ProviderSnapshotSources` adapters into `DeviceStatusRegistry` and `NotesAccessRegistry`. The adapters query on a worker thread, observe provider notifications, map explicit availability states into the shared models, and do not access Firebase or host-private data directly. Before the core provider exists or grants access, the registries expose Unavailable/Not Authorized states. This is a safe, testable seam; it is not a claim that the live host feed is already deployed.

## Security and privacy

- The local passcode is a convenience gate only; it does not authorize remote device actions.
- The host enforces Firebase authentication, device policy and all device-local Android permissions.
- The plugin never asks for camera, microphone, notification-listener or broad-storage access.
- Notes are read-only and remain subject to the user's selected host-side document grants.
- Provider access is limited by a signature permission; no unauthenticated exported endpoint is allowed.
- No implicit installation, permission escalation, root, sandbox bypass or hidden sensor capture.

## Build

```bash
gradle -p workbench/nerds-only --no-daemon \
  :device-status:test \
  :feature:testDebugUnitTest \
  :cute-theme:assembleDebug \
  :jarvis-theme:assembleDebug \
  :plugin:testDebugUnitTest \
  :plugin:assembleDebug \
  :preview:assembleDebug
```

See [README.md](README.md) for APK output paths and the full module inventory.
