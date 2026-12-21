# HomeHost

**HomeHost is a simple, game-first Android app.** The core product is the arcade: six self-contained games, a clean launcher and ordinary game settings. Device-control, messaging, storage and monitoring do not belong in the core game runtime. **Nerds Only remains an optional destination in Settings, delivered as an importable plugin inside HomeHost—not as a second Android app.**

This repository is a consolidation of the active HomeHost drafts. It includes integrated app code, optional test applications, and unfinished security/remote-access foundations. A source file, passing unit test or successful APK build does not by itself mean a feature is production-ready.

> **Important migration note:** the current `main` source snapshot still contains legacy Nerds Only modules and related settings/theme code. The agreed target is a signed `.hhplugin` bundle: HomeHost verifies the bundle, stages it in private app storage, and renders its local HTML/CSS/JavaScript in a restricted in-app WebView. This implementation is being developed in draft PRs #45 and #46 and is not yet complete or merged. Preserve the existing feature work while changing its delivery boundary; do not interpret legacy modules as permission to add privileged features to the core game runtime.

## Product direction

### Core app

- Open directly into a simple arcade launcher.
- Keep the six games independent, playable and usable offline.
- Keep ordinary settings focused on gameplay, display, accessibility, sound, haptics and saved progress.
- Do not put remote-device controls, camera/microphone access, messaging, file management or monitoring in the core app.
- Keep the game engines and their resources independent of experimental companion and remote-access code.

### Optional, importable Nerds Only plugin

Nerds Only remains the final destination in ordinary Settings. Before a plugin is imported, it opens a polished **Developer & Beta Tester Access** page explaining that both a verified plugin and a safety key are required. The page will provide a configurable trusted download action (with a clear not-published-yet state until a signed release exists) and an import action for a downloaded bundle.

The plugin is a versioned, signed `.hhplugin` ZIP bundle containing a manifest and local HTML/CSS/JavaScript UI/assets. HomeHost—not the bundle—owns signature and compatibility checks, file-hash/size/path validation, private staging and atomic activation. The verified bundle is rendered inside HomeHost through a restricted local WebView and a narrow, versioned, allow-listed in-process JavaScript/native bridge. Safety-key verification and rate limiting remain host-owned.

This is **not** a standalone APK, Android application, launcher, package query or cross-app ContentProvider. No arbitrary DEX/native-code execution is allowed from the bundle. The six-game app must remain complete and useful without the plugin, while the existing J.A.R.V.I.S./Mochi dashboards, themes and wider Nerds Only capability work remain in scope for the optional extension. Draft PRs #45 and #46 implement the plugin-side bundle and core-side host respectively; integrated CI and physical-device acceptance are still required before this architecture can be called complete.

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
| Legacy Nerds Only/J.A.R.V.I.S./Cute Mode workspace | Native/reference sources remain in the current snapshot; the bundle UI is under development | Preserve the existing work and package the optional experience as an imported in-app plugin; no separate app |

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

The command above describes the current `main` source snapshot, which still contains legacy Nerds Only modules. The games-only host and importable `.hhplugin` implementation are being changed on draft PRs #45 and #46; do not treat this legacy build command as proof that the new host/import/runtime boundary is complete.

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
- The games-only core must not inherit remote-access permissions, services or dependencies from the optional Nerds Only plugin. The plugin must not gain unrestricted access either: privileged capabilities stay host-owned and are exposed only through an explicit, versioned allow-list.
- Verify the signed bundle before import; reject unsigned or incompatible bundles, path traversal, unexpected files, oversized entries and arbitrary executable payloads. Keep the WebView local-only, restrict navigation/resources with a content security policy, and do not expose the bridge to unverified content.

## Acceptance still required

The consolidated source has automated CI coverage, but these real-device checks remain outstanding:

1. Install the Standard and Mochi Cuteness Lab APKs on the original Redmi Pad and Samsung Galaxy M06 5G.
2. Check layout, touch targets, board clearance, animation/reduced-motion behaviour, accessibility labels and text scaling.
3. Test every game through a full play/restart/restore cycle.
4. Test Kiki clip availability, speaker/headphone levels, latency, interruptions, mute/volume controls and lifecycle behaviour.
5. Launch Little World, navigate back, background/foreground the app and check Activity lifecycle.
6. Test the Remote Control Lab independently on two physical phones, including consent, disconnect/reconnect and target-side stop.
7. Complete a security review and production-runtime migration before describing the remote-access foundation as a working product capability.
8. Complete the signed `.hhplugin` flow end-to-end: trusted download configuration, import, signature/manifest/hash/path/size validation, private staging, atomic activation, restricted WebView rendering, safety-key gating and rollback/recovery. Verify that no standalone plugin APK/application/launcher/provider is produced and that the six-game app remains complete when no plugin is imported. Complete same-device acceptance of the integrated host and plugin.

No physical-device acceptance is claimed by this README.

## Project structure

~~~text
HomeHost/
├── android/                 Main Android project and current app flavours
├── device-status/           Shared device-status contract
├── nerds-only-access/       Legacy native/reference source retained during in-app bundle migration
├── remote-control-lab/      Standalone two-phone test application
├── remote-access/           Staged security/protocol foundation
├── scripts/                 Source validators and Kiki voice-bank generator
├── docs/                    Product, progress, architecture and audio notes
├── web/                     Existing browser portal/controller
└── .github/workflows/        CI and manual developer workflows
~~~

## Working rule

Keep the base app simple. Prefer one coherent implementation over parallel drafts. When implementations overlap, preserve stable interfaces, tests and the more complete verified behaviour; combine complementary work rather than duplicating it. Keep experimental systems isolated until their integration and acceptance criteria are met. The Nerds Only packaging change must not delete or de-scope the existing dashboards, themes, companion work, remote-control lab or remote-access plans. Update this README and the relevant architecture/progress document whenever the implementation boundary changes.
