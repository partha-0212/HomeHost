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
