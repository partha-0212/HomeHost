# HomeHost

**HomeHost (the app branded as Mochi Hub) is a game-first Android app with an optional protected Nerds Only extension.** The core product is the arcade: six self-contained games, a clean launcher and ordinary game settings. Device-control, messaging, storage, monitoring and advanced device utilities stay outside the core game runtime. Nerds Only is delivered as a signed `.hhplugin` bundle that the user downloads and imports into HomeHost; it runs inside the existing app and is **not** a second Android app or APK.

This repository is the source of truth for the whole project: the Android arcade, Mochi companion and Little World, Kiki voice experiment, Nerds Only themes and capabilities, browser portal, remote-control prototype, and secure remote-access foundations. A feature appearing in a branch, UI, source file, static validator, unit test or CI artifact does not by itself mean the end-user capability is finished.

> **Merger baseline (21 December 2026):** the audited `main` tree at `b540d092ff689cc877a6120f72238e9239523a39` contained 441 tracked files. PR #44 had consolidated a major group of drafts. PRs #45–#48 were still open drafts during this audit. The current `main` source still contains the older embedded Nerds Only modules and broad device permissions; the new games-only core and imported-plugin architecture are not complete until the implementation PRs are reconciled, tested together and merged.

> **Migration status:** the current `main` snapshot still contains legacy embedded Nerds Only modules and settings/theme code. Draft PR [#45](https://github.com/partha-0212/HomeHost/pull/45) builds the signed-bundle workbench; draft PR [#46](https://github.com/partha-0212/HomeHost/pull/46) is responsible for the core Settings destination, download/import flow, verification, private installation, WebView runtime and in-process host API. Neither draft alone proves that the end-to-end importer works. Until both are updated, integrated and accepted, treat the imported-plugin experience as **in progress**, not shipped. Do not reintroduce a standalone plugin package, launcher, APK, external ContentProvider or cross-app signature permission.


## Live merger status — 21 December 2026, 14:35 IST

This is the current GitHub coordination snapshot. It supersedes the 14:10 IST status section below in the commit history. Branches and workflow runs move quickly; always re-fetch the exact PR head and run SHA immediately before review or merge.

### Repository and swarm state

- `main` remains at `b540d092ff689cc877a6120f72238e9239523a39`.
- GitHub returned **69 branch refs** and **60 total pull requests**. **13 PRs are open:** #53 and #57 are ready for review; #45–#52, #55, #56 and #59 remain Draft.
- PRs #54, #58 and #60 (temporary combined QA harnesses) are **closed, not merged**. #54/#58 reused `qa/nerds-only-combined-validation`; #60 used `qa/nerds-only-current-heads`. Both QA refs are verified cleanup candidates after Agent 5 records all run results; neither has been deleted.
- All 13 open PRs target `main` at the recorded base except Agent 8's intentional stack: #55 targets #50's head, #56 targets #55's head, and #59 targets #56's head.
- No production merge, branch deletion, force-push or history rewrite was performed during this refresh.
- Active work branches include `agent-6-game-resource-qa`, `agent-7/goal-25-pet-interactions`, `agent8/remote-control-lab-session-lifecycle`, `agent8/rc-lab-00-encoder-feasibility`, `agent8/rc-lab-01-host-controller-discovery`, `agent8/rc-lab-02-data-only-webrtc` (PR #59, unapproved; preserve and pause), `agent-9/remote-access-foundation`, `feat/agent-10-nexus-browser-portal`, and the #45–#49 branches. Agent 4's branch retains the historical `agent3/` prefix.
- PR #49 remains the single-file control-plane PR on `merger/agent-1-control-plane`; its only changed path is `README.md`. Its current SHA is intentionally not self-pinned in this file.

### Active PR ledger

| PR / owner | Current branch head | Owned scope / current implementation state | Latest relevant verification | Next required gate |
|---|---|---|---|---|
| [#45 — Agent 3: signed Nerds Only bundle](https://github.com/partha-0212/HomeHost/pull/45) | `3ec245250989d062e75e0af2ccc0c1d7ade7b379` | 18 paths under `workbench/nerds-only/**`; signed `.hhplugin`, frozen SDK v1, builder/validator, bridge client and archive tests. SDK blob `e9f1a03f5bcc38ca24a2b860b5defb107d7af0c2`. | Workbench CI [#50783819935](https://github.com/partha-0212/HomeHost/actions/runs/50783819935) **success**; Android CI [#50783819900](https://github.com/partha-0212/HomeHost/actions/runs/50783819900) **failure** at legacy main-tree Mochi Notes source assertion. | Keep Draft. Re-run host integration after #46 instrumentation and build issues are fixed; keep SDK v1 frozen. |
| [#46 — Agent 2: games-only Android core and plugin host](https://github.com/partha-0212/HomeHost/pull/46) | `d9fdbc4950b9d3873ecd105ffcffaf29042ec885` | 25 Android/core paths plus validator/workflow. Games-only core, SAF importer, hostile-archive verifier, private atomic activation/rollback, restricted WebView, six-method host API, native safety-key verifier and Little World pet-storage bridge. | Android CI [#50782638905](https://github.com/partha-0212/HomeHost/actions/runs/50782638905) **fails at the real WebView instrumentation step**; repeated `adb` commands exit 1, and the detailed instrumentation log was unavailable. | Keep Draft. Diagnose emulator/instrumentation startup versus WebView test failure and rerun; production signing key remains unset/fail-closed. |
| [#47 — Agent 4: integration QA](https://github.com/partha-0212/HomeHost/pull/47) | `fc359cf652605286c61b60ef375febc1d514402a` | Two paths: integration acceptance document and static cross-PR validator. | Android CI [#50784697609](https://github.com/partha-0212/HomeHost/actions/runs/50784697609) **in progress** at this head. Prior combined snapshots passed 183/183 and 230/230; these do not certify current-head runtime/device behaviour. | Keep Draft until the current head's CI and combined checks complete. |
| [#48 — Agent 5: project records and preservation inventory](https://github.com/partha-0212/HomeHost/pull/48) | `5f350007932f9e584297d1d5ea000bd45136dd27` | Product charter, progress log, 69-branch register and preservation inventory. | Docs report 69 branches / 60 PRs, but their state roll-up still needs correction for #47/#52/#53 and the closed PR #60. | Finish the state/register corrections; then this documentation deliverable can be reviewed. No branch deletion until owner review. |
| [#49 — Agent 1: merger control plane](https://github.com/partha-0212/HomeHost/pull/49) | Self-reference: use the live PR head; do not pin a SHA inside this README. | `README.md` only; central ownership, dependency, status and preservation controls. | Open / Draft. | Maintain the live ledger; no merge or cleanup without owner review. |
| [#50 — Agent 8: Remote Control Lab session lifecycle](https://github.com/partha-0212/HomeHost/pull/50) | `ea1392a94b670404ff1a3a562965ff21aeb06cbe` | Session teardown, projection/encoder/peer release and sharing-presence cleanup. | Lab CI [#50756406299](https://github.com/partha-0212/HomeHost/actions/runs/50756406299) **success**. | Physical two-phone disconnect/reconnect, fresh MediaProjection consent, target stop and role reversal remain NOT RUN. |
| [#51 — Agent 7: Little World pet care and state](https://github.com/partha-0212/HomeHost/pull/51) | `cdf959bde29d5edeeecbfeb0aff5f556e5a37cef` | Pet-care actions, deterministic needs/mood, bounded progression, schema-v1 state repository, migration/recovery/reset and selection of the native `HomeHostPetStorage` adapter with memory fallback. | Android CI [#50782400254](https://github.com/partha-0212/HomeHost/actions/runs/50782400254) **success**. | Process-restart persistence/restore and physical-device acceptance remain NOT RUN; Goal 25 remains partial. |
| [#52 — Agent 9: Remote Access policy, crypto and authorization](https://github.com/partha-0212/HomeHost/pull/52) | `e39e0afa818dede99bc21ad02b7aedff77f7cf4a` | Remote capability policy, P-256 interop, signed command/replay checks, crash-safe transfers and TURN issuer tests. | Remote Access Foundation [#50786141253](https://github.com/partha-0212/HomeHost/actions/runs/50786141253) and Android CI [#50786141314](https://github.com/partha-0212/HomeHost/actions/runs/50786141314) are **in progress** at this head. | Keep Draft until both exact-head workflows pass. Production Firebase/Worker deployment, production runtime integration and physical network acceptance remain unverified. |
| [#53 — Agent 10: NEXUS browser portal](https://github.com/partha-0212/HomeHost/pull/53) <badge color='success'>Ready for review</badge> | `58add73257c3c38cea7835ac2377e5988a067fc6` | 12 `web/**`/Pages paths: mobile J.A.R.V.I.S. UI, Firebase path/access boundary, lifecycle cleanup and bounded data normalizers. | Pages validation [#50784250817](https://github.com/partha-0212/HomeHost/actions/runs/50784250817) **success**; Android CI [#50784250829](https://github.com/partha-0212/HomeHost/actions/runs/50784250829) **success** on this exact head. | Implementation/test task is review-ready. Firebase Emulator, production Pages deployment and live third-phone tests remain separate acceptance gates. |
| [#55 — Agent 8: RC-LAB-00 encoder feasibility](https://github.com/partha-0212/HomeHost/pull/55) | `b94bcfd8446b58852661195369aaa9fef3f04c9a` | Four lab paths; stacked on #50. Device-local encoder inventory/export and pinned WebRTC source feasibility note. | Lab CI [#50762955195](https://github.com/partha-0212/HomeHost/actions/runs/50762955195) **success**. | Codec inventory, sustained FPS, negotiated codec, latency and thermal measurements on both phones remain NOT RUN. |
| [#56 — Agent 8: RC-LAB-01 host/controller discovery](https://github.com/partha-0212/HomeHost/pull/56) | `f93d16ed2cb973b809470fb84759b45dbe76b2ee` | Eight lab paths; stacked on #55. Host Mode, same-account device availability, controller state and lifecycle/availability handling. | Lab CI [#50764884821](https://github.com/partha-0212/HomeHost/actions/runs/50764884821) **success**. | Two-phone login/discovery/control/approval/revocation and device lifecycle acceptance remain NOT RUN. |
| [#57 — Agent 6: six-game resource/audio QA](https://github.com/partha-0212/HomeHost/pull/57) <badge color='success'>Ready for review</badge> | `9da805fb510f9a341b2ceed421a195de4f7f126d` | Six-game specs, resource/audio provenance, asset validator + 16 offline tests, game-layer workflow and physical-device QA sheet. | Game Layer Validation [#50782110878](https://github.com/partha-0212/HomeHost/actions/runs/50782110878) **success**; Android CI [#50782110566](https://github.com/partha-0212/HomeHost/actions/runs/50782110566) **success**. | Implementation/CI task is review-ready; physical game/audio/accessibility/battery/thermal tests remain NOT RUN. |

### Duplicate-branch cleanup assessment

The following refs have been checked against the current main tree and contain **no unique file changes relative to main** at the comparison base above. They are safe deletion candidates after Agent 5 records the audit result. One pair also shares the exact same commit SHA.

| Branch candidate | Verified result | Disposition |
|---|---|---|
| `feature/goal-26-mochi-game-invasions` | SHA `8f8f70bbc01e7fa9f516bd2d3fad26c0c1c649c0`; 0 ahead / 105 behind / 0 changed files versus main. | Stale tree copy; no unique file content. |
| `feature/goal-27-mochi-voice-lines` | Exact same SHA as `feature/goal-26-mochi-game-invasions`; 0 ahead / 105 behind / 0 changed files. | Duplicate branch pointer; keep at most one historical ref. |
| `feature/complete-arcade-layer-current-main` | 0 ahead / 254 behind / 0 changed files. | Stale main-tree copy. |
| `feature/mochi-character-cast-dialogue` | 0 ahead / 77 behind / 0 changed files. | Stale main-tree copy. |
| `feature/mochi-little-world-cast-preview` | 0 ahead / 98 behind / 0 changed files. | Stale main-tree copy. |
| `qa/nerds-only-combined-validation` | Temporary PRs #54 and #58 are closed; same ref reused for two disposable source snapshots. | Temporary QA copy; delete after Agent 5 records both PRs/runs. |
| `qa/nerds-only-current-heads` | Temporary PR #60 is now closed; combined contract 230/230 passed, Workbench CI passed, Android CI failed at Validate source tree (detailed log unavailable). | Temporary QA copy; delete after Agent 5 records the PR/run results. |

**Deletion status:** not executed. The connected GitHub actions available in this session do not expose branch-ref deletion. Do not repurpose `update_ref` or force-move a branch to imitate deletion. Agent 5 should add these verified candidates to the register; then delete the refs using a repository interface with branch-delete permission. Preserve #26 or #27 only if the owner explicitly wants one historical alias; neither contains a tree difference from main.

### Temporary and closed Nerds Only QA records

**PR #54 and #58** are closed (not merged) and reused `qa/nerds-only-combined-validation`. #54's older snapshot passed 183/183 static checks; #58's refreshed snapshot passed 230/230. The shared branch is a cleanup candidate after Agent 5 records both PR/run histories.

**PR #60** is also closed (not merged) on `qa/nerds-only-current-heads`. Its pinned #45/#46/#47 source snapshot combined validator [#50784302916](https://github.com/partha-0212/HomeHost/actions/runs/50784302916) passed **230/230** static checks with all three negative controls rejected as expected. Workbench CI [#50784302479](https://github.com/partha-0212/HomeHost/actions/runs/50784302479) passed. Android CI [#50784302569](https://github.com/partha-0212/HomeHost/actions/runs/50784302569) failed at `Validate source tree`; detailed job logs were unavailable. The #47 source snapshot was already behind the latest live #47 head. Neither temporary QA result is latest-head integration acceptance. Both QA branches are cleanup candidates, not product code.

### Agent 6 — PR #57 implementation and CI handoff

Agent 6 opened [PR #57](https://github.com/partha-0212/HomeHost/pull/57) from `agent-6-game-resource-qa` at `9da805fb510f9a341b2ceed421a195de4f7f126d`, based on `main` `b540d092ff689cc877a6120f72238e9239523a39`. Comparison at PR creation: **25 commits ahead / 16 changed paths**.

- The PR includes six-game spec/resource/audio-provenance reconciliation, a hardened asset validator with 16 offline tests, the game-layer CI workflow, and the physical-device QA run sheet. It does not change Android source or the main Android workflow.
- Exact-head Game Layer Resource and Spec Validation [#50782110878](https://github.com/partha-0212/HomeHost/actions/runs/50782110878) **passed**, including source wiring, resource provenance/manifests and all 16 validator tests.
- Exact-head HomeHost Android CI [#50782110566](https://github.com/partha-0212/HomeHost/actions/runs/50782110566) **passed**.
- PR #57 has been moved to **ready for review**. Physical-device checks remain **NOT RUN** and must not be inferred from CI.
- Agent 6 has no additional implementation goal authorised after this bounded delivery.

### Unapproved Agent 8 branch — pause requested

A new PR [#59](https://github.com/partha-0212/HomeHost/pull/59) exists on `agent8/rc-lab-02-data-only-webrtc`, head `abfb0c888c311928f171fe5ab7f38a96686ae834`, based on #56 head `f93d16ed2cb973b809470fb84759b45dbe76b2ee`. It adds data-only WebRTC offer/answer/ICE, ordered data channel RTT, separate STUN-only/TURN-only policies, bounded session/host lease and teardown. Lab Android CI [#50784247898](https://github.com/partha-0212/HomeHost/actions/runs/50784247898) **passed**. The goal was started without owner GO despite the previous pause instruction. PR #59 remains Draft and Agent 8 has been instructed to pause; physical direct-P2P and forced TURN tests in both directions remain NOT RUN.

### Immediate cross-agent handoffs

1. **Agent 2 / #46:** current combined static host/bundle contract step passes, but two Standard `PluginArchiveVerifierTest` store activation/rollback cases fail with IOExceptions. Fix the root cause and rerun current-head Android CI. Keep the production signing key intentionally unset and fail closed.
2. **Agent 3 / #45:** bundle CI is green; standalone Android CI still sees the legacy Notes assertion from the unchanged main base. The current #46 workflow fetches the live Agent 3 bundle and Agent 4 validator and runs the combined contract gate. Revalidate against exact live heads after #46 is green.
3. **Agent 4 / #47:** current head `fc359cf652605286c61b60ef375febc1d514402a` has Android CI [#50784697609](https://github.com/partha-0212/HomeHost/actions/runs/50784697609) still in progress. Maintain the static validator and acceptance document; do not equate 230 static checks with WebView runtime, real cryptography, production signing or physical-device acceptance.
4. **Agent 5 / #48:** reconcile the preservation inventory/register to the current 69 branch refs / 60 PRs / 13 open PRs; #54/#58/#60 are closed, and only #53/#57 are ready for review. Correct #47/#52/#53/#59 states and record both closed QA branches as deletion candidates, with the detailed run outcomes above. Six zero-diff/duplicate candidates remain pending actual branch-ref deletion. File-level/binary-hash equivalence beyond selected items remains pending.
5. **Agent 6 / #57:** open PR is in place and the dedicated game-layer workflow passed; report the final Android CI outcome. Physical-device tests remain NOT RUN. No implementation beyond that handoff.
6. **Agent 7 / #51:** JS schema/progression tests pass, but actual process-restart persistence is not wired. #46 provides a narrow native adapter; connect it only within the approved cross-PR task, keep the memory-only fallback truthful, and test process restart/restore.
7. **Agent 8 / #50/#55/#56:** both RC-LAB-00 and RC-LAB-01 CI are green, but the device codec/performance and two-phone acceptance matrix is unrun. Stop at the current stack; no RC-LAB-02 without explicit owner GO.
8. **Agent 9 / #52:** current head `e39e0afa818dede99bc21ad02b7aedff77f7cf4a` has Remote Access Foundation and Android CI in progress. Report both exact-head results, then wait before beginning another goal.
9. **Agent 10 / #53:** Pages validation is green on the current head; report the Android build result. Browser/Firebase/Pages production and live-device acceptance remain separate.

### Merge, acceptance and preservation controls

- Verify every workflow's `head_sha` equals the exact SHA under review and check which steps actually ran. A prior green run does not validate a later head.
- Keep the plugin dependency order: Agent 3 bundle/SDK, Agent 2 host/importer, Agent 4 combined QA. The current #46 workflow now invokes the combined contract validator against the live Agent 3/Agent 4 branches; re-run after relevant source heads move.
- No #45/#46 merge decision until exact-head Android CI, archive rollback/activation tests, combined contract checks, no-plugin six-game regression, release trust-anchor state and current host acceptance are reviewed.
- No production readiness claim for Remote Control Lab, Remote Access, Little World or the browser portal based only on source presence or isolated CI.
- No branch deletion, force-push, history rewrite, source retirement or merge of unreviewed work until Agent 5's refreshed inventory is reviewed by Agent 1 and the owner. Ahead/behind/path counts are ancestry metadata, not file-level preservation evidence.

**Agent 1 next checkpoint:** refresh the active branch/PR heads and CI after the requested handoffs. Preserve the exact SHA and test evidence in this ledger. Do not bulk-merge drafts or prune branches.

## Product architecture — owner-approved two-layer model (21 December 2026)

# Product architecture decision — 21 December 2026

**Owner-approved clarification:** HomeHost / Mochi Hub is ONE app with TWO layers.

## Core app: the complete game zone

The arcade games and the Mochi companion together ARE the core app. This includes all six games, launcher, gameplay, game progress, ordinary settings, music/SFX/haptics, Mochi's character cast, home presence, dialogue, expressions, animations, interactions, game companionship/invasions, Little World virtual-pet experience, companion state and supported voice experience/assets (including Kiki where enabled).

The app must be complete and useful with only the core installed. All six games and Mochi/Little World must work offline where applicable, without Nerds Only installed, enabled or granted permissions. Mochi is not part of the plugin and must never be gated by it.

## Optional installable plugin: Nerds Only and all advanced extras

All advanced remote-device and Nerds Only capabilities belong in an optional, signed, versioned, importable plugin: pairing/trust/device administration, status and telemetry, camera/microphone/home security, notifications, files/transfers, messages/notes, calls, remote viewing/control, WebRTC/P2P/STUN/TURN, NEXUS browser portal, security/session infrastructure and plugin-specific themes/settings/access gate.

The plugin plugs into the existing HomeHost app and appears as an integrated in-app destination. It is not a second Android application, standalone APK/launcher or parallel product. Expected user journey: download/import, verify signature and compatibility, explicitly approve requested capabilities, activate, and use the new features inside HomeHost. It must be disableable, updateable and removable without damaging games, Mochi, Little World, core settings or their saved data.

## Non-negotiable architecture

- Dependency direction is plugin -> documented host APIs. Core games and Mochi must never depend on the plugin.
- Plugin absent, disabled, incompatible or failing must not prevent core startup or operation.
- Keep plugin permissions, services, receivers, privileged operations and network dependencies out of the core app unless independently required by core functionality.
- Plugin installation must be explicit, signature-verified, versioned, compatibility-checked, fail-closed and rollback-safe. Use narrow, versioned host APIs and declared capabilities.
- Prove a clean core-only build/install works with no plugin bundle and no plugin permissions.
- Disable/removal must stop plugin services, revoke sessions and release resources without deleting core game or companion state.
- J.A.R.V.I.S./Cute Mode themes and the protected access gate apply to the plugin workspace, not the core arcade/Mochi experience.

## Agent routing

Agent 1 maintains this authoritative decision and coordination record. Agent 2 owns the core-only Android boundary (games + Mochi + Little World + supported voice remain core). Agent 3 owns the signed importable Nerds Only plugin. Agent 4 validates both core-only operation and plugin lifecycle without core regression. Agent 5 reconciles charter/progress/preservation docs. Agents 8/9/10 treat remote-control, remote-access and NEXUS as plugin capabilities. Other agents retain their assigned paths but classify each feature under this two-layer architecture.

This decision does not authorize a new implementation goal, merge, branch deletion or history rewrite. Apply it to currently approved work and report conflicts. Continue one bounded goal at a time; no next goal without explicit owner GO.

**Authoritative detail:** see [docs/PRODUCT-CHARTER.md](docs/PRODUCT-CHARTER.md).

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

**Owned scope:** game-specific paths under assets/, docs/architecture/GAME-*.md, docs/architecture/GAME-RESOURCE-HANDOFF.md, docs/audio/**, scripts/validate-game-assets.py, scripts/tests/test_validate_game_assets.py, docs/architecture/GAME-ACCEPTANCE-MATRIX.md and .github/workflows/game-layer-validation.yml. The current branch is `agent-6-game-resource-qa` at `570777ecf2a4e637d5422a4f5a12d8ab74864540` (15 commits ahead, zero behind and 13 changed paths versus `main` at `b540d092ff689cc877a6120f72238e9239523a39`). It includes the initial source/runtime audio reconciliation and acceptance matrix plus new validator/resource-manifest work beyond the last written handoff. There is no numbered PR or push-triggered workflow run recorded. Pause further implementation until Agent 6 supplies an updated handoff and the owner confirms the next bounded goal; then keep the work on its own draft PR. Do not reuse an unrelated stale resource branch or overwrite another owner's paths.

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




### Phase 3 execution playbooks: Agents 7–10

These four workstreams build on existing source. They are not permission to replace the existing product or to merge prototypes into the production app without acceptance. Each agent must refresh branch refs before starting, identify which unique work is already on main, keep its assigned path boundary, and deliver a source/test/device evidence handoff. The current repository now has active first-slice draft PRs for Agents 7–10 (#51, #50, #52 and #53 respectively); the historical branches remain preservation evidence, not permission to merge old snapshots wholesale.

#### Agent 7 — React Native Little World, cast and Kiki offline voice (fresh PR)

**Owned scope:** src/little-world/**, scripts/generate-mochi-voice-bank.py, scripts/validate-mochi-*.py, scripts/validate-little-world-cast.py, scripts/validate-rn-integration.py and docs/architecture/MOCHI-*.md. Android native source, Android manifests/Gradle, Android tests, MainApplication/LittleWorldActivity and the native voice player/scheduler remain Agent 2 territory. New root dependencies or native modules require Agent 1 coordination and Agent 2 implementation.

**Current baseline to preserve:** main already has a React Native 0.89.1 / React 19.3 host and a distinct LittleWorldActivity. The current Little World screen is a seven-character cast preview with selectable characters, authored thoughts, mood palettes and accessory pools; it explicitly says it is not yet the finished pet room. The native app already has the seven-character cast, 100-line Mochi home bank, invitation bell/next-game state, shared game-session companion, stable authored dialogue identities and native canvas companion placement. The isolated Cuteness Lab has a pre-generated Kiki voice-bank generator/player/scheduler path. Do not rebuild or fork these systems.

1. **Audit the existing code, owner-approved product direction and historical branch work before editing.**
   - Read docs/architecture/MOCHI-VIRTUAL-COMPANION-EXPANSION.md, MOCHI-CHARACTER-CAST.md, MOCHI-COMPANION.md, MOCHI-STARTUP-WELCOME.md and any MOCHI documents linked from docs/architecture/README.md.
   - Read src/little-world/App.js, CharacterAvatar.js and characterCast.js; scripts/validate-little-world-cast.py, scripts/validate-rn-integration.py and scripts/validate-mochi-voice.py; scripts/generate-mochi-voice-bank.py; docs/MOCHI-VOICE-AUDITION.md; and the native voice catalog/player/scheduler as read-only integration evidence.
   - Read the current root package.json, index.js, Babel/Metro config, Android RN host and CI workflow as read-only dependencies. Do not casually upgrade React Native, React, Hermes, AGP, Kotlin or Gradle.
   - Compare feature/goal-23-rn-little-world-host, feature/goal-24-mochi-home-presence, feature/goal-26-mochi-game-invasions, feature/goal-27-mochi-voice-lines, feature/goal-28-kiki-voice-on-rn-plus-invasions, feature/mochi-character-cast-dialogue, feature/mochi-character-cast-integration, feature/mochi-cute-theme and feature/mochi-cuteness-test-lab against current main. The branch names are historical evidence, not a reason to restore old files wholesale.
   - Report the current main SHA, selected fresh branch base SHA, historical branch heads inspected, changed paths and which features are already integrated. Create a new Agent 7 branch from current main; do not continue editing an old historical branch.

2. **Keep the app boundary exactly as designed.**
   - The arcade launcher, ordinary Settings, all six games, game engines, home mascot and game companion remain native Android. Only Mochi's Little World room is a self-contained React Native surface hosted inside the existing app.
   - Little World must be bundled locally with the app. Do not make it a WebView, hosted web page, remote React application or a second APK.
   - Keep the seven cast members and identities: Mochi, Pip, Nori, Sunny, Miso, Berry and Matcha. Preserve each profile's own role, silhouette, palette, expression/mood vocabulary and accessory pool. Supporting characters must not become recolours or aliases for Mochi.
   - Preserve stable authored line IDs and mood metadata. Never generate a new ID from rendered sentence text; a wording change must not silently remap a clip or a stored recent-line reference.
   - The Little World preview currently has local React state only. Do not claim pet-state persistence merely because a component retains useState while mounted.

3. **Build the pet room in small components around a deterministic local state model.**
   - Replace the cast-preview-only landing composition with the approved warm, pastel room/play space. Mochi remains the visual centre; meters, menus and controls stay secondary. Maintain responsive phone/tablet layout and Android Back navigation.
   - Break the current large App.js into focused components/modules where useful: room/surface composition, pet avatar/animation, interaction hit regions, toy/food tray, needs/status presentation and local state/controller. Do not add a game engine or a heavy 3D renderer for this small 2D/2.5D character feature.
   - Implement the small pet state defined in MOCHI-VIRTUAL-COMPANION-EXPANSION: hunger, energy, affection/comfort, playfulness, derived mood, and enough timestamps/versioning to restore state safely. Derive mood from bounded state, not from an LLM or arbitrary string guesses.
   - Needs change gradually and are capped. Returning after a long absence must be pleasant. Never punish absence, erase progress, impose streak loss, guilt-trip, send negative absence notifications, or create a state that can only be repaired by repeated daily use. Provide a user-visible reset for pet state and local interaction history.
   - Separate pure state transitions from React component rendering. Make transitions deterministic and injectable with a test clock so elapsed-time behaviour, bounds, reset and restore can be unit-tested without sleeping or timers.
   - Define a typed persistence interface and versioned state schema. Before implementing persistence, determine whether a supported native storage bridge already exists. If durable app-private storage requires a new Android NativeModule, manifest permission, Gradle package or root dependency, do not edit android/** or package.json; send Agent 2 a narrow interface request and keep the JS adapter mockable until that native work is approved.
   - Handle malformed, older and partially written state by normalising to safe defaults. Do not store credentials, microphone recordings or voice model weights in pet state.

4. **Implement the approved direct interactions and accessible responses.**
   - Pet/rub: distinguish a short tap from a stroke across approved head/back regions. Mochi leans into the touch, closes its eyes and has a short purr response.
   - Feed: allow a food item to be dragged to Mochi; complete a grab/eat/swallow response and adjust hunger/play state within caps. Cancelled or out-of-region drags must not consume an item.
   - Tickle: touch the defined tickle regions; play a small wiggle/squirm/roll/laugh reaction.
   - Boop: tap the nose and use a quick surprised/cross-eyed reaction.
   - Play: offer a small initial toy set such as ball, feather and yarn; Mochi chases/pounces and sometimes misses. Keep toy state bounded and local.
   - Cuddle/rest: hold or gently stroke Mochi; transition into relax/curl/sleep responses and restore energy gradually.
   - Touch handling must distinguish tap, drag, long-press and cancel. Avoid accidentally triggering multiple actions from one gesture. Add clear cancellation and prevent the pet room from stealing Android Back or system gestures.
   - Provide accessible names, roles, state descriptions and non-gesture alternatives for every important interaction. Support TalkBack, keyboard/switch focus where available, large text, reduced motion and touch targets that do not depend only on colour or animation.
   - Ensure every sound/animation has a visual and accessible equivalent. No perpetual animation or high-frequency JS loop is needed when the room is idle.

5. **Preserve invitation and game-companion continuity without editing native game code.**
   - The native invitation bell means “Mochi joins the next game only”; it must be consumed and cleared when that game session starts and must not leak into the next game.
   - Invited and uninvited entrance pools remain separate. An invited Mochi is eager/curious; uninvited entrance cannot start until the first accepted meaningful game action. Invalid/no-op input, menu taps and route changes are not gameplay actions.
   - Keep the 18 entrance ideas in the owner-approved specification as a future library using one reusable character rig, weighted selection and recent-choice suppression; do not create 18 unrelated videos or an external animation engine.
   - The native shared companion controller remains the single source of game-event truth. Agent 7 may audit its events and stable IDs, but must not create parallel per-game personalities or infer wins/merges/near-losses from pixels or RN component state.
   - Send any required native event, home-animation, lifecycle or storage changes to Agent 2 with exact source file, API proposal, expected event, test and acceptance criterion. Do not patch native Java/Kotlin code from this branch.

6. **Keep the current Kiki voice task limited to the selected offline authored-line pipeline.**
   - The selected voice is Kitten TTS Mini 0.8, Kiki, English, embedding ID expr-voice-5-f. Use the official Hugging Face Kitten TTS demo described in docs/MOCHI-VOICE-AUDITION.md for audition. Do not substitute Kitten TTS 2 or a different voice embedding.
   - Audition real authored lines from the current stable home/game dialogue catalog, not generic invented sample text only. Compare the approved starting speed 1.0 with 0.95 and 1.05; report the selected speed and owner-listening result. The demo has per-visitor/network limits, so test a small representative sample rather than submitting the full bank.
   - Continue using scripts/generate-mochi-voice-bank.py as the local developer-side generator. Preserve its pin to the Kitten TTS 0.8.1 wheel/model ID, Kiki voice identity, stable line IDs, text hashes and incremental clip reuse.
   - Generate compact local mono OGG clips into the existing Cuteness Lab asset path. Model weights stay in the developer Hugging Face cache and are never copied into the APK or committed as a model. Do not add live model inference to the production Standard app.
   - Check the generated manifest against the exact catalog export: every spoken clip maps to one stable ID and matching text hash; every file has an exact byte count, SHA-256, codec/sample rate/channel metadata and duration; no duplicate IDs/paths; no stale clip is silently mapped to changed text.
   - Missing, unsupported or dynamic-number lines remain silent thoughts. Never fall back to Android generic TTS or a different speaker. Supporting cast voiceStatus remains voice-pending until separate voice selection and audition is approved.
   - Preserve the current privacy boundary: no microphone permission, recording, transcription, speech upload, LLM, hosted TTS, runtime Kitten inference or voice cloning in this voice-bank task. Talkback conversation, STT and LLM are separate future decisions and must not be started by implication.
   - Keep native MochiVoicePlayer, MochiVoiceScheduler, Settings controls, flavour source sets and Android permission merge owned by Agent 2. Agent 7 generates/validates the asset bank and hands the exact manifest/IDs to Agent 2.

7. **Make offline playback and voice cadence testable.**
   - Extend scripts/validate-mochi-voice.py to verify required source files, the exact Kitten TTS Mini 0.8/Kiki/embedding identity, the Cuteness Lab-only asset destination, stable ID/text-hash manifest structure, no Standard-flavour voice assets and no microphone permission in the Lab merged-manifest contract.
   - Extend scripts/generate-mochi-voice-bank.py tests or add focused Python tests for catalog parsing, stable ID normalisation, text-hash reuse, missing/duplicate IDs, deterministic manifest ordering, corrupt existing clip replacement and partial generation. Tests must use temporary fixtures and must not generate a full voice bank in CI.
   - Add Node tests for Little World's pure pet-state transitions and character/dialogue data: seven unique profiles, unique stable line IDs, valid moods/palettes, accessory pool integrity, repeat avoidance, petting/feeding/tickling/booping/playing/cuddling effects, bounds, elapsed-time cap, reset, corrupted restore and state version migration.
   - Add a fake audio adapter to verify the JS UI requests the correct stable line ID and never guesses a clip from sentence text. Native MediaPlayer/focus/lifecycle tests remain Agent 2's responsibility.
   - Run the existing React Native source validator, Little World cast validator, voice validator and Mochi companion/invasion validators. Keep each result tied to the exact source SHA.
   - Run the actual Android Standard and Cuteness Lab tests/builds through Agent 2's owner workflow; a JS static validator alone does not prove the activity, APK asset packaging or device playback.

8. **Update documentation and deliver a bounded handoff.**
   - Update only the MOCHI docs owned by this workstream. Distinguish implemented room interactions, JS logic/unit-tested, native-persistence bridge pending, generated clip bank, Android playback and physical audition.
   - Keep the original goal-by-goal sequence in MOCHI-VIRTUAL-COMPANION-EXPANSION. After each authorised goal, test it, update the record and wait for the owner's explicit Go before advancing to another goal. This does not authorise local STT/LLM/conversational Talkback.
   - Report exact branch/base/head SHA, changed paths, generated clip count/total bytes, manifest checksum, audition settings/results, test commands and Android handoff dependencies.
   - No audio resource, native Activity, game engine, or Android permissions are merged from this workstream.

**Known Agent 7 baseline boundary:** main already has the cast preview, seven identities, stable sample line IDs, native home/game companion logic and Kiki offline clip player/generator foundation. The missing room/pet-state behaviour is a real feature gap; do not report the cast preview as a finished pet room. The existing voice path is pre-generated authored lines, not live TTS or conversational voice.

#### Agent 8 — isolated two-device Remote Control Lab (fresh PR)

**Owned scope:** remote-control-lab/** and .github/workflows/remote-control-lab.yml. Keep this as an isolated research/test application. It must not alter android/**, production Firebase device records, web/**, the Nerds Only plugin or production remote-access code. At this audit, the current tree already contains a lab application and workflow, and historical branches experiment/remote-control-lab and prototype/remote-control-lab exist; there is no active Agent 8 PR.

1. **Refresh and preserve the existing lab branches before creating work.**
   - Read remote-control-lab/README.md and docs/IMPLEMENTATION-PLAN.md, the full standalone app manifest/Gradle files, MainActivity, RemoteControlActivity, ScreenShareService, RemoteInputAccessibilityService, RemoteLabFirebase and TurnConfig.
   - Inspect both experiment/remote-control-lab and prototype/remote-control-lab against main. Preserve every useful unique commit/file before choosing the base. Do not assume the newer-looking branch is the better implementation.
   - Create a fresh Agent 8 branch from the latest main SHA after this audit; report base SHA and exact owned paths to Agent 1. Retain the isolated app ID and never install this project over HomeHost.
   - The agreed first deliverable is the reliable two-device loop only: same-account sign-in, target-owner approval, Android capture consent, full-screen remote view and touch/gesture input. Do not expand into the complete remote-access suite.

2. **Retain the same-account identity and target-owner approval flow.**
   - Both lab installations sign into the same temporary test Firebase account. Keep each installation's stable local device ID and list only records under that authenticated UID.
   - One installation acts as target/host; the other as controller. Roles can be reversed by opening the other phone as controller.
   - A controller creates one fresh, unguessable session/request ID under the selected target's authenticated user path. The request identifies controller device, target device, created/expiry time and requested scope. Reject self-target, mismatched UID, stale request and malformed identity.
   - On the target, show the exact requesting device and a clear Allow/Decline decision. Each new remote-control session requires a fresh in-app approval. Reject/expire stale requests and prevent two simultaneous controllers from racing the same target.
   - Do not silently trust every signed-in device for screen capture. The same test account limits discovery to the owner's devices; the target user must still approve each remote session.
   - Requests currently depend on a live Firebase listener and a surviving target process. Preserve the honest limitation: Android force-stop/process death cannot be silently bypassed. Push wake-up is not part of this bounded lab task.

3. **Use Android's system capture consent and a visible foreground service correctly.**
   - Request MediaProjection only after the target owner taps Allow. Start the mediaProjection foreground service only after the Android system consent result has been granted.
   - Keep the ongoing, visible notification with Stop sharing and the Android privacy indicator. The owner must be able to stop capture from the notification at any time.
   - Treat MediaProjection as a revocable, one-session user grant. When capture stops, is revoked, the service is destroyed or the app is re-created without a valid grant, discard the stale token and request fresh Android system consent before a new capture session.
   - Reusing a still-active projection service for another in-app-approved session is acceptable only while the platform grant/service is still valid. Do not invent an unattended re-arm path. The owner accepts being asked for Android approval again after reconnect when required for reliability/platform compliance.
   - Handle Android 14+ foreground-service type and projection token rules, notification permission, orientation/size changes, app backgrounding and projection revocation. Failure must stop the service, clear presence and close peers rather than advertising a stale online/share state.
   - Keep permissions minimal: Internet/network, foreground mediaProjection service and notifications, plus the explicitly enabled gesture-only AccessibilityService. Do not add camera, microphone, contacts, SMS, storage, notification-listener, overlay or device-admin permissions.

4. **Make the screen publisher and full-screen controller robust.**
   - Preserve the current screen capture flow: MediaProjection → ScreenCapturerAndroid → video source/track → WebRTC PeerConnection → controller SurfaceViewRenderer. Keep Firebase as signalling/presence only; video must flow over WebRTC/DTLS-SRTP, never Firebase.
   - Keep target capture at a device-aware resolution/frame rate with a long-edge cap; use measured stats and target hardware rather than assuming 60 FPS. Do not increase bitrate/resolution if it makes input latency worse.
   - Keep the controller view immersive and full-screen with only a compact status/control dock for Back and Disconnect. Show clear pending/denied/busy/connecting/live/failed/closed states.
   - Ensure video tracks render only for the active session. On every teardown remove the sink, release SurfaceViewRenderer/EGL/PeerConnectionFactory, close DataChannel and clear observers/listeners/queued ICE candidates.
   - Fix orientation/aspect handling. The controller maps touch from the displayed video content rectangle to target-normalised coordinates, accounting for letterboxing, rotation, changed source dimensions and resize. Never map a black letterbox region into a misleading edge touch.
   - Keep input independent of video decoding. The ordered DataChannel carries discrete tap/long-press/swipe/Back commands and acknowledgements; reject malformed/unknown operations, non-finite/out-of-range coordinates, oversized messages and commands from a closed/unapproved session.
   - Input dispatch must use only the explicitly user-enabled gesture-only AccessibilityService. It must not inspect UI trees, collect text, read passwords, scrape screens, bypass keyguard, operate protected system permission prompts or defeat secure-window restrictions.
   - Provide an explicit stop/disconnect action on both devices. A target stop immediately closes the peer, clears session state and updates presence; a controller disconnect removes its signalling record and stops local resources.

5. **Harden lifecycle, failure and reconnect states.**
   - Use a single state machine for signed-in, available, request-pending, approval-pending, projection-consent-pending, sharing, controller-connected, disconnected, denied, expired, failed and stopped.
   - Make each asynchronous callback session-scoped. An answer or ICE candidate from an old session must not attach to the newly selected target/session.
   - Apply Firebase onDisconnect cleanup and local teardown. Remove listeners and references in onStop/onDestroy as appropriate; also clear server-side stale presence using timestamps/expiry because process death may skip Activity callbacks.
   - Add a timeout for unanswered target approval and ICE connection. Expire pending requests, stop an abandoned capture when policy says no active session remains, and never report a session as live solely because Firebase says approved.
   - Reconnect must use a new session ID and redo in-app target approval. Obtain fresh MediaProjection consent whenever the old token/service no longer remains valid.
   - TURN configuration may continue to use this isolated lab's test-only relay setup. Coordinate future Worker adoption with Agent 9; do not copy a permanent TURN secret into source, APK, web code or logs.

6. **Add tests and run CI that exercises more than compilation.**
   - The current workflow provisions Java 17, Gradle 8.11.1 and Android API 35, then runs testDebugUnitTest and assembles the APK. The current repository tree has no meaningful lab unit-test suite, so a green test task can be nearly empty.
   - Add pure-Java/JVM tests for touch coordinate mapping across portrait/landscape/aspect ratios/letterboxing, input message parser allow-list/range checks, session expiry/state transitions, stale callback rejection, duplicate request suppression, single-controller target lock and reconnect ID freshness.
   - Add Android instrumentation/manual cases for target approval, MediaProjection consent, revoke/Stop sharing, background/foreground lifecycle, notification stop, orientation and accessibility gestures. Keep tests isolated from production HomeHost.
   - Update the workflow to build/test this app with a toolchain actually supported by its Gradle/AGP files; do not change versions blindly to match main if it breaks the isolated project. Ensure pull_request and push-to-main path triggers work and the test sources are included.
   - Run static lint/source checks where appropriate, JVM tests, APK assembly and any instrumentation task that can run in CI. Mark emulator-incompatible projection/accessibility tests NOT RUN rather than treating APK compilation as proof.
   - Do not modify .github/workflows/homehost-build.yml or .github/workflows/remote-access-foundation.yml.

7. **Run the two-device acceptance test and hand off evidence.**
   - Install the same lab APK on both intended devices. Test both host/controller role orientations over same Wi-Fi and different networks/mobile data.
   - Confirm both devices sign in once; the peer is listed; the target receives the right request; Decline prevents video/input; Allow plus Android capture approval starts full-screen video; tap, swipe, long press and Back act on the target; Disconnect stops both sides; reconnect starts a fresh approval/grant flow.
   - Test target app force-stop/process death, capture stop via notification, Android permission revocation, screen rotation, screen lock/secure-window boundaries, network interruption and recovery.
   - Record device model, Android version/build, app commit/APK hash, selected ICE candidate path (direct or TURN), video resolution/frame rate, input round-trip/visible-response measurement and every failure.
   - Do not claim “works on all networks” or “low latency” without repeated direct and relayed network tests and measured percentiles.
   - Report exact branch/base/head SHA, APK artifact/run, tests, physical results, known limitations and the reusable components (if any) that Agent 9/2 may evaluate for later integration. Reuse requires a separate review; this lab does not become production code by passing its own tests.

**Current lab limitation to retain:** the existing README already says the target process must remain alive for request prompts and a push wake service is not included. The workflow currently compiles/assembles the APK but lacks a substantive automated test suite. Solve and report these gaps without trying to bypass Android consent.

#### Agent 9 — remote-access security and transport foundation (fresh PR)

**Owned scope:** remote-access/** and .github/workflows/remote-access-foundation.yml. This workstream owns standalone protocol/security/transfer/Worker primitives and integration contracts. It does not own android/**, web/**, Firebase production rules or Remote Control Lab. At this audit the foundation files and three historical branches exist, but there is no active Agent 9 PR.

**Current source truth:** remote-access/README.md explicitly labels the foundation staged and says runtime integration is pending. The folder already contains P-256 command/key primitives, capability policy, replay protection, chunk codecs, resumable sender/receiver, signed receipts, browser crypto/command/Turn adapters and a Cloudflare Worker source. The Worker is not deployed and has no secrets configured. The production Android app still has the legacy CloudflareTurnManager credential path; the new Worker client is not yet integrated into that app.

1. **Audit the current foundations and historical branches.**
   - Read remote-access/README.md, docs/ARCHITECTURE.md, PROTOCOL.md, THREAT-MODEL.md, IMPLEMENTATION-PLAN.md, BASELINE-COMPATIBILITY.md, THEME-INTEGRATION-CONTRACT.md and shared/capabilities.json.
   - Read every Android primitive/test, the browser controller-session-crypto and signed-command tests, turn-credentials.js, Worker source/config/example, package files and .github/workflows/remote-access-foundation.yml.
   - Compare feature/remote-access-foundation, feature/remote-access-foundation-review and feature/remote-access-foundation-v2 to main. Preserve unique improvements and test cases; do not cherry-pick an older branch over the current integrated baseline without a file-level comparison.
   - Create a fresh Agent 9 branch from the latest main SHA and a separate PR. Report base SHA and owned paths first.

2. **Freeze the identity and product trust model.**
   - Use one authenticated Firebase account UID across the owner's two Android installations and optional browser controller. Android installations have stable per-install device IDs and may have non-exportable P-256 keys in Android Keystore. Browser controller key is ephemeral and memory-only.
   - The receiving host remains the security enforcement point. Each command is bound to authenticated UID, controller ID, exact target device ID, session ID, operation ID, capability, operation, increasing sequence, issue/expiry timestamps, 256-bit nonce, exact payload digest and P-256 signature.
   - The product's current architecture is same-account auto-enrolment and receiver verification. The QR invitation, mutual pairing and local PairingTrustStore classes retained in remote-access are experimental leftovers from an earlier proposal; do not turn them into a required user-facing product flow or add a second pairing wizard.
   - Keep the six-digit Nerds Only local workspace PIN separate from Firebase authentication and remote command authorization. Do not treat it as a substitute for session signatures, account auth or device-local permission.
   - Never put private keys, Firebase service credentials, TURN permanent keys, Analytics tokens or reusable ICE credentials in Git, APK/browser bundles, SharedPreferences, Firebase records or logs.

3. **Complete and test P-256 identity/signature interoperability.**
   - Keep the strict secp256r1/P-256 key parameter validation. Reject other curves and malformed public keys even when a caller claims the key type is EC.
   - Keep Android's DER-to-P1363 adapter exact and test both directions, leading zero padding, long-form invalid DER lengths, negative/truncated integers, wrong signature size and malformed sequence.
   - Ensure Android Keystore private keys are non-exportable; public key registration is bound to authenticated UID and the exact stable device ID. Handle key invalidation/reinstall by requiring a new enrolment and new session rather than falling back to a software plaintext private key.
   - Keep browser CryptoKey private material non-extractable and memory-only. Clear references on sign-out, page reload, selected-controller session close and expiry.
   - Add a shared deterministic cross-platform test vector that is signed by browser WebCrypto and verified by the Java implementation, and vice versa where supported. Include exact transcript bytes and 64-byte P1363 signature encoding; don't compare only parsed JSON fields.

4. **Complete command authorization as one fail-closed receiving pipeline.**
   - Keep one allow-list for capability IDs and operations. Reject unknown capability/operation, too-large payload, wrong protocol version, wrong UID, wrong controller, wrong target, wrong session, expired/not-yet-valid timestamps, stale/duplicate nonce, sequence rollback, invalid signature, payload digest mismatch, revoked session or absent local grant.
   - Evaluate current Android readiness for each operation: user-selected storage scope, notification access, camera/microphone runtime permission, monitoring armed state, correct foreground service, hardware availability and explicit confirmation. A previous permission grant is not sufficient when the current service/hardware state is unavailable.
   - Keep capability requests distinct from granted capabilities. A capability can be requested, granted by account/session policy, denied by device permission, unavailable by hardware/service state or unimplemented. Never infer success from missing telemetry.
   - Make RemoteCommandAuthorizer verify the exact source/target/session context, signature, payload digest, expiry, nonce, sequence and capability policy before any operation executes. ReplayGuard commits the sequence atomically only after all prior validations pass. A failed validation must not advance state; process/service restart invalidates the active session and requires a new handshake.
   - Keep replay memory bounded; at capacity reject or close an old session rather than evicting replay state for an active session.
   - Add tests for every denial path, including null/oversized fields, wrong account/target/controller/session, invalid signature, tampered payload, clock boundary, duplicate nonce, old sequence, sequence overflow, expired/revoked session, disabled permission/service, missing capability grant, repeated session-close, capacity exhaustion and concurrent submissions.
   - Keep public error codes stable and safe. Never leak signing key bytes, nonce secrets or internal provider responses.

5. **Complete bounded resumable file transfers.**
   - Keep binary transfer chunks off Firebase. Firebase carries only authenticated signalling/session/metadata; WebRTC DataChannel carries chunk bytes.
   - Preserve bounded chunk size, transfer ID, file name/path validation, sequence/offset, per-chunk hash, backpressure, durable ACK/checkpoint and final SHA-256.
   - Receiver must write to a private partial file, validate every offset/chunk/hash, flush and persist a bounded checkpoint, reject conflicting duplicate chunks, validate final byte count and digest, and only then atomically commit to the selected destination. A failed or cancelled transfer must never appear as a completed file.
   - Sender must resume only from an authenticated receiver checkpoint that matches transfer ID, source size/hash, target device, session and chunk size. A checkpoint from another file/session or a future/non-aligned offset is rejected.
   - Signed FileTransferReceipt must bind owner UID, sender/receiver device IDs, session, transfer ID, file name, size, SHA-256 and completion time; validate it against the expected transfer context and pinned peer key.
   - Test crash/restart at several offsets, duplicate/conflicting chunks, out-of-order chunks, corrupted chunks, wrong resume checkpoint, path traversal, filename collision, disk full, cancellation, source mutation during send, final hash mismatch and atomic-rename unsupported. If atomic finalisation is not supported by the filesystem, retain the partial and report failure rather than claiming completion.
   - Keep any prototype DurableCommunicationStore clearly unintegrated until its Android Keystore encryption, crash recovery, schema migration, lifecycle and instrumentation tests exist. Do not claim durable messages/notes are complete based on that file.

6. **Harden the Cloudflare TURN credential Worker before any deployment.**
   - Treat remote-access/cloudflare/worker/src/index.ts as source, not a deployed backend. Verify current Cloudflare API semantics and dependency versions before changing the integration.
   - Verify Firebase ID tokens using the configured Firebase secure-token JWKs, exact project issuer/audience, RS256 algorithm, valid subject, iat/auth_time bounds and signature. Reject missing, malformed, wrong-project, expired and invalid tokens.
   - Enforce the configured owner UID allow-list. Keep CORS restricted to the exact Pages origin; native clients may omit Origin but still require a valid Firebase token and owner UID. Deny unexpected browser origins, non-POST methods, oversized requests and missing configuration.
   - Generate only short-lived TURN credentials (current contract: 600 seconds). Do not return the permanent Cloudflare TURN key or Analytics token. Do not log tokens, TURN usernames/passwords, full request headers or raw provider bodies.
   - Query monthly TURN egress and fail closed for new TURN issuance if Analytics is unavailable, malformed, incomplete or indicates the 200 GB issuance threshold was reached. Preserve direct STUN/P2P when TURN is unavailable. State truthfully that issuance cutoff is not an instantaneous absolute billing cap because existing allocations and analytics delay remain.
   - Verify correct response cache policy (no-store), expiration metadata, authenticated TURN server presence, bounded response payload and safe error mapping. Verify any cookie/header behaviour against the deployed Cloudflare API; do not assume a process-global mutable cookie is safe for all Worker requests without evidence.
   - Add Worker tests using a local test harness with mocked Firebase JWK/token verification and mocked Cloudflare TURN/Analytics endpoints. Cover valid owner, wrong UID, wrong issuer/audience/algorithm, expired token, missing secrets, bad Origin/preflight, oversized body, Analytics failure/partial results, threshold reached, TURN API rejection, malformed ICE response, TTL/expiry and no-secret/no-provider-detail response. The tests must never need production secrets.
   - Run Worker typecheck and unit tests. Keep wrangler.toml.example as placeholders only. A successful local typecheck is not deployment.

7. **Make browser and Android adapters compatible with one protocol.**
   - Keep remote-access/web/controller-session-crypto.js, signed-command.js and turn-credentials.js as the shared browser security/credential modules. Add tests for key non-extractability, transcript canonical bytes, P1363 output, operation/capability allow-list, payload size, nonce length, sequence/time limits, abort handling, redirect errors, stale credentials and selected ICE route.
   - Keep WorkerTurnClient as a native adapter source; it is not production-connected merely because the class compiles. Keep permanent TURN secrets out of it.
   - Align the capability catalogue, Java enums, JavaScript allow-lists and Worker endpoint response with one versioned schema. Add a machine-readable contract fixture and test that all implementations agree on names/versions/maximum sizes/status codes.
   - Coordinate with Agent 10 for browser-module integration and Agent 2 for Android host/device-key/receiver integration. Send exact API signatures, transcript test vector, expected credential response and migration notes. Do not edit web/** or android/** from this branch.

8. **Use CI to prove all isolated foundations and state what remains untested.**
   - Preserve .github/workflows/remote-access-foundation.yml's current Java 17, standalone policy tests, Android API compilation, Node browser crypto tests and Worker typecheck; add the Worker unit-test command and cross-platform vectors.
   - Keep the job read-only and secret-free. It should not require an actual Cloudflare key or deploy the Worker.
   - Pin Node/toolchain/package lock files; avoid unconstrained npm install for a security-sensitive Worker where a lockfile can be committed.
   - Run the full policy script, Java/browser crypto tests, Android API compile, Worker tests and typecheck on the final pushed head SHA. Provide the exact log/run link.
   - Mark production Android integration, browser dashboard integration, Worker deployment, real TURN routing, resumable live transfer and physical NAT/device tests as pending until their owners complete them.

9. **Deliver integration contracts, not unreviewed production claims.**
   - Send Agent 2 a native contract for Android Keystore key lifecycle, session handshake, RemoteCommandAuthorizer context creation, receiver policy checks, transfer adapter and WorkerTurnClient. Identify exactly which classes remain test-only until wired.
   - Send Agent 10 the browser module import contract, signed-session/session-command fixtures, Worker URL configuration and credential renewal/route-inspection API. Agent 10 owns web/** and chooses when to integrate it.
   - Update only remote-access/** documentation and the owned workflow. Report branch/base/head SHA, all test commands, test vector checksums, Worker deployment state and unimplemented host/portal work.
   - Do not mark remote access as production ready until Agent 2 and Agent 10 have integrated the compatible code and real-device tests pass.

**Current Agent 9 baseline corrections:** the remote-access README already warns that the Worker is undeployed, permanent TURN secrets are still in the legacy production Android path, the Worker source is not connected to the production host, and DurableCommunicationStore is a prototype. Preserve those distinctions. Do not convert the old QR-pairing classes into the chosen same-account product identity model.

#### Agent 10 — NEXUS third-phone browser portal, Firebase and Pages delivery (fresh PR)

**Owned scope:** web/**, config/**, firebase.json, database.rules.json, index.js, package.json, babel.config.js, metro.config.js and .github/workflows/homehost-pages.yml. The user-facing outcome is the browser controller that signs into the same Firebase account and can select either enrolled Android device. Agent 10 does not own Android device services, remote-access security primitives, Remote Control Lab or Little World component source.

**Current baseline to preserve:** web/index.html/app.js/styles.css already provide browser sign-in, account-scoped device discovery, one selected-device WebRTC session, remote file browse/download/upload, read-only Notes, notification history and browser-originated calls when host call standby is enabled. Firebase is used for authentication/device metadata/WebRTC signalling; the actual file and media payload travels through WebRTC. The current page is a generic 900px dashboard with a single selected target; it is not yet the finished narrow-third-phone-first NEXUS console. The current browser auth uses browserSessionPersistence.

1. **Audit current app, config and deployment before redesigning the UI.**
   - Read docs/architecture/WEB-CONTROL-PORTAL.md, web/index.html, web/app.js, web/styles.css, web/firebase-config.js, config/firebase-web.template.js, firebase.json, database.rules.json, .github/workflows/homehost-pages.yml and root React Native package/build files.
   - Trace all existing browser DataChannel messages and host handlers for file list/download/upload/cancel/ACK, Notes list/read, notification history and call negotiation. Read the Android/Worker code as a read-only contract dependency; do not claim a button can invoke an operation unless an actual host handler and device permission/service path exist.
   - Identify where browser calls, file transfers, TURN status/credentials, connection teardown and active device selection are implemented. Preserve working event/data contracts unless Agent 2/9 approve a versioned change.
   - Create a fresh Agent 10 branch from the latest main SHA; compare the current web branch and any relevant previous portal branch/history before porting unique improvements. There is no active Agent 10 PR at this audit.
   - Keep the production static site deployment limited to web/**. Do not move the website into the native Android WebView or replace the native app shell with a website.

2. **Complete the NEXUS device-selection and multi-device control model.**
   - The browser signs into the same Firebase Auth account used by the two HomeHost devices. It is a controller session, not another Android host: do not generate a deviceId or write a fake device registration for the browser.
   - Preserve browserSessionPersistence as the default unless the owner explicitly approves another session-storage policy. Clear password fields after sign-in; offer an obvious sign-out; tear down all active calls, peer connections, DataChannels, transfer writers and Firebase listeners on sign-out.
   - Keep both enrolled Android devices in a stable device overview. Show a name, freshness/last-seen timestamp, real status and capabilities reported by that device. Distinguish OFFLINE, STALE, UNKNOWN, permission-denied, service-inactive and available; do not call a device ONLINE because an old database record exists.
   - Let the user select phone A, return to the device overview, select phone B and switch targets without signing out or repeating account setup. A switch must first close the previous session and release local resources; stale callbacks from A must not update B's selected-device UI.
   - Bind every action, listener path, transfer and status panel to the exact selected device ID under the authenticated UID. Never interpolate an untrusted device name into innerHTML; use DOM textContent.
   - Design narrow-phone-first: clear device chooser, selected-device header, high-value status, concise feature navigation, readable transfer list, large touch targets and a usable return-to-devices action. Desktop can expand the same information hierarchy, not create a second divergent dashboard.
   - Keep the existing single auth surface; do not add independent accounts, pair codes, QR registration or a browser-side permission bypass.

3. **Harden Firebase data shape and security rules without breaking the existing host.**
   - The current database.rules.json has root read/write false and permits authenticated users to read/write only their own /users/{uid} subtree. This is the essential privacy boundary; do not replace it with public or cross-UID access.
   - Audit every actual Android/browser path under users/{uid}: devices, device presence, ICE servers/turnStatus, sessions/SDP/ICE candidates, Notes responses, notification history, call state and transfer metadata. Add validation/index rules where the current write schema is stable and the rules can express it.
   - Keep host-owned writes and browser/controller writes distinct where feasible. A same-account browser can write only within its UID tree, but this rule alone does not authenticate a signed remote command or prove that a device approved an operation; the receiving Android host must enforce Agent 9's signature/capability/session contract.
   - Use Firebase Emulator Suite/rules-unit-testing for allowed same-UID reads/writes, denied cross-UID reads/writes, unauthenticated requests, malformed device/session schema and path-level access. Do not weaken rules merely to make a demo connect.
   - Preserve the exact existing schema until tests prove a tighter rule is compatible with current Android clients. Coordinate any native path or field rename with Agent 2 and Agent 9 before changing it.
   - Keep Firebase web API key/app ID/project/database URL as public client configuration only. Never add service-account JSON, Admin SDK private key, Firebase service credentials, TURN permanent key or Cloudflare Analytics token to web/**, config/**, pages artifacts or localStorage.
   - Keep web/firebase-config.js and config/firebase-web.template.js consistent. Place only the public Firebase project fields in the shipped static bundle; no secret configuration is required for Firebase client authentication.

4. **Integrate the current WebRTC features without sending payload through Firebase.**
   - Keep Firebase as Auth/device registry/presence/signalling only. Do not upload file bytes, screen frames, audio or video blobs to Realtime Database or static storage.
   - Keep SDP and ICE candidate exchange session-scoped and bound to UID/device/session IDs. On disconnect, timeout, sign-out, target switch or page shutdown, remove the Firebase session record and listeners.
   - Preserve current browser DataChannel support for file listing, download and upload. Retain File System Access API streaming for large downloads where supported; do not load multi-gigabyte files into a JavaScript Blob or RAM fallback. Clearly show unsupported-browser capability and never say a transfer succeeded merely because the local stream was written.
   - Preserve bounded chunk upload, DataChannel backpressure, upload ACK waits, completion size verification, cancellation and partial-file cleanup. Add digest/verified-completion display only when the host supplies the expected checksum/receipt.
   - Preserve read-only Notes and notification history. Treat them as optional host capabilities with truthful unavailable/permission states. Do not add note write/delete, arbitrary file paths or Android private database access from the browser.
   - Preserve current browser-to-device call behaviour and local microphone permission prompt. Display the target's actual call readiness/permission state. End the call and stop browser media tracks on target switch, disconnect, tab/page lifecycle and sign-out.
   - Camera viewing, monitoring, remote input, durable messages, remote control or pairing are not enabled just because UI space exists. Add them only after Agent 2/9 exposes a stable signed capability/action contract and a device-side implementation.

5. **Consume Agent 9's security/Worker modules through an explicit interface.**
   - Coordinate with Agent 9 before integrating remote-access/web/controller-session-crypto.js, signed-command.js or turn-credentials.js. Treat their exported functions and test vectors as the source interface; do not copy their crypto/signature code into web/app.js.
   - Each browser controller session uses a fresh non-extractable P-256 WebCrypto private key held in memory only. Clear it on sign-out, page reload, target/session switch and expiry. The browser does not store private keys in localStorage, IndexedDB, URL parameters or Firebase.
   - Sign the exact session transcript/command bytes expected by Android: account UID, controller ID, target ID, session/operation IDs, allowed capability/operation, sequence, issue/expiry window, 256-bit nonce and payload digest. Do not invent another canonical JSON or signature format.
   - Every command is an allow-listed operation with a bounded payload. UI hiding is not authorization; the Android receiver must reject an unsigned/expired/replayed/ungranted command. Keep the older unsigned legacy browser transport only as a compatibility path until Agent 2 has migrated the receiver; do not silently claim it is secured.
   - Obtain short-lived TURN credentials from Agent 9's HTTPS Worker adapter using the current Firebase ID token in an Authorization header, no-store, credentials omitted and redirects rejected. Never place the token/credentials in URL, database, logs or persistent browser storage.
   - Start with direct P2P/STUN and TURN candidates available according to the shared policy. Use actual selected candidate-pair statistics to display direct vs relay route. If the first direct/ICE attempt fails, allow only the agreed bounded relay ICE restart and preserve the active session/transfer state.
   - Refresh short-lived TURN credentials before expiry (current Worker contract is 10 minutes; target renewal around 8 minutes) only when the selected route uses TURN. Do not restart healthy direct sessions unnecessarily.
   - Keep the UI available when Worker/TURN fails if direct STUN/P2P can still work; show relay unavailable and the actual route rather than pretending relay is ready.

6. **Make the portal truthful, private and resilient.**
   - Separate account state, device freshness, transport state, capability state, permission state, active session and transfer state in the UI. One “connected” boolean must not imply all capabilities are usable.
   - Validate all Firebase/host-provided strings and numbers before display. Use textContent and safe DOM construction for names, filenames, notification content, Notes titles/text, status/error details and route labels. Avoid dynamic innerHTML.
   - Add explicit loading, empty, denied, stale, offline, error, retry and disconnected states. Never map missing data to 0%, online, complete, granted or empty-success.
   - Do not request microphone/camera until the user deliberately starts a call or another approved capability. Stop media tracks and release peer resources deterministically.
   - Add CSP appropriate for the Firebase SDK/CDN modules, WebRTC and exact application origins. Keep no inline JavaScript/eval or arbitrary third-party analytics. Pin CDN module versions and review the required connect-src for Firebase Auth/Realtime Database and the approved TURN Worker. Do not copy the stricter plugin-bundle connect-src none policy to this network-enabled website.
   - Preserve the site's HTTPS-only delivery and accessible/mobile layout: visible focus, keyboard use, contrast, text zoom, safe-area insets, 44–48dp touch targets and reduced-motion support.

7. **Add functional tests for browser, Firebase and protocol behaviour.**
   - Add unit tests for device freshness/selection, switch-target teardown, session lifecycle, ICE candidate queueing, Worker credential expiry/renewal, route detection, signed-command payload bounds, malformed Firebase objects, safe DOM rendering and status-state mapping.
   - Add rules tests using Firebase Emulator for same-UID allow, cross-UID deny, anonymous deny and malformed path/schema rejection. Keep emulator data isolated and reset per test.
   - Add integration tests against mocked WebRTC/Firebase adapters for browser sign-in, device A → device B switch, disconnect during ICE setup, sign-out during transfer, transfer cancel/ACK timeout, call end and page reload cleanup.
   - Test actual supported browser families. The current large-file path depends on secure-context File System Access API support; where unsupported, explain the limitation rather than falling back to an unbounded RAM buffer.
   - Coordinate signed-session and Worker contract test vectors with Agent 9 and the host receiver handshake with Agent 2. A browser test that only verifies its own signature generation is not proof the Android verifier accepts it.

8. **Make GitHub Pages deployment reproducible and safe.**
   - Preserve .github/workflows/homehost-pages.yml as the owner-controlled deployment workflow. It currently deploys only on push to main/manual dispatch, verifies web/index.html, web/app.js and web/firebase-config.js, rejects REPLACE_ placeholders and uploads only the web directory.
   - Add a pull_request validation path that checks HTML/JS/CSS, test suites, config placeholders and rules tests without deploying. Keep deployment credentials scoped to GitHub Pages permissions; do not give a PR build write/deploy access.
   - Ensure web/** changes trigger validation/deploy; ensure firebase.json/database.rules.json/config template changes trigger the appropriate non-deploy validation. Do not push Firebase rules to production from an ordinary Pages deploy.
   - Preserve the separation between root package.json/index.js/Metro/Babel for the React Native Android host and web/app.js for the static site. If changing root dependencies is necessary, coordinate with Agent 7 and Agent 1; do not remove React Native packages because the portal uses Firebase CDN modules.
   - Test a clean Pages artifact with only web/ content and verify relative asset paths, Firebase config, HTTPS, auth persistence, device discovery and no leaked local environment/config files.

9. **Coordinate API compatibility and complete the portal handoff.**
   - Send Agent 9 the exact browser adapter needs for signed session proofs, command envelopes, capability IDs and Worker TURN credentials. Do not modify remote-access/**.
   - Send Agent 2 the exact Firebase session schema, target actions, browser controller identity fields, file/Notes/notification/call protocol and any receiver changes required. Do not modify android/**.
   - Send Agent 1 the feature list that is actually integrated, any UI-only/future workspace items, the browser/Android compatibility matrix, Firebase rules test result and Pages workflow run.
   - Report exact branch/base/head SHA, changed paths, browser/Node/emulator commands, CI result and physical third-phone tests. Keep the browser features that already work while migrating one protocol at a time.
   - Do not call NEXUS complete until a real third Android phone can sign into the same account, see both enrolled phones, select either, switch between them, run the currently supported actions and see truthful offline/permission/unavailable states with secure session teardown.

**Current portal risks to preserve in the work plan:** the present dashboard connects to one selected target at a time and requires a return-to-devices flow to switch; browser auth uses session persistence; Firebase rules currently isolate each UID but have only broad per-user read/write permissions; the active Pages workflow deploys on main but has no PR validation job; the browser still uses the legacy host signalling/DataChannel path until Agent 2/9 integration. Do not claim the new signed-command or Worker architecture is live until both ends are connected and tested.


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
