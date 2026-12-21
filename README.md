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
| **Agent 6 — arcade resources and audio QA** | Verify all six game modules against their specs; reconcile source-vs-runtime resource records; maintain provenance/licences; add a six-game evidence matrix and reproducible asset-validator tests. Report Android source defects to Agent 2 rather than editing game code. | `assets/games/**`, game-specific `assets/audio/**`, `docs/architecture/GAME-*.md`, `docs/audio/**`, `scripts/validate-game-assets.py`, `scripts/tests/test_validate_game_assets.py`, `docs/architecture/GAME-ACCEPTANCE-MATRIX.md`, `.github/workflows/game-layer-validation.yml`. No `android/**`, `scripts/validate-source.py` or root README edits. |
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


### Phase 2 execution playbooks: Agents 4–6

#### Agent 4 — cross-PR integration QA (PR #47)

**Owned scope:** docs/NERDS-ONLY-INTEGRATION-ACCEPTANCE.md and integration-tests/validate-nerds-only-contract.py. Agent 4 owns the acceptance specification and static integration gate only. Agent 4 does not edit Android implementation, bundle implementation, Agent 2/3 validators or either implementation workflow.

1. **Inspect the host and bundle at their actual current revisions before changing the QA contract.**
   - Read the entire workbench/nerds-only/PLUGIN-SDK.md on Agent 3's current PR #45 head; read the bundle manifest, HTML, JavaScript, builder, archive validator and bundle tests.
   - Read Agent 2's complete PR #46 changed-file list and patch, including Settings route classes, app and flavour manifests, Gradle configuration, importer/bridge sources, tests and scripts/validate-source.py.
   - Read the authoritative merger README and Agent 5's current product/progress draft. Do not copy the obsolete five-agent numbering from the first draft of the acceptance document.
   - Record the exact PR base/head SHAs in the acceptance doc or handoff. Do not run the final validator against a mixed checkout and then describe it as one branch's CI result.

2. **Correct the document's ownership and decision record.**
   - The top of docs/NERDS-ONLY-INTEGRATION-ACCEPTANCE.md currently labels the plan as owned by the old Agent 3 QA workstream and its workstream table contains the old assignment: Agent 1 host, Agent 2 bundle, Agent 3 QA, Agent 4 project docs and Agent 5 preservation.
   - Replace that historical assignment with the active map: Agent 1 merger lead; Agent 2 Android host/core; Agent 3 plugin bundle; Agent 4 integration QA; Agent 5 product records/preservation inventory; Agent 6 game/resource QA; Agents 7–10 retain their README assignments.
   - Keep historical comments and earlier decisions traceable, but explicitly state that old Agent labels and the external provider proposal were superseded by the current ten-agent assignment and the imported in-app plugin architecture.
   - Keep the acceptance doc as a test plan and evidence record. It must not claim that code, cryptography, WebView or device tests passed unless the exact test ran against the stated commit.

3. **Understand and preserve the current validator's useful coverage.**
   - The current integration-tests/validate-nerds-only-contract.py already checks that the SDK contains the six v1 method names and availability vocabulary; the manifest preserves plugin identity, safety-key requirement, no-native-code flag, themes, six workspace IDs and planned capability IDs; the bundle sends allow-listed messages and parses the serialized JSON string in event.data; the bundle has local-only network/CSP restrictions; and the core source contains WebViewAssetLoader, HomeHostPlugin WebMessageListener, origin/main-frame checks, JavaScriptReplyProxy, the six method names, status values, signature/hash/ZIP/staging/activation tokens, Settings import/download states and absence of old sidecar identifiers.
   - Preserve those checks. Improve them where semantics can be checked from source or a small fixture, but do not turn the script into a copy of either implementation's source validator.
   - The existing validator is intentionally static. Its presence does not prove that its assumptions match the runtime or that it ran in CI.

4. **Strengthen exact SDK v1 contract checks.**
   - Read the SDK and assert the exact six method names and exact API version; reject unexpected method declarations in the plugin client and host allow-list.
   - Check the request envelope fields: apiVersion, requestId, method and payload. Check success and error envelopes, request correlation, malformed JSON handling and bounded request/message input.
   - Check the bundle listener parses event.data as a JSON string, resolves only the matching requestId, removes completed pending requests and handles timeout/error/unknown request IDs without leaving requests hanging.
   - Add method-specific result checks rather than merely searching for field names:
     - security.unlock returns only unlocked=true on success; no key or verifier is returned.
     - security.lock returns locked=true and clears the session.
     - deviceStatus.getSnapshot returns the immutable snapshot with truthful availability/report structure.
     - notes.list wraps the notes report under data.notes and includes selected_source_count separately.
     - notes.read is bound to an opaque noteId; returned noteId must match; only CURRENT may include readable text.
     - capabilities.get returns an explicit capabilities array; a missing capability is never inferred to be available.
   - Check the exact CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN and ERROR vocabulary. Reject aliases or fabricated empty/current states.
   - Check both sides use the same field nesting. In particular, the notes.list availability path is data.notes.availability in the SDK response; the UI must not flatten it to data.availability.

5. **Strengthen bundle and manifest integration checks without duplicating Agent 3's archive verifier.**
   - Confirm the manifest template preserves pluginId, format/version, hostApiVersion, minimum host compatibility, index.html entry point, developer/beta-tester audience, requiresSafetyKey=true, nativeCode=false, signing key identity, sorted file records, both theme IDs, all six workspace IDs and the complete planned capability catalogue.
   - Confirm the HTML uses the fixed local CSP and local files only; scan all bundle HTML/JavaScript/CSS for remote URLs, fetch/XHR/WebSocket/EventSource, iframe, dynamic imports, eval, new Function and inline event handlers.
   - Confirm the application JavaScript sends only the SDK v1 allow-list and never performs local key verification, persists the safety key or exposes host data through unescaped HTML.
   - Invoke Agent 3's source validator, archive validator and hostile-archive/signature tests as separate commands when that branch is available. The integration validator should confirm these tools and required paths exist; Agent 3 owns their implementation and detailed cryptographic tests.

6. **Strengthen host integration checks against real files and all relevant manifests.**
   - Inspect the actual implementation paths under android/app/src/main and the merged Standard/Cuteness Lab manifest configuration. Do not limit review to a single manifest if flavour overlays can add/remove permissions or providers.
   - Confirm WebViewAssetLoader serves only the verified private plugin directory at the fixed appassets origin; the listener is named HomeHostPlugin and is registered for the exact trusted origin; messages are accepted only from the main frame and trusted origin; replies use JavaScriptReplyProxy serialized JSON strings.
   - Confirm navigation, file/content access, mixed content, popups, external URLs, arbitrary JavaScript bridges and DOM/local storage are blocked or disabled as required by the SDK.
   - Confirm the host has one explicit allow-list for the six methods and denies every other method. Do not accept a generic dispatcher merely because all six strings appear somewhere in the project.
   - Confirm host checks enforce Ed25519 with a pinned public-key ID, canonical manifest bytes, exact file inventory, SHA-256, file/count/expansion limits, hostile ZIP paths and forbidden executable/native payloads.
   - Confirm import writes into fresh app-private staging, validates before activation, atomically switches the active bundle and keeps the last known-good version on every failed update.
   - Confirm the native safety-key verifier is owner-provisioned, fails closed when absent, rate-limits attempts and does not return secrets to the bundle.
   - Confirm no-plugin, rejected-plugin and incompatible-plugin states leave all six games and ordinary Settings usable.
   - Treat string/token checks as guardrails only. Use unit or instrumentation tests for behaviour wherever possible.

7. **Make the validator fail for the known bad architecture and pass only on a combined implementation tree.**
   - The validator must fail on the old main snapshot because the plugin host is not yet integrated, and it must fail on Agent 2's current provider-shaped branch because the provider/package/permission model is expressly forbidden.
   - Test it separately against the bundle-only branch, host-only branch and a temporary combined tree. Record which conditions fail on each and why. A failure on an intentionally incomplete branch is expected; hiding that failure or weakening the check is not acceptable.
   - Use a combined checkout with both implementation changes present at exact recorded SHAs. A validator run on main, PR #45 alone or PR #46 alone is not an integrated pass.
   - The current script performs broad token checks. Add focused checks for response shapes, lifecycle/lock semantics, host origin restrictions, manifest flavour declarations and method authorization, but do not claim that static checks prove runtime cryptography or WebView isolation.

8. **Define the test matrix by level and report each level independently.**
   - Static source/contract: validator invocation, SDK shape, manifest/bridge/UI compatibility, obsolete architecture identifiers and no-plugin Settings/game fallback.
   - Bundle cryptography/archive: deterministic archive build, canonical manifest, correct/wrong Ed25519 key, tampered signature, tampered payload, duplicate entries, traversal/absolute/backslash paths, symlink/encrypted entry, too many files, excessive file/expansion ratio, unknown/unlisted payload and forbidden native executable. Agent 3 owns the detailed tests.
   - Android host unit tests: importer limits, manifest parsing, signature/key rejection, bridge envelopes/authorization, report states, Notes ID/grant checks, safety-key rate limit, failed-update rollback and version compatibility. Agent 2 owns these tests.
   - WebView/instrumentation: trusted main frame versus subframe/foreign origin, blocked external navigation and popup, file/content access disabled, JavaScriptReplyProxy string round-trip, lock on navigation/timeout/background and no-plugin/rejected-import flow. Coordinate exact cases with Agent 2.
   - Physical acceptance: original Redmi Pad and Samsung Galaxy M06 5G, both relevant app flavours, import/launch/lock/update/rollback, accessibility, layout and lifecycle. Mark NOT RUN until performed on hardware.

9. **Do not let a passing static validator remain invisible to CI.**
   - PR #47 owns only the acceptance document and validator. Do not edit .github/workflows/homehost-build.yml or Agent 2's script.
   - Give Agent 2 the exact invocation, required working directory and expected exit semantics. Ask Agent 2 to call python3 integration-tests/validate-nerds-only-contract.py from the repository root after the validator is available in the integration checkout.
   - If PR #47 has not yet entered the base branch, either run it from a deterministic combined checkout that includes the exact PR #47 commit or coordinate the safe merge order with Agent 1. Do not claim the Android workflow executed it when the workflow logs show it did not.
   - A green Android workflow that runs only scripts/validate-source.py is not evidence for this validator. Record the workflow run SHA and inspect its job steps/logs to prove the integration command actually ran.
   - Agent 4 must not modify Agent 2's workflow to make the result green; report the required CI handoff and let the workflow owner implement it.

10. **Complete the QA handoff.**
    - Report the exact PR #47 base/head SHA, both owned paths, validator line count/version, exact commands, per-branch pass/fail counts, and the combined tree's source SHAs.
    - List every positive check, every known blind spot and every test that is NOT RUN.
    - Give Agent 1 one explicit decision: ACCEPTED STATIC CONTRACT / BLOCKED BY HOST / BLOCKED BY BUNDLE / BLOCKED BY TEST WIRING.
    - Keep the end-to-end product gate blocked until the implementation and runtime tests pass; do not declare Nerds Only shipped.

#### Agent 5 — product records and preservation inventory (PR #48)

**Owned scope:** docs/PRODUCT-CHARTER.md, docs/PROGRESS.md and docs/PROJECT-PRESERVATION-INVENTORY.md. Agent 5 must not edit README.md; Agent 1 owns the root README on PR #49. The current PR #48 already contains charter/progress changes; preserve them and add the missing inventory rather than restarting from main.

1. **Refresh the evidence baseline before editing records.**
   - Fetch the live main SHA, PR #48 base/head SHA, all 59 historical branch tips from the latest branch listing, and all active PR base/head SHAs. The earlier 59-branch list in the PR conversation is a snapshot, not permanent truth.
   - Read the entire current main docs/PRODUCT-CHARTER.md and docs/PROGRESS.md, then compare the PR #48 versions against them. Also read the merger README, the current PR #45–#49 descriptions/comments, the top-level repository tree and the active implementation source for any statement being repeated.
   - Do not update a product claim solely because a prior README or a previous progress paragraph says it is true. Verify the relevant source/manifest/test/workflow or label it historical, prototype, staged, planned, unverified or NOT RUN.
   - Preserve the exact base/head SHAs and audit timestamp in docs/PROJECT-PRESERVATION-INVENTORY.md.

2. **Reconcile the Product Charter without shrinking the product.**
   - Keep HomeHost/Mochi Hub as one complete game-first Android application with six independent native games and one ordinary Settings hierarchy.
   - Keep the final Nerds Only Settings destination and the approved in-app imported signed .hhplugin architecture: Developer & Beta Tester Access before import; verified plugin AND safety key required; no second APK/package/launcher/provider; host-controlled signature, archive, storage, WebView, permissions and native API.
   - Preserve both Nerds Only themes (J.A.R.V.I.S. and warm Mochi Mode), all six workspaces (CORE, NODES, DATA, NOTES, COMMS, SYSTEMS) and every approved future capability. Packaging changes delivery; they do not delete the camera, monitoring, device pairing, storage, transfers, messaging, notes, calls, diagnostics or third-device portal roadmap.
   - Preserve the Mochi seven-character cast, home presence/invitation and shared game entrance behaviour; Little World remains a React Native preview until persistent pet behaviour and interaction are implemented and accepted.
   - Preserve the Kiki / Kitten TTS Mini 0.8 offline pre-generated voice experiment as a separate Cuteness Lab flavour. Do not claim live TTS, runtime inference, LLM, microphone capture or STT.
   - Preserve Remote Control Lab as an isolated two-phone prototype and Remote Access Foundation as staged security/protocol/Worker source until runtime integration, deployment, secrets and device acceptance are verified.
   - Keep the quality constraints: native games; offline gameplay; local saves; TalkBack/focus/large text/reduced motion; audio bus/focus/lifecycle rules; explicit user consent and host-owned permissions; no secrets in Git; no false current device/notes/capability states.
   - Check that the definitions of done are measurable and distinguish source exists, unit/static tests pass, integrated, physical-device verified and production released.

3. **Correct the current-control section and agent ownership references in docs/PROGRESS.md.**
   - The PR #48 draft's top current-control section correctly describes the pre-pivot main snapshot and active #45/#46 drafts, but its early workstream table still contains older five-agent labels: Agent 1 host, Agent 2 bundle, Agent 3 integration, Agent 4 whole-project documentation. Replace these with the authoritative current allocation: Agent 1 merger/README; Agent 2 Android host/core; Agent 3 bundle; Agent 4 integration QA; Agent 5 project records/preservation; Agent 6 game/resource QA; Agents 7–10 as the merger README defines.
   - Audit the top-level current milestone, current product state, existing connected-backend claims, first-run integration, release-signing boundary and physical-acceptance text against the actual main tree and merged PR history. Separate capabilities that are integrated on pre-pivot main from the work being built in draft PRs.
   - Reconcile stale queued/in-progress labels for goals whose later append-only entries document implementation. Do not rewrite historical dated entries or silently change the meaning of old decisions. Add a dated status-reconciliation entry explaining the discrepancy and link each corrected status to its evidence.
   - Preserve the chronological log as append-only. Correct summaries/current-control tables and add a new dated entry; do not delete failed attempts, earlier architecture proposals or the reasoning that led to the in-app .hhplugin pivot.
   - Record exactly which CI runs prove which steps. A successful source validator, unit test or APK build is not physical-device acceptance, release-signing acceptance or production deployment.

4. **Build docs/PROJECT-PRESERVATION-INVENTORY.md as a real inventory, not a branch-name dump.**
   - Begin with audit timestamp, repository, current main SHA, branch-list timestamp, total live branch count, PR count and methodology. Refresh all values immediately before publishing.
   - List every current top-level directory and important root-level build/config file. For each, describe what it contains, whether it is production source, documentation, asset/provenance material, test harness, prototype, staged foundation or generated output, and who owns it in the active ten-agent map.
   - Inventory every live branch, including those without an open PR. For each row record: branch name, full head SHA, base ref or merge-base SHA, whether it has an associated PR, PR number/state if any, number of commits unique to the compared base, changed-file count, unique paths or a link to a detailed path listing, unique behaviour/assets/docs, overlap/supersession relationship, and preservation decision.
   - For PR branches use the PR's actual base ref/base SHA and head SHA; for a branch without a PR compare its merge-base with the freshly fetched main SHA. Do not assume all branches were created from current main.
   - Use git merge-base, git rev-list, git log and git diff rather than timestamps or commit counts alone:
     ~~~bash
     git fetch origin --prune
     git branch -r --no-merged origin/main
     git merge-base origin/main origin/BRANCH_NAME
     git rev-list --count origin/main..origin/BRANCH_NAME
     git log --oneline --decorate origin/main..origin/BRANCH_NAME
     git diff --stat origin/main...origin/BRANCH_NAME
     git diff --name-status origin/main...origin/BRANCH_NAME
     ~~~
     Replace BRANCH_NAME per branch and use the PR's real base when it differs from main. A branch can contain unique commits even when its final files are similar to main; inspect the patch before marking it superseded.
   - Inventory all PRs #1–#49 present at this audit, not just open PRs. Record title, state/merged status, head branch/head SHA/base SHA, exact changed paths, conflicts/overlap, unique work carried into later PRs, dependencies and actual acceptance. Explicitly trace closed-unmerged work that was later preserved in other merges (for example the Mochi cast, Little World, Kiki and consolidation streams); never infer discard from closed/unmerged status.
   - Add a project workstream table for: source-first migration; six native games; ordinary Settings; Mochi cast/home/game companion; Little World; Kiki voice lab; Soft Arcade audio; Nerds Only legacy native reference modules; new .hhplugin bundle/host; browser portal; Remote Control Lab; Remote Access Foundation/Worker; and theme/game resource libraries.
   - For every workstream mark source integration, test/CI evidence, runtime status, physical acceptance, release/deployment status and next owner/dependency. Distinguish integrated, prototype, staged, planned, blocked and unverified.
   - Preserve concrete unique items, not only branches: unique source/classes, assets and licences, manifests/hashes, scripts/validators, workflow definitions, docs/specs, tests, build configuration, and any unmerged feature behaviour. Link each unique item to its branch/commit/path and state whether it is already preserved on main, needs porting, is redundant, or needs owner review.
   - Record all risky cleanup candidates separately. No branch deletion, force push, history rewrite or source retirement is part of this inventory task. State explicitly that cleanup is prohibited until Agent 1 and the owner review every preservation decision.

5. **Add a repeatable review and evidence method.**
   - Validate that every branch listed still exists and that every SHA matches the Git ref at publication time. Recheck active PR metadata and exact changed-file lists.
   - Include a conflict/overlap matrix for PR #45–#49 and the other open PRs; show which streams depend on which interfaces and which owner is allowed to edit each shared path.
   - Cross-check progress-log claims against current code, resource manifests, docs, CI workflows and PR history. Keep source existence and automated checks separate from on-device evidence.
   - Run markdown hygiene checks (links, headings, duplicate or stale agent tables, whitespace) and git diff --check. Do not claim a test was run unless its exact command and result are present.

6. **Finish the PR handoff without taking control of the merge.**
   - Keep PR #48's changed paths limited to the charter, progress log and new preservation inventory. Never restore README.md to this PR.
   - Report the refreshed branch/PR counts, main/base/head SHAs, branch-by-branch audit method, unresolved comparisons and any branch whose GitHub diff could not be inspected.
   - Send Agent 1 a list of unique branch-only items that need a separate owner to port, including the exact destination owner. Do not port another agent's code yourself.
   - Do not delete any branches. Agent 1 and the owner decide whether a branch can be retired after the inventory has been reviewed.

**Current PR #48 issues to resolve:** the required docs/PROJECT-PRESERVATION-INVENTORY.md is not yet in the changed-file list, and the draft progress-log workstream table still contains the former five-agent numbering. Correct both while retaining the useful charter/progress edits already present.

#### Agent 6 — six-game specification, resource and audio QA

**Owned scope:** game-specific paths under assets/, docs/architecture/GAME-*.md, docs/architecture/GAME-RESOURCE-HANDOFF.md, docs/audio/**, scripts/validate-game-assets.py, scripts/tests/test_validate_game_assets.py, docs/architecture/GAME-ACCEPTANCE-MATRIX.md and .github/workflows/game-layer-validation.yml. At the current audit there is no Agent 6 PR/head recorded; start a fresh branch from the latest main SHA (suggested branch: agent-6-game-resource-qa) and report its base SHA to Agent 1 before editing. Do not take a stale resource branch as the base without first reviewing its unique work.

1. **Read the full six-game specification and source/test set before making changes.**
   - Read docs/architecture/GAME-4096.md, GAME-MAZE.md, GAME-TETRIS.md, GAME-SNAKE.md, GAME-SUDOKU.md and GAME-MINESWEEPER.md, plus GAME-RESOURCE-HANDOFF.md, ARCADE-DESIGN-SYSTEM.md, ARCADE-DEVICE-PERFORMANCE.md, docs/audio/RUNTIME-AUDIO-CONTRACT.md, SOUND-ASSET-REGISTER.md and HAPTIC-AND-MOTION-MAP.md.
   - Audit the Android implementation as read-only evidence: Game4096Engine/Game4096Screen/Game4096Store; MazeEngine/MazeGameScreen/MazeStore; TetrisEngine/TetrisGameScreen/TetrisStore; SnakeEngine/SnakeGameScreen/SnakeStore; SudokuEngine/SudokuGameScreen/SudokuStore; MinesweeperEngine/MinesweeperGameScreen/MinesweeperStore; ArcadeActivity/ArcadeNavigator; MochiAudioController and the relevant shared settings/audio code.
   - Read the six engine tests and shared game/audio tests: Game4096EngineTest, MazeEngineTest, TetrisEngineTest, SnakeEngineTest, SudokuEngineTest, MinesweeperEngineTest, ArcadeNavigatorTest, MochiAudioControllerTest and MergeAudioProfileTest. Also inspect the source validator's game/resource assertions, but do not edit scripts/validate-source.py or Android source/tests.
   - For every game, create an evidence row: documented rule; engine method/state that implements it; screen/control path; store/save version; test case proving it; validator/resource check; remaining manual test. If an item cannot be located, mark it missing rather than infer it from the specification.
   - Verify the game routes, difficulty/settings IDs, autosave behaviour, process/activity restoration, lifecycle pause/resume, audio route and no-network/no-cloud boundary. These are part of game completeness, not merely artwork.
   - Keep the six native modules independent and game-first. No game engine rewrite, external game engine, third-party gameplay code, sprite pack, remote feature or plugin dependency is authorised by this workstream.

2. **Audit the rule engines against their documented edge cases.**
   - 4096: pairwise merge/no chain merge in one move, one spawn per valid move, undo, win/continue, game over, deterministic save/restore and the 4-to-4096 value-aware audio profile.
   - Maze: arrow-clearance rather than corridor navigation; blocked-arrow first blocker; one move per successful clear; seeded generator's known solution; independent solver validation; restart and level progression; custom accessibility actions.
   - Tetris: 10×20 board; all seven pieces; seven-bag fairness; rotations/wall kicks; hold limit; ghost/next queue; drop scoring; simultaneous line clears; level/gravity progression; pause/resume; exact PRNG continuation in versioned save.
   - Snake: 20×22 board; 90-degree turn queue; reversal rejection; uniform unoccupied food placement; score/growth and five-food speed progression; wall/body collisions; legal tail-vacating move; full-board win; pause/timer/save lifecycle.
   - Sudoku: 9×9 and 3×3 constraints; four difficulty presets; fixed clues; pencil notes; hints/check/mistake semantics; generator uniqueness; cancellable background generation; old board retained until replacement puzzle succeeds; save/restore and timer behaviour.
   - Minesweeper: Beginner 9×9/10, Intermediate 16×16/40, Expert 16×30/99; delayed first-click mine generation; safe 3×3 first opening; Reveal/Flag modes; chording; iterative flood fill; safe-cell win; timer and record persistence; measured scrollable 42dp Expert grid; renderer fallback scoped only to this board.
   - Check both expected and pathological inputs in tests: corrupt or old saves, maximum boards/levels, repeated fast inputs, route/background transitions, invalid difficulty and deterministic seeded replay.
   - Any defect requiring a change under android/** or android/app/src/test/** goes to Agent 2 as a precise handoff: file, method, failing case, expected result, actual result and recommended patch. Do not edit that code or cherry-pick around its owner.

3. **Resolve the source-versus-runtime audio inventory accurately.**
   - Treat the manifests as separate layers; do not collapse them:
     - assets/audio/manifest.json describes the 70-file original procedural CC0 WAV source archive and is deliberately marked staging/source-only, not the runtime player inventory.
     - assets/audio/games/manifest.json records the first-pass 15 procedural game WAV extracts preserved from that archive. They are retained for reference/provenance and are not a second set of live runtime events.
     - assets/audio/runtime-sfx/manifest.json records the 33 individually curated PlinkFX OGG runtime effects (12 shared UI plus six-game event effects); these are the files in Android res/raw used by MochiAudioController.
     - assets/audio/music/manifest.json records six distinct CC0 game soundtracks, including 4096 Quiet Gears and Sudoku Slow Stride; each is marked INTEGRATED_RUNTIME and maps source/runtime paths and checksums.
     - assets/audio/runtime-manifest.json records runtime routes, event names and controller behaviour.
   - Preserve exact creator/source URL, licence text, source filename/path, source and runtime byte counts, SHA-256, upstream Git blob identity where available, codec/container, sample rate/channels and transcode details. Do not substitute one creator's track for another or call a paid source CC0.
   - Do not copy a full third-party sound archive into the app. The 70-file procedural source ZIP and first-pass 15 WAV extracts are not live runtime assets merely because they are committed. The runtime SFX set is the 33 curated OGG files; game music is a separate six-track family.
   - Confirm 4096 is represented in the six-track music/runtime manifests even though assets/games/resource-manifest.json deliberately lists only the five non-4096 game modules. Do not “fix” that split by duplicating or inventing 4096 source WAV entries.
   - Check every declared runtime path exists, every exact size/hash matches, every source member agrees with the preserved archive where applicable, every unique resource name maps to one event, and every game has the required event coverage.
   - Check that runtime OGG assets have valid container signatures and recorded format metadata; game-specific procedural WAV masters are valid RIFF/WAVE with the declared sample rate/channels/bit depth. Music OGG/MP3/WAV files must match their declared media signatures and source/runtime transcode identity.
   - Verify the runtime controller actually routes the manifest events and soundtrack IDs for every game through the shared MochiAudioController. If the audio manifest claims an event that the Android screen does not invoke, or the Android screen plays a resource not in the manifest, report it to Agent 2 rather than editing Android source.

4. **Correct stale or contradictory game/audio documentation.**
   - GAME-RESOURCE-HANDOFF.md contains older acquisition-era statements that Sudoku music is absent/paid-acquisition-pending and that the first-pass WAVs represent runtime events. The current music manifest records the CC0 Slow Stride track as integrated, and the 15 WAVs are a preserved first-pass/source family rather than the 33 PlinkFX OGG runtime family. Reconcile the handoff so its status, per-game rows, Sudoku section and runtime explanation all agree with the manifests.
   - assets/audio/SOURCES-AND-EXPANSIONS.md still describes only four committed game-music tracks and says the Sudoku paid Quiet Hours acquisition is pending. Update it to reflect the actual six integrated tracks and clearly distinguish historical source research from the current runtime inventory.
   - Review each GAME-*.md audio section for superseded WAV/runtime names, old staging language, obsolete status lines or audio behaviour inconsistent with RUNTIME-AUDIO-CONTRACT.md and runtime-manifest.json. Keep the gameplay specification itself intact when only the audio implementation changed.
   - Reconcile SOUND-ASSET-REGISTER.md and assets/audio/README.md with exact current manifest status. Keep the 70-source procedural archive labelled source/staging-only; keep the Nerds Only theme audio separate from public arcade audio.
   - Do not rewrite historical acquisition records to conceal the original paid-source choice or earlier staging decision. Explain that the final runtime choice changed to Slow Stride and cite the current manifest/merge evidence.
   - Add or complete docs/architecture/GAME-ACCEPTANCE-MATRIX.md with the six rule-engine rows, controls/accessibility, save/lifecycle, audio route, source/test evidence and physical acceptance state. Use “CI verified”, “source integrated”, “NOT RUN on device” and “owner accepted” distinctly.

5. **Strengthen scripts/validate-game-assets.py and test the validator itself.**
   - Preserve the current checks for the five non-4096 game resource entries, 15 first-pass WAV extracts, 33 curated PlinkFX OGG files, source ZIP byte equality, Git blob identity, SHA-256, game-specific music source/runtime file equality and six integrated soundtracks.
   - Improve validation of malformed JSON, missing keys, duplicate game IDs, duplicate paths/resource IDs, invalid or unknown status values, missing/extra soundtrack entries, absent 4096 coverage in the six-track music inventory, licence/provenance fields and incorrect runtime paths.
   - Enforce that the five non-4096 entries remain the expected set in the game resource manifest while the music/runtime manifest covers exactly all six games. Make the distinction explicit in error messages.
   - Check there are no unexpected live runtime game-effect resources outside the manifest and no manifest entries that point to a missing Android resource. A file that exists but is not declared is not automatically approved for runtime use.
   - Ensure archive checks reject a corrupt ZIP/member, missing or duplicate member, unsafe relative path and mismatch between archive source bytes and the extracted source file.
   - Keep the validator deterministic, read-only, offline and independent of Android build outputs. Do not download new sources from the validator or infer licensing from filenames.
   - Add scripts/tests/test_validate_game_assets.py with temporary fixture copies or focused helper tests for: malformed manifest, duplicate game/effect/path/resource ID, missing source/runtime file, wrong bytes/SHA/Git blob, wrong WAV/OGG/MP3 signature, bad ZIP/member mismatch, incorrect license/status, omitted game soundtrack and undeclared runtime file. The tests must not mutate repository assets or depend on network access.
   - Print a clear summary separating first-pass/source WAVs, curated runtime OGG effects, six soundtrack files and the five non-4096 icon/resource entries. Never print “all assets are runtime” when the manifest explicitly says staging/source-only.

6. **Make the game-layer workflow run on the branches that actually need it.**
   - The current .github/workflows/game-layer-validation.yml runs on workflow_dispatch and push to the historical feature/complete-arcade-layer-current-main branch only; it has no pull_request trigger and no automatic main push trigger. Replace the stale branch-only trigger with pull_request and push-to-main coverage plus workflow_dispatch.
   - Add path filters for assets, game/audio documentation, scripts/validate-game-assets.py, its tests, the game/engine source and tests (read-only trigger paths), and the workflow itself. A relevant resource/game PR must not silently skip the validator.
   - Align the job's toolchain with the active .github/workflows/homehost-build.yml: Java 17, Gradle 9.4.1, Android platform 36/build-tools 36.0.0 and the required NDK if the task needs it. The old workflow currently provisions Gradle 8.11.1 and Android 35 while the main Android workflow uses Gradle 9.4.1 and Android 36; remove that drift.
   - Run the source/resource checks before the Gradle test task. Run scripts/validate-game-assets.py and its new tests. Reuse the exact Standard/Lab test task names from the current homehost workflow, or document why this resource-only job intentionally runs a narrower test set.
   - Do not take over or edit .github/workflows/homehost-build.yml. Agent 2 owns it. If the main Android workflow already covers the same tests, keep the game-layer workflow focused on a clearly distinct resource/spec regression gate rather than maintaining two drifting copies.
   - Do not make the job filter depend on an old feature branch that may be deleted. Ensure it runs for a pull request targeting main and for a merge to main.

7. **Prepare a truthful physical QA handoff.**
   - Create a repeatable manual matrix for the original Redmi Pad and Samsung Galaxy M06 5G: each game launch/play/restart/save/restore; narrow-phone/tablet layout; text scaling; TalkBack/focus actions; reduced motion; high-frequency touch; lifecycle/background/resume; music start/stop/route switch; global mute and per-game volume; audio focus interruption; headphone/speaker balance; soundtrack seams; battery/thermal/frame pacing.
   - Record exact device model, Android version/build, HomeHost commit/APK variant and test result. If the device is unavailable, mark each item NOT RUN; do not infer success from source checks or screenshots.
   - Do not change the user-approved game mechanics, replace licensed audio, add a paid pack, add a new engine or claim a benchmark without owner approval.
   - Send Agent 2 all source-level defects that need Android edits. Send Agent 1 any acceptance blocker or product-level ambiguity. Agent 6 owns the resource/spec evidence, not Android implementation.

8. **Complete the Agent 6 branch and handoff.**
   - Create a fresh branch from the latest main SHA, publish the branch/head SHA and exact owned files to PR #49 before making edits. Use a new PR for the resource/spec work; do not modify PRs #45–#48 or another agent's branch.
   - Report every file changed, every manifest status corrected, every validator behaviour added, exact commands and CI run SHA.
   - Include the six-game matrix and the physical-device test matrix with NOT RUN entries as appropriate.
   - Keep the result separate from Agent 2's Android code. If an Android fix is needed, attach the precise issue and wait for the owner of android/** to implement it.

**Known Agent 6 baseline corrections:** the music manifest already shows six integrated tracks, including 4096 Quiet Gears and Sudoku Slow Stride; the older resource handoff/source-expansion prose still contains pending/only-four-track language. The 70 procedural WAV archive and 15 first-pass game WAV extracts are preserved source/reference material, while the 33 PlinkFX OGG set is the curated runtime SFX family. Do not merge these categories or accidentally reintroduce superseded audio as duplicate runtime resources.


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
