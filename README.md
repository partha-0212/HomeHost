# HomeHost / Mochi Hub

HomeHost is a game-first Android application whose public app is branded **Mochi Hub**. It combines a six-game native arcade, a protected Nerds Only area with J.A.R.V.I.S. and Cute Mode themes, an existing Firebase/WebRTC browser controller, and Mochi's expanding virtual-companion experience.

This repository also contains two deliberately separate engineering areas: an offline Kiki voice test flavour and a standalone two-phone remote-control laboratory. The secure remote-access foundation is staged source and tests; it is not yet wired into the production runtime.

The status labels below distinguish integrated product code, isolated prototypes, unfinished features and physical-device acceptance. A successful compile is not proof of an end-to-end feature.

## At a glance

### Integrated in the main app

- Six native Android games: 4096, Maze, Tetris, Snake, Sudoku and Minesweeper.
- A responsive game-first launcher with recognisable game artwork.
- One nested Android-style Settings hierarchy.
- Protected Nerds Only access with two separate native themes: J.A.R.V.I.S. and Cute Mode.
- Shared device-status snapshots consumed by both internal themes.
- Firebase email/password sign-in, per-installation device identity and existing HomeHost browser/device signalling and transfer paths.
- Existing browser-controller device selection, file operations, notification-history display and WebRTC call path when the target's local standby is available.
- Separate J.A.R.V.I.S. and Cute Mode interaction sounds, six game music identities and a curated CC0 game-effect set.
- Mochi's home thought panel, one-use invitation bell, shared six-game session controller and eighteen entrance profiles.
- Seven-character cast, emotion-matched rendering, character-specific accessories and stable dialogue IDs.
- React Native 0.89.1 Android host and the selectable Little World cast preview.

### Integrated as isolated development/test work

- A Mochi Cuteness Lab Android product flavour for local playback of pre-generated Kiki clips. The normal Standard flavour remains silent.
- A standalone remote-control-lab Android app for experimenting with full-screen screen sharing and gesture-only input between two phones.
- A remote-access security/protocol foundation containing policy, crypto, signed-command, replay-guard, transfer-resume and Cloudflare Worker source plus isolated tests.

### Not complete

- The full Little World pet room, including persistent needs, pet actions, room objects, conversation memory, push-to-talk, STT and an LLM reply brain.
- The complete generated Kiki OGG clip bank. The generator and playback path exist; the full bank has not been generated and committed by default.
- Live Kitten TTS synthesis inside Little World. Current Kiki playback uses pre-generated clips, not runtime TTS.
- Production integration and deployment of the secure remote-access foundation and TURN Worker.
- The remaining durable messaging/notes-sync, fully symmetric two-phone session, production monitoring and final NEXUS browser experience.
- Physical-device acceptance on the original Redmi Pad and Samsung Galaxy M06 5G, plus release signing and upgrade tests.

## Product structure

~~~text
HomeHost / Mochi Hub
├── Android app
│   ├── Native arcade: 4096, Maze, Tetris, Snake, Sudoku, Minesweeper
│   ├── Nested Settings
│   └── Nerds Only
│       ├── J.A.R.V.I.S. theme
│       └── Cute Mode theme
├── Mochi companion
│   ├── Native home/game companion
│   ├── Seven-character cast and dialogue
│   ├── React Native Little World preview
│   └── Optional offline Kiki clip playback in Cuteness Lab
├── Existing browser controller
├── remote-control-lab (separate Android test application)
└── remote-access (staged security/protocol foundation)
~~~

The arcade and ordinary Settings remain native Android. React Native is mounted only through the Little World Activity. The browser controller is a separate third-phone surface. The remote-control lab is a separate app and does not replace the production APK.

## Native arcade

The six games are independent native screens and engines. Each retains its own local game state, difficulty, sound effects, soundtrack and saved records. Mochi's companion is docked outside the active board hit area.

| Game | Purpose |
|---|---|
| 4096 | Number-tile merging with a 4096 target |
| Maze | Amaze-style arrow-clearance maze |
| Tetris | Falling-block puzzle |
| Snake | Grid-based grow-and-avoid game |
| Sudoku | Number-placement puzzle |
| Minesweeper | Grid deduction puzzle |

The recognisability-art draft contributed improved artwork for 4096, Maze, Sudoku and Minesweeper. The current Tetris and Snake artwork is retained. Older game-engine and screen snapshots were not used to replace the newer integrated versions.

### Settings and Nerds Only

One normal Settings destination provides nested pages for display, accessibility, sound, per-game preferences, saves, notifications, assets/storage, support and recovery.

Nerds Only is the final protected destination. All non-game device systems belong behind that gate. The two themes use separate design systems and sound identities:

- **J.A.R.V.I.S.**: restrained high-tech panels, telemetry, cyan/ice/amber accents and crisp electronic feedback.
- **Cute Mode**: warm Mochi-themed panels, plush character language, soft pops and gentle sparkle/loading cues.

The browser controller is J.A.R.V.I.S.-styled only. It does not expose a Cute Mode selector and cannot grant a target phone's local Android permissions.

## Mochi and the seven-character cast

Mochi is the lead character. Six supporting friends have separate jobs rather than being recoloured duplicates.

| Character | Role |
|---|---|
| Mochi | Lead companion and host |
| Pip | Scout and messenger |
| Nori | Caretaker and comfort keeper |
| Sunny | Celebration spark |
| Miso | Quiet planner |
| Berry | Playmaker and comic relief |
| Matcha | Puzzle scout and clue spotter |

Each character has a stable base identity, a distinct silhouette, coordinated expressions, emotion-matched speech/halo colours and character-specific accessories. Accessory selection avoids an immediate repeat when alternatives exist.

Current authored content:

- **100** home comments with stable home IDs and speaker/emotion metadata.
- Roughly **500** contextual game dialogue variants across the six games.
- **280** cold-start welcome phrases, kept as a separate bank.
- **28** initial Little World preview thoughts, four per character.
- **18** game entrance profiles: nine invited and nine mock-offended/uninvited styles.

The invitation bell is one-use. When the player invites Mochi, she enters when the game opens. Without an invitation, she stays hidden and excluded from accessibility until the game engine accepts the first state-changing action. Invalid/no-op inputs do not trigger her. The invitation tone persists for the round and changes entrance and outcome reactions.

Specifications:
- docs/architecture/MOCHI-CHARACTER-CAST.md
- docs/architecture/MOCHI-COMPANION.md
- docs/architecture/MOCHI-VIRTUAL-COMPANION-EXPANSION.md

### Little World: current boundary

The home mascot opens a native-hosted React Native preview. The flower placeholder has been replaced by a selectable seven-character roster, featured-character panel, authored thoughts, emotion-matched palettes and random accessories.

This is a **cast preview/integration shell**, not the finished pet room. Persistent pet needs/moods, feeding/tickling/cuddling/rest interactions, room inventory, local conversation memory, push-to-talk, speech recognition, a local LLM and live TTS are not yet delivered as a complete feature.

## Kiki voice: offline test flavour only

The selected voice identity for Mochi is **Kiki from Kitten TTS Mini 0.8**. The voice implementation is separate from the Standard product build.

Implemented:
- Stable IDs for startup, home and game lines.
- Voice catalogue and developer export of fixed authored text.
- Local MediaPlayer for packaged OGG clips, with asynchronous preparation, cleanup and Android audio-focus handling.
- Persistent thoughts/spoken cadence scheduler targeting approximately 40% spoken lines, a 15-second ordinary speech gap, no consecutive ordinary spoken lines and a short home-speech cap.
- Voice enabled and volume controls inside the Cuteness Lab flavour.
- Manual voice-bank generator and static validator.
- Separate mochiLab product flavour and manual GitHub Actions workflow.

Not implemented:
- No runtime TTS synthesis runs inside Android.
- No microphone permission is added for this voice feature.
- No STT, LLM, voice cloning or cloud speech service is used by the test flavour.
- Supporting characters are not assigned Kiki's voice; they remain voice-pending.
- The complete OGG clip bank is not generated/committed by default. Missing clips remain silent thoughts.
- Live voice conversation belongs to future Little World work, not the current native home/game player.

The normal **Standard** flavour is silent. The optional **Mochi Cuteness Lab** flavour has voice controls and can play a local Kiki clip only when the matching stable-ID asset exists. It uses application ID suffix .mochilab and a manifest overlay that removes Internet, camera, microphone, storage-management, host-service and notification-listener capabilities not needed for local voice audition.

See docs/MOCHI-VOICE-AUDITION.md. The workflow .github/workflows/mochi-voice-lab.yml is a manual developer workflow, not an automatically published voice pack.

## Audio, haptics and licensing

Sound is part of the interaction design. The current app has six distinct game soundtrack mappings, an integrated shared/game CC0 effect set and separate J.A.R.V.I.S./Cute Mode theme feedback.

- The shared PlinkFX selection is integrated as **33 individual CC0 OGG effects**.
- Six game music identities remain separate.
- J.A.R.V.I.S. and Cute Mode have independently selected touch/entry sound families.
- Runtime manifests and the source register record provenance and licensing.
- Music, interface effects and game effects have separate controls.
- Haptics use Android action-oriented feedback and respect preferences.

Audio documentation:
- docs/audio/SOUND-ASSET-REGISTER.md
- docs/audio/RUNTIME-AUDIO-CONTRACT.md
- docs/audio/HAPTIC-AND-MOTION-MAP.md
- assets/audio/README.md

Physical-speaker/headphone loudness, loop seams and subjective fit still need device review. Paid theme-pack archives are not committed to the public repository.

## Existing device and browser runtime

The main Android app and browser retain the existing HomeHost Firebase/WebRTC integration. At source level the product includes account sign-in, installation/device registration, host services, browser-to-device file operations, notification-history retrieval and a WebRTC call path when the target device's local standby state permits it.

Do not treat the presence of these code paths as proof of every operating mode. Android background-start restrictions, process death, foreground-service requirements, battery management, permissions and network topology determine whether a target is reachable. A permission grant is not the same as a service being active or a session being connected.

The production TURN path still needs the planned migration and operational configuration before it can be considered replaced by the new Worker foundation.

## Remote Control Lab: separate test application

remote-control-lab is a standalone Android project with its own application ID, Gradle build and Firebase test data path. It is intended to prove a responsive full-screen controller between two phones before stable parts are integrated into Nerds Only.

Current test flow:
1. Install the same test APK on both phones and sign in to the same test Firebase account.
2. On the target, explicitly enable the gesture-only AccessibilityService in Android Settings.
3. Select the other device and request control.
4. The target owner must approve the in-app access request.
5. Android MediaProjection consent is required when starting a screen-capture session.
6. The controller displays the remote screen and forwards tap/swipe/long-press/Back actions through the dedicated test transport.
7. The target owner can stop capture through Android's persistent foreground-service notification.

Boundaries:
- The accessibility service dispatches gestures; it does not read screen text or keystrokes.
- Android's system screen-capture consent and visible notification/indicators remain in effect.
- Camera, microphone, general storage, notification-listener and device-admin permissions are not part of this test app.
- The target app must be alive and signed in. If Android kills or force-stops it, the prototype cannot wake it by itself; a push-notification backend is not included.
- This app is **not** the production HomeHost APK and has not yet passed physical-device acceptance.

Build:

~~~bash
gradle -p remote-control-lab --no-daemon :app:testDebugUnitTest :app:assembleDebug
~~~

Output: remote-control-lab/app/build/outputs/apk/debug/app-debug.apk

Details: remote-control-lab/README.md and remote-control-lab/docs/IMPLEMENTATION-PLAN.md.

## Remote Access Foundation: staged, not production-integrated

remote-access contains the selected secure-protocol foundation:
- Capability policy, crypto/signature primitives, signed command envelopes and replay guard.
- Pairing/QR primitives retained as isolated experiments, not the selected product enrolment flow.
- Chunk codec, resumable sender/receiver and receipt/checkpoint logic.
- Browser session-signing helpers.
- Cloudflare Worker source for Firebase-token validation and short-lived TURN credential issuance.
- Threat model, protocol, architecture, staged plan and isolated Java/Node tests.

**This foundation is not wired into the production Android host/browser runtime.** The Worker is not deployed; no Worker secrets are configured; the production app has not migrated to Worker-issued TURN credentials. DurableCommunicationStore under remote-access/prototypes is experimental and is not compiled into the app. It is not shipped durable messaging or notes sync.

Run the isolated foundation tests:

~~~bash
sh remote-access/tests/run-policy-tests.sh
node remote-access/web/controller-session-crypto.test.js
node remote-access/web/signed-command.test.js
cd remote-access/cloudflare/worker && npm install && npm run typecheck
~~~

Remote-access stages (preserving the complete intended capability set):
1. Same-account device enrolment and identity.
2. Capability/session authorisation and secure command delivery.
3. TURN Worker deployment and direct-P2P/relay fallback migration.
4. Bidirectional resumable file transfer.
5. Durable messages and conflict-safe notes.
6. Camera, microphone and call lifecycle.
7. Browser/NEXUS and native theme integration.
8. Security, regression, performance and multi-device acceptance.

See remote-access/README.md, remote-access/docs/ARCHITECTURE.md, remote-access/docs/PROTOCOL.md, remote-access/docs/THREAT-MODEL.md and remote-access/docs/IMPLEMENTATION-PLAN.md.

## Build environment

| Component | Version / value |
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

The standalone remote-control project uses its own Gradle/SDK setup and cannot silently change the production Android build.

### Build the Android app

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

APK output:
- Standard: android/app/build/outputs/apk/standard/debug/app-standard-debug.apk
- Mochi Cuteness Lab: android/app/build/outputs/apk/mochiLab/debug/app-mochiLab-debug.apk

Standard is the normal game/companion app and does not include the Kiki clip bank. Lab is an optional parallel installation.

### Run source validators

~~~bash
python3 scripts/validate-source.py
python3 scripts/validate-mochi-invasions.py
python3 scripts/validate-game-assets.py
python3 scripts/validate-rn-integration.py
python3 scripts/validate-mochi-cast.py
python3 scripts/validate-little-world-cast.py
python3 scripts/validate-mochi-voice.py
~~~

### Generate the offline Kiki clip bank

Use Python 3.12, FFmpeg with libvorbis and the pinned Kitten TTS Mini 0.8.1 wheel. The generator reads the voice catalogue exported by the Android unit test and writes stable-ID OGG assets under android/app/src/mochiLab/assets/mochi_voice/kiki/.

Small audition batch:

~~~bash
python3 scripts/generate-mochi-voice-bank.py --limit 12 --speed 1.0
~~~

Full bank after audition:

~~~bash
python3 scripts/generate-mochi-voice-bank.py --speed 1.0
~~~

Generated files are not part of the Standard build. Review the manifest/checksums and clip quality before treating the bank as complete.

## CI workflows

- .github/workflows/homehost-build.yml: validators, unit tests, Standard APK and Mochi Cuteness Lab APK.
- .github/workflows/mochi-voice-lab.yml: manual Kiki bank generation and Lab APK build.
- .github/workflows/remote-access-foundation.yml: isolated security/crypto policy, Android adapter compile, browser signing tests and Worker type-check.
- .github/workflows/remote-control-lab.yml: independent remote-control test application build and unit tests.

CI is necessary, not sufficient. It does not prove screen layout, accessibility, haptics, audio quality, offline runtime, memory use, network traversal or Android background lifecycle on physical phones.

## Security and platform limits

- No Firebase service-account key, Cloudflare TURN secret or private signing key belongs in Git or an APK.
- Browser authentication does not grant local Android permissions.
- Remote commands must be authorised by the receiving phone, not only by the browser UI.
- File and note access must respect Android scoped storage and app sandboxing.
- Camera/microphone capture must use Android's required permissions, foreground services, privacy indicators and owner-visible controls.
- Android may restrict background service starts after process death/reboot; never describe that as bypassed.
- The remote-control lab's AccessibilityService is explicitly user-enabled and gesture-only.
- The Kiki test flavour uses pre-generated local clips; it does not record, transcribe or send speech.

## Device acceptance and release gates

Target devices:
- Original Redmi Pad.
- Samsung Galaxy M06 5G.

Still required:
- Install and launch Standard and Mochi Cuteness Lab builds.
- Test all six games and settings; verify game boards, companion docks and touch hit areas.
- Review seven-character rendering, palette contrast, accessories, TalkBack labels and all entrance profiles.
- Verify Standard remains silent and Lab plays only existing Kiki clips; test mute, volume, interruption, audio focus and lifecycle cleanup.
- Verify RN preview launch, Back navigation, orientation and process recreation.
- Test the remote-control lab on two physical phones, including target approval, MediaProjection consent, gestures, accessibility, disconnect/reconnect and stop-sharing.
- Test remote-access primitives and Worker deployment only after backend secrets, security rules and receiving-side integration are reviewed.
- Measure cold start, APK size, memory, battery, background behaviour, network use and audio loudness.
- Configure release signing and test in-place upgrades before publishing.

## Roadmap

| Goal | Current status |
|---:|---|
| 00–14 | Arcade foundation, six games, Settings, Nerds Only and both internal themes integrated; physical-device acceptance remains for parts of the baseline. |
| 15 | Same-account Firebase identity/device registration exists; mutual session/capability authorisation remains incomplete. |
| 16 | Existing read-only selected-note access is present; durable messaging and conflict-safe note sync are not integrated. |
| 17 | Existing WebRTC call/transfer paths exist; production symmetric sessions, TURN Worker migration and exhaustive network acceptance remain. |
| 18 | Existing notification-history and file operations exist; broader permission-aware device capability integration remains. |
| 19 | Foreground host/service foundations exist; robust transparent home monitoring across lifecycle/reboot remains incomplete. |
| 20 | Existing browser controller exists; final mobile-first NEXUS experience and secure backend migration remain. |
| 21–22 | Security, lifecycle, accessibility, performance and signed-release acceptance pending. |
| 23 | RN 0.89.1 host and cast preview integrated; models/full pet room/device feasibility pending. |
| 24 | Home presence, 100 comments, one-use invitation bell and seven-character cast integrated; physical-device review pending. |
| 25 | Full Little World pet room and persistent pet state queued. |
| 26 | Invited/uninvited game entrances, 18 profiles, accepted-action hooks and outcome-tone dialogue integrated; physical-device review pending. |
| 27 | 100 home / roughly 500 game lines and stable IDs integrated; Kiki playback test flavour and generation workflow present; full generated clip bank and quality acceptance pending. |
| 28 | Little World push-to-talk and offline STT queued. |
| 29 | Little World SmolLM2 reply brain and local conversation memory queued. |
| 30 | Live Kitten TTS inside Little World queued. |
| 31 | Full companion privacy/performance/accessibility/device acceptance pending. |

The remote-control lab and remote-access foundation are parallel engineering workstreams. They do not, by themselves, make Goals 15–20 complete.

## Development rules

1. Read the product requirements, current README and latest progress entry before editing.
2. Prefer current integrated implementations over old branch snapshots. Compare overlapping files before selecting a version.
3. Preserve useful additive behaviour and merge compatible improvements rather than replacing whole files indiscriminately.
4. Keep prototypes, credentials, generated model weights and private media out of the production APK and public source unless explicitly required.
5. Write tests and validators for security, state transitions and important UI boundaries.
6. Update README and docs/PROGRESS.md whenever implementation status changes.
7. Never mark a feature complete based only on a successful build. Physical-device acceptance and documented limitations remain separate gates.
8. Keep the product identity: game-first outside Nerds Only; non-game device systems behind the protected gate; browser controller J.A.R.V.I.S.-only.
