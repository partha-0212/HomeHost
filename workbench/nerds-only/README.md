# Nerds Only — importable HomeHost plugin

Nerds Only is an optional protected extension **inside the existing HomeHost app**. It is not a separate Android application and does not require installing a second APK.

The public HomeHost app remains a complete, clean game-first experience. The six games remain playable without the plugin. The final Settings destination is reserved for developers and beta testers; it opens a polished access page that explains a verified plugin and safety key are both required.

## What the plugin delivers

- A versioned .hhplugin archive that is imported into HomeHost's private storage.
- Two complete presentation identities: J.A.R.V.I.S. and Mochi Mode.
- The same six workspaces in both themes: CORE, NODES, DATA, NOTES, COMMS and SYSTEMS.
- The plugin's own safety-key entry experience; the base app does not show the old six-digit passcode gate.
- A narrow host API for status, Notes and future device capabilities.

All intended Nerds Only capabilities remain in the project. Pairing/trust, durable messaging, selected-folder Notes, storage and transfers, calls, camera/monitoring, remote control, diagnostics, browser/NEXUS and secure remote access are still separate implementation and acceptance milestones. The bundle UI must not claim a capability works before the host service exists and has passed its tests.

## Source layout

- bundle/ — HTML/CSS/JavaScript plugin content loaded inside the host WebView.
- No standalone Android plugin application or APK module is included. The earlier external-app prototype was retired when the owner clarified the importable in-app bundle model.
- feature/ — original native local passcode/access-gate reference.
- jarvis-theme/ and cute-theme/ — original native theme/dashboard references and visual source material.
- device-status/ — shared read-only status and Notes model reference.
- preview/ — native visual harness for the original access-flow/theme references.
- scripts/build-plugin-bundle.py — produces a .hhplugin archive.
- scripts/validate-plugin-bundle.py — validates source and built archive.
- PLUGIN-SDK.md — authoritative host/plugin integration contract.

The old native code is retained as reference so useful behaviour and planned capabilities are not lost while the UI is ported into the in-app bundle.

## Build and validate a development preview

Requirements: Python 3, JDK 17, Gradle 8.11.1 and Android SDK Platform 35 / Build Tools 35.0.0.

~~~bash
python3 workbench/nerds-only/scripts/validate-plugin-bundle.py
python3 workbench/nerds-only/scripts/build-plugin-bundle.py \
  --dev-unsigned \
  --output workbench/nerds-only/build/nerds-only-development-preview.hhplugin
python3 workbench/nerds-only/scripts/validate-plugin-bundle.py \
  --archive workbench/nerds-only/build/nerds-only-development-preview.hhplugin

gradle -p workbench/nerds-only --no-daemon \
  :device-status:test \
  :feature:testDebugUnitTest \
  :feature:assembleDebug \
  :cute-theme:assembleDebug \
  :jarvis-theme:assembleDebug \
  :preview:assembleDebug
~~~

The .hhplugin produced by --dev-unsigned is explicitly non-installable in production. The CI upload is a development preview, not a public download. A release bundle requires the Ed25519 private signing key held outside the repository and the corresponding public key pinned in the host app. Do not commit either private key or an actual safety key.

## Install experience and security

The HomeHost core owns the Nerds Only Settings placeholder, download/import UX, archive verification, private staging, atomic activation, WebView runtime and native host API. Until a signed release is published, the UI must say the plugin is not published yet. The host must reject unsigned/invalid archives and fail closed when the safety-key verifier has not been provisioned.

No arbitrary native-code loading, external scripts, cross-app launcher or sensor permission is added by the plugin bundle. HomeHost remains responsible for account authentication, every Android permission and every sensitive operation.

See PLUGIN-SDK.md and PLUGIN-CONTRACT.md. The full project remains under development; plugin packaging is not the completion of the Nerds Only capability roadmap.
