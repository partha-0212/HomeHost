# Mochi Hub

**A polished six-game arcade with a two-phone private control suite and a J.A.R.V.I.S.-only browser portal.**

Mochi Hub is the planned evolution of HomeHost. The repository is source-first and the existing Android/Web application is being evolved one carefully scoped milestone at a time. This is an active project: the roadmap below distinguishes shipped baseline code from planned functionality so that documentation never claims a feature exists before it does.

> **Project rule:** one goal at a time. Finish it, test it, record the decisions and problems, confirm the result, and wait for the owner's explicit **Go** before starting the next goal.

> **Current status:** The six-game arcade, Nerds Only access gate, both six-workspace themes, shared device-status feed, read-only local Notes and independent J.A.R.V.I.S./Mochi theme sounds are integrated. Theme audio was merged in [PR #32](https://github.com/partha-0212/HomeHost/pull/32) as [commit 38816e2](https://github.com/partha-0212/HomeHost/commit/38816e2544a5f5ad7c29e900499961d633cb829f); the owner confirmed the sounds work. The existing runtime also supports Firebase email/password login, device registration, browser-to-device file operations, notification-history retrieval and browser calls when local call standby is enabled. The first-run setup entry and automatic host-start continuation are included in [PR #34](https://github.com/partha-0212/HomeHost/pull/34); see the [first-run launch guide](docs/LAUNCH-SETUP.md) for the exact setup sequence. CI currently produces debug-signed builds; stable release signing is still required for safe in-place upgrades. **Not yet a complete product:** mutual device approval/revocation, durable messaging, resumable transfers, home monitoring, screen sharing, remote input and the final mobile-first J.A.R.V.I.S. web portal are still outstanding. Physical-device lifecycle, network, accessibility and long-duration acceptance remain necessary; CI is not a substitute.

## Getting started

Use the [first-run launch guide](docs/LAUNCH-SETUP.md) for Firebase project preparation, Android account/device setup, the third-phone browser path and the current capability limitations. Do not treat a successful APK build as proof that real-device or multi-network acceptance has passed.

## Non-negotiable product requirements

These requirements govern every implementation decision. A shortcut that breaks one of them is not an acceptable completion.

1. **Game-first opening screen.** Launch into a clean, attractive arcade containing the playable mini-games as large illustrated tiles. Do not put messaging, camera, file access, device status or remote controls on the arcade home screen.
2. **Six-game launch library.** 4096 (2048-style merging with a 4096 target), an Amaze-style maze game, Tetris, Snake, Sudoku and Minesweeper. Each game is an independent, lightweight module with its own settings, saved state, controls and tests.
3. **One Settings app.** All ordinary app and game settings live in one navigable Settings area. Use real nested screens and meaningful sub-pages, not one long page of headings and toggles. The final destination is **Nerds Only**, after the ordinary settings.
4. **Nerds Only boundary.** All non-game device systems live exclusively inside this protected area: pairing, device overview, home monitoring, camera and microphone, notifications, file access and transfers, messages, calls, network, storage, security and diagnostics. Do not scatter these controls elsewhere.
5. **One consistent public-facing arcade design.** The arcade and ordinary Settings share one cohesive game-zone visual language, typography, icon system, spacing, motion and sound rules.
6. **Two complete Nerds Only themes.** On entering Nerds Only, choose either **J.A.R.V.I.S.** or **Cute Mode**. Each is a complete, meticulously designed theme for the entire internal control suite, not a recoloured screen or a partial skin. Navigation, controls, empty states, errors, dialogs, diagnostics and theme-specific touch/loading sounds must all be covered. J.A.R.V.I.S. gets restrained high-tech relay sounds and a power-up/charging loading sequence; Cute Mode gets distinct soft pops, mallet/bell notes and a gentle sparkle loading sequence. Never reuse one sound family with pitch changes.
7. **A cute arcade launcher identity.** The Android application icon is a recognisable, friendly game-zone mascot. The internal J.A.R.V.I.S. theme does not change the launcher identity.
8. **Two-device, same-account model.** Both devices sign in using the same account credentials but have separate device identities. Each device must be explicitly approved and must grant its own local permissions. Either paired device can initiate an allowed session; neither is permanently the host or viewer.
9. **Reliable communication and cross-app notes.** Chat and notes must be durable across disconnections. Provide a unified, source-aware notes view for both paired phones, covering built-in and installed notes apps wherever a documented, user-authorised text/export interface exists, plus user-selected text files. Respect Android app sandboxing and encryption: unsupported private stores must offer an explicit share/export/import path rather than a claimed bypass. Live calls and direct transfers use peer-to-peer connectivity where possible, with a clearly defined relay/fallback path. Do not promise unlimited bandwidth or offline delivery without storage and infrastructure to support it.
10. **Transparent home monitoring.** Once a local owner has explicitly armed monitoring and granted the relevant permissions, the paired device should be able to request the live camera feed without a fresh prompt for every view while the monitoring service remains active. Show Android's persistent foreground-service notification and all required camera indicators. Never imply that ordinary Android permissions bypass OS background-camera restrictions, reboot restrictions or process death.
11. **Permission honesty.** Request every legitimate permission the feature needs, including special settings access where justified. Explain why it is needed and provide a graceful unavailable state when Android or the device manufacturer denies or limits it. No hidden capture, silent permission escalation or misleading “always on” status.
12. **Source, security and licensing discipline.** Keep the source tree organised, preserve the existing application identity until a planned migration, keep secrets out of Git, audit third-party licenses, and document all adapted assets and code.
13. **Cross-device quality.** Design and test for different Android screen sizes, densities, orientations, performance levels and audio outputs. Optimise memory, battery, network use and asset size. Do not sacrifice correctness for decorative effects.
14. **Third-phone browser access.** A third phone must be able to open the existing web companion, sign in and access either Android phone from the same page. Extend the existing Firebase/WebRTC core rather than replacing it. The browser portal is J.A.R.V.I.S.-themed only, mobile-first and deliberately simple; it has no Cute Mode selector and cannot bypass phone-local permissions.
15. **No unfinished release.** A screen is not complete because it compiles or looks acceptable in one screenshot. It must pass functional, visual, accessibility, performance and regression checks in both applicable Nerds Only themes before being marked done.

## Product structure

```text
Mochi Hub
├── Arcade
│   ├── 4096
│   ├── Maze
│   ├── Tetris
│   ├── Snake
│   ├── Sudoku
│   └── Minesweeper
├── Settings
│   ├── Display and appearance
│   ├── Accessibility and input
│   ├── Sound and haptics
│   ├── Game library and individual game settings
│   ├── Saves, statistics, offline play and storage
│   ├── Help, credits, updates and recovery
│   └── Nerds Only [final destination]
│       ├── Mission overview and paired devices
│       ├── Home security and camera monitoring
│       ├── Notifications and storage access
│       ├── Messages, unified notes and calls
│       ├── P2P networking and transfers
│       ├── Security and permissions
│       └── Reports for Nerds
└── Web Control Portal [third-phone browser]
    └── J.A.R.V.I.S. only — sign in, choose either phone, use its available controls
```

Inside Nerds Only, the selected theme applies consistently to every internal destination. Outside that area, the arcade and ordinary Settings retain the shared game-zone design. The web portal is a separate browser client with J.A.R.V.I.S. styling only; it reuses the existing account, signalling and transport core.

## Audio and interaction quality standard

Sound is part of the interface design, not an afterthought. We will curate distinct sound identities rather than collect random effects. Each game receives a soundtrack from a different source/creator and a genuinely different musical palette; one pack is not spread across the launch library by changing BPM. Music has its own volume control, starts only after entering a game and does not autoplay on the arcade home screen. J.A.R.V.I.S. and Cute Mode also have independently sourced touch and loading sound families.

- Prefer assets from reputable, well-documented sound designers and libraries with clear reuse rights. Prefer CC0 or similarly permissive terms where quality is comparable; record exact source URLs, creator, license, attribution requirements and any edits in an asset register.
- Evaluate sound on **quality and fit**, not popularity alone: clean transient, natural envelope, no clicks or clipping, appropriate duration, low fatigue, consistent tonal palette and intelligibility on tablet/phone speakers and headphones.
- Choose coordinated families for tap, selection, navigation, success, failure, notification and game events. J.A.R.V.I.S. may use precise restrained electronic cues; Cute Mode may use warm, soft playful cues. Both should share the same interaction timing and accessibility rules.
- Keep effects short and lightweight. Avoid repeated loud sounds, unnecessary ambience, overused swooshes and sounds that compete with speech or calls.
- Give 4096, Maze, Tetris, Snake, Sudoku and Minesweeper six different soundtrack sources and musical identities. The current shortlist assigns one source pack/creator per game; do not reuse one pack across the launch library. Prefer seamless loops, use gentle fades for longer non-looping compositions, and respect audio focus. Keep Music volume separate from short game effects.
- J.A.R.V.I.S. and Cute Mode must have independent touch and loading sound design. J.A.R.V.I.S. uses crisp, restrained electronic cues and a charging/boot-up sequence. Cute Mode uses warm rounded pops, mallet/music-box notes and a soft sparkle sequence. Never make them the same effects pitch-shifted.
- Use Android's action-oriented haptic feedback where possible; custom vibration is not the default. Respect system haptic preferences and avoid buzzy or repetitive feedback.
- Keep a public asset register with source URL, creator, exact licence, rating snapshot, technical metadata, edits and device-audition result. A high rating is a screening signal, not a substitute for listening.

Curated source masters and manifests are under [assets/audio](assets/audio/README.md). All six game modules and shared Soft Arcade UI use the integrated runtime effects. A curated 33-file PlinkFX CC0 OGG set replaces the first-pass WAV payloads under the existing `R.raw` resource IDs; the original Mochi startup puff and all six game music tracks remain unchanged. The [runtime SFX manifest](assets/audio/runtime-sfx/manifest.json) records per-file source paths, licences, checksums and technical details. Physical playback and loudness/loop-seam review remain pending. Current working specifications: [Arcade design system](docs/architecture/ARCADE-DESIGN-SYSTEM.md), [mascot and home-screen design](docs/architecture/ARCADE-MASCOT-AND-HOME.md), [sound asset register](docs/audio/SOUND-ASSET-REGISTER.md), [haptic/motion map](docs/audio/HAPTIC-AND-MOTION-MAP.md), [runtime audio contract](docs/audio/RUNTIME-AUDIO-CONTRACT.md), and [J.A.R.V.I.S. web control portal architecture](docs/architecture/WEB-CONTROL-PORTAL.md).
- Provide independent UI/game/notification volume controls, a global mute, sensible defaults and respect for Android audio focus and silent settings.
- Never copy a soundtrack, branded effect or asset pack merely because it is recognisable. License and provenance must be checked before inclusion.

The owner approved the six distinct CC0 game-music source mappings and separate Lowbit Lab (J.A.R.V.I.S.) / Eight Lanes (Cute Mode) theme SFX sources on 2026-12-20. The PlinkFX shared/game effect selection is now acquired and integrated as 33 individual CC0 OGG files, with source hashes and the CC0 notice recorded. The paid theme packs have **not** been purchased or bundled; their implementation and audio identities remain separate future work. Device playback, perceived loudness, loop seams and target-device acceptance remain pending. The public repository must not contain raw paid pack archives.

## Visual quality standard

- Use a documented design system: semantic colour tokens, typography scale, spacing, corner radii, elevation, icon rules, motion curves and component states.
- Maintain consistent hierarchy and interaction patterns across the arcade and ordinary Settings.
- Build each Nerds Only theme as a complete design system variant, including dialogs, navigation, loading, empty, error, disabled and permission states.
- Prefer deliberate composition and useful visual richness over either bare minimalism or decorative clutter.
- No placeholder labels, fake controls, “coming soon” screens presented as finished, generic filler copy, arbitrary gradients or uncoordinated effects.
- Review screenshots and real-device interactions at multiple sizes and in both internal themes before acceptance.


## Mochi virtual companion expansion

The owner has approved a larger Mochi experience as a planned post-baseline workstream. The existing six-game companion remains the foundation; this expansion turns Mochi into a plush, expressive virtual pet with its own Little World, a one-game invitation bell, 18 shared entrance animations, curated home/game dialogue, mood-aware win/loss reactions and optional local voice conversation.

- **Home:** Remove the old “little play break” card. Keep the six-game launcher as the focus, with a compact tappable Mochi character and a discreet one-use invitation bell. On opening, Mochi shows one prewritten comment with a matching pose. The comment may appear as a silent thought or occasionally be spoken using a pre-generated Kiki clip; home is not always silent, but it never listens to the user.
- **Little World:** This is the only React Native feature and the only place where the user talks to Mochi. The entire pet room, interactions, needs/moods, microphone, speech recognition, reply brain, conversation memory, Kiki voice and settings live here. Pet/rub, feed, tickle, boop, toys/play, cuddle and rest. Needs evolve gently; no guilt, punishment, streak pressure or permanent affection loss.
- **Game companion:** If invited, Mochi arrives as soon as the game opens and is curious/excited. If not invited, Mochi stays hidden until the first accepted gameplay action, then enters mock-offended. The one-game bell state resets after that session. Session tone carries through gameplay and produces different invited/uninvited win/loss reactions.
- **Character/dialogue:** One consistent plush 2D rig with a seven-member cast, coordinated expressions/poses, emotion-matched palettes and character-specific random accessories. The current draft expands home comments from 50 to 100 and the contextual six-game bank from roughly 250 to roughly 500 event variants. Stable speaker and line IDs are prepared for later voice-clip pairing. Preserve the existing brand cues and all board-safe placement/accessibility rules.
- **Native home/game speech:** These screens use only prewritten lines. Each displayed comment becomes either a **thought** (text bubble only: Mochi is thinking but not saying it) or a **spoken line** (text plus matching pre-generated Kiki audio). Use a balanced cadence of about 35–40% spoken and 60–65% thought-only, ordinarily no more than two thoughts in succession and never two ordinary spoken comments consecutively. A short gameplay speech cooldown prevents chatter; major events may override it. There is no microphone, STT, LLM or runtime TTS inference outside Little World.
- **Talkback:** Push-to-talk inside Little World only. Local STT → small local reply brain → Kiki TTS. Mochi uses short, playful replies, remembers a small set of running jokes and recent replies locally, and avoids repetition. No always-on mic, cloud inference or retained raw recordings.

### Selected offline stack

| Role | Selected choice | Approx. storage |
|---|---|---:|
| Conversational brain (Little World only) | SmolLM2-360M-Instruct GGUF Q4_K_M through llama.cpp/JNI | ~270 MB |
| Live conversational voice (Little World only) | Kitten TTS Mini 0.8, **Kiki**, via official React Native SDK | ~83 MB |
| Offline speech fallback (Little World only) | Whisper.cpp Tiny English Q5_1 | ~32.2 MB |
| Native home/game speech | Pre-generated compressed Kiki clips paired with fixed line IDs | Measure after voice-bank generation |
| Pet/game effects | Curated CC0/permissive audio | ~5–10 MB |

The existing Android app remains native Java; only Little World is embedded as a complete React Native feature using React Native's brownfield integration for a single screen/flow. The arcade home, all six games, settings and Nerds Only remain native. Use Android's explicitly on-device SpeechRecognizer on API 31+ only when available; otherwise use the local Whisper fallback. Never silently use a recogniser that may send audio to a server. Kitten's Mini 0.8 Kiki weights are Apache-2.0; Kiki is the selected lively/energetic voice. The current Kitten React Native SDK uses local ONNX inference on Android and supports Kiki, but is documented as a developer preview; pin and validate it on both target devices. SmolLM2 uses llama.cpp through Android NDK/JNI, exposed only to Little World.

Home/game speech clips are pre-generated from the same Kiki voice during asset preparation, compressed and packaged as an audio content bank. Native screens only choose and play these clips; they never load the TTS model, run the conversational brain or listen to the microphone.

The optional Little World model pack is expected to be about **390–395 MB** (SmolLM2 ~270 MB, Kitten Mini ~83 MB, Whisper Tiny ~32.2 MB, pet SFX ~5–10 MB), plus small native runtime/phonemiser files and cache. Budget approximately **400–450 MB** for optional intelligence storage. Pre-generated home/game voice clips are a separate compressed content asset bank; measure its exact size after rendering the final line set. Keep model weights out of the normal APK and download on demand with progress, checksum verification and removal controls. Model stages must be benchmarked for peak memory and latency on the Samsung Galaxy M06 5G and original Redmi Pad.

Implementation is split across review branches rather than being treated as one merged feature: `feature/goal-23-rn-little-world-host` contains the isolated React Native host/preview surface; `feature/goal-24-mochi-home-presence` contains the home thought panel and one-use invitation bell; and `feature/goal-26-mochi-game-invasions` contains invited/uninvited entry paths and the shared game-session controller. The additive `feature/mochi-character-cast-dialogue` branch is based on Goal 26 and adds the seven-character cast, a lightweight native Canvas avatar rig, mood-matched bubble/halo colours, constrained random accessories, 100 home comments and approximately 500 contextual game variants with stable content IDs. These branch changes are not merged or owner-accepted yet. The separate 280-line cold-start greeting bank is unchanged. The cast/dialogue branch deliberately does not modify TTS, the audio controller, voice models, speech recognition or audio manifests; generated clips and the thought/spoken scheduler remain pending. The complete React Native pet room, model feasibility evidence and voice conversation also remain pending. See [Mochi Character Cast](docs/architecture/MOCHI-CHARACTER-CAST.md) and [Mochi — Virtual Companion and Talkback Expansion](docs/architecture/MOCHI-VIRTUAL-COMPANION-EXPANSION.md).

## Implementation roadmap

Only the current goal is worked on. Later goals remain queued; they are not silently bundled into the active change.

| Order | Goal | Status |
|---:|---|---|
| 00 | Convert the release ZIP repository into an organised source tree; make CI and Pages operate directly on source | **Complete** |
| 01 | Publish the product charter, quality gates, roadmap and progress-log process | **Complete** |
| 02 | Define the arcade design system and curate/test the sound and haptic library | **Complete — owner-approved source/pack mapping and design foundation recorded; runtime device checks deferred to implementation goals** |
| 03 | Design the cute arcade mascot, icon family and arcade home screen | **Complete — Mochi mascot, six vector game icons and responsive portrait/tablet home designs** |
| 04 | Build the arcade shell and reusable navigation/component foundation | **Complete — responsive six-tile launcher, adaptive icon, shared UI components, typed routes and tested back stack** |
| 05 | Build the unified, nested Android-style Settings experience | **Complete — searchable categories, nested preference pages, local persistence, per-game defaults and scoped recovery** |
| 06 | Build and polish the 4096 game module | **Core game and swipe-first visual refinement implemented and CI-verified; owner device review pending** |
| 07 | Build and polish the Amaze-style arrow-clearance Maze module | **Implemented and merged (PR #19); CI-verified; owner device review pending** |
| 08 | Build and polish the Tetris module | **Implemented and CI-verified (PR #22); owner device review pending** |
| 09 | Build and polish the Snake module | **Implemented and CI-verified in [PR #23](https://github.com/partha-0212/HomeHost/pull/23); owner device review pending** |
| 10 | Build and polish the Sudoku module | **Implemented and CI-verified; physical-device review pending** |
| 11 | Build and polish the Minesweeper module | **Implemented and CI-verified; physical-device review pending** |
| 12 | Build the Nerds Only entry, access gate and internal navigation | **Implemented — integrated; CI verified; physical review pending** |
| 13 | Design and finish the complete J.A.R.V.I.S. internal theme | **Implemented — six workspaces; device review and theme SFX acceptance pending** |
| 14 | Design and finish the complete Cute Mode internal theme | **Implemented — six workspaces and Notes parity; device review and theme SFX acceptance pending** |
| 15 | Implement account/device identity, mutual pairing and permission state | Queued |
| 16 | Implement durable messages plus unified, source-aware notes access/import from both phones and supported built-in/third-party notes apps, with reconnect synchronisation | Queued |
| 17 | Implement calls, P2P negotiation, relay fallback and resumable transfers | Queued |
| 18 | Integrate notifications, storage and bidirectional device capabilities | Queued |
| 19 | Implement transparent home monitoring within Android's supported lifecycle | Queued |
| 20 | Build the third-phone J.A.R.V.I.S. web control portal on the existing Firebase/WebRTC core, with access to both Android phones | Queued |
| 21 | Security, accessibility, performance, battery, network and regression hardening | Queued |
| 22 | Final multi-device acceptance, release build, installation checks and repository privacy review | Queued |
| 23 | Brownfield React Native Little World/model feasibility — SmolLM2, official Kitten Kiki RN SDK, Whisper fallback and native host integration | **Preview surface on branch; model/device feasibility and owner acceptance pending** |
| 24 | Redesign Mochi's character and home presence; remove the play-break card and add comments/one-use bell | **In progress — home thought panel and invite toggle; cast branch expands home lines to 100; RN entry and voice clips pending** |
| 25 | Build all of Mochi's Little World as a complete React Native feature: virtual pet, interactions, needs, moods, sounds and Talkback shell | Queued |
| 26 | Add shared invitation/session controller and 18 safe game entrance animations across all six games | **In progress — both invitation paths, 18 entrances, accepted-action hooks and tone-aware outcomes implemented on feature branch; CI/device acceptance pending** |
| 27 | Add prewritten home/game dialogue, thought/spoken scheduler and pre-generated Kiki voice-clip bank | **Content prework on cast branch: 100 home / ~500 game variants with IDs; scheduler and Kiki clips still pending** |
| 28 | Add push-to-talk capture and offline Android/Whisper speech recognition inside React Native Little World only | Queued |
| 29 | Add SmolLM2 character replies, intent routing, anti-repetition and local running-joke memory inside Little World only | Queued |
| 30 | Integrate Kitten TTS Kiki through the React Native SDK for live Little World replies and voice controls | Queued |
| 31 | End-to-end companion polish, privacy, performance, accessibility and two-device acceptance | Queued |

The detailed state, decisions, problems and solutions are recorded in [the progress log](docs/PROGRESS.md). The [Mochi cross-game companion spec](docs/architecture/MOCHI-COMPANION.md) defines the shared buddy, contextual line events, board-relative sizing and placement for all six games. The [Mochi Character Cast spec](docs/architecture/MOCHI-CHARACTER-CAST.md) defines the seven roles, mood palette, accessory pools, stable line IDs and voice boundary. The Goal 04 implementation contract is in [the arcade shell and navigation handoff](docs/architecture/ARCADE-SHELL-AND-NAVIGATION.md). Goal 05's hierarchy, preference behaviour and boundaries are in [the Settings experience specification](docs/architecture/SETTINGS-EXPERIENCE.md). The complete requirement set is in [the product charter](docs/PRODUCT-CHARTER.md). Goals 02, 03, 04 and 05 are complete. The cold-start Mochi welcome and its shared 25ms-per-character reveal are documented in [the startup welcome spec](docs/architecture/MOCHI-STARTUP-WELCOME.md). The 4096 module was merged in [PR #10](https://github.com/partha-0212/HomeHost/pull/10); the companion/startup refinement in [PR #13](https://github.com/partha-0212/HomeHost/pull/13); swipe-first artwork/motion in [PR #15](https://github.com/partha-0212/HomeHost/pull/15); Maze in [PR #19](https://github.com/partha-0212/HomeHost/pull/19); and Tetris in [PR #22](https://github.com/partha-0212/HomeHost/pull/22). Snake and the completed Sudoku/Minesweeper modules are integrated on `main`; source/resource validation and the final debug APK build passed in [run 50588520870](https://github.com/partha-0212/HomeHost/actions/runs/50588520870). Target-device acceptance remains the next real-world gate.

## One-goal development and acceptance process

For every goal:

1. Read the current charter, roadmap and last progress entry before editing.
2. Select only the next queued goal. Do not mix unrelated work into the same change.
3. Inspect existing implementation and dependencies before deciding how to change them.
4. Write the scope, exclusions and acceptance checks before implementation.
5. Implement the smallest complete vertical slice. Reuse proven components only after checking source, maintenance, dependencies and license.
6. Run relevant automated checks and inspect the actual UI on representative devices/sizes. For theme-dependent work, test both Nerds Only themes.
7. Fix issues within the current goal. Do not leave known visual or functional defects for a later pass and label the screen complete.
8. Update this README's roadmap status and append a progress entry including commit, decisions, problems, solutions, tests and remaining limitations.
9. Report the finished goal and wait for the owner's explicit **Go** before starting the next goal.

The next-goal check happens at the start and close of each development turn. It is a planning check only; it must never interrupt or expand the active goal. Work is performed in the current session, not silently in the background.

## Current implementation baseline

The repository contains the reorganised HomeHost 2.1.2 Android and web source, a Mochi arcade launcher and nested Settings experience, plus all six native playable game modules. The protected Nerds Only gate and both six-workspace themes are integrated into the production Android source. Their live device state comes from the shared status contract; read-only Notes use owner-selected Storage Access Framework folders and are also exposed through the third-device J.A.R.V.I.S. dashboard. Physical review on the target phone and tablet, plus acquisition/playback acceptance for the two paid theme SFX packs, remains outstanding. Symmetric device pairing, durable full messaging, screen sharing, remote input and redesigned home monitoring remain later planned work.

See [docs/legacy/](docs/legacy/) for historical 2.1.2 release notes. They describe the old baseline and are not proof that roadmap features exist.

## Repository layout

```text
.
├── android/                 Native Android application
├── web/                     Browser companion dashboard
├── config/                  Safe configuration templates
├── docs/
│   ├── architecture/        Architecture notes and decisions
│   ├── legacy/               Historical HomeHost 2.1.2 documents
│   ├── PRODUCT-CHARTER.md    Detailed requirements and quality gates
│   └── PROGRESS.md           Dated implementation and decision log
├── scripts/                 Validation and maintenance tools
├── .github/workflows/       Android CI and GitHub Pages deployment
├── database.rules.json      Firebase Realtime Database rules
└── firebase.json            Firebase CLI configuration
```

## Build the current Android baseline

Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0 and Gradle 8.11.1.

```bash
python3 scripts/validate-source.py
gradle -p android --no-daemon assembleDebug
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

## Security and public-repository hygiene

The repository is public. Never commit service-account credentials, private keys, passwords, TURN secrets, private chat data, camera footage, device identifiers or personal information. Firebase Web client configuration is public client-side configuration; access control must be enforced by Firebase Authentication and database rules. Keep local secrets outside the repository and review every generated artifact before publishing it.

A successful build is a compilation result, not proof of background reliability, security or real-device behaviour.
