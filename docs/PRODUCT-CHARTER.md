# Mochi Hub Product Charter

**Status:** Authoritative product requirements  
**Last updated:** 2026-12-21  
**Scope:** This document defines the product constraints against which every roadmap goal is reviewed. A roadmap item is not implemented merely because it appears here.

## 1. Core product architecture — two-part plug-and-play product

**Owner-approved decision (2026-12-21): HomeHost / Mochi Hub is ONE app with TWO layers. The arcade games, Mochi companion, Little World, character cast, Kiki voice experience, game audio, themes and ordinary game settings together form the actual core app. Remote-device features and the complete Nerds Only feature set belong in an optional installable plugin. Do not describe Mochi or the companion as part of a separate plugin.**

The product must feel complete and useful when only the core app is installed. The user can install and run it as a normal polished game zone, with all core games and companion experiences available without installing or enabling the optional plugin.

The second layer is a plug-and-play extension that adds the advanced utilities and remote-device capabilities. It must be installable/importable into the existing HomeHost app and integrated into its experience, not shipped as a separate companion app that users must launch independently. The plugin must be removable/disableable without breaking the core arcade or Mochi experience.

### 1.1 Core app — the complete game zone

The core app includes, as one unified product:

- Arcade launcher and all six games: 4096, Maze, Tetris, Snake, Sudoku and Minesweeper.
- The complete Mochi companion experience, including the native character cast, home presence, game invasions/companionship and Little World virtual-pet experience.
- Mochi dialogue, authored thoughts, expressions, animations and supported voice playback (including the Kiki voice experience when its relevant assets/flavour are included).
- Game-specific audio, music, touch feedback, visual themes and ordinary game settings.
- Core offline gameplay, game progress and companion state, with no dependency on the optional plugin for ordinary operation.

The arcade and Mochi are not separate products or optional plugin modules. They are the identity of the app and must be developed, tested and presented together as the core HomeHost / Mochi Hub experience.

### 1.2 Optional Nerds Only plugin — advanced capabilities

All advanced non-game utilities and remote-device features that have historically lived under **Nerds Only** belong to the optional plugin. This includes, as applicable and once implemented:

- Device identity administration, pairing, trust, approvals and revocation.
- Remote device status, diagnostics, reports and telemetry.
- Home security, camera viewing, microphone and other remote sensor capabilities.
- Notification access/history and device event access.
- Shared storage, remote file browsing and transfers.
- Messaging, notes aggregation/synchronisation and related data services.
- Audio/video calls and communication tools.
- Remote control, screen viewing/sharing and authorised remote input.
- P2P/WebRTC connections, signalling, STUN/TURN relay and remote-access security/session infrastructure.
- The NEXUS browser portal and any browser-based controller interface.
- Plugin-specific settings, protected access gate and J.A.R.V.I.S. / Cute Mode presentation for the advanced workspace.

The list defines the product boundary, not completion. Each capability must be clearly labelled implemented, staged, prototype, planned or unverified in project status documents. A UI or protocol foundation alone does not make a capability operational.

### 1.3 Plug-and-play installation and integration

The intended user journey is:

1. Install HomeHost / Mochi Hub. The core app opens directly into the polished game zone; games and Mochi work normally.
2. In the app's ordinary Settings, find the optional **Nerds Only** / plugin destination.
3. Obtain the signed plugin bundle through the supported download/import flow, review its identity and requested capabilities, and explicitly approve installation.
4. HomeHost verifies the bundle signature, compatibility, permissions/capability declarations and integrity before activation.
5. The plugin is installed into the existing app's private, controlled plugin environment and becomes available through the app's integrated Nerds Only destination. It must not require a second launcher icon or a separately installed Android APK.
6. The user can open, disable, update or remove the plugin without losing or disabling games, Mochi, Little World, core settings or core saved progress.
7. If the plugin is absent, disabled, incompatible, revoked or fails to load, the core app remains fully usable. Show a clear plugin-unavailable state; never crash or block the arcade.

"Installable plugin" means a distinct, versioned, signed, importable extension package with its own lifecycle and capability boundary. It does **not** mean a separate Android app/APK. The plugin may run in a restricted WebView/in-process host or another deliberately isolated runtime, subject to the approved SDK and security architecture. Native privileged operations must be exposed through narrow, explicit, authenticated host APIs; the plugin must not gain arbitrary access to the core app or device by virtue of being installed.

### 1.4 Architecture and dependency rules

- The dependency direction is **plugin → documented host APIs**. The core arcade and Mochi must never depend on the plugin.
- The plugin must not be a required library, Gradle module dependency or startup prerequisite for the core app.
- Keep core game/companion code and plugin code/resources/permissions/services separable at build and runtime boundaries.
- The plugin must not add its permissions, services, receivers, browser code or network dependencies to the core install unless independently required by the core app.
- A clean core-only build/install must prove that all six games, Mochi, Little World and core settings work with no plugin bundle present and no plugin permissions granted.
- Plugin installation must be explicit, authenticated, signature-verified, versioned, rollback-safe and fail-closed. Do not load unsigned, tampered, incompatible or unsupported bundles.
- Declare each plugin capability and permission with a human-readable purpose. Request access only when the user enables the corresponding feature, and preserve Android runtime permission prompts and privacy indicators.
- Plugin uninstall/disable must stop services, revoke sessions/tokens, release resources and remove plugin-owned state according to a documented retention/migration policy. It must not erase core game or Mochi state.
- Preserve a stable, versioned host/plugin contract. Do not allow the plugin to call arbitrary host methods, access arbitrary files, execute unrestricted code or bypass Android security controls.
- The app remains one product and one user experience: the plugin extends the app rather than creating a parallel application.

## 2. Core app experience

### 2.1 Arcade entry and game library

The first screen after normal launch is the game arcade, with a discreet route to ordinary Settings and the Mochi companion's home presence. The core experience must not expose remote-device administration or Nerds Only controls unless the optional plugin is installed and enabled.

The initial six games are:

1. **4096** — sliding and merging number tiles, with 4096 as the target tile.
2. **Amaze-style Maze** — a polished maze/puzzle game.
3. **Tetris** — falling-block puzzle game.
4. **Snake** — grid-based movement and growth.
5. **Sudoku** — number-placement puzzles with pencil marks and difficulty options.
6. **Minesweeper** — grid-based deduction with flags and difficulty options.

Each game is an isolated module with its own engine/state, UI, settings, saved data and test coverage. The shared arcade shell supplies consistent navigation and presentation. Game rules and saved progress must not depend on plugin installation or the selected plugin theme.

### 2.2 Mochi companion is core

Mochi is a first-class part of the core app, not a feature gated behind Nerds Only or the optional plugin.

The core companion scope includes the character cast, home presence, authored dialogue/thoughts, expressions, animations, interactions, game-session appearances/invasions and the Little World experience. Voice playback and its content/asset pipeline are also part of the companion roadmap. Features may ship incrementally, but plugin presence must never be a prerequisite for Mochi to appear or function.

Little World and companion state should persist locally and remain usable offline to the extent the feature requires. When the plugin is absent, companion interactions must continue to work without importing plugin APIs or requesting plugin permissions.

### 2.3 Core Settings

There is one ordinary Settings destination in the core app. It includes gameplay, display, accessibility, sound, haptics, input, game library and individual games, difficulty, animations, scores, saves, offline play, performance, assets, game data/storage, support, credits, updates and recovery.

The Nerds Only destination is the entry point for the optional plugin experience. If the plugin is not installed, it presents a clear install/import explanation. If installed and enabled, it opens the plugin. It must not contain a second copy of ordinary core settings.

## 3. Optional plugin information architecture and themes

The Nerds Only plugin contains the advanced workspace and exposes its controls through the plugin's integrated destination inside HomeHost. The protected access gate belongs to the plugin, not the core arcade. Its local passcode is only a local access gate, not a replacement for Android device lock, encryption or account security. Never store a passcode in plaintext.

The plugin may offer:
- **J.A.R.V.I.S.** — sophisticated technical command-centre language: dark materials, precise information hierarchy, restrained cyan/electronic accents and purposeful instrument-like details.
- **Cute Mode** — warm, playful and carefully composed: teddy/heart motifs, soft colour relationships, friendly illustrations and gentle transitions.

Both themes must be complete across every plugin screen. They share behaviour and navigation contracts but may use distinct visual expression. Plugin-specific touch and loading audio identities remain distinct. These themes do not replace or gate the core arcade's own visual identity.

## 4. Sound, haptics and craftsmanship

Sound assets must be deliberately selected and audibly tested. Popularity alone is not evidence of quality. Record exact source, creator, license, attribution, file format, edits, audition results and approval status for every shipped asset.

The core arcade and Mochi have their own coherent visual/audio identity. Provide global mute plus independent UI, game music, game effects and companion voice controls. Respect Android audio focus and accessibility preferences. Plugin audio feedback must remain separately configurable and must not be required by core screens.

Support reduced motion, scalable text, adequate touch targets and readable contrast. Keep animation and rendering costs suitable for mid-range Android hardware. The game zone should remain polished and responsive even when plugin components are unavailable.

## 5. Plugin remote capabilities, trust and privacy

The plugin's advanced features must use explicit, least-privilege capability contracts. Both paired phones authenticate using the same account but have distinct device identities and cryptographic key material. A device is not trusted merely because it knows the shared account password. Each side must explicitly approve pairing, local permissions remain local, and revocation invalidates future access.

All remote camera/microphone, screen capture, notification, storage and input capabilities must remain inside the optional plugin boundary and obey Android permission, foreground-service, consent and privacy-indicator requirements. A browser controller cannot grant permissions on behalf of a phone.

The NEXUS third-phone browser portal, Firebase signalling, WebRTC transport, STUN/TURN relay, signed commands, transfers, messaging, notes and calls are plugin capabilities. They must not be loaded or required by the core arcade runtime.

The plugin's notes access must use legitimate documented interfaces or user-selected document providers. Never bypass app sandboxing, private databases or encryption. Clearly label unsupported or export-required sources.

## 6. Engineering and acceptance rules

- Keep core games and Mochi independently buildable/testable without the plugin.
- Keep plugin SDK, bundle builder/validator, importer, runtime and capability adapters versioned and independently tested.
- Do not let optional plugin dependencies leak into the core manifest or build.
- Review third-party code, dependency maintenance and licences before inclusion.
- Store secrets outside the public repository.
- Validate on multiple Android sizes, orientations, densities and performance classes.
- Measure memory, battery, CPU/GPU and network behaviour for expensive features.
- Keep automated tests plus real-device acceptance for permissions, pairing, calls, transfers, companion interactions, voice, lifecycle and performance.
- Maintain explicit status labels: implemented, staged, prototype, planned or unverified.

## 7. Definition of done for every goal

A goal is complete only when all applicable items below are true:

1. Scope and explicit exclusions are recorded.
2. The feature works end-to-end; no dead controls or placeholder interactions remain.
3. Relevant automated tests and static checks pass.
4. UI review covers representative screen sizes and states.
5. Core features work without the plugin; plugin features work only through the documented host/capability boundary.
6. Sound and haptics are checked, muted and accessible where applicable.
7. Performance and lifecycle behaviour are checked at the level appropriate to the feature.
8. Regressions against the existing baseline are checked.
9. Known limitations, decisions and third-party attributions are documented.
10. README roadmap and progress log are updated with the commit and verification evidence.
11. The owner is given a clear summary and the next goal is not started until they explicitly say **Go**.

A passing build alone does not satisfy this definition.
