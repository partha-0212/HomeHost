# Nerds Only in-app plugin SDK — host API v1

This is the implementation contract for the **importable HomeHost plugin bundle**. It supersedes the earlier standalone Android APK / cross-package ContentProvider experiments. The final plugin is not an Android package, has no application ID or launcher, and must never open outside HomeHost.

## Product and user flow

HomeHost remains a complete, game-first app. Nerds Only is the final protected Settings destination and an optional extension:

1. With no plugin installed, opening Nerds Only displays the polished **Developer & Beta Tester Access** page.
2. That page says access requires both a **verified Nerds Only plugin** and a **safety key**.
3. The user can download the official .hhplugin release asset directly. Until there is a signed release, the Download button must show “Plugin not published yet” rather than link to an unsigned developer artifact.
4. The user imports the downloaded file. The core app verifies it, stages it and activates it in app-private storage.
5. Opening Nerds Only after import renders the bundle inside HomeHost's restricted WebView. There is no separate app installation, package icon, external launcher or Play Store-style APK prompt.
6. The plugin provides the safety-key entry page. The host validates the key; it is not hard-coded or checked by public JavaScript.
7. A compatible plugin update replaces only the bundle. The host APK needs an update only when the host API or native host capabilities themselves change.

The access-key verifier is provisioned by a developer/owner-controlled host setup path. Do not add a first-run “anyone can choose the key” flow. An unset verifier fails closed. The plugin cannot change, reset or reveal the verifier.

## .hhplugin archive

The .hhplugin is a ZIP container with the extension .hhplugin, not an APK.

~~~text
nerds-only.hhplugin
├── manifest.json
├── index.html
├── styles/
│   ├── app.css
│   └── fonts.css
├── scripts/
│   └── app.js
└── META-INF/
    └── signature.json       # present only in a signed release
~~~

manifest.json is canonical UTF-8 JSON: keys sorted lexically, compact separators, exactly one trailing LF. It includes the immutable plugin identity, format/API version, minimum host version, entry point, developer/beta-tester audience, requiresSafetyKey=true, nativeCode=false, the two theme IDs, all six workspace IDs, requested capabilities, distribution marker, signing key ID and a sorted files array. Each file record has path, sizeBytes and lowercase SHA-256.

Release META-INF/signature.json contains:

~~~json
{
  "algorithm": "Ed25519",
  "keyId": "homehost-nerds-only-release-1",
  "signatureBase64": "..."
}
~~~

The detached Ed25519 signature covers the exact canonical bytes of manifest.json. The public key identified by keyId is pinned in the HomeHost core; the corresponding private key is kept outside Git and outside the plugin archive. A release is installable only when the distribution is signed_release, the key ID is trusted, the signature is valid, every listed file is present exactly once, and every size/hash matches.

Unsigned development_preview bundles are generated only for UI/CI inspection. They are **not installable by a production HomeHost build** and must not be published as the direct Download link. Never silently downgrade signature verification or accept an unsigned file because the user selected it.

### Archive limits

Host importers enforce these limits before activating a bundle:
- Maximum 128 payload files.
- Maximum 5 MiB per file.
- Maximum 20 MiB total uncompressed payload.
- No duplicate paths, absolute paths, .., ., backslashes, symbolic links, encrypted ZIP entries or path separator tricks.
- Reject path collisions, duplicate manifest.json, unexpected files, extreme compression ratios and ZIP-bomb-like expansion.
- Reject native/executable content such as .apk, .aar, .dex, .jar, .class, .so, .dll, .dylib, .exe, .bin, .pyc and .pyo.

Never extract over the active plugin. Extract into a fresh staging directory under app-private storage, verify every file, mark content read-only, then activate atomically. On any failure, retain the last known-good plugin version. Keep one rollback copy until the new version has launched and passed initial validation.

## In-app WebView runtime

The host loads only the verified active bundle using AndroidX WebViewAssetLoader from app-private storage at an origin such as:

https://appassets.androidplatform.net/plugins/nerds-only/index.html

Security requirements:
- Use WebViewCompat.addWebMessageListener with the exact trusted appassets origin; require isForMainFrame == true and validate sourceOrigin.
- Do not use a broad addJavascriptInterface for downloaded content.
- Enable JavaScript only for a verified active bundle. Disable file access, content access, file-URL universal access, mixed content, multiple windows and untrusted navigation. Disable DOM storage unless a future API explicitly requires it.
- Intercept navigation and block every external origin, unknown path, intent:, file:, content: or custom scheme. No popups, downloads or external scripts from inside the plugin.
- Enforce CSP: local scripts/styles/assets only; connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'.
- The plugin source contains no remote fetch, WebSocket, inline executable script, eval, new Function, iframe or arbitrary code loader.
- Destroy the WebView and clear the in-memory unlock session when locking, navigating away or the host Activity is stopped for the configured security timeout.

Do not load DEX/native code or use DexClassLoader from a downloaded ZIP. All native functionality stays compiled in HomeHost and is exposed through a tiny, explicitly allow-listed API.

## JavaScript host bridge v1

The bridge is an origin-scoped WebMessageListener named HomeHostPlugin. The plugin sends:

~~~json
{
  "apiVersion": 1,
  "requestId": "nerds-1",
  "method": "security.unlock",
  "payload": { "safetyKey": "user-entered-key" }
}
~~~

The host returns through the same message listener:

~~~json
{
  "requestId": "nerds-1",
  "ok": true,
  "data": { "unlocked": true }
}
~~~

Errors return ok=false, a stable error code and a safe human-readable message. Never return the safety key, verifier, account token, private key or other secret to JavaScript.

### v1 methods

| Method | Allowed before key unlock | Purpose |
|---|---:|---|
| security.unlock | Yes | Verify the safety key using host-owned verifier; success unlocks this plugin session only |
| security.lock | Yes | Lock immediately and clear the host/plugin unlock session |
| deviceStatus.getSnapshot | No | Read-only host-reported device/status snapshot |
| notes.list | No | Read-only metadata from host-selected folders |
| notes.read | No | Read one host-approved note by opaque ID |
| capabilities.get | No | Return explicit current/unavailable capability states |

All other methods are denied by default. Future host API additions are versioned and individually allow-listed. Pairing/revocation, file operations, messages, calls, camera/monitoring, remote control, diagnostics and TURN/network functions remain planned capabilities; listing them in project scope does not mean they are already implemented or automatically granted. Each will require the correct account authorization, host policy, device-local permission/service state and user consent where Android requires it.

### v1 request and response shapes

Every request has `apiVersion: 1`, a unique opaque `requestId`, one exact allow-listed `method`, and a JSON-object `payload`. The reply is posted as a JSON **string** to the injected object's `onmessage` event; JavaScript must parse `event.data` before reading the envelope. Success is `{requestId, ok: true, data}`; failure is `{requestId, ok: false, code, message}`. A malformed, unknown or mismatched request is rejected without exposing implementation details.

The plugin v1 bundle consumes these exact response bodies:

- `security.unlock`: `data = { "unlocked": true }` only after the host validates the owner-provisioned safety key. A rejected key returns an error envelope; do not return a verifier, hint or comparison detail.
- `security.lock`: `data = { "locked": true }` after the host clears the session. The UI also locks immediately on its side.
- `deviceStatus.getSnapshot`: `data` is the immutable status snapshot itself. It contains top-level `availability` and a `devices` report; the report preserves `availability`, `source`, optional `observed_at_ms`, `value` only for CURRENT/STALE, and optional `detail`.
- `notes.list`: `data = { "notes": <Report<NoteMetadata[]>>, "selected_source_count": <Report<number>> }`. A NoteMetadata item has `id`, `title`, `mime_type`, `size_bytes`, `modified_at_ms` and `source_label`. The list never contains note bodies.
- `notes.read`: payload is `{ "noteId": "<host-issued-id>" }`. Success data is `{ "noteId": "<same-id>", "title": "...", "availability": "CURRENT", "text": "..." }`. Non-CURRENT outcomes include `noteId`, `availability` and safe `detail`, and omit `text`. The host must re-check that the requested ID remains covered by an owner-approved folder grant.
- `capabilities.get`: `data = { "capabilities": [ ... ] }`. Each item has `id`, `label`, `availability`, `source` and optional `detail`. The bundle displays only the reported state; an absent item is UNKNOWN, never success.

Report availability uses only `CURRENT`, `STALE`, `UNAVAILABLE`, `NOT_AUTHORIZED`, `UNKNOWN` or `ERROR`. CURRENT/STALE values include their observation timestamp. For every other state, the value is omitted. The host must not translate missing data into zero, false, empty-success or ONLINE.

### Safety-key rules

- The plugin UI collects the key but never validates it itself.
- The host validates it using a host-owned salted verifier and a constant-time comparison; never store plaintext.
- The verifier is provisioned only by an owner/developer-controlled process; no default key or public “create your own key on first launch” bypass.
- Failed attempts are rate-limited by the host and produce no information about the stored verifier.
- A successful key unlock is session-scoped, is cleared on lock/timeout/process death, and does not replace account authentication or Android permissions.
- The plugin bundle must not include a usable key, verifier, signing private key or bypass path.

## Themes and workspace preservation

The bundle keeps both visual identities:
- **J.A.R.V.I.S.** — restrained high-tech command console.
- **Mochi Mode** — warm, cute companion/control-room presentation.

Both expose the same six workspace IDs and feature boundaries: CORE, NODES, DATA, NOTES, COMMS and SYSTEMS. UI differences must not change native behaviour or access policy. Missing reports are UNKNOWN/UNAVAILABLE, not fabricated values. The old native Java themes and passcode code remain in the workbench as reference material until their useful behaviour has been ported and reviewed; do not delete feature requirements to reduce the bundle.

## Completion is broader than bundle packaging

This PR prepares the signed bundle format and initial UI. The full Nerds Only project remains to be completed with the core host importer/runtime and future native APIs, followed by integration and physical-device acceptance. A bundled screen, signed archive or passing CI is not proof that camera, calls, messaging, monitoring or remote control are complete.
