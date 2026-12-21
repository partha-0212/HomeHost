# HomeHost ↔ Nerds Only in-app plugin integration

## Final architecture

Nerds Only is an optional extension imported into HomeHost. It is not a separately installed/openable Android app.

~~~text
HomeHost Android app
  ├── Arcade: six games, playable without Nerds Only
  ├── Ordinary Settings
  │    └── Nerds Only (final protected destination)
  │         ├── No plugin: Developer & Beta Tester Access page
  │         │    ├── Download official .hhplugin (unavailable until signed release)
  │         │    └── Import downloaded .hhplugin
  │         └── Verified plugin imported
  │              └── In-app WebView
  │                   ├── Safety-key gate (plugin UI, host verified)
  │                   ├── J.A.R.V.I.S. theme
  │                   ├── Mochi Mode
  │                   └── CORE / NODES / DATA / NOTES / COMMS / SYSTEMS
  └── Native, permission-aware host API
       └── Explicit allow-listed operations only
~~~

The game-first app must remain clean, polished and complete-feeling without the plugin. The plugin is not required to play the six games. It is a separate optional feature package, not a missing piece of the core launcher.

## Workstream ownership

- Plugin PR #45 owns the .hhplugin format, bundle content, themes, safety-key UI contract, bundle builder/validator and workbench documentation.
- Core PR #46 owns the Settings destination and developer/beta placeholder, direct-download/import UI, signature verification and archive installation, WebView runtime and native API implementation.
- The PRs must keep changed paths disjoint and remain draft until combined acceptance passes.

## Import and activation

The core downloads or accepts a selected .hhplugin file, verifies its canonical manifest and Ed25519 signature with a pinned trusted public key, enforces the version/size/path limits from PLUGIN-SDK.md, verifies each payload hash, extracts to a fresh app-private staging directory, makes it read-only and atomically activates it. Failed import retains the previous known-good plugin. The user never installs a second APK.

Only signed release bundles are production-installable. The CI development-preview bundle is unsigned and must be rejected by production import.

## WebView and API

The core serves the bundle from app-private storage with AndroidX WebViewAssetLoader. Use a locked origin and WebViewCompat.addWebMessageListener restricted to the expected origin and main frame. No broad JavascriptInterface, file access, external navigation, network fetch, frames, popups or downloaded native code.

The in-process host API is versioned. Version 1 has security.unlock / security.lock, deviceStatus.getSnapshot, notes.list, notes.read and capabilities.get. The host validates the safety key; the bundle must not contain a key or verifier. Every other method is denied until the host explicitly implements and authorises it.

The host owns account identity, device policy, sensor/service state, storage access, pairing, calls, monitoring and remote actions. Each future capability must enforce its own local permission and authorisation boundary. The plugin cannot silently turn on sensors or bypass Android controls.

## Safety key and anti-declassification boundary

The Settings placeholder clearly says **DEVELOPERS & BETA TESTERS ONLY** and requires both a verified plugin and safety key. The old six-digit local passcode dialog is not part of the public/core Settings flow. The plugin UI collects the safety key; the host checks it against an owner-provisioned verifier. No default key, public first-use key creation, hard-coded secret or bypass is allowed. An absent verifier fails closed.

This safety key is an additional access gate, not a replacement for account authentication, device approval or Android permissions.

## Scope remains intact

Only delivery changes. Preserve the complete intended project: six games, Mochi character/dialogue/game companion and Kiki voice experiment, all Nerds Only theme and workspace requirements, future pairing, durable messaging, notes, file operations, calls, transparent monitoring, remote input, third-phone/browser access, secure remote-access foundations and physical-device/release acceptance. Do not delete these requirements or mark them complete because a bundle has been built.

## Acceptance still required

- Signed release archive built and verified with the public key pinned by the host.
- Invalid signature, altered payload, duplicate/unsafe paths, ZIP bomb, incompatible version and unsigned preview rejected.
- Import/rollback/upgrade tested; compatible bundle update does not require HomeHost APK update.
- WebView origin/CSP/navigation restrictions and host API allowlist tested.
- Safety-key verifier provisioning, rate limits, lock timeout, sign-out and process-death behaviour tested.
- All six workspaces and both themes rendered in the app.
- Real host capabilities implemented and tested before being labelled available.
- Physical-device testing on target Android devices and release signing completed.

A green CI run or rendered mock is not end-to-end completion.
