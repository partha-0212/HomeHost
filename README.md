# HomeHost

**HomeHost (the app branded as Mochi Hub) is a game-first Android app with an optional protected Nerds Only extension.** The core product is the arcade: six self-contained games, a clean launcher and ordinary game settings. Device-control, messaging, storage, monitoring and advanced device utilities stay outside the core game runtime. Nerds Only is delivered as a signed `.hhplugin` bundle that the user downloads and imports into HomeHost; it runs inside the existing app and is **not** a second Android app or APK.

This repository is the source of truth for the whole project: the Android arcade, Mochi companion and Little World, Kiki voice experiment, Nerds Only themes and capabilities, browser portal, remote-control prototype, and secure remote-access foundations. A feature appearing in a branch, UI, source file, static validator, unit test or CI artifact does not by itself mean the end-user capability is finished.

> **Merger baseline (21 December 2026):** the audited `main` tree at `b540d092ff689cc877a6120f72238e9239523a39` contained 441 tracked files. PR #44 had consolidated a major group of drafts. PRs #45–#48 were still open drafts during this audit. The current `main` source still contains the older embedded Nerds Only modules and broad device permissions; the new games-only core and imported-plugin architecture are not complete until the implementation PRs are reconciled, tested together and merged.

> **Migration status:** the current `main` snapshot still contains legacy embedded Nerds Only modules and settings/theme code. Draft PR [#45](https://github.com/partha-0212/HomeHost/pull/45) builds the signed-bundle workbench; draft PR [#46](https://github.com/partha-0212/HomeHost/pull/46) is responsible for the core Settings destination, download/import flow, verification, private installation, WebView runtime and in-process host API. Neither draft alone proves that the end-to-end importer works. Until both are updated, integrated and accepted, treat the imported-plugin experience as **in progress**, not shipped. Do not reintroduce a standalone plugin package, launcher, APK, external ContentProvider or cross-app signature permission.

## Product direction

### Core app

- Open directly into a simple arcade launcher.
- Keep the six games independent, playable and usable offline.
- Keep ordinary settings focused on gameplay, display, accessibility, sound, haptics and saved progress.
- Do not put remote-device controls, camera/microphone access, messaging, file management or monitoring in the core app.
- Keep the game engines and their resources independent of experimental companion and remote-access code.

### Optional in-app Nerds Only extension

Nerds Only remains the final, clearly gated destination in Settings, below ordinary game settings. Before import, it opens a polished **Developer & Beta Tester Access** page explaining that both a verified plugin and a safety key are required. The page provides a configurable trusted direct-download action and an import action; until a production-signed release is published and its trust key is pinned by the host, the download action must show a truthful unavailable/not-published state.

The user imports one signed `.hhplugin` ZIP bundle into HomeHost. The host validates its signature, manifest, hashes, compatibility, archive paths and size limits; stages it in app-private storage; and activates it atomically. The verified local UI then runs inside a restricted in-app WebView using a narrow, versioned, origin-scoped host bridge. Updates to a compatible bundle must not require a HomeHost APK update.

There is no second Android package, launcher icon, separately installed APK, external ContentProvider or inter-app signature permission. The host retains control of Android permissions and privileged operations. The plugin owns the safety-key screen, but native host code performs verification and rate limiting; no usable key is embedded in the public bundle. The two complete Nerds Only themes and the six-workspace capability plan remain in scope. The packaging change does not remove or declassify any planned feature.

### Optional Mochi experiments

Mochi's character, dialogue and voice work is retained as an experimental companion track. The native cast and Little World preview are present in the repository, while the Kiki voice test is isolated in the **Mochi Cuteness Lab** build flavour. These experiments must not become a reason to add network, microphone or LLM dependencies to the ordinary games build.

## What's in the repository

| Area | Current state | Boundary |
|---|---|---|
| Six native games | Integrated | Core arcade code |
| Game launcher and game settings | Integrated | Core app |
| Recognisable game artwork | Integrated | Four refreshed icons; Tetris and Snake artwork retained |
| Mochi native companion and seven-character cast | Integrated in current source | Experimental companion work; not a prerequisite for game engines |
| React Native Little World host/cast preview | Integrated scaffold | Preview, not a finished virtual-pet product |
| Kiki voice playback | Integrated in separate Cuteness Lab flavour | Pre-generated offline clips only |
| Remote Control Lab | Separate Android test app | Prototype; not production remote control |
| Remote Access Foundation | Staged source and isolated tests | Not wired into production runtime |
| Legacy Nerds Only/J.A.R.V.I.S./Cute Mode source | Still present in the current `main` snapshot; bundle work is active in PR #45 | Being ported into an optional signed `.hhplugin`; host import/runtime is owned by PR #46; not a second app |

## Arcade

The current arcade contains six native games:

| Game | Description |
|---|---|
| 4096 | Number-tile merging game with a 4096 target |
| Maze | Arrow-clearance maze |
| Tetris | Falling-block puzzle |
| Snake | Grid-based grow-and-avoid game |
| Sudoku | Number-placement puzzle |
| Minesweeper | Grid deduction puzzle |

Each game has its own screen/engine and retains its own gameplay state, difficulty, audio and saved records. Game-specific artwork is maintained as Android vector resources. The updated 4096, Maze, Sudoku and Minesweeper icons use recognisable game motifs; Tetris and Snake artwork were not replaced by that change.

The shared Mochi game-session/invitation work adds invited and uninvited entrance behaviour across the six games. It is experimental companion functionality, not a requirement for a game to run.

## Mochi companion and Little World

The native cast has seven characters:

| Character | Role |
|---|---|
| Mochi | Lead companion and host |
| Pip | Scout and messenger |
| Nori | Caretaker and comfort keeper |
| Sunny | Celebration spark |
| Miso | Quiet planner |
| Berry | Playmaker and comic relief |
| Matcha | Puzzle scout and clue spotter |

The cast includes distinct silhouettes, expressions, palettes, accessories and authored dialogue. Stable content IDs are used for home and game lines so voice assets can be mapped to authored content without depending on the line's current wording.

The Little World React Native Activity currently provides a selectable cast preview, featured-character presentation and authored thoughts. It is **not** a completed virtual pet room. Persistent needs, room inventory, feeding/tickling/cuddling/rest interactions, durable conversation memory, push-to-talk, speech recognition and an LLM reply brain are not delivered as a finished feature.

## Kiki voice: Cuteness Lab only

The selected voice identity is **Kiki from Kitten TTS Mini 0.8**. The current implementation is an offline audition/playback path in the separate 'mochiLab' product flavour.

Implemented in source:

- Stable IDs/catalogue for existing startup, home and game phrases.
- Local playback of pre-generated OGG clips.
- Voice enable/volume controls and a thought-versus-spoken cadence scheduler.
- Playback lifecycle handling, including audio focus/interruption and stopping on Activity pause.
- Unit tests, static validation and a manual voice-bank generation workflow.
- A manifest overlay for the Lab flavour that excludes permissions and services not needed for local voice audition.

Not implemented:

- No live TTS inference inside the Android app.
- No LLM, generated dialogue, speech recognition, Whisper or microphone capture.
- No hosted speech API or network voice playback.
- Supporting cast members do not yet have separate voices.
- The complete generated OGG bank is not committed by default. A missing clip remains a silent thought.
- The Hugging Face audition and local generation workflow do not replace real-device playback and quality acceptance.

The normal **Standard** flavour remains silent. The **Mochi Cuteness Lab** flavour is an optional parallel install for testing Kiki; it is not the default game experience.

See [Kiki voice audition](docs/MOCHI-VOICE-AUDITION.md) and the manual workflow '.github/workflows/mochi-voice-lab.yml'.

## Remote-control and remote-access experiments

### Remote Control Lab

'remote-control-lab/' is a standalone Android test application intended to test a two-phone, full-screen remote-control flow independently of the main app.

The prototype flow requires both phones to be signed in to the same test account, explicit target-side accessibility approval for gesture dispatch, target-owner approval of the access request, and Android MediaProjection consent for screen capture. The target can stop capture through Android's foreground-service notification.

The prototype's accessibility service dispatches gestures; it is not intended to read screen text or keystrokes. Android system consent and privacy indicators remain in effect. The lab has not passed physical-device acceptance and is not the production HomeHost app.

Build it separately:

~~~bash
gradle -p remote-control-lab --no-daemon :app:testDebugUnitTest :app:assembleDebug
~~~

### Remote Access Foundation

'remote-access/' contains staged security/protocol work:

- Capability policy and authorization primitives.
- Signature, pairing and key-validation experiments.
- Signed command envelopes and replay protection.
- Chunked/resumable file-transfer primitives and receipts.
- Browser controller-signing helpers.
- Cloudflare Worker source for token validation and short-lived TURN credentials.
- Threat model, architecture/protocol documents and isolated tests.

**This foundation is not integrated into the production Android/browser runtime.** The Worker is source only: it has not been deployed and has no production secrets configured. The current production TURN path has not been migrated. 'DurableCommunicationStore' is retained under prototypes and is not compiled as shipped durable messaging or notes sync.

Run the isolated checks:

~~~bash
sh remote-access/tests/run-policy-tests.sh
node remote-access/web/controller-session-crypto.test.js
node remote-access/web/signed-command.test.js
cd remote-access/cloudflare/worker
npm install
npm run typecheck
~~~

Do not infer production readiness from these isolated tests.

## Build environment

The main Android project currently uses:

| Component | Version |
|---|---|
| Java | 17 |
| Gradle | 9.4.1 |
| Android Gradle Plugin | 9.2.1 |
| Kotlin | 2.3.21 |
| Android compile SDK | 36 |
| Android Build Tools | 36.0.0 |
| Android NDK | 28.2.13676358 |
| minSdk | 26 |
| targetSdk | 34 |
| Node.js | 22.16.0 |
| React Native | 0.89.1 |
| React | 19.3.0 |

The standalone Remote Control Lab has its own Gradle project and build configuration.

### Build Standard and Cuteness Lab variants

~~~bash
npm install --no-audit --no-fund
gradle -p android --no-daemon \
  :device-status:test \
  :nerds-only-access:testDebugUnitTest \
  :app:testStandardDebugUnitTest \
  :app:testMochiLabDebugUnitTest \
  :app:assembleStandardDebug \
  :app:assembleMochiLabDebug
~~~

APK outputs:

- Standard: 'android/app/build/outputs/apk/standard/debug/app-standard-debug.apk'
- Mochi Cuteness Lab: 'android/app/build/outputs/apk/mochiLab/debug/app-mochiLab-debug.apk'

This command describes the **current `main` snapshot**, which still builds the legacy embedded Nerds Only module. The games-only core and imported-bundle architecture are being implemented in draft PRs #45 and #46. The command above is therefore a transitional repository build, not proof that plugin download, verification, import, WebView execution or update acceptance is complete. After the PRs merge, update these commands and artifact paths to match the verified core build; the `.hhplugin` preview/release artifact is separate from the HomeHost APK.

### Source validators

~~~bash
python3 scripts/validate-source.py
python3 scripts/validate-mochi-invasions.py
python3 scripts/validate-game-assets.py
python3 scripts/validate-rn-integration.py
python3 scripts/validate-mochi-cast.py
python3 scripts/validate-little-world-cast.py
python3 scripts/validate-mochi-voice.py
~~~

### Generate Kiki's offline clip bank

Use Python 3.12, FFmpeg with OGG/Opus support and the pinned Kitten TTS Mini 0.8.1 tooling. The generator exports the authored voice catalogue and creates local clips under the Mochi Lab asset path.

Small audition batch:

~~~bash
python3 scripts/generate-mochi-voice-bank.py --limit 12 --speed 1.0
~~~

Full bank after audition:

~~~bash
python3 scripts/generate-mochi-voice-bank.py --speed 1.0
~~~

Listen to the generated clips and inspect the manifest/checksums before treating the bank as complete. Generated clips are not included in the Standard build.

## CI

The consolidated workflows cover:

- Main Android source/resource validators and unit tests.
- Standard and Mochi Cuteness Lab APK assembly.
- Offline Kiki voice boundary validation.
- Remote Access Foundation policy/crypto/Worker checks.
- Separate Remote Control Lab unit tests and APK assembly.

CI passing means the configured automated checks passed for that commit. It does **not** establish physical-device acceptance, usability, accessibility, audio quality, network traversal or reliable Android background lifecycle.

## Security and privacy boundaries

- Never commit Firebase service-account credentials, Cloudflare secrets, private signing keys or production tokens.
- Keep microphone/camera capture opt-in and tied to Android's permission model and visible privacy indicators.
- Keep screen capture behind Android MediaProjection consent.
- Keep remote input limited to explicitly authorised target-side actions.
- Do not treat a local six-digit UI gate as a network authentication credential.
- Do not claim that a prototype security primitive protects production traffic until it is integrated and tested end-to-end.
- The games-only core must not inherit the Nerds Only plugin's services or broad permissions. The optional bundle runs in a restricted local WebView and receives only explicit, versioned host capabilities; Android permissions remain controlled by HomeHost.
- Never execute DEX/JAR/APK/native code from a downloaded bundle. Verify the pinned signing identity, manifest, hashes, compatibility, archive paths and size limits before atomic activation in app-private storage.
- Keep the Nerds Only safety key out of public bundle code and validate/rate-limit it in trusted native host code.

## Acceptance still required

The consolidated source has automated CI coverage, but these real-device checks remain outstanding:

1. Install the Standard and Mochi Cuteness Lab APKs on the original Redmi Pad and Samsung Galaxy M06 5G.
2. Check layout, touch targets, board clearance, animation/reduced-motion behaviour, accessibility labels and text scaling.
3. Test every game through a full play/restart/restore cycle.
4. Test Kiki clip availability, speaker/headphone levels, latency, interruptions, mute/volume controls and lifecycle behaviour.
5. Launch Little World, navigate back, background/foreground the app and check Activity lifecycle.
6. Test the Remote Control Lab independently on two physical phones, including consent, disconnect/reconnect and target-side stop.
7. Complete a security review and production-runtime migration before describing the remote-access foundation as a working product capability.
8. Complete the signed `.hhplugin` bundle and host importer together: direct trusted download configuration, signature/manifest/hash/compatibility/path/size checks, safe app-private staging and atomic activation, restricted local WebView, origin-scoped in-process bridge, native safety-key verification and regression tests. Verify the six-game app remains usable without an imported bundle. No second APK or standalone plugin app is part of acceptance.

No physical-device acceptance is claimed by this README.

## Repository map

| Path | Purpose and boundary |
|---|---|
| `.github/workflows/` | Android, game-layer, Pages, voice-lab, Nerds Only workbench, Remote Access Foundation and Remote Control Lab automation. |
| `android/` | Main Android/Gradle project: arcade launcher, six games, ordinary Settings, native Mochi companion and build flavours. On audited `main`, it still includes legacy Nerds Only modules and host/device permissions; PR #46 is intended to remove that coupling. |
| `assets/audio/` | Runtime audio manifests, CC0 source library, game SFX/music, theme-audio provenance and notices. Source archives are not automatically runtime assets. |
| `assets/games/` | Game resource handoff and manifest; a resource shelf is not a game implementation. |
| `assets/themes/` | Font, icon and visual-source provenance reserve; only adopted, licensed and used files belong in runtime APKs. |
| `config/`, `firebase.json`, `database.rules.json` | Public Firebase client configuration template, hosting setup and database rules. Never place service-account credentials or private keys here. |
| `docs/` | Product charter, progress history, launch/setup notes, architecture, game, audio and companion specifications. |
| `remote-access/` | Staged security, identity, capability, pairing, crypto, transfer and Cloudflare Worker foundation. Its new primitives are not the production remote-access runtime. |
| `remote-control-lab/` | Separate Android two-phone remote-control test application. It is a prototype, not the HomeHost production app. |
| `scripts/` | Source/resource validators and the manual Kiki voice-bank generator. |
| `src/little-world/` | React Native Little World preview and character-cast UI. |
| `web/` | Existing browser portal/controller and its Firebase-facing client. It is retained as a compatibility baseline; the full future third-device/NEXUS experience is not complete. |
| `workbench/nerds-only/` | Legacy native access/theme/device-status reference modules plus the in-progress importable plugin bundle, SDK and preview tooling on the plugin workstream. |

The workbench may build a `preview-debug.apk` as a **developer-only native visual reference harness** for the preserved legacy theme modules. It is not the Nerds Only delivery package and must never be distributed as a standalone plugin app. The user-facing extension is only the signed `.hhplugin` imported into HomeHost.
| Root JS/build files | React Native entry point, Metro/Babel configuration and dependency manifest. |

The Gradle project names `:device-status`, `:nerds-only-access`, `:nerds-only-jarvis` and `:nerds-only-mochi` are mapped under `workbench/nerds-only/`; they are not separate top-level directories.

## Ten-agent merger protocol

The owner communicates project-wide decisions to **Agent 1**, the merger lead. Agent 1 records accepted decisions here and routes bounded tasks to the rest of the swarm. Every agent identifies itself in GitHub coordination messages as **Agent 2**, **Agent 3**, … **Agent 10**. Do not invent a different identity or assume a PR author name identifies the working agent.

### Agent ownership and path boundaries

| Agent | Responsibility | Primary owned paths |
|---|---|---|
| **Agent 1 — merger lead** | Owner liaison, final conflict decisions, integration order, branch preservation/cleanup, merger README and coordination PR. | `README.md`; merger coordination branch/PR. No silent edits to another agent's implementation paths. |
| **Agent 2 — Android core** | Six-game app integration, ordinary Settings, games-only packaging, Nerds Only access destination, importer, signature/archive checks, WebView runtime and native host bridge. | PR #46; `android/**`, `scripts/validate-source.py`, `.github/workflows/homehost-build.yml`. |
| **Agent 3 — plugin bundle** | `.hhplugin` manifest/content/build, J.A.R.V.I.S. and Mochi plugin UIs, plugin safety-key screen contract, SDK and bundle CI. | PR #45; `workbench/nerds-only/**`, `.github/workflows/nerds-only-workbench-ci.yml`. |
| **Agent 4 — integration QA** | Cross-PR contract audit, static checks, hostile-input/security test plan and joint acceptance matrix. | PR #47; `integration-tests/**`, `docs/NERDS-ONLY-INTEGRATION-ACCEPTANCE.md`. Must not modify Agent 2/3 implementation or CI paths. |
| **Agent 5 — preservation and project records** | Full-tree/branch inventory, reconcile historical goals with actual implementation, preserve unfinished scope and maintain project records. | `docs/PROJECT-PRESERVATION-INVENTORY.md`, `docs/PRODUCT-CHARTER.md`, `docs/PROGRESS.md`. |
| **Agent 6 — arcade resources and audio QA** | Verify all six game modules against their specs; close missing asset/audio/resource gaps; maintain provenance/licences and a reproducible resource handoff. Report game-source changes to Agent 2 rather than editing Android source. | `assets/**`, `docs/architecture/GAME-*.md`, `docs/audio/**`, `scripts/validate-game-assets.py`, `.github/workflows/game-layer-validation.yml`. Does not edit Android game source without an Agent 1 handoff. |
| **Agent 7 — Mochi, Little World and Kiki** | Finish the React Native Little World/cast experience and Kiki's local cute-voice clip workflow using stable phrase IDs; validate offline playback and companion continuity. No LLM, STT or hosted speech is assumed. | `src/little-world/**`, `scripts/generate-mochi-voice-bank.py`, `scripts/validate-mochi-*.py`, `scripts/validate-little-world-cast.py`, `scripts/validate-rn-integration.py`, `docs/architecture/MOCHI-*.md`. Native Android source changes route through Agent 2. |
| **Agent 8 — Remote Control Lab** | Finish the isolated two-phone proof: same-account sign-in, target-side approval and MediaProjection consent, full-screen viewing, gesture input, stop/disconnect/reconnect and a clear physical-device acceptance report. Do not expand it into unrelated product features. | `remote-control-lab/**`, `.github/workflows/remote-control-lab.yml`. |
| **Agent 9 — Remote Access Foundation** | Complete and test the staged identity, capability policy, signed/replay-resistant commands, P2P/TURN, transfer-resume and Worker foundation; define stable native integration contracts for Agent 2. Keep secrets out of Git and do not claim production deployment until actually deployed and verified. | `remote-access/**`, `.github/workflows/remote-access-foundation.yml`. |
| **Agent 10 — web portal, Firebase and delivery** | Finish the third-phone NEXUS/browser control experience for selecting either enrolled Android phone; reconcile Firebase identity/rules, WebRTC signalling, mobile-first UI, Pages deployment and release configuration. Preserve the existing browser client until replacement paths pass regression. | `web/**`, `config/**`, `firebase.json`, `database.rules.json`, `index.js`, `package.json`, `babel.config.js`, `metro.config.js`, `.github/workflows/homehost-pages.yml`. |

A path owner may delegate a smaller task, but the owner remains accountable for review and a complete handoff. If two workstreams need the same file, stop and ask Agent 1 to coordinate one agreed edit; do not resolve the collision by overwriting the other branch.


### Phase 1 execution playbooks: Agents 1–3

These are execution instructions, not merely role descriptions. Follow the order below. Complete the lower-level file and test work before describing the larger workstream as finished. The current draft branches contain useful work, but their CI results and PR descriptions must be judged against the final in-app architecture, not their earlier design assumptions.

#### Agent 1 — merger lead and control plane (PR #49)

**Owned scope:** README.md on merger/agent-1-control-plane, plus coordination/review actions in the merger PRs. Agent 1 does not take over Android, bundle, test, game, voice or remote-access implementation paths.

1. **Re-establish the exact baseline before issuing or approving work.**
   - Fetch the remote refs and record the current main SHA, the head SHA of PRs #45, #46, #47, #48 and #49, and each PR's base SHA. Do not reuse an earlier audit SHA if a branch has moved.
   - For each active PR, inspect the changed-file list and patch, not only the PR title/body. Record the exact paths and whether the change is production code, a test, a validator, documentation, a preview or a prototype.
   - Use a repeatable local audit when a checkout is available:
     ~~~bash
     git fetch origin
     git rev-parse origin/main
     git diff --name-status origin/main...origin/feat/nerds-only-standalone-plugin
     git diff --name-status origin/main...origin/feat/games-only-core
     git log --oneline --decorate origin/main..origin/feat/nerds-only-standalone-plugin
     git log --oneline --decorate origin/main..origin/feat/games-only-core
     ~~~
   - Update the baseline in this README only after verifying it. Keep the timeline audit file as historical evidence, not as a substitute for checking live branch tips.

2. **Freeze one cross-agent contract before host implementation proceeds.**
   - Treat workbench/nerds-only/PLUGIN-SDK.md on PR #45 as the authoritative host/bundle contract. The current SDK v1 methods are exactly security.unlock, security.lock, deviceStatus.getSnapshot, notes.list, notes.read and capabilities.get.
   - Confirm the request envelope (apiVersion, requestId, method, payload), string-serialized JSON reply, correlation by requestId, success/error envelope and all method-specific result shapes.
   - Confirm the availability vocabulary is exactly CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN and ERROR.
   - Record the exact SDK file SHA in the coordination thread when Agent 3 declares it frozen. Agent 2 must implement that version, not a remembered or independently invented provider protocol.
   - Any change to a method, payload, response shape, security rule or availability state requires an explicit Agent 1 decision and synchronized updates by the owners of the SDK, host and QA validator. Do not silently mutate v1; a breaking change requires a version change.

3. **Give each implementation agent a bounded, ordered task.**
   - Agent 2 owns only the Android core, Android source validator and HomeHost Android workflow. Agent 3 owns only the Nerds Only workbench/bundle and its dedicated workflow.
   - Send the appropriate playbook section and the relevant PR link to each agent. Require a reply identifying the exact branch/base/head SHA and the first bounded task before the agent begins a new implementation slice.
   - If Agent 2 needs a bundle/SDK change, Agent 2 reports the exact incompatibility to Agent 1 and Agent 3; Agent 2 does not edit workbench/nerds-only/**.
   - If Agent 3 needs host behaviour or an Android permission/capability, Agent 3 reports the required API/result to Agent 1 and Agent 2; Agent 3 does not add native Android privileges or host code.
   - Agent 4 owns the cross-PR integration validator. Agent 2 may invoke it from CI only after coordinating the dependency and workflow change; Agent 2 must not edit Agent 4's validator path.

4. **Maintain a live blocker ledger in PR #49.**
   - For every checkpoint record: branch, base SHA, head SHA, exact changed paths, implemented/UI-only/prototype status, tests and run links, failures, unresolved cross-agent dependencies, and the next bounded task.
   - A green workflow is evidence only for the steps that actually ran. Open its job list/log when a result is surprising; verify that the run's head SHA equals the PR head being reviewed.
   - Mark the old PR #46 provider branch as an architecture blocker until it is removed. Mark PR #45 as bundle-side work only until the host importer and WebView exist. Do not let either PR body, a debug APK or a static source check overstate the result.

5. **Review code and branch compatibility before accepting a handoff.**
   - Compare each changed file against its base and check for edits outside its ownership boundary.
   - Review manifest permissions/components, Gradle project dependencies, build flavours, archive/SDK formats, storage paths, host/bundle message names and test invocation paths as one connected system.
   - Inspect tests to see which behaviour they actually exercise. A string-presence validator does not prove archive extraction, signature verification, WebView isolation, key verification or a physical-device flow.
   - Ask for a narrow regression test whenever a review finds a specific defect. Do not silently repair another agent's implementation file.

6. **Use this dependency and merge sequence.**
   - First, Agent 3 freezes the bundle format and SDK v1 contract and makes the bundle-side tests green.
   - Second, Agent 2 implements the importer and native host against that frozen contract while retaining the standalone games core. Agent 2 must not wait for or invent a second bridge.
   - Third, Agent 4 runs the integration validator against a tree containing both the final bundle and final host changes. If the QA branch is not based on a combined tree, coordinate a temporary integration base or equivalent CI checkout; a validator run against only main or only one feature branch is not cross-PR acceptance.
   - Fourth, review failed-import/rollback behaviour, actual WebView restrictions, no-plugin games regression, release trust anchor and the final CI head SHAs. Only then decide whether PR #45 and #46 can be merged in dependency order. Do not mark the product shipped merely because the two PRs were merged.
   - If a branch needs rebasing or a contract correction, have its owner make the change on its own branch. Do not force-push or rewrite another agent's history.

7. **Keep the project and its history intact.**
   - Do not delete, rename or overwrite branches as part of the first-three-agent work.
   - Wait for Agent 5's verified preservation inventory and review it before any retirement proposal.
   - Update this README for accepted product/architecture/coordination rules. Route detailed dated milestone/test records to Agent 5's docs/PROGRESS.md; do not edit Agent 5's paths.
   - End each review with one specific blocker or acceptance decision, not a vague "looks good".

**Agent 1's completion condition:** the first three agents have clear non-overlapping tasks; the SDK is frozen and shared; all branch/PR claims are tied to live SHAs; the provider design is rejected; a combined host+bundle QA result exists; and no unreviewed work or branch history has been discarded.

#### Agent 2 — Android core, importer and in-app host (PR #46)

**Owned scope:** android/**, scripts/validate-source.py and .github/workflows/homehost-build.yml. The PR is currently feat/games-only-core. Preserve its valid games-only/settings work; replace the obsolete provider stub rather than throwing away the branch wholesale.

1. **Audit and classify the current PR before changing it.**
   - Keep the working arcade launcher, six game routes/engines, normal Settings hierarchy, SettingsNavigator back stack/state restoration, ordinary SettingsStore, Mochi/Little World routing that belongs in the core, and the Cuteness Lab flavour boundary.
   - Keep the Gradle cleanup that stops the core from depending on the legacy Nerds Only Gradle modules. Confirm android/settings.gradle.kts and android/app/build.gradle.kts still produce the Standard and Cuteness Lab variants without directly linking the old :device-status, :nerds-only-access, :nerds-only-jarvis or :nerds-only-mochi projects.
   - Before coding, make a checklist of every current PR #46 changed file. Preserve useful work in ArcadeActivity.java, SettingsActivity.java, SettingsCatalog.java, SettingsNavigator.java and SettingsStore.java; test it after the plugin changes.
   - Do not copy native dashboard modules back into the core app just to make a UI appear. The native workbench remains reference material while the web bundle becomes the UI.

2. **Remove the superseded cross-app bridge completely.**
   - Delete android/app/src/main/java/com/homehost/redmipad/NerdsOnlyBridgeProvider.java, NerdsOnlyBridgeContract.java and provider-specific tests.
   - Remove the <queries><package android:name="com.homehost.nerdsonly.plugin" /></queries> block from android/app/src/main/AndroidManifest.xml.
   - Remove the exported <provider>, its authority, and the READ_NERDS_ONLY_STATUS signature permission. Remove every package-launch or cross-package provider reference from Settings and tests.
   - Remove now-obsolete provider/permission-removal entries from android/app/src/mochiLab/AndroidManifest.xml; the Lab overlay should remove only permissions/services that really remain in the merged Standard manifest.
   - Search the entire owned Android/validator scope for NerdsOnlyBridgeProvider, NerdsOnlyBridgeContract, READ_NERDS_ONLY_STATUS, com.homehost.nerdsonly.plugin, provider authorities and getLaunchIntentForPackage. The only acceptable occurrence is a negative regression assertion or explanatory migration note; no runtime declaration or positive requirement may remain.
   - Do not replace the provider with a new external service, broadcast receiver, bound service, exported Activity or generic IPC endpoint. The plugin runs inside this app.

3. **Make ordinary Settings and Nerds Only a real in-app destination.**
   - Preserve the existing Settings landing page and category/detail/game routes. Add a distinct typed Nerds Only route in SettingsNavigator; support push, back, route restoration and state restoration just like the other routes.
   - Keep the Nerds Only row as the last destination in Settings. It must not launch another package or send the user to a browser.
   - Implement the no-plugin page in SettingsActivity: developer/beta-tester classification, clear statement that both a verified plugin and safety key are required, a Download control that truthfully says "Plugin not published yet" while no release URL/trust anchor exists, and an Import action that opens Android's document picker for a .hhplugin.
   - Use the Storage Access Framework (ACTION_OPEN_DOCUMENT with an openable file selection) and copy from the returned content URI through ContentResolver into a bounded private temporary file. Do not trust the filename, MIME type or .hhplugin extension as proof of authenticity. Handle picker cancellation, revoked URI access, unreadable files, process recreation and oversized input without crashing Settings.
   - Once imported, the Settings destination should display the verified plugin entry point in HomeHost. Keep distinct states for no plugin, importing/verifying, installed/ready, update rejected, and import failure. A failed import must leave the previously active plugin untouched.
   - Do not use the previous six-digit ordinary Settings PIN as the plugin safety key. Do not add a public first-launch "create your own safety key" bypass.

4. **Implement archive verification as a separate, testable layer before extraction.**
   - Create a small host-side package/class boundary (for example, PluginArchiveVerifier) that accepts a file plus a pinned trust configuration and returns a validated manifest/file inventory or a typed rejection. Keep parsing/verification out of the Activity.
   - Use the exact .hhplugin format in workbench/nerds-only/PLUGIN-SDK.md. Require manifest.json, the declared local entry point and META-INF/signature.json for a release archive. Reject development_preview for production installation.
   - Parse the manifest as UTF-8, enforce the canonical JSON byte representation (sorted keys, compact separators, exactly one trailing LF), validate the plugin identity/format, plugin ID, API version, minimum host version, entry point, audience, requiresSafetyKey=true, nativeCode=false, theme/workspace IDs, capability declarations and signingKeyId.
   - Pin only the Ed25519 public release key in the host. Never put a private signing key or owner safety-key verifier secret in the repository, asset bundle or test artifact. If the production public key is not yet supplied/approved, leave production import disabled; use generated test keys only in tests.
   - Verify the detached Ed25519 signature over the exact canonical manifest bytes. Require the signature key ID to match both the manifest and the host's pinned key ID. Reject an unknown key, missing key, invalid signature, malformed signature metadata, unsigned preview or any implicit trust downgrade.
   - Enforce the SDK archive limits before writing payload files: at most 128 payload files, at most 5 MiB per payload file, at most 20 MiB total uncompressed payload, bounded compression ratio (align the chosen limit with the bundle validator; use 200:1 unless the shared contract is deliberately amended), and reject ZIP bombs/oversized compressed or expanded input.
   - Reject duplicate entry names, duplicate manifest/signature entries, path aliases/collisions, absolute paths, . and .. path segments, backslashes, NULs, drive prefixes, path separator tricks, encrypted entries, symbolic links, non-regular entries, unexpected unlisted files and forbidden native/executable suffixes (.apk, .aar, .dex, .jar, .class, .so, .dll, .dylib, .exe, .bin, .pyc, .pyo).
   - Use a ZIP reader that exposes the entry metadata needed to identify symlinks/encryption; do not assume ZipInputStream alone proves an archive contains only regular files. Never extract a path before its normalized destination is proven to remain under the fresh staging root.
   - Compare the exact archive inventory to manifest.files: every payload file appears exactly once, every size matches, and the lowercase SHA-256 of every expanded payload matches. Reject missing, extra, duplicated, tampered or differently-cased/colliding paths.

5. **Stage, activate and roll back atomically.**
   - Keep plugin data under HomeHost internal app storage (filesDir/a private no-backup directory), never shared external storage or a world-readable location.
   - Copy validated files to a newly created version-specific staging directory. Re-check byte counts and hashes while copying. Do not extract over the active directory.
   - After complete verification, make the installed content read-only to the app's UI-serving path. Activate by an atomic same-filesystem directory rename or a small atomic active-version pointer update; do not expose a half-written directory.
   - Keep one last-known-good version until the candidate has opened successfully and passed initial runtime validation. On any import, disk-full, permission, parse, startup or activation failure, keep/restore the previous version and show a useful safe error.
   - Clean abandoned staging directories on next startup without touching the active version or rollback copy. Add version/update tests, including a failed second import while a good plugin is already installed.

6. **Host the verified UI in a restricted WebView.**
   - Add only the AndroidX WebKit dependency needed for WebViewAssetLoader and WebViewCompat.addWebMessageListener; pin a compatible version and keep dependency scope limited to the host module.
   - Serve only the active verified directory through WebViewAssetLoader at the fixed local origin https://appassets.androidplatform.net/plugins/nerds-only/. Do not use file://, content://, a remote URL or a general-purpose local file server.
   - Enable JavaScript only after an installed bundle has passed verification and only for the exact trusted entry path. Do not enable broad addJavascriptInterface.
   - Disable file access, content access, universal access from file URLs, mixed content, multiple windows/popups, downloads and untrusted navigation. Disable DOM storage unless a future, separately reviewed SDK version requires it.
   - Intercept every navigation/request that could leave the exact trusted origin/path; block external URLs, intent:, file:, content:, custom schemes, unknown appassets paths, popups and downloads. Apply a CSP that permits local scripts/styles/assets only and sets connect-src, frame-src, object-src, base-uri and form-action to 'none'.
   - Add WebViewCompat.addWebMessageListener with object name HomeHostPlugin and the exact trusted appassets origin. For every message require isForMainFrame == true and exact sourceOrigin; reject messages from any other frame/origin.
   - Clear the plugin unlock session and destroy/lock the WebView on explicit lock, leaving Nerds Only, configured inactivity timeout, Activity stop/background timeout or process teardown. Never keep a live key or unlocked state in a saved Bundle, preferences or WebView local storage.

7. **Implement the SDK v1 bridge as a narrow allow-list.**
   - Parse the received message as a JSON object. Enforce apiVersion == 1, a non-empty bounded requestId, one exact method name and a JSON-object payload. Reject malformed, unknown, oversized, duplicate/replayed-in-session or unauthorized messages safely. Return a JSON string using JavaScriptReplyProxy.postMessage; the bundle must receive a string in event.data.
   - Implement only the six v1 methods:
     - security.unlock: accept the key only in the request payload, validate against a host-owned salted verifier with constant-time comparison, rate-limit failures in native code, fail closed if the verifier is not provisioned, and return only {unlocked:true} on success. Never return a verifier, key hint or comparison detail.
     - security.lock: clear the session immediately and return {locked:true}.
     - deviceStatus.getSnapshot: return the immutable status snapshot directly, preserving truthful availability, source, observation timestamp and report shape. Use UNAVAILABLE/UNKNOWN when the host has no live source; never invent a current device or zero value.
     - notes.list: return {notes: Report<NoteMetadata[]>, selected_source_count: Report<number>}. Port only the existing owner-granted, read-only folder flow where it is compatible; expose metadata only, not note bodies. If no approved source is available, return a truthful non-CURRENT report.
     - notes.read: accept only an opaque host-issued noteId, re-check the current owner-granted source before reading, and return text only when availability is CURRENT. A client-supplied path or arbitrary URI must never be accepted as the ID.
     - capabilities.get: report each capability with id, label, availability, source and optional safe detail; missing/unimplemented capabilities are UNKNOWN or UNAVAILABLE, never success.
   - All non-security methods require an unlocked plugin session. Do not expose generic command execution, filesystem browsing, camera, microphone, remote input, file transfer, messaging, calls, pairing or account-token methods in v1.
   - Keep every method's exact result shape, including the nested notes.list.data.notes.availability path. Agent 2 must not flatten or rename SDK fields to suit the Android implementation.

8. **Replace the old positive provider validator with meaningful regression checks.**
   - In scripts/validate-source.py, remove checks that require a standalone plugin, external package query, provider class, provider authority or signature permission. Remove checks that only pass because the old model exists.
   - Add checks for the Settings route/page, truthful unpublished download state, document-picker import route, production rejection of unsigned previews, host-pinned Ed25519 trust, canonical manifest/hash/size/path checks, private staging/atomic activation/rollback, exact WebView origin/main-frame listener/CSP settings and all six SDK v1 method names.
   - Add negative assertions for every obsolete provider/package/launcher identifier. Avoid brittle string-only checks where a JVM/unit test can exercise the behaviour.
   - Add focused JVM tests for route/state handling, archive limits, path traversal/duplicates, malformed/non-canonical manifest, unknown/wrong key, bad signature, tampered file, forbidden payload, unsupported API version, malformed bridge message, pre-unlock denial, safety-key failure/rate limit, Notes ID mismatch/revoked grant, and failed-update rollback.
   - Add Android instrumentation/device checks for WebView origin/main-frame handling, JavaScriptReplyProxy string serialization, navigation blocking, lock lifecycle and document-picker import. If instrumentation cannot be run in CI, mark it NOT RUN and provide the exact manual test steps.

9. **Wire CI to the actual checks and protect the six-game baseline.**
   - .github/workflows/homehost-build.yml must run source validators, the Standard and Cuteness Lab JVM test tasks, and both APK assembly tasks against the final code. Do not remove the six-game or Mochi voice tests to get a green build.
   - Add the Agent 4 contract validator invocation only after its exact path is present in the checked-out tree and Agent 4 confirms its CLI. Do not duplicate or take ownership of Agent 4's validator.
   - Ensure the validator executes before the Gradle build, so a stale architecture assertion fails with an actionable message rather than hiding behind a later step.
   - Test both flavours: Standard contains the six games and no experimental device-host services/permissions; Cuteness Lab remains the local/offline voice test flavour and does not inherit removed plugin/provider/service components.
   - Run the complete workflow on the final pushed PR head, then check that the run's head SHA equals the new PR head.

10. **Complete the PR handoff.**
    - List every retained file/feature and every removed provider artifact.
    - Report importer/verifier/staging/WebView/bridge classes and exact paths.
    - Report every test command and CI run URL with the commit SHA; mark unrun physical/WebView/release-signing cases honestly.
    - Keep PR #46 draft until bundle+host integration passes the joint QA gate and the no-plugin six-game regression passes.

**Current PR #46 correction required before feature work can be called complete:** its changed files currently add NerdsOnlyBridgeProvider.java and NerdsOnlyBridgeContract.java, declare the provider/package query/signature permission in the manifest, and contain positive provider assertions in scripts/validate-source.py. Remove that design; do not discard the valid Settings/Gradle/core cleanup around it.

#### Agent 3 — Nerds Only bundle, UI and release packaging (PR #45)

**Owned scope:** workbench/nerds-only/** and .github/workflows/nerds-only-workbench-ci.yml. Build on the existing native theme/reference work and current bundle; do not move host implementation into the workbench or make a standalone APK.

1. **Inventory and preserve the material already present.**
   - Read PLUGIN-SDK.md, PLUGIN-CONTRACT.md, INTEGRATION.md, the bundle source, the native J.A.R.V.I.S. and Mochi theme Activities, and the existing builder/validator/tests before editing.
   - Preserve the six workspace identities CORE, NODES, DATA, NOTES, COMMS and SYSTEMS, the J.A.R.V.I.S. high-tech visual direction, the warm Mochi direction, the developer/beta-tester classification, the safety-key gate and all roadmap capability requirements.
   - Treat the old native theme/access modules as reference implementations until their useful presentation/behaviour is ported and reviewed. Do not delete them simply because the browser bundle now exists.
   - The user-facing delivery is only a signed .hhplugin. The workflow's preview-debug.apk is a developer-only native visual reference harness, never a plugin download or a second app.

2. **Keep one exact SDK source of truth.**
   - PLUGIN-SDK.md is authoritative for the archive format, signature, host origin, listener name, messages, method names, payloads, response shapes and safety-key rules. Keep PLUGIN-CONTRACT.md and INTEGRATION.md as summaries that link to it; do not let them define different APIs.
   - Freeze v1 to these six methods only: security.unlock, security.lock, deviceStatus.getSnapshot, notes.list, notes.read, capabilities.get.
   - Requests contain {apiVersion:1, requestId, method, payload}. Responses are serialized JSON strings with {requestId, ok:true, data} or {requestId, ok:false, code, message}. The JavaScript listener must parse event.data with JSON.parse before reading fields and resolve only the matching pending requestId.
   - Never assume postMessage returns a native result synchronously. Add request timeout/error handling and clear pending requests on lock/navigation.
   - The safety key is collected by the bundle UI but validated by the native host. Do not store it, compare it, encode a default value or treat a local JavaScript boolean as proof of unlock.

3. **Finish and harden the single-page bundle UI.**
   - Keep the entry point at bundle/index.html, local styles under bundle/styles/, and the single local application script under bundle/scripts/app.js unless there is a concrete reason to split source files.
   - Make the first-use screen clearly say "Developers & Beta Testers Only", explain that both a verified plugin and safety key are required, and show the lock/access state honestly.
   - The six workspaces must remain present in both themes with the same content/API behaviour. Changing from J.A.R.V.I.S. to Mochi changes presentation only, not permissions or capability access.
   - Keep all host-derived values tied to their SDK reports. Start unknown; render CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN and ERROR distinctly. Missing telemetry must not become "online", zero devices, empty-success or a completed transfer.
   - Fix the current SYSTEMS Notes-status lookup: notes.list returns data.notes as a Report<NoteMetadata[]> and data.selected_source_count as a separate report. The UI must read the nested state.notes.notes.availability (and the nested report's other fields), not state.notes.availability.
   - For notes.list, render only returned metadata. For notes.read, compare the returned noteId to the requested ID and display text only when availability === "CURRENT"; render all other results as unavailable and never reuse stale note text.
   - Audit every innerHTML template. Any host-supplied title, label, detail, ID, filename or error text interpolated into markup must pass a context-appropriate escape function; dynamic attributes such as data-note-read must be escaped too. Prefer DOM nodes plus textContent for untrusted content. Do not use innerHTML to insert note bodies.
   - Keep the lock action visible and reliable. Clear the key input after submission, do not log it, do not persist it, and switch the UI back to locked state immediately when lock is requested. Reflect host rejection/rate limiting without revealing whether a particular key fragment was correct.
   - Ensure touch targets, focus state, text scaling, keyboard navigation, contrast, narrow-phone/tablet layouts and reduced-motion behaviour remain usable in both themes.

4. **Keep the web bundle local and constrained.**
   - Ship only the manifest plus HTML/CSS/JavaScript and local static assets/fonts. Do not add remote fonts, analytics, telemetry, CDNs, iframes, fetch, XMLHttpRequest, WebSocket, EventSource, dynamic imports, eval, new Function, inline event handlers or remote script/style references.
   - Keep the local CSP in the HTML entry point: local scripts/styles only; connect-src 'none', frame-src 'none', object-src 'none', base-uri 'none', form-action 'none'. Keep all asset URLs relative to the bundle entry point.
   - Do not add a generic bridge helper that sends arbitrary method names. The client API helper must enforce the six-method allow-list, request shape, request IDs, pending-request correlation and JSON-string response parsing.
   - Keep host capabilities informational and read-only in v1. A visually present future workspace is not permission to initiate an operation that the host has not exposed.

5. **Make the manifest and .hhplugin deterministic and verifiable.**
   - Use workbench/nerds-only/bundle/manifest.template.json as the source template. Require the fixed plugin identity/format, plugin ID nerds-only, host API v1, minimum host version, index.html entry point, audience, requiresSafetyKey=true, nativeCode=false, both themes, all six workspace IDs, requested capabilities, distribution marker, signing key ID and sorted file records.
   - Canonicalise manifest JSON as UTF-8 with lexically sorted keys, compact separators and exactly one trailing LF. Every payload file record contains its normalized relative path, exact sizeBytes and lowercase SHA-256.
   - Use the existing scripts/build-plugin-bundle.py as the primary deterministic packager. Preserve explicit modes: --dev-unsigned for development/CI previews, or --private-key plus --key-id for signed release builds. Never silently default to unsigned output.
   - Release signing is Ed25519 over the exact canonical manifest bytes. Private release keys must stay outside Git and outside the ZIP; CI tests should generate ephemeral keys. META-INF/signature.json contains only the declared algorithm, key ID and Base64 signature.
   - The production host must reject development_preview, unknown key IDs, a missing signature or any signature/hash mismatch. A successful local preview validation does not make the preview installable or publishable.

6. **Strengthen source and archive validation.**
   - Keep scripts/validate-plugin-bundle.py checking the source tree for required files, manifest semantics, all six workspace IDs, both theme IDs, local-only CSP/content, six SDK methods, no dynamic/network code, escaped dynamic text, safe paths and size limits.
   - Keep archive validation independent from source validation. Inspect the ZIP actually produced; check exact inventory, duplicate/extra/missing paths, canonical manifest/signature metadata, trusted key ID, Ed25519 signature, per-file size/SHA-256, file count, total expansion, compression ratio, path traversal/absolute/backslash/collision rules, encrypted/symlink/non-regular entries and forbidden executable/native suffixes.
   - Do not use only happy-path tests. Extend tests/test_plugin_bundle.py with negative cases for tampered manifest, tampered UI payload, bad/missing/wrong signing key, malformed signature JSON, non-canonical JSON, duplicate ZIP entries, traversal/absolute/backslash paths, excessive file count/size/ratio, unexpected files and .apk/.dex/.so/other executable payloads.
   - Add JavaScript tests or deterministic fixtures for request correlation, serialized-string event.data, malformed response, timeout, Notes wrapper shape, note ID mismatch, key clearing, hostile host text and both theme/workspace navigation.
   - Ensure a development preview can pass the development validator but is always rejected under production-trust mode. Test that distinction explicitly.

7. **Make the workbench workflow prove the bundle it uploads.**
   - .github/workflows/nerds-only-workbench-ci.yml must run source validation, deterministic preview build, packed-archive validation and all signature/tamper/hostile-ZIP tests.
   - Keep the preserved native reference-module tests/builds if they remain useful; label the uploaded preview-debug.apk as a developer-only visual reference harness and keep it separate from the .hhplugin artifact.
   - Do not place a real release private key in GitHub workflow YAML, repository files, artifacts or logs. A release job may be configured later with an approved secret; until then, CI builds only an unsigned development preview.
   - Report the exact archive path, archive size/hash, manifest identity, validator command and workflow run SHA. Mark production signature/public-key pinning and end-to-end import as pending until Agent 2 verifies them.

8. **Finish with the native host and QA owners, not in isolation.**
   - Send Agent 2 the frozen SDK SHA and a method-by-method response fixture or test vector. Resolve any discrepancy before either side changes field names.
   - Send Agent 4 the exact SDK SHA, expected bundle inventory, archive validator command and test list. Ask Agent 4 to validate the combined host+bundle branch, not the bundle alone.
   - Keep PR #45 draft until the bundle CI is green, the Notes-state mismatch is fixed, the SDK and host use the same exact shapes, and combined QA has no contract blocker.

**Current PR #45 correction required:** the bundle's current SYSTEMS renderer reads the Notes availability from the outer state.notes object, but the SDK wraps the report under state.notes.notes. Fix this together with a regression fixture. The existing plugin CI success proves the bundle/reference workflow ran; it does not prove HomeHost can import, verify, activate or execute the bundle.


### Required agent handoff format

Every agent posts in the merger coordination PR using this structure:

1. **Identity:** `Agent N — workstream`.
2. **Source:** branch name and exact base/head commit SHA.
3. **Changed paths:** exact file list; clearly mark read-only audit paths.
4. **What exists:** implementation behaviour and entry points verified in source, not just intended behaviour.
5. **Decisions:** important choices, rejected alternatives and unresolved conflicts.
6. **Verification:** exact commands, CI run links, commit SHA and pass/fail results.
7. **Gaps:** unfinished, untested, device-dependent, security-sensitive or externally blocked work.
8. **Handoff:** the next bounded task and the dependency/agent that must receive it.

Every statement must be labelled accurately as implemented, staged, prototype, planned or unverified. A test that was not run must be marked **NOT RUN**; a UI without a working service must be marked **UI ONLY**. Do not claim completion based only on a successful compile.

### Task routing for additional agents

When helper agents become available (Agent 6 onward, or bot11, bot12 and later), Agent 1 gives each one **one bounded task** with: a clear objective, one non-overlapping path set, a known base branch/SHA, a deliverable, and an acceptance command or review criterion. The new agent must first read this README, the charter, the progress log, the preservation inventory and the relevant owning PR; then post its identity and plan before editing.

An agent must not broaden its task, change another agent's path, merge its own work into `main`, delete branches or mark an item complete without review. New findings and owner decisions are reported to Agent 1 for the authoritative documentation update.

### Conflict resolution and merge rules

1. **Owner decisions outrank branch assumptions.** New user instructions go to Agent 1 and are recorded in the coordination thread and this README when accepted.
2. **Preserve, then improve.** Compare competing implementations. Keep the more complete, secure and tested version; combine complementary behaviour. Never choose a newer branch merely because its timestamp or commit count is larger.
3. **Prove compatibility.** Check changed-file ownership, public interfaces, Android manifest/Gradle dependencies, plugin SDK/host contracts, data formats, tests and CI together.
4. **No false green.** Unit/static/CI success is not physical-device, WebView-security, production-signing or network acceptance.
5. **Merge in dependency order.** Host/plugin work must agree on the same contract. Do not mark either implementation complete until joint acceptance is green.
6. **Preserve every unique contribution.** Before retiring a branch, compare it with the intended merge base and record or port every useful unique commit/file. Closing or deleting a branch is not permission to discard work.
7. **Clean up last.** Remove obsolete branches only after the preservation inventory confirms their useful changes are merged, superseded or deliberately rejected with a reason. Never delete the only copy of unfinished work.
8. **Keep one source of truth.** Update this README for product/architecture and swarm rules; update the charter for requirements; append to the progress log for dated events and verification; use the acceptance document for test gates.

### Documentation and coordination links

- [Product charter](docs/PRODUCT-CHARTER.md) — authoritative requirements and product boundaries.
- [Progress log](docs/PROGRESS.md) — chronological decisions, goal state, test evidence and next work.
- [Documentation index](docs/README.md) — architecture, six game specs, companion and audio documents.
- [Nerds Only SDK and integration work](https://github.com/partha-0212/HomeHost/pull/45) — detailed plugin bundle and API contract while the draft remains under review.
- [Cross-PR acceptance and QA plan](https://github.com/partha-0212/HomeHost/pull/47) — integration matrix and security checks while the draft remains under review.
- **Project preservation inventory:** Agent 5 must add `docs/PROJECT-PRESERVATION-INVENTORY.md` and link it here before branch cleanup begins.

---

**Working rule:** finish the whole project without silently shrinking it. Prefer one coherent, tested implementation over parallel drafts, preserve the most advanced verified work, keep experimental systems isolated until their acceptance gates pass, and record every important owner decision and handoff through Agent 1.
