# Nerds Only plugin bundle contract

**The authoritative architecture is the in-app .hhplugin bundle.** Nerds Only is not a standalone Android app, APK, launcher or inter-package ContentProvider.

HomeHost remains a full six-game Android application. Nerds Only remains a protected optional extension containing the J.A.R.V.I.S. and Mochi themes and the same planned six workspaces and device/communications capabilities. The project scope is not reduced by changing the delivery method.

## User experience

Before a plugin is imported, the last Settings destination opens a complete Developer & Beta Tester Access page. It states that the verified plugin and safety key are both required. It exposes a configurable direct-download action and an import-file action. Until a signed release exists, download is visibly unavailable rather than pointing at an unsigned preview.

After importing a verified .hhplugin, the user opens Nerds Only inside HomeHost. The plugin bundle supplies the lock screen and workspace UI. The host validates the safety key. No six-digit passcode prompt remains in the base Settings path. A compatible bundle can be updated without replacing the HomeHost APK.

## Format and runtime

- Archive type: ZIP container with .hhplugin extension.
- Bundle entry point: index.html.
- Content: manifest.json, HTML, CSS, JavaScript and local assets only.
- Trust: canonical manifest, SHA-256 for each payload file and detached Ed25519 signature from a key pinned in HomeHost.
- Runtime: verified local content in a controlled WebView served by AndroidX WebViewAssetLoader.
- API: versioned, origin-scoped WebMessageListener called HomeHostPlugin.
- No native DEX/APK/JAR loading, no arbitrary downloaded code execution, no separate package and no external launcher.

See PLUGIN-SDK.md for the complete manifest, signature, archive limits, import/atomic activation, WebView hardening, host API and safety-key requirements.

## Development preview vs. release

The CI artifact is an unsigned development preview for UI/validation only. A production HomeHost importer must reject it. It must not be used as the direct Download link. The direct link will be configured only after the signed release artifact exists and its signing public key is pinned in the host runtime.

## Preservation and completion

The original native access gate, J.A.R.V.I.S./Mochi themes, six-workspace design and capability requirements remain source/reference material in this workbench. Porting them into the bundle and completing host-side native capabilities remain active work. Do not mark the feature complete based on a successful archive build or UI preview.
