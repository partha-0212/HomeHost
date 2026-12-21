# Nerds Only in-app plugin — integration and acceptance plan

**Status:** Agent 4 integration-QA acceptance plan for the 2026-12-21 in-app-plugin pivot. This document owns test gates and evidence only; it does not claim that the plugin importer, privileged capabilities, cryptographic runtime, WebView isolation, or physical-device acceptance are complete.

## Product boundary

HomeHost remains one complete six-game Android app. Nerds Only is an optional, protected extension imported as a signed `.hhplugin` ZIP bundle and rendered inside HomeHost. It is not a standalone APK, Android package, launcher, or inter-app ContentProvider.

The final Nerds Only row remains the last destination in Settings. Before import it opens a polished Developer & Beta Tester Access page with a clear requirement for both a verified plugin and a safety key, plus:
- A configurable trusted download action that stays unavailable until a signed release artifact and pinned public key exist.
- An import action for a downloaded `.hhplugin` file.
- A truthful plugin status and a graceful no-plugin state.

After import, HomeHost opens the bundle in its restricted WebView. The host owns bundle trust, key verification, storage, permissions, authorization and all native capabilities. The plugin itself supplies the lock-screen UI, J.A.R.V.I.S./Mochi themes and six workspace surfaces. A compatible bundle update must not require a HomeHost APK update.

The packaging pivot does not reduce project scope. The six games, Mochi character/companion work, Kiki voice experiment, both Nerds Only themes and all six planned workspaces, remote-control lab and secure remote-access work remain active project work. A bundle, preview screen or passing CI is not proof that those future capabilities are implemented.

## Workstream ownership

| Agent / workstream | Owned surface or responsibility | Expected deliverable |
|---|---|---|
| Agent 1 — merger lead / PR #49 | `README.md` and central merger coordination record | Authoritative project README, ten-agent routing, evidence handoffs and preservation-first integration control |
| Agent 2 — Android host/core / PR #46 | `android/**`, `scripts/validate-source.py`, `.github/workflows/homehost-build.yml` | Games-only core; Settings destination; download/import; bundle verification and atomic activation; restricted WebView; versioned host bridge |
| Agent 3 — plugin bundle / PR #45 | `workbench/nerds-only/**`, `.github/workflows/nerds-only-workbench-ci.yml` | Versioned `.hhplugin` format, manifest/UI/assets, builder/validator, plugin SDK and bundle CI |
| Agent 4 — integration QA / PR #47 (this branch) | `docs/NERDS-ONLY-INTEGRATION-ACCEPTANCE.md` and `integration-tests/validate-nerds-only-contract.py` | Cross-PR contract audit, static integration validator, acceptance matrix and evidence-based security-risk review |
| Agent 5 — product records and preservation / PR #48 | `docs/PRODUCT-CHARTER.md`, `docs/PROGRESS.md`, `docs/PROJECT-PRESERVATION-INVENTORY.md` | Reconciled product/status records and a verified inventory of unique branch-only work before cleanup |
| Agent 6 — arcade assets and game/resource QA | Arcade assets, game specifications, audio provenance and QA | Preserve and validate game resources/specifications and licensed audio provenance |
| Agent 7 — Mochi / Little World / Kiki voice | Mochi companion, character cast, Little World and voice work | Preserve and validate companion, React Native preview and offline Kiki voice work |
| Agent 8 — Remote Control Lab | Isolated two-phone Remote Control Lab | Keep the proof-of-concept isolated and report its actual device/control acceptance state |
| Agent 9 — Remote Access Foundation | Secure remote-access foundation | Maintain protocol, security, transfer and Worker foundation with deployment/secret boundaries |
| Agent 10 — browser portal and web hosting | Browser portal, Firebase, Pages, `web/**`, `config/**` and top-level React Native build/hosting configuration | Maintain third-device web access and its hosting/build integration |

### Assignment and supersession record

This is the current ten-agent assignment, not the earlier five-agent draft mapping. The former labels that placed Android host work under Agent 1, bundle work under Agent 2, QA under Agent 3, or product records under Agent 4 are historical and superseded by the PR #49 coordination map. The PR #47 branch name may retain its earlier `agent3/` prefix; that branch name does not override the current identity: this workstream is Agent 4.

The earlier standalone-APK / external ContentProvider proposal is also superseded. The accepted target is one HomeHost app importing a signed `.hhplugin` bundle and rendering it in a restricted in-app WebView. This QA plan rejects the old package/provider/signature-permission architecture.

**Reviewed source snapshot (2026-12-21):**
- PR #47 QA validator branch before this documentation update: `agent3/nerds-only-integration-qa` at `06d48f3b0155f3a7d71a2d9ce866f703bcce1868`; base `main`: `b540d092ff689cc877a6120f72238e9239523a39`.
- PR #45 plugin bundle: `feat/nerds-only-standalone-plugin` at `3fdb83335c98af7cbb2389444778acd393490ffa`.
- PR #46 Android host/core: `feat/games-only-core` at `8bcee97d70f0782f94a7298bea515633fd350aea`.

These are the exact implementation revisions inspected during this pass. The implementation branches may advance again; rerun the integration checks and refresh SHAs after either side changes.

### Source-review findings at this snapshot (not test results)

- **Host / PR #46:** the obsolete external provider declarations and bridge stub remain removed. The latest rechecked head `5d7f6c97739e932c1bf15a37e5bd7d554ae3a5c3` includes `PluginArchiveVerifier.java`, `PluginBundleStore.java` and `PluginArchiveVerifierTest.java`. Source review shows the store stages verified content, re-hashes files, makes content read-only, activates via an atomic pointer update and supports rollback. The host test file covers fail-closed production-key absence, injected test-key verification, payload tampering, invalid signatures, an unsafe traversal path and store rollback. It does not yet have dedicated regression cases for duplicate ZIP entries, symlinks/encryption, compression-ratio/size limits and the broader hostile-archive matrix. The production release key ID and pinned Ed25519 public-key constants are still empty, and a host test explicitly asserts production import fails closed until a release key is pinned. The Settings page still disables download/import and says the restricted WebView host is not implemented/tested. No `WebViewAssetLoader`, `HomeHostPlugin` WebMessageListener or six-method native host API implementation is present in the changed host files at this snapshot. These are source-review findings, not proof from a running APK.
- **Bundle / PR #45:** `PLUGIN-SDK.md` defines the exact six-method v1 contract and per-method bodies. The current bundle handler still accepts a non-string `event.data` object rather than failing closed, and branches on truthiness of `response.ok` rather than validating the boolean envelope. The latest bundle source now preserves the `notes.list` error wrapper with nested `notes` and `selected_source_count` reports; this specific issue seen in the earlier head has been corrected. The happy-path Notes renderer and `notes.read` ID/CURRENT checks use the intended nesting.
- **CI evidence:** PR #45's Plugin Bundle CI run [#50756131474](https://github.com/partha-0212/HomeHost/actions/runs/50756131474) completed successfully. Its log shows source validation, unsigned development bundle creation, packed-archive validation, signature/tamper regression tests and reference-module tests passed. This is bundle-side CI only; it does not validate the Android host. PR #46's earlier Android run [#50756621775](https://github.com/partha-0212/HomeHost/actions/runs/50756621775) failed at `Test and build Standard and Mochi Cuteness Lab variants` after its source/resource validators passed; the available job metadata does not expose the Gradle failure detail. The latest rechecked host-head run [#50757916130](https://github.com/partha-0212/HomeHost/actions/runs/50757916130) was still in progress during this review. PR #47's Android CI run [#50757622974](https://github.com/partha-0212/HomeHost/actions/runs/50757622974) was also in progress; its job steps are the ordinary Android build and do not invoke `integration-tests/validate-nerds-only-contract.py`. No CI run currently demonstrates execution of the cross-PR validator.
- **Integration execution:** `python3 integration-tests/validate-nerds-only-contract.py` from the repository root is the intended command once PR #45 and PR #46 are present in the same checkout. The command has **NOT RUN** against an exact combined checkout in this QA pass. No PR #47 workflow result demonstrates that the validator ran. A green bundle workflow or a failing Android Gradle job is not evidence that this cross-PR validator ran.

Keep PR #45 and #46 draft until their changed-file boundaries remain disjoint and all integrated gates pass. If ownership changes, record the exact paths and acceptance criteria in the PR conversation before editing.

## Authoritative bundle and runtime contract

The plugin-side SDK at `workbench/nerds-only/PLUGIN-SDK.md` is the detailed source contract for bundle format and host API v1. The host implementation must match it or update it through an explicit cross-PR agreement.

### Bundle authenticity and archive safety

- The `.hhplugin` is a ZIP archive with a canonical `manifest.json`, `index.html`, local CSS/JavaScript/assets and release signature metadata.
- A release manifest identifies the immutable plugin, format/API version, minimum host version, entry point, required safety-key gate, themes/workspaces, requested capabilities, distribution type, signing key ID and sorted file records.
- Each payload file has a declared size and SHA-256 digest. The detached Ed25519 signature covers the exact canonical manifest bytes. The host pins the trusted release public key.
- CI development previews may be unsigned or signed with an ephemeral CI key; they are for inspection only and must not be accepted by production import or published as the official download.
- Validate the complete archive before activation. Enforce the SDK limits (128 payload files, 5 MiB per file, 20 MiB aggregate uncompressed payload) and reject duplicate/absolute/traversal paths, backslashes, path collisions, symlinks, encrypted entries, unexpected files, extreme compression ratios and executable/native payloads.
- Extract into a fresh app-private staging directory. Verify every file, make the staged content read-only, then atomically activate it. Keep the last known-good version available for rollback. A failed import must leave the active plugin unchanged.

### WebView isolation

- Load only the verified active bundle using AndroidX WebViewAssetLoader and a fixed local app-assets origin.
- Expose the bridge only to that exact origin and main frame using an origin-scoped WebMessageListener. Do not expose a broad `addJavascriptInterface` to downloaded content.
- Disable file/content access, universal file-URL access, mixed content, popups, multiple windows and external navigation. Block unknown local paths and all external/custom schemes.
- Use a restrictive CSP: local scripts/styles/assets only; no remote connections, frames, objects, base URL changes or form submissions.
- Reject inline/external script execution, `eval`, `new Function`, remote fetch/WebSocket and arbitrary code loading in the bundle.
- Clear the unlock session and destroy/lock the WebView on explicit lock, timeout, process death and the agreed lifecycle transitions.

### Host bridge v1

The plugin-side SDK defines an origin-scoped WebMessageListener named `HomeHostPlugin`. AndroidX delivers a native `JavaScriptReplyProxy.postMessage(String)` reply to JavaScript as a **string** in `event.data`. The bundle must JSON-parse that string (and fail safely on malformed JSON) before reading `requestId`, `ok`, `data` or `message`; do not assume the event data is already a JavaScript object. See the [AndroidX WebViewCompat API reference](https://developer.android.com/reference/androidx/webkit/WebViewCompat).\n\nRequests use this envelope:

~~~json
{
  "apiVersion": 1,
  "requestId": "nerds-1",
  "method": "security.unlock",
  "payload": { "safetyKey": "user-entered-key" }
}
~~~

Successful responses use `requestId`, `ok: true` and a bounded `data` object. Errors use `ok: false`, a stable error code and a safe human-readable message. The host must not return the safety key, verifier, account token, private signing key or other secret.

The v1 methods in the plugin SDK are:

| Method | Expected authorization | Purpose |
|---|---|---|
| `security.unlock` | Before unlock | Host-side safety-key verification; unlock this plugin session only |
| `security.lock` | Always allowed | Immediately lock and clear the session |
| `deviceStatus.getSnapshot` | After unlock | Read-only host status snapshot |
| `notes.list` | After unlock | Read-only metadata for host-approved folders |
| `notes.read` | After unlock | Read one host-approved note by opaque ID |
| `capabilities.get` | After unlock | Return explicit capability states |

All unlisted methods must fail closed. Validate API version, request IDs, message size, payload types and authorization on every call. No generic command execution, arbitrary filesystem/network access, sensor activation or remote-control command surface belongs in v1.

The UI must display `CURRENT`, `STALE`, `UNAVAILABLE`, `NOT_AUTHORIZED`, `UNKNOWN` and `ERROR` states honestly. Missing telemetry must never be converted into invented values or a false “no devices” result.

### Safety-key and capability rules

- The plugin UI collects the safety key; only native host code validates it.
- The host provisions a salted verifier through an owner/developer-controlled setup path. An unset verifier fails closed. There is no default key or public first-run key-creation bypass.
- Use constant-time comparison, rate-limit failures, return only an authorization result, and keep successful unlock state session-scoped.
- The bundle contains no usable safety key, verifier, signing private key or unlock bypass.
- HomeHost remains responsible for Android permissions, account authorization, foreground-service rules, user consent and privacy indicators. A requested capability is not an automatic grant.
- The v1 bridge is read-only apart from session lock/unlock. Messaging, calls, camera/microphone, monitoring, remote control, file writes and other privileged actions remain future individually reviewed host APIs.

## Integrated acceptance matrix

| Gate | Required checks | Pass condition |
|---|---|---|
| Product shell | No plugin installed; open final Settings destination; test download action and import picker | Polished Developer & Beta Tester Access page; no dead/blank screen; download truthfully says not published until release exists |
| Bundle manifest | Canonical JSON, required identity/version/entry point, theme/workspace IDs, file inventory and capability declarations | Valid manifest accepted; missing, duplicate, unknown or incompatible fields rejected |
| Signature | Trusted Ed25519 release key, modified manifest, wrong key ID, invalid signature, unsigned preview, ephemeral CI key | Only a correctly signed release from the pinned key is installable in production |
| Archive defence | Traversal, absolute paths, duplicate entries, symlink, encrypted entry, path collision, oversized files, excessive expansion, unexpected file and native executable payload | Every hostile/invalid archive rejected before it can alter the active plugin |
| Atomic activation | Import valid bundle, interrupt/fail during staging, import corrupt update over a known-good version, rollback | Active version changes atomically; failed update preserves the last known-good bundle |
| WebView origin | Trusted local main frame, subframe, foreign origin, external link, intent/file/content/custom scheme, popup and redirect | Bridge only available to the verified local main frame; untrusted navigation and popups blocked |
| WebView policy | CSP, no remote requests, file/content access disabled, no mixed content or arbitrary script/native execution | Only verified local content executes; no ambient filesystem/network/native access |
| Bridge protocol | Valid v1 request; unknown version/method; malformed JSON; duplicate/unknown request ID; oversized payload; timeout; unauthorized request | Bounded, deterministic response; unknown or invalid requests fail closed without crashing the app |
| Safety key | Correct/incorrect key; unset verifier; repeated failures; lock; timeout; process death; rotation/background transition | Host verifies and rate-limits; no secret leaks; session unlock clears at the defined security boundary |
| Capability truthfulness | No device data, stale data, denied access, partial data and unavailable APIs | UI shows exact host-reported state; no fabricated device, account, notes or permission data |
| Settings regression | No plugin; plugin imported; plugin corrupt/unsupported; remove/replace plugin; ordinary settings and all six games | Six games and ordinary settings remain fully usable regardless of plugin state |
| Update compatibility | Install compatible plugin update without changing HomeHost APK; attempt too-new host API requirement | Compatible bundle update works in place; incompatible bundle is rejected with a clear status |
| Release readiness | Signed release artifact, pinned public key, version compatibility, reproducible checksum and download URL | Direct download is enabled only for the verified release asset; CI preview is never represented as production release |
| Physical devices | Original Redmi Pad and Samsung Galaxy M06 5G; import/launch/lock/update/rollback and lifecycle checks | No layout/lifecycle regressions or app instability; record device/Android/build versions and evidence |

## CI and merge gates

1. PR #45's dedicated workbench workflow validates the bundle manifest, file hashes/signature envelope, archive safety rules, local UI and bundle artifact. A CI-generated preview is not a production-signed release.
2. PR #46's core workflow validates the games-only source boundary, Settings shell, importer/runtime/bridge tests and both intended app variants.
3. The integrated source must pass both PR workflows after they target the same agreed host API v1 contract. Update/rebase and rerun checks after either side changes the contract.

   After both implementation surfaces are present in one checkout, run `python3 integration-tests/validate-nerds-only-contract.py`. It is intentionally expected to fail on the pre-pivot `main` snapshot or when either implementation side is missing. Its checks are static regression guards, not proof of cryptographic correctness or physical-device acceptance.
4. Review the changed-file lists for accidental overlap and verify obsolete standalone-APK artifacts are no longer part of the shipped design: no plugin application ID, launcher Activity, external package query, inter-app ContentProvider or signature permission.
5. Keep both PRs draft until all automated checks and end-to-end imported-bundle acceptance pass. A green build is necessary but not sufficient.
6. Record physical-device results separately. Do not claim full Nerds Only capability completion from the plugin UI/packaging milestone.

### Reproducible combined-tree procedure

Use a clean clone and the recorded PR refs; do not run the integration validator against a mixed checkout assembled from unrecorded files.

~~~bash
git fetch origin refs/pull/45/head:refs/remotes/origin/pr-45
git fetch origin refs/pull/46/head:refs/remotes/origin/pr-46
git fetch origin refs/pull/47/head:refs/remotes/origin/pr-47
git switch --detach b540d092ff689cc877a6120f72238e9239523a39
git switch -c qa/nerds-only-combined
git merge --no-ff --no-edit refs/remotes/origin/pr-45
git merge --no-ff --no-edit refs/remotes/origin/pr-46
git merge --no-ff --no-edit refs/remotes/origin/pr-47
git rev-parse HEAD
python3 integration-tests/validate-nerds-only-contract.py
~~~

Record the three fetched PR head SHAs and the final merge SHA with the output. Stop and report path conflicts instead of silently resolving ownership overlap. The current PR #46 snapshot is expected to fail the importer/WebView/bridge/pinned-key gates; do not call that an integration pass. Run separate branch-only checks using the script's `--root` option only when each branch is available as its own clean worktree. No branch-only or combined-tree run is claimed in this record.

## Current known integration risks

- The original PR descriptions and branch contents began with a standalone APK / external provider design. They must be kept aligned with the owner-approved in-app bundle pivot; stale provider or app-launch code must not survive merely because it compiles.
- The host and bundle must use the same bridge name, exact method names, request/response envelope, version handling, authorization rules and capability-state vocabulary.
- An unsigned CI bundle or an ephemeral CI signature is not a trusted download.
- A public bundle cannot contain the safety key, verifier or signing private key. The host must fail closed when key provisioning is absent.
- A bundle import/update must not delete or corrupt the currently active known-good plugin on failure.
- Nerds Only stays optional: missing, corrupt or incompatible plugin state must never prevent HomeHost's six games from launching.
- The migration is a packaging change, not a cancellation of the planned Nerds Only workspaces, themes or other HomeHost project streams.

## Completion reporting

For each gate, report the exact commit SHA, workflow run/result, test command, device/build details where relevant, and any remaining limitation. Use “implemented”, “automated test passed”, “integrated”, “physical-device verified” and “production released” as separate status labels; do not collapse them into one “done” status.
