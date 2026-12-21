# Mochi Hub Progress Log

This file is the chronological project record. Add a new dated entry after each bounded goal. Do not rewrite history to make a step appear smoother than it was.

## Current control

- **Current milestone:** Consolidate the games-only Android core with the optional signed Nerds Only bundle/importer architecture.
- **Current product state:** The current `main` snapshot still contains the older embedded Nerds Only modules and Settings gate. Draft PR #45 owns the signed `.hhplugin` bundle workbench; draft PR #46 owns the games-only core, Settings access page, safe download/import, private install, WebView runtime and host bridge. Neither PR is yet accepted as a complete end-to-end plugin installation. The six games remain the core product; the full Nerds Only themes/workspaces, Mochi/Kiki work, Remote Control Lab and Remote Access Foundation remain in scope.
- **Merged audio integration:** [PR #32](https://github.com/partha-0212/HomeHost/pull/32) was merged as [commit 38816e2](https://github.com/partha-0212/HomeHost/commit/38816e2544a5f5ad7c29e900499961d633cb829f). Its Android and Nerds Only module CI runs passed before merge.
- **Existing connected backend:** Firebase Email/Password authentication and Realtime Database, unique per-install device IDs, the Android foreground host, WebRTC file browse/upload/download, browser notification-history retrieval, browser-to-host calls when local call standby is enabled, and read-only notes from folders explicitly granted on the host.
- **First-run integration:** [PR #34](https://github.com/partha-0212/HomeHost/pull/34) exposes the existing account/device setup screen from the protected Systems page in both themes. After sign-in, it starts hosting when required shared-storage access is already granted; otherwise it resumes the host-start flow after the owner grants that Android permission. Notification permission and other sensitive capabilities remain explicit.
- **Not a complete release yet:** mutual device approval/revocation, durable messaging, resumable interrupted transfers, transparent home monitoring, screen sharing, remote input, a fully device-neutral/mobile-first J.A.R.V.I.S. web portal, and several two-phone synchronisation requirements remain unfinished. The exact current boundary is recorded in [docs/LAUNCH-SETUP.md](LAUNCH-SETUP.md).
- **Release signing:** The current CI APK is debug-signed with runner-generated keys. The previously tested APK and new `main` APK have different certificate fingerprints, so they cannot update one another in place. A stable keystore stored only in protected GitHub Actions secrets is required before distributing upgradeable releases; do not uninstall an existing app without an explicit data-migration decision. The `.hhplugin` release has a separate trust requirement: HomeHost must pin the production signing public key/fingerprint, and CI-only preview signatures must never be accepted as production releases.
- **Physical acceptance:** Permission return behaviour, foreground-service persistence, Xiaomi Auto-start/battery restrictions, overnight screen-off reliability, phone-to-phone transfer/call paths, accessibility and real-device performance must be tested on the target hardware. CI does not claim these tests have passed.
- **Execution rule:** Keep each implementation and validation slice bounded. Do not mark a product capability complete merely because its UI or APK compiles.
- **No background work:** work is performed during active sessions only; no later delivery is implied.

## 2026-12-21 architecture decision — Nerds Only as an imported in-app plugin

The owner has replaced the previously discussed separate-app delivery approach. This is a packaging/runtime decision, **not a reduction of HomeHost's feature scope**.

### Required product architecture

- HomeHost remains one complete, game-first Android application with all six games and ordinary Settings.
- Nerds Only remains the last Settings destination, below ordinary game settings. Before import it displays a polished **Developer & Beta Tester Access** page, with a truthful plugin status and download/import actions.
- Nerds Only is delivered as one signed `.hhplugin` archive (ZIP container with manifest, hashes, HTML/CSS/JavaScript and local assets). The user downloads that file and imports it into the existing HomeHost app.
- The host verifies the production signing identity, canonical manifest, per-file hashes, compatibility, archive paths and size limits. It stages the content in app-private storage and activates it atomically.
- Verified local content runs inside a restricted WebView. The host exposes only a narrow, versioned, origin-scoped in-process bridge. Android permissions and privileged operations remain native/host-owned.
- The plugin owns the safety-key entry UI; native code validates and rate-limits the key. The key is not embedded in public bundle code. No old six-digit Settings passcode is placed in front of the plugin.
- Compatible plugin updates do not require a HomeHost APK update. The direct download URL remains unpublished/unavailable until the production-signed release and pinned trust key exist.

### Explicitly excluded

There is no second Android app/package, standalone plugin APK, launcher Intent, external ContentProvider, cross-app signature permission, arbitrary DEX/JAR/native code loading, or untrusted remote-code execution from the bundle.

### Workstream ownership

- **Agent 1 — merger control plane (PR #49):** owns the root `README.md` and central merger coordination. Other agents must not edit the README.
- **Agent 2 — HomeHost core (PR #46):** owns `android/**`, `scripts/validate-source.py` and the HomeHost Android workflow; implements the games-only host, in-app plugin import/verification, restricted WebView runtime and native bridge.
- **Agent 3 — plugin bundle (PR #45):** owns `workbench/nerds-only/**` and the dedicated bundle workflow; builds the signed `.hhplugin`, manifest, UI, SDK, builder and validator. This is an in-app plugin, not a standalone APK.
- **Agent 4 — integration acceptance (PR #47):** owns the cross-PR acceptance document and static contract validator; it must not edit either implementation surface or either implementation workflow.
- **Agent 5 — product records and preservation (PR #48):** owns `docs/PRODUCT-CHARTER.md`, `docs/PROGRESS.md` and `docs/PROJECT-PRESERVATION-INVENTORY.md`. Agent 5 does not own `README.md`. Branch cleanup is blocked until the preservation inventory and subsequent content-level review are complete.

### Status and acceptance boundary

The current `main` snapshot still represents the pre-pivot embedded implementation. PR #45 and PR #46 are draft workstreams and must remain unmerged until their obsolete standalone/provider assumptions are removed, both CI paths pass, the bundle and host agree on the exact bridge contract, and integrated download/import/WebView/safety-key tests pass. CI alone does not establish production release signing or Redmi Pad/Galaxy M06 physical-device acceptance.

The delivery pivot does **not** abandon or mark complete any existing project work: the six games, Mochi companion and Little World, Kiki voice experiment, both Nerds Only themes and all six planned workspaces/capabilities, Remote Control Lab, and the secure remote-access foundation remain active project scope.


## Status legend

- `QUEUED` — not started.
- `ACTIVE` — the single current goal.
- `REVIEW` — implementation and tests are done; owner review is pending.
- `COMPLETE` — all applicable acceptance checks passed and the result was recorded.
- `BLOCKED` — progress requires a documented external dependency or decision.

## Completed milestones

### Goal 00 — Source-first repository migration

**Status:** COMPLETE  
**Date:** 2026-12-19  
**Merge commit:** [e239259](https://github.com/partha-0212/HomeHost/commit/e239259eb01a19004aa81a12925366f08e254b2f)  
**Pull request:** [#1 — Restructure HomeHost as a source-first repository](https://github.com/partha-0212/HomeHost/pull/1)

**Scope delivered**

- Promoted the HomeHost 2.1.2 Android and web source from the release archive to the repository root.
- Established `android/`, `web/`, `config/`, `docs/`, `scripts/` and `.github/workflows/` as source locations.
- Moved historical setup/release/validation/third-party notes under `docs/legacy/`.
- Added a root README, architecture documentation and `.gitignore`.
- Removed the two source-release ZIP archives from the repository root.
- Changed Android CI to build directly from `android/`.
- Changed GitHub Pages deployment to deploy directly from `web/`.
- Kept the public Firebase Web client configuration used by the existing Pages dashboard; no service-account key was added.

**Problems encountered and resolutions**

1. The first migration attempt assumed an extra `source/` directory inside the ZIP. The archive actually contained `android/` and `web/` directly at its root. The workflow was corrected to detect and validate the actual source root.
2. The one-time GitHub Actions runner could not push a commit that changed workflow files because its ephemeral token lacked the special Workflows scope. The migration commit preserved workflow files byte-for-byte; the authorised GitHub connection updated the Android and Pages workflows separately.
3. The GitHub Pages workflow was still ZIP-dependent. It was replaced with direct deployment from `web/`.

**Verification**

- Source-tree static validator: passed in CI.
- Android debug APK: built successfully from the new root-level `android/` directory.
- Android CI on merged `main`: [run 50500711016 — success](https://github.com/partha-0212/HomeHost/actions/runs/50500711016).
- GitHub Pages deployment on merged `main`: [run 50500710975 — success](https://github.com/partha-0212/HomeHost/actions/runs/50500710975).
- Verified root tree contains `android/`, `web/`, `config/`, `docs/`, `scripts/` and `.github/`; no ZIP files remain at repository root.

**Not included**

No new arcade interface, games, themes, Settings redesign, device pairing, messages, calls or camera behaviour was implemented in this migration.

---

## Completed goal — Goal 02: Arcade design system and sound/haptic curation

**Status:** COMPLETE — design foundation and source/pack curation approved; runtime asset verification deferred to implementation goals  
**Started:** 2026-12-19  
**Branch:** `goal-02-arcade-system`  
**Scope:** Define the shared visual foundation for the arcade and ordinary Settings, define motion/haptic/audio event semantics, and curate licensed sound candidates. Do not build a visible screen, mascot, game, or Settings navigation in this goal.

### Decisions made

- Public-facing direction is **Soft Arcade**: warm ivory canvas, dark plum-ink typography, restrained jewel accents, six coherent game-card colour families.
- The Nerds Only zone is explicitly excluded from these tokens. It will get two independent, fully designed themes in its own goals.
- Reusable semantic Android colour, dimension and motion resources are the source of truth. New resources are deliberately not connected to the existing `AppTheme`, so the working HomeHost screen does not become a partial theme conversion.
- Typography uses system fonts to avoid a custom-font APK-size and licensing burden.
- Motion uses a short-to-medium semantic scale (100–350ms); no perpetual decorative animation on the arcade home screen.
- Haptics prefer Android's action-oriented `View.performHapticFeedback` API. No `VIBRATE` permission is planned for routine UI feedback.
- A rating-led Freesound SFX shortlist was selected; the owner gave positive feedback on the effects on 2026-12-20. The per-event variants remain a runtime selection; the higher-energy “Bonk Click” remains excluded from the default map.
- The owner explicitly approved the corrected six-source/creator game-music mapping on 2026-12-20; Tiny Puzzle BGM is reserved for 4096 only.
- The owner explicitly approved the two separate Nerds Only theme SFX sources on 2026-12-20: Lowbit Lab for J.A.R.V.I.S. and Eight Lanes for Cute Mode.
- No paid pack purchase, runtime download or audio binary integration is claimed. The owner-approved source choices are documented; exact file variants, hashes and device playback are acquired/verified with the game and theme implementations.

### Work delivered so far

- `android/app/src/main/res/values/colors.xml` — semantic arcade palette and six game-card colour pairs.
- `android/app/src/main/res/values/dimens.xml` — spacing, radii, layout and touch-target tokens.
- `android/app/src/main/res/values/integers.xml` — shared motion-duration tokens.
- `docs/architecture/ARCADE-DESIGN-SYSTEM.md` — visual direction, responsive rules, components, typography, motion, contrast and accessibility.
- `docs/audio/SOUND-ASSET-REGISTER.md` — SFX feedback record, six distinct game-BGM candidates, CC0 provenance, playback rules and device audition tables.
- `docs/audio/HAPTIC-AND-MOTION-MAP.md` — semantic event map and Android haptic/motion rules.
- Static source validator extended to parse resource XML, check required tokens, verify 48dp minimum touch target and calculate text/game-tile contrast.

### Verification evidence

- [Android CI run 50502620912](https://github.com/partha-0212/HomeHost/actions/runs/50502620912) completed successfully.
- The source validator passed, including the new palette contrast, XML token, sound-register and haptic-spec checks.
- Android debug APK compilation passed. The generated artifact is available from the run for 14 days (artifact: `HomeHost-debug-APK`).
- PR [#2 — Define the Mochi Hub arcade design and feedback foundation](https://github.com/partha-0212/HomeHost/pull/2) is open as a draft and has no changes merged into `main`.

### Goal 02 completion boundary and downstream verification

Goal 02 is the design/curation milestone, not the runtime audio integration milestone. The owner’s current source/pack approval closes the creative selection decision. The real-device matrix, exact file hashes and physical haptic feel require the game/audio player and real controls, which do not exist yet and are owned by the later implementation goals.

1. The shared Soft Arcade colour, spacing, touch-target and motion resources are present and statically validated.
2. The sound register records the owner-approved six-source-per-game mapping, independent Nerds Only theme packs, licence terms, source URLs and playback contracts.
3. The haptic/motion map defines the semantic event system and Android API strategy. Physical actuator feel remains a real-control test for Goal 04 and applicable later game/theme goals.
4. The approved paid-source selections have not been purchased or downloaded; no raw audio archive or runtime binary is committed. Exact file acquisition, per-file SHA-256 and selected-asset notices are completed only when the assets are integrated.
5. The token foundation deliberately remains unconnected to the legacy HomeHost screen. It will be activated by the complete arcade shell, not as a partial theme conversion.

### Goal 02 exit criteria

- [x] Source validator checks palette contrast, XML resources, sound-source mapping and haptic/motion specification.
- [x] Android CI debug build passes with the new resources; final PR-head validation/build completed successfully in run [50541793799](https://github.com/partha-0212/HomeHost/actions/runs/50541793799).
- [x] Owner approval of the shared short-effect direction is recorded.
- [x] Owner approval of six distinct game-music sources and both separate Nerds Only theme SFX packs is recorded.
- [x] Music-only volume, game-only playback, UI/game/notification separation, fades and audio-focus requirements are specified.
- [x] Haptic event semantics, Android API approach, timing and reduced-motion requirements are specified.
- [ ] Real-device playback/haptic feel and exact per-file hashes — explicitly deferred to the corresponding runtime integration goals; not claimed as passed here.

Goal 03 remains queued and has not started. The owner must explicitly say **Go** before it begins.
---

## Active / queued goals

| Order | Goal | Status | Exit condition |
|---:|---|---|---|
| 01 | Product charter and progress discipline | **COMPLETE — owner approved by starting Goal 02** | Public README, detailed charter, roadmap and progress log committed and verified |
| 02 | Arcade visual system + sound/haptic curation | **COMPLETE** | Soft Arcade design tokens, component rules, motion/haptic/audio specifications, owner-approved six-source game soundtrack mapping and separate Nerds Only theme SFX packs; runtime file/device checks deferred to integration goals |
| 03 | Cute arcade mascot, icon family and home-screen visual design | **COMPLETE** | Approved icon and complete responsive arcade-screen specification |
| 04 | Arcade shell and shared navigation foundation | **COMPLETE** | Functional game-first launcher and reusable shared components |
| 05 | Nested Android-style Settings experience | **COMPLETE** | Full settings hierarchy with final Nerds Only destination |
| 06 | 4096 game module | **REVIEW — implemented and CI-verified; owner device review pending** | Complete gameplay, preferences, save state, animations and tests |
| 07 | Amaze-style arrow-clearance Maze module | **REVIEW — merged in PR #19; CI-verified; owner device review pending** | Solvable generated puzzles, legal-arrow rules, touch/accessibility input, local saves, settings and tests |
| 08 | Tetris module | **REVIEW — implemented and CI-verified; owner device review pending** | Complete gameplay, controls, settings, save/score state and tests |
| 09 | Snake module | QUEUED | Complete gameplay, settings and tests |
| 10 | Sudoku module | QUEUED | Puzzle logic, notes, difficulty, validation and tests |
| 11 | Minesweeper module | QUEUED | Board generation, flags, difficulty, state and tests |
| 12 | Nerds Only gate and navigation | **IMPLEMENTED — merged to main; post-merge CI passed; physical review pending** | Local passcode gate, theme chooser, protected Settings entry and non-exported theme routes |
| 13 | J.A.R.V.I.S. internal theme | **IMPLEMENTED — merged to main; post-merge CI passed; device review and theme SFX pending** | Six workspaces, honest telemetry states, Notes, diagnostics, HUD styling and J.A.R.V.I.S.-specific entry sequence |
| 14 | Cute Mode internal theme | **IMPLEMENTED — merged to main; post-merge CI passed; device review and theme SFX pending** | Same six workspaces, Notes/diagnostics parity, warm styling and Mochi-specific entry sequence |
| 15 | Shared-account device identity and mutual pairing | QUEUED | Independent device identities, bilateral approval, revocation and permission checks |
| 16 | Durable chat and notes | QUEUED | Local persistence, offline queue, sync, delivery/read states and tests |
| 17 | Calls, P2P and resumable file transport | QUEUED | Direct negotiation, TURN fallback, lifecycle, retry and tests |
| 18 | Notifications, storage and bidirectional device access | QUEUED | Local permission flows and symmetric capability tests |
| 19 | Home-monitoring service | QUEUED | Explicit arming, transparent camera service, remote viewing while active, lifecycle/OS-limit tests |
| 20 | Third-phone J.A.R.V.I.S. web control portal | QUEUED | Existing Firebase/WebRTC core extended; one browser session can open either of the two Android phones |
| 21 | Security, accessibility and performance hardening | QUEUED | Threat review, regression, device matrix and optimisation evidence |
| 22 | Final release and repository privacy review | QUEUED | Final APK, installation checks, multi-device acceptance and privacy review |

## Append-only development entries

### Goal 01 — Product charter, public README and progress system

**Status:** COMPLETE — owner review pending  
**Date:** 2026-12-19

**Scope**

- Put the fixed product requirements at the top of the public repository README.
- Define the product structure, design/audio quality standards, implementation roadmap and one-goal workflow.
- Create a detailed product charter as the authoritative requirements source.
- Establish this progress log as the chronological record of status, decisions, problems, solutions, commits and tests.
- Record the next goal without starting its implementation.

**Decisions recorded**

- The arcade and ordinary Settings share one consistent cute game-zone design system.
- The Nerds Only area has its own theme selector: complete J.A.R.V.I.S. or complete Cute Mode.
- The launcher icon remains a cute arcade mascot in either internal theme.
- Sound assets will be selected for measured/auditioned quality, fit, technical cleanliness and clear licensing—not popularity or store rating alone.
- Every asset must have source, creator, exact licence, attribution and modification metadata.
- One goal is implemented at a time. The next goal is not started until explicit owner approval.

**Problems and solutions**

- No implementation blocker identified for this documentation job. The public README will state planned features as planned, not as completed.

**Verification**

- Product charter, README and documentation index are present in the public repository.
- The README places the non-negotiable requirements before the roadmap and progress links.
- Android source validation and debug APK build passed on the documentation tree: [CI run 50501383069](https://github.com/partha-0212/HomeHost/actions/runs/50501383069) (commit `683fffa658c719b0577c550920c5865f543f4af0`).
- The final log-status edit only records that result; it does not change app source, build configuration or validation inputs.
- No app source or runtime behaviour was changed in this goal.

**Next queued goal**

Goal 02 — define the arcade design system and curate/test the sound and haptic library. Research and audition candidate assets; do not begin screen implementation in that job.


### Goal 02 update — game-specific background music

**Date:** 2026-12-20  
**Scope:** Extend the current audio-curation goal only. No next-goal work started.

**Owner direction**

- The owner responded positively to the short sound-effect shortlist.
- Requested soothing, casual-game-style background music, with a different track for every launch game.
- The reference is a broad mood/quality target only; no Candy Crush music, melody, branding or arrangement is to be copied.

**Research and decisions**

- Located yema7582's *Tiny Puzzle BGM Loops Vol.1* original itch.io listing: ten calm puzzle/casual loops, eight-bar seamless loop design, OGG and WAV formats, 44.1 kHz/16-bit stereo, and CC0 as stated by the creator.
- Selected six provisional, non-repeating candidates: Quiet Gears (4096), Glass Maze (Maze), Last Piece (Tetris), Moss Garden (Snake), Rain Window (Sudoku) and Deep Library (Minesweeper).
- Kept four unused tracks as alternates. Each candidate still needs actual playback review; BPM and creator labels do not prove its sound or fatigue profile.
- Defined a separate music volume bus and rules for game-only playback, seamless looping, fades, pause/background behaviour and Android audio-focus interruptions.

**Files updated**

- `docs/audio/SOUND-ASSET-REGISTER.md` — added BGM source, CC0 terms, provisional game mapping, playback policy and six-track audition matrix.
- `scripts/validate-source.py` — extended static validation to require six unique BGM candidates and their source/licence record.
- `README.md` — documented unique per-game music and the independent music volume control.
- This progress log — recorded the owner request and remaining review gates.

**Limitations**

- Music is not yet downloaded into the repository or bundled in the APK.
- No music loop has been auditioned on target hardware, so this is a curated shortlist, not a final soundtrack approval.
- No game/player implementation has begun; that remains outside Goal 02.

**Next action inside Goal 02**

Listen to the six candidate loops from the original pack, then confirm or revise the mapping. Keep Goal 03 queued.


### Goal 02 update — soundtrack correction, theme audio identity and third-phone portal architecture

**Date:** 2026-12-20  
**Scope:** Record owner corrections and refine current Goal 02 audio/architecture specifications only. No future implementation goal has started.

**Owner corrections and additions**

- The owner correctly noted that the first Tiny Puzzle pack forms one unified musical palette. Its tracks must not be spread across all six games. That pack is now reserved for 4096 only.
- Each of the other five games gets a candidate from a different creator/source with a genuinely different instrumental and arrangement identity.
- J.A.R.V.I.S. and Cute Mode must have separate touch and loading sounds. J.A.R.V.I.S. uses precise high-tech relay sounds and a power-up/charging sequence; Cute Mode uses adorable rounded pops, mallet/bell notes and a gentle sparkle sequence. They are not pitch-shifted versions of the same effects.
- A third phone must access both Android phones through the existing browser companion. The web portal is J.A.R.V.I.S.-themed only and should remain simple.

**Research findings**

- Replaced the shared-pack six-track map with six distinct soundtrack sources: yema7582 (4096), sheetwise (Maze), Not Jam (Tetris), Tsorthan Grove (Snake), CSAF (Sudoku, paid candidate) and beardalaxy (Minesweeper). Each remains subject to listening, precise licence/terms check, format/size/hash recording and device acceptance.
- Added two theme-specific SFX source candidates: Lowbit Lab Audio & FX for J.A.R.V.I.S.'s boot/charge/scan language and Eight Lanes Co. for Cute Mode's rounded pops, mallet/bell and sparkle language. Both remain audition candidates.
- Inspected the current browser/Android source boundaries. The existing web client already uses Firebase Authentication with `browserSessionPersistence`, lists account device records, uses Firebase signalling and WebRTC, and exposes remote files, notification history and browser video/audio calling for a selected phone. The device picker can see multiple records but the current flow maintains one selected remote target at a time.
- The future web portal will extend this existing architecture and improve the mobile UI; it will not introduce a new backend or transport stack. The third browser session is a controller, not a third Android host. It cannot grant phone-local permissions.

**Files updated**

- `docs/audio/SOUND-ASSET-REGISTER.md` — replaced shared-pack mappings with six different sources; added J.A.R.V.I.S. and Cute Mode SFX source candidates and loading/touch design rules.
- `docs/audio/HAPTIC-AND-MOTION-MAP.md` — documented distinct theme-specific touch/loading sound behaviour and anti-fatigue rules.
- `docs/PRODUCT-CHARTER.md` — added browser portal requirement, existing-core preservation, J.A.R.V.I.S.-only web rule and independent theme audio identities.
- `docs/architecture/WEB-CONTROL-PORTAL.md` — new architecture plan grounded in current Firebase/WebRTC code.
- `README.md`, `docs/architecture/README.md` — updated product structure, audio policy and the future portal goal.
- `scripts/validate-source.py` — revised static checks for distinct music sources and the separate theme SFX packs.

**Roadmap change**

- Added Goal 20: third-phone J.A.R.V.I.S. web control portal.
- Renumbered the existing hardening and final acceptance goals to 21 and 22.
- Goal 03 remains the next queued goal. It has not started.

**Limitations / open review**

- None of the six music candidates or two new theme SFX packs has been physically auditioned or approved.
- The Sudoku full pack is a paid candidate; its free preview must be listened to before any purchase decision.
- No music/SFX binary was downloaded, added to Android resources or bundled into an APK.
- The browser portal architecture is documented only; no web code or server behaviour has changed.


### Owner approval — revised soundtrack, theme feedback and web portal direction

**Date:** 2026-12-20

The owner approved the revised direction recorded above:
- One genuinely distinct music source/creator per game; Tiny Puzzle BGM Loops Vol.1 is reserved for 4096 only.
- Separate J.A.R.V.I.S. high-tech charging/boot touch-and-loading sounds and Cute Mode adorable pop/mallet/sparkle touch-and-loading sounds.
- A third-phone browser controller for both Android phones, reusing the existing Firebase/WebRTC architecture, with a simple J.A.R.V.I.S.-only website.

**Approval boundary:** This approves the product requirements, architecture and provisional candidate direction. It does not mean the actual music/SFX files have been auditioned, licensed-file details rechecked at download, or approved for bundling. Goal 02 remains active until those audio review gates are closed. Goal 03 remains queued and has not started.


### Goal 02 closure — owner-approved sound source selection and downstream test boundary

**Date:** 2026-12-20  
**Decision:** The owner explicitly approved the latest distinct soundtrack/source mapping for all six games and the separate J.A.R.V.I.S. and Cute Mode sound-pack sources. This supersedes the earlier provisional/awaiting-owner-approval wording in the December 20 shortlist update.

**Final owner-approved source mapping**

- 4096 — Quiet Gears / yema7582 (Tiny Puzzle BGM Loops Vol.1; this pack is exclusive to 4096).
- Maze — Moonwell Glade / sheetwise (Rune Halls).
- Tetris — Peak Performance / Not Jam (Not Jam Music Pack 2).
- Snake — Harmony in the Mists / Tsorthan Grove.
- Sudoku — Quiet Hours / CSAF (the source pack is approved; select one of its four Reading tracks and, where acquired, the matching drumless stem during Goal 10 integration).
- Minesweeper — Dark Woods Loop / beardalaxy.
- J.A.R.V.I.S. theme SFX — Sci-Fi UI & Hologram SFX / Lowbit Lab Audio & FX.
- Cute Mode theme SFX — Bubble Mallet UI SFX / Eight Lanes Co.

**Clarifications recorded**

- The Sudoku source page is the *Quiet Hours* pack name, not the name of the exact Reading track. The actual Reading track choices and available drumless stems are listed in the sound register.
- The owner approval is source/pack selection approval. No purchase, download, per-file hash, APK integration or hardware playback test is implied.
- No raw paid pack archive belongs in this public repository. Only selected distributable runtime assets may be included under their applicable terms.
- Physical haptic feel and game-music playback must be tested with real UI/game controls when the relevant implementation exists; Goal 02 is no longer held open by tests that cannot yet be performed.

**Verification / merge gate**

- Final CI passed on PR head `e739c1aaa1d2e7c456251c0f355efb8f12e692b4`: run [50541793799](https://github.com/partha-0212/HomeHost/actions/runs/50541793799). Source validation, Android debug APK build and artifact upload all completed successfully. PR #2 was squash-merged to `main` as commit `207fe7c076d40eab953ad3140c949b68afb90404`.
- Goal 02 changes remain limited to design tokens and documentation/static validation. No Goal 03 implementation was started.

**Next queued goal:** Goal 03 — mascot, icon family and Arcade home-screen design. Await explicit owner **Go**.

### Goal 03 — Mochi mascot, icon family and arcade home-screen design

**Status:** COMPLETE  
**Date:** 2026-12-20  
**Branch:** `goal-03-mascot-home`

**Scope delivered**
- Created the original Mochi cloud-foxling mascot as editable vector artwork. The launcher identity is character-only; wordmark text remains separate.
- Created six original game-icon vectors: 4096, Maze, Tetris, Snake, Sudoku and Minesweeper, plus a Settings gear symbol.
- Created phone portrait and tablet landscape home-screen compositions.
- Defined responsive breakpoints, balanced grid geometry, content bounds, tile dimensions, accessibility labels/targets, focus and pressed states.
- Kept the arcade strictly game-first: six game tiles and one discreet Settings entry; no device controls, account widgets, profile, promotion or secondary navigation.
- Added validator coverage for the vector artwork and design handoff.

**Design decisions**
- Mascot: Mochi, a soft ivory cloud-foxling with curled plum tail, rose cheeks and teal forehead spark.
- Every game illustration reuses the already-approved Goal 02 colour family; artwork remains separate from card background and label.
- Wordmark uses system rounded sans. Launcher art contains no text and remains unchanged between future Nerds Only themes.
- Adaptive-icon safe-zone/masking rules are recorded, but the legacy HomeHost launcher metadata was not changed.
- Editable master vectors are under `docs/assets/arcade/`; Goal 04 will port them into Android VectorDrawable/adaptive-icon resources as part of the complete shell.

**Verification**
- Both delivered SVG master files parse as XML and expose explicit viewBoxes; the validator checks the mascot, six game icon symbols, Settings symbol and both home compositions.
- Final Android CI passed on PR head `206849e6cb20a610433544ac68b6afa78816c362`: run [50543310871](https://github.com/partha-0212/HomeHost/actions/runs/50543310871). Source validation, Android debug APK build and artifact upload all completed successfully.
- PR [#3](https://github.com/partha-0212/HomeHost/pull/3) was squash-merged to `main` as commit `82ad6167e6bf2618c6ab1f865a804deede9d36e1`.
- Existing HomeHost runtime screen, manifest label, AppTheme, game logic and navigation remain untouched.

**Not included**
- No gameplay, Settings application, Nerds Only UI, device-control surfaces or audio binaries were implemented.
- The new launcher mark is not activated in the legacy app; it is prepared for the complete Mochi Hub shell.
- Goal 04 has not started.

**Next queued goal:** Goal 04 — arcade shell and reusable navigation/component foundation. Await explicit owner **Go**.


### Goal 04 — arcade shell and reusable navigation/component foundation

**Status:** COMPLETE  
**Date:** 2026-12-20  
**Branch:** `goal-04-arcade-shell` (shared-component refinement: `goal-04-component-kit-refinement`)

**Scope delivered**
- Promoted the Mochi Hub arcade to the Android launcher entry point and changed the installed app label to Mochi Hub.
- Implemented a responsive, game-first native Android home screen with the six Goal 03 game illustrations, semantic tile colours, consistent card geometry and a single Settings destination.
- Added reusable `ArcadeComponents` factories for scalable text, rounded surfaces, ripple feedback, accessible icon actions and game tiles; both the Settings gear and six game cards use these shared components.
- Ported Mochi into Android VectorDrawable artwork and created adaptive launcher resources with a separate monochrome mark. The foreground artwork is scaled into the central 66% safe area.
- Added `ArcadeNavigator`, a small route/history layer with HOME as an unpoppable root, Settings and six typed game destinations, duplicate-route suppression, back navigation and saved-state restoration.
- Added honest handoff screens for destinations whose feature goals have not been implemented yet. They state that gameplay or nested Settings is not available; they do not simulate a working feature or expose dead controls.
- Wired the existing semantic palette into the app theme and set coordinated status/navigation bar colours.
- Retained the existing Firebase/hosting console source as a non-exported internal Activity. The arcade itself contains no account, camera, files, notifications, calls, host controls or device status.
- Added unit tests for root/back behaviour, route identity, Settings navigation and duplicate navigation. CI now runs those tests before building the debug APK.

**Design and architecture decisions**
- The home screen follows the Goal 03 breakpoints: two columns below 600dp; three balanced columns at 600dp and wider; responsive page insets and card spacing; centred content with a bounded width; six tiles remain balanced.
- Tiles use the shared 18dp standard-card radius from Goal 02, the approved game-specific colour pairs, system rounded typography and vector artwork. Every tile has a single accessible “Open [game]” target, a visible keyboard/DPAD focus outline and a bounded ripple response. The reusable tile and icon-action builders live in `ArcadeComponents`, not inside the Activity.
- Game labels follow the responsive type contract: 18sp on narrow phones and 20sp at 600dp and wider. The Settings icon action has the same visible keyboard/DPAD focus treatment as game tiles.
- Settings remains the only non-game home destination and is represented by one 48dp gear target in the header. There is no bottom navigation or duplicate Settings entry.
- System Back and the in-screen Back action use the same route stack. The navigation model can be exercised without Android Views and its saved route history survives Activity recreation.
- The old host console was not deleted or rewritten. It is now non-exported and is reserved for integration behind the protected internal area in later goals.

**Not included**
- No playable game engine was added. The six game routes are honest milestone handoffs; their dedicated implementations remain Goals 06–11.
- The Settings application itself, categories, search, persisted preferences and Nerds Only remain out of scope for this goal (Goal 05 and later).
- No new Firebase, device identity, pairing, web portal, host-service or background capability was implemented.
- No SFX/music files, haptics or game-specific runtime audio were bundled or claimed as hardware-tested.
- No visual acceptance on a physical phone/tablet is claimed from CI alone. The debug APK build and automated checks are evidence of source/build correctness, not a substitute for the later multi-device review.

**Verification**
- Route-stack unit tests are included in `android/app/src/test/` and are executed by the Android CI workflow.
- Source validation checks the arcade entry point, internal-only legacy console, adaptive icon resources and shell/navigation source files.
- Final CI passed on corrected PR head `4e2ba91bb8583119d025f4a4a85465d071fdacc6`: run [50544454311](https://github.com/partha-0212/HomeHost/actions/runs/50544454311). All 45 source-validation checks passed; `testDebugUnitTest`, `assembleDebug` and APK artifact upload all completed successfully. PR [#4](https://github.com/partha-0212/HomeHost/pull/4) was squash-merged to `main` as commit `a67dcc8c87045de1215bb1d22fff1b16c0d40521`.
- Shared-component refinement CI passed on corrected PR head `3f2087fd36279b5be563057bd82138d7eb47b21a`: run [50544836279](https://github.com/partha-0212/HomeHost/actions/runs/50544836279). All 47 source-validation checks passed; `testDebugUnitTest`, `assembleDebug` and APK artifact upload succeeded. PR [#5](https://github.com/partha-0212/HomeHost/pull/5) was squash-merged to `main` as commit `42011467de3cdbcdb92ba3b99ece975141ed5bb9`.

**Next queued goal:** Goal 05 — unified, nested Android-style Settings. Await explicit owner **Go**.


### Goal 05 — unified, nested Android-style Settings and Mochi arcade character refinement

**Status:** COMPLETE  
**Date:** 2026-12-20  
**Branch:** `goal-05-settings-and-arcade-character`

**Scope delivered**
- Added a native `SettingsActivity` with a searchable landing page and eight ordinary categories: Display & appearance; Accessibility & input; Sound & haptics; Game library; Saves & offline play; Notifications & performance; Assets & storage; Support, credits & recovery.
- Added a distinct category page and fine-grained detail page for each configurable setting. No all-in-one settings dump or duplicate Settings entry was added.
- Added six individual game preference pages. Each stores difficulty, animation, music and effects defaults and has a score/save availability explanation.
- Added `SettingsNavigator` with a typed route stack, root/back semantics and state restoration. Search text and per-route scroll positions survive drilling into a page and returning.
- Added `SettingsStore` backed by the dedicated app-private `mochi_hub_settings` preferences file. Reset requires explicit confirmation and clears only this file.
- Wired text size, reduced motion and haptics to live UI behaviour. Audio levels, game defaults, offline play and autosave are stored now and marked as future-consumer preferences until their corresponding features ship.
- Android notification controls and app information/storage open their Android system settings pages. No permission is granted by the app on the user's behalf.
- Kept Nerds Only as the final Settings destination, with a truthful Goal 12 handoff. No legacy host, camera, file, message, call or remote-device surface is exposed.
- Added the Mochi-led welcome card to the arcade: “MOCHI'S ARCADE”, a short friendly line, a larger mascot art well and one sparkle accent. The six game tiles remain the main choices and there is no idle animation or decorative overload.
- Added a coherent category icon family, Settings route/model/store/catalog tests, and validator coverage.

**Design decisions**
- The welcome card adds mascot personality through scale, hierarchy and one decorative sparkle rather than animation, gradients or extra home destinations.
- Settings follows the familiar Android hierarchy: searchable category landing -> category page -> detail page. Game preferences are grouped under their own game page.
- Eight categories keep the landing page scannable while including all ordinary settings named in the product charter. Nerds Only is visually separated after the ordinary categories.
- Every control either persists a real local preference, opens an Android settings page, or shows explanatory information. Features not yet shipped (runtime game audio, game score/save engines, downloadable assets and Nerds Only) are explicitly labelled as future integrations.
- Search results can open a matching preference directly. Back and Activity recreation restore current route, route history, query and scroll state.
- The reset action only touches `mochi_hub_settings`; authentication, encrypted Cloudflare credentials and host state remain separate.

**Not included**
- No playable game engines, game scores, saved boards or game-data export/import.
- No runtime audio binaries or actual audio playback integration; source/creator curation remains recorded in the sound asset register.
- No Nerds Only passcode gate, internal navigation, device controls or themes (Goal 12 onward).
- No notification history access, camera or remote file controls in ordinary Settings.
- No cloud sync or cross-device preference sync.
- No real-device visual/accessibility acceptance is claimed by CI. The owner should review the new build on phone/tablet after installation.

**Verification**
- Added JVM coverage for Settings navigation, route/history restoration, game/catalog completeness and preference normalisation.
- Source validation checks the Settings Activity's non-exported manifest declaration, category catalog, preference store, reset boundary, search/navigation hooks, mascot welcome panel and vector icon assets.
- Final CI passed on corrected PR head `b8762207efc2ae8fa51d465e3925928f9f3c717a`: run [50547287112](https://github.com/partha-0212/HomeHost/actions/runs/50547287112). All 56 source-validation checks passed; `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload completed successfully. PR [#6](https://github.com/partha-0212/HomeHost/pull/6) was squash-merged to `main` as commit `948ae6445ce4a0356576b12f65db6d57926215f3`.

**Next queued goal:** Goal 06 — build and polish the 4096 game module. Await explicit owner **Go**.


---

## Mochi startup welcome — arcade-shell polish

**Status:** COMPLETE — CI passed on the final branch head  
**Date:** 2026-12-20  
**Branch:** `feature/mochi-random-welcome`

**Scope delivered**
- Added a short cold-start overlay with Mochi's speech bubble, a single wink, a return to the open-eye mascot and a soft handoff to the existing arcade home.
- Added 280 distinct locally stored greeting options: 240 general cute/flirty greetings and 40 light jokes about the six arcade games.
- Ensured adjacent launches cannot select the same line; the phrase selector stores only the previous phrase index in a dedicated local preference file.
- Added standalone wink and speech-tail vector artwork.
- Respects the existing reduced-motion setting and the Android system animator scale. Returning from Settings or moving between arcade destinations does not replay the greeting.
- Added tests and static validation for phrase count, uniqueness, sensitive-topic exclusions and no-repeat selection.

**Privacy boundary**
- Phrase selection is fully offline and has no dependency on account, communication, device-control or Nerds Only implementation.
- Mochi's lines are limited to playful welcomes, harmless compliments and optional arcade-game teasing. They do not mention or imply any private comms/control capability or destination.

**Remaining verification**
- CI run [50549116902 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549116902) on final head `4832bc5f066eb6b9b0d5443a044111d7b81e3b90`: source validation, `testDebugUnitTest`, `assembleDebug` and APK artifact upload all passed.
- Real-device animation timing, TalkBack announcement and the reduced-motion presentation still require owner review after installation.

**Next queued goal remains:** Goal 06 — 4096 game module. It has not started and requires the owner's explicit **Go**.


---

## Mochi startup welcome — timing refinement

**Status:** COMPLETE — final pull-request CI passed  
**Date:** 2026-12-20  
**Branch:** `feature/mochi-welcome-timing`

**Owner feedback addressed**
- The original welcome dismissed after 1.65 seconds and winked after 610ms, leaving too little time to read the phrase and making the wink easy to miss.
- Increased the minimum greeting hold to 3,000ms. The animated path then fades for 300ms, so the full launch-to-home sequence takes approximately 3.3 seconds.
- Delayed the wink to 1,000ms after launch and held the wink expression for 750ms before restoring Mochi's open-eye artwork.
- The Reduced Motion/system-animations-disabled path remains static, but now holds the greeting for the same 3,000ms minimum.
- Added static validation for the explicit minimum display, wink timing, wink hold and exit fade values.

**Verification**
- Final PR CI [50549935846 — success](https://github.com/partha-0212/HomeHost/actions/runs/50549935846): source validation, `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload passed on head `ce6a4a0df19abf132fb8b6d201f71edbd446034f`.
- Real-device confirmation of the longer reading time and wink visibility remains pending installation.

**Scope**
- Timing polish only. The phrase bank, no-repeat selection, startup-only lifecycle, accessibility semantics and privacy boundary are unchanged.
- Goal 06 remains queued and has not started.


---

## Mochi startup welcome — five-second delayed-reveal refinement

**Status:** IMPLEMENTED — automated CI pending; owner device review required  
**Date:** 2026-12-20  
**Branch:** `feature/mochi-welcome-five-second-reveal`

**Owner feedback addressed**
- The prior three-second version still felt too quick. The owner requested a longer five-second startup, a clearly visible wink, and a randomized line that appears together with the wink only after at least 1.5 seconds of blank loading.

**Revised sequence**
- 0–1,500ms: a completely blank Soft Arcade background. No mascot, phrase, speech bubble, wordmark or decorative entrance is shown.
- At 1,500ms: select the next local phrase and reveal it at the same time as Mochi's wink artwork.
- The greeting bubble and mascot enter together. Mochi receives a more pronounced 620ms overshoot bounce; the wink remains visible for 1,350ms before the open-eye artwork returns.
- Keep the full composition readable for 3,500ms after reveal, then fade to the arcade over 400ms.
- Expected launch-to-home duration is approximately **5,400ms**, exceeding the requested five-second minimum.
- Reduced Motion/system animator scale keeps the same blank phase and total duration, but presents the winking greeting as a static composition without movement or fade.

**Implementation and tests**
- Centralised the sequence values in `MochiWelcomeTiming.java`.
- Added `MochiWelcomeTimingTest` to verify the blank phase, wink hold, phrase readability window and five-second minimum in both motion modes.
- Updated the source validator, startup specification and public README so implementation and published roadmap stay aligned.
- The 280-phrase bank, no-consecutive-repeat behaviour, startup-only lifecycle and private-feature copy boundary are unchanged.

**Verification**
- Pending GitHub Actions source validation, JVM unit tests and Android debug APK build on this feature branch.
- Actual visual timing, TalkBack announcement and reduced-motion presentation still require owner review on the installed phone build.

**Scope**
- This remains a standalone startup-animation refinement. No game implementation or Goal 06 work has started.
- Goal 06 — 4096 — remains queued and requires the owner's explicit **Go**.


### Verification update — five-second delayed-reveal refinement merged

**Status:** REVIEW — merged to `main`; CI passed; owner device review pending  
**Date:** 2026-12-20  
**Pull request:** [#9 — Give Mochi's startup a deliberate five-second reveal](https://github.com/partha-0212/HomeHost/pull/9)  
**Merge commit:** [253e3be](https://github.com/partha-0212/HomeHost/commit/253e3be04963382f75fb701905f891f1c2c2c5bd)  
**Validated head:** [985bdf6](https://github.com/partha-0212/HomeHost/commit/985bdf677816c81e00279ff6fb760a47fa9504c5)

**Verification evidence**
- Final PR CI [50551098070 — success](https://github.com/partha-0212/HomeHost/actions/runs/50551098070) passed source validation, `testDebugUnitTest`, `assembleDebug` and debug APK artifact upload.
- The CI artifact is `HomeHost-debug-APK`; artifact SHA-256: `957af554a7afd4acee152482ba648ddaf060e33d7c04a658c559d308471476c9`.
- The installed-device review remains the final acceptance check for how the timing, wink visibility, TalkBack announcement and Reduced Motion presentation feel in practice.

**Control**
- No game work was included. Goal 06 — 4096 — remains queued and requires the owner's explicit **Go**.


---

## Goal 06 — 4096 game module

**Status:** REVIEW — merged to `main`; PR and post-merge CI passed; owner device review pending  
**Date:** 2026-12-20  
**Branch:** goal-06-4096  
**Merged:** `c2877dd6a4db6df974240d11ba494855510801c8`

**Pull request:** [#10 — Build the standalone 4096 game module](https://github.com/partha-0212/HomeHost/pull/10)

**Scope**
- Replace the existing 4096 navigation handoff with a complete, playable native game surface.
- Keep the rules engine independent of Android UI and put active-game data in its own app-private save store.
- Activate the existing 4096 difficulty and animation settings without changing settings for the other five games.
- Add one-step undo, local best score, optional active-board autosave, win/continue and game-over flows.
- Add JVM rule/state tests and source-validator coverage.
- Record the module contract in docs/architecture/GAME-4096.md.

**Implementation choices**
- 4 × 4 board; two starting tiles; one new tile after each valid move.
- Each pair merges at most once per move. No-op moves do not spawn or alter undo.
- Difficulty controls the chance of a new 4: Relaxed 20%, Classic 10%, Challenge 5%.
- Reaching 4096 pauses until the player chooses to continue. One-step undo restores the exact preceding board and score.
- Swipe, visible arrow buttons and keyboard/DPAD movement are supported.
- The active board is stored in the dedicated mochi_4096_game file only when the existing Automatic saves preference is enabled. Best score remains local regardless of that setting.
- Music/effects preferences remain stored but no audio playback is claimed because the selected licensed source file is not yet acquired and bundled.

**Exclusions**
- No changes to Maze, Tetris, Snake, Sudoku or Minesweeper gameplay.
- No changes to Nerds Only, device pairing, messaging, monitoring, transport or the third-phone portal.
- No cloud save or sync.
- No physical-device acceptance is claimed by automated CI.

**Verification**
- Merge: [PR #10](https://github.com/partha-0212/HomeHost/pull/10) was squash-merged to `main` as `c2877dd6a4db6df974240d11ba494855510801c8`.
- Final PR CI [50551763211 — success](https://github.com/partha-0212/HomeHost/actions/runs/50551763211) passed source validation, JVM tests, debug APK assembly and artifact upload on head `3b543e653c8d49d09ffef160ad164ee186f143c0`.
- Post-merge `main` CI [50551894950 — success](https://github.com/partha-0212/HomeHost/actions/runs/50551894950) passed the same checks on merge commit `c2877dd6a4db6df974240d11ba494855510801c8`.
- Verified APK artifact SHA-256: `9d052aace222ca25141c8a79a21c6113e3dd2dd6104685daa30b85045addb6f2`.
- Physical swipe feel, text sizing and TalkBack review remain for owner device acceptance after the APK is installed.

**Next queued goal:** 07 — Amaze-style Maze. It remains untouched and requires separate explicit owner **Go** after Goal 06 review.


---

## Goal 06 — presentation and Mochi startup iteration 2

**Status:** REVIEW — merged to main; final PR and post-merge CI passed; owner visual review pending  
**Date:** 2026-12-20  
**Branches:** feature/mochi-number-garden-startup-v2; feature/mochi-final-look-pause-800ms  
**Base:** 5a4332fde05690dcf77e677c985977cf477dd82b

**Owner feedback**
- The 4096 rules work functionally, but the active-play screen felt too plain and lacked character.
- The startup wink happened alongside the greeting instead of after it. The owner wants time to read the line, look at open-eyed Mochi, then see the wink immediately before the home reveal.
- The longer startup should become a safe preparation window for Android-side app initialization.

**Design and implementation plan**
- 4096 becomes **Mochi's Number Garden** while retaining the Soft Arcade design language and all existing game rules.
- Use the original mascot vector as a guide with state-aware reactions, not as continuous decoration.
- Add a unified score/personal-best ribbon, semantic tile colour ladder, tinted board tray, cross-shaped direction pad and clearer win/no-moves feedback.
- Replace the 5.4-second splash with a 10.3-second choreography: 3.2s open-eyed local preparation; 4.8s readable greeting; 0.8s eye-contact pause; 0.9s wink; 0.6s home fade.
- Add a local-only asynchronous warm-up task on a worker thread. It reads UI/accessibility/save defaults, touches the static game/settings catalog and reads local best-score metadata.
- Keep current startup tasks network-free and permission-free. Future camera/microphone, notification, storage or foreground-service work requires explicit opt-in, current Android permissions and OS lifecycle eligibility.

**Scope and exclusions**
- 4096 game engine, merge logic, scoring, difficulty, undo and save model are unchanged.
- Maze, Tetris, Snake, Sudoku, Minesweeper, Nerds Only, device pairing, communications and web portal are untouched.
- No permission prompt, Firebase/network session, shared-storage scan, camera/microphone start or foreground service is triggered by launcher startup.
- No music is claimed as active until a licensed runtime audio file is acquired and integrated.

**Verification**
- [PR #11 CI — success](https://github.com/partha-0212/HomeHost/actions/runs/50554204197) validated the 4096 Number Garden UI, local warm-up, timing tests, source validator, Android build and APK upload.
- [PR #12 CI — success](https://github.com/partha-0212/HomeHost/actions/runs/50554771105) validated the final 10.3-second schedule and the same full build/test pipeline.
- [Post-merge main CI — success](https://github.com/partha-0212/HomeHost/actions/runs/50554906166) passed on merge commit `44ac8e124d76f5857ace8f4864c4f7a83cff815c`.
- Final debug APK: 53.7 MB; SHA-256 `33f9e14d4ff26a66f9306b5d70c29834cc2acce650614bf883019a196b5bd663`.
- Visual cadence, touch layout, text scale and TalkBack behaviour still need owner review on the installed APK.

**Merge record:** PR [#11](https://github.com/partha-0212/HomeHost/pull/11) merged the character-led 4096 and base 10-second splash as `6dc93978258e0d2180248a6b630f63a536b87bc1`. PR [#12](https://github.com/partha-0212/HomeHost/pull/12) extended the look pause to 0.8 seconds and merged the final 10.3-second sequence as `44ac8e124d76f5857ace8f4864c4f7a83cff815c`.

**Next queued roadmap goal remains:** 07 — Amaze-style Maze. Do not begin it until this refinement and Goal 06 are accepted and the owner gives separate explicit **Go**.


---

## Mochi companion — shared six-game design, 4096 integration and startup typewriter

**Status:** MERGED TO `main` — PR #13 and Android CI passed; owner phone/tablet review pending  
**Date:** 2026-12-20  
**Branch:** `feature/mochi-cross-game-companion`  
**Pull request:** [#13 — Add Mochi's floating game companion and live text reveal](https://github.com/partha-0212/HomeHost/pull/13)  
**Merge commit:** [a34e228](https://github.com/partha-0212/HomeHost/commit/a34e22898b78d0fe17910bae98f3114ae081de36)

**Owner direction**
- Add a small floating Mochi companion to each game, with a friendly message bubble above its head.
- The companion should enter one second after a game starts, slide into position, and respond to actual game-state events with relevant compliments.
- The message should appear as though a language model is generating tokens live, character by character.
- Keep the character's size relative to the game board consistent across devices and choose a side rail or a reserved corner/dock according to the game's geometry.
- Apply the same token-by-token text reveal to the startup greeting.

**Design decisions**
- The avatar is 25% of the shorter side of the playable board, clamped to 64–120dp for legibility and compact layouts. This is board-relative, not screen-relative.
- Wide layouts use a side rail only when it fits without shrinking the board. Narrow layouts use a right-aligned lower dock below the board; the speech blob sits above Mochi.
- Entry begins 1,000ms after the game surface is entered and uses a short slide/fade. No continuous idle motion is added.
- The shared typewriter reveals one character every 25ms with a slim caret. It announces the completed sentence once, not every partial character.
- Ordinary reactions use a 1.9-second cooldown; the line being typed is not interrupted by ordinary events. High-priority milestones may replace it.
- The copy is authored and stored locally. Random selection from event-specific pools creates the live-generation illusion; this is not a real model call and makes no network request.
- Reduced Motion displays the full sentence without typing/slide/wink animation while preserving the startup timing slot.
- Companion UI uses reserved layout space and must never cover the board, game pieces, grid cells, Snake's path, Minesweeper tiles, or game input controls.

**Implementation delivered on the branch**
- Added `MochiCompanionBrain` with dedicated event banks for Number Garden (4096), Maze, Tetris, Snake, Sudoku and Minesweeper.
- Added `MochiCompanionSizing`, `MochiCompanionView`, `MochiTypewriter` and `MochiTypingTiming` as reusable presentation components.
- Integrated the companion into the playable 4096 screen. It reacts to 2/4 spawns, merges, high-tile milestones, a crowded board, undo, new board, victory, game over and continue.
- Added transient 4096 engine metadata for last spawned tile, largest merge and highest tile. These are reset on undo/restore and are not written to the existing save format.
- Startup uses the same typewriter. The full 4.8-second reading window begins after the final character appears; with current 40–70 character phrases, the complete startup becomes approximately 11.3–12.05 seconds.
- Added JVM tests for event-bank coverage/privacy, board-relative sizing, typewriter timing, 4096 transient signals and typed startup timing.

**Remaining integration boundary**
- Maze, Tetris, Snake, Sudoku and Minesweeper remain queued as game modules. The shared phrase pools and precise placement/event contracts are documented, but no placeholder gameplay or fake event production has been added.
- Their corresponding game goals must connect their real engine transitions to the common companion events and apply the documented game-specific placement. The companion must not claim to be running in a game that has not yet been built.
- Android CI [50558139277 — success](https://github.com/partha-0212/HomeHost/actions/runs/50558139277) passed all 94 source-validation checks, JVM tests, Android debug APK assembly and artifact upload on PR head `069905e4f93a0f6c743554f6a212c9d9a4f15969`.
- Debug APK artifact SHA-256: `6fba41a6e4df19bf5acaa5004ac948f52ed5422b7e70fb6b90ee41e181e5ee87`.
- Physical phone/tablet checks remain for spacing, typing cadence, swipe/touch non-interference, TalkBack and Reduced Motion.

**Problems encountered and resolutions**
1. The old Goal 06 validator expected a static companion card. The new source validator checks the reusable view, actual event signals and responsive placement instead.
2. The first phone-layout pass put the message beside Mochi. The layout was changed to a vertical bubble-above-avatar composition, right-aligned below the board.
3. Companion event signals could have altered persistent game state if added to serialization. They are transient metadata only; the save format remains `4096v1`.
4. A live region plus an explicit announcement could duplicate TalkBack output. The typewriter disables per-character live announcements and announces the completed line once.

**Next queued roadmap goal:** 07 — Amaze-style Maze. No work on Goal 07 has started. Wait for owner device acceptance and separate explicit **Go**.


### Follow-up polish — bubble scaling and terminal reaction cadence

**Status:** MERGED TO `main`; CI passed; owner device review pending  
**Date:** 2026-12-20  
**Pull request:** [#14 — Polish Mochi bubble scaling and game-over reactions](https://github.com/partha-0212/HomeHost/pull/14)  
**Merge commit:** [495efe6](https://github.com/partha-0212/HomeHost/commit/495efe60462a294e08d1bb706ea95b2537d57f57)

**Changes**
- Increased the phone-dock speech bubble from a three-line to a five-line maximum. This preserves the full authored sentence more reliably when the app's accessibility text scale is increased.
- Removed the extra game-over reaction from unsuccessful moves on an already-terminal board. The line is emitted when the board first transitions to game over (or when a terminal board is first opened), not on every later swipe.

**Verification**
- Final CI [50558448773 — success](https://github.com/partha-0212/HomeHost/actions/runs/50558448773): source validator, JVM unit tests, debug APK assembly and artifact upload passed.
- Final debug APK artifact SHA-256: `910337c998dbc7ed48b43f19debf02bec86a4b0724159e29ba9661d4a2280b4b`.
- Device review of bubble layout at increased text scales and the companion's cadence remains pending.

**Control**
- This remains part of the active Mochi companion refinement. No Goal 07 game implementation has started; Goal 07 still requires the owner's separate explicit **Go**.


---

## Premium arcade marks, swipe-first Number Garden and tactile motion refinement

**Status:** MERGED TO `main` — PR #15 and Android CI passed; owner device review pending  
**Date:** 2026-12-20  
**Branch:** `feature/premium-arcade-touch-ui`  
**Pull request:** [#15 — Polish game artwork, swipe-first Number Garden and touch motion](https://github.com/partha-0212/HomeHost/pull/15)  
**Merge commit:** [7d37924](https://github.com/partha-0212/HomeHost/commit/7d3792408aa0eb4b4110bcc7178365590f2f6854)

**Owner feedback**
- Existing six game logos felt like basic prototypes and needed more finished, high-end illustration work.
- Remove visible arrow-button gameplay; use the reclaimed space for a larger board.
- Touch, open and route transitions should feel more fluid and noticeable, with restrained iOS-like polish.
- Increase colour separation and foreground/background contrast slightly without flipping to an extreme palette.

**Implementation on branch**
- Replaced all six game VectorDrawables with a consistent layered illustration grammar: dimensional silhouettes, secondary facets, clean focal details and game-specific accents.
- Number Garden no longer displays a directional pad or keyboard/WASD hints. The 4096 board is capped at 520dp where the screen width allows, and Mochi is docked below it instead of sharing the board's width in a side rail.
- Added a short board-contact response, subtle tile arrival stagger, and shared press-in/glide-out feedback for arcade tiles, icon actions and game buttons.
- Route changes now use a restrained layered exit/enter transition with cubic easing, while preserving the Reduced Motion/system animator-scale path.
- Retained TalkBack directional custom actions on the board, without visible arrow controls.
- Nudged the semantic palette one step deeper: slightly darker muted ink and outlines, more distinct tinted card fills, and a slightly warmer canvas. The foreground/background pairs remain above 4.5:1 text contrast by WCAG relative luminance.

**Scope**
- No game rules, score model, save schema, companion event logic or other device-control features were changed.
- No new gameplay screen was created. The five unbuilt games remain queued.
- Real-device touch feel, frame pacing and rendered art balance remain part of owner device acceptance.


**Verification**
- Android CI [50560708821 — success](https://github.com/partha-0212/HomeHost/actions/runs/50560708821) passed all **98/98** source checks, the JVM unit-test task, Android debug APK assembly and artifact upload on PR head `f4caeb8285ff59a91d89f78c2e67995fe14e14ce`.
- Debug APK artifact SHA-256: `480dd3a0ddfcb663de37628730ce7572e055bd3d3b7b13b458f02903fffa3c25`.
- Physical phone/tablet visual review remains necessary for icon balance, board scale, touch feel, route cadence and reduced-motion presentation.


---

## Staged full-project SFX library

**Status:** STAGED ON FEATURE BRANCH — source validation pending; no playback integration  
**Date:** 2026-12-20  
**Branch:** `feature/audio-asset-library`

**Owner request**
- Gather a comprehensive sound-effects library for startup, Arcade, six games, Cute Mode, J.A.R.V.I.S., notifications and Nerds Only functionality.
- Keep the library available in the repository for one later coordinated integration pass; do not enable playback now.
- Include playful, funny/comedic effects alongside functional UI and system cues.

**What was added**
- Original procedural CC0 WAV library: 70 finite sound effects, grouped under Soft Arcade, Cute Mode, J.A.R.V.I.S., Loading, six game-specific folders and Nerds Only functionality.
- 24 kHz, mono, 16-bit PCM WAV masters, with a machine-readable manifest and one ZIP for convenient acquisition.
- CC0 notice, external-source index, exact source/licence links and the downstream audition checklist.
- External CC0 packs were researched and recorded as optional expansions. Their third-party raw archives are not represented as bundled. Paid Lowbit Lab / Eight Lanes / Quiet Hours packs remain external and are not copied into public Git.

**Boundaries**
- No Java/Kotlin/website playback code, SoundPool, audio focus, volume settings, notification-channel routing or music player changes.
- No BGM tracks are contained in this SFX bundle. The existing six-source music map remains documented separately.
- The procedural sounds are first-pass candidates and are not marked device-auditioned or final-selected.


---

## Cross-game resource staging — 2026-12-20

**Status:** Prepared on `chore/stage-remaining-game-resources`; implementation untouched.

- Reused the five existing vector icons for Maze, Tetris, Snake, Sudoku and Minesweeper.
- Extracted 15 existing original Mochi Hub CC0 game-effect WAVs from the 70-effect master archive into per-game folders: Maze (2), Tetris (3), Snake (3), Sudoku (3), Minesweeper (4).
- Staged four individually selected CC0 background-music files: Maze / *Moonwell Glade* (OGG), Tetris / *Peak Performance* (96 kbps MP3), Snake / *Harmony in the Mists* (96 kbps MP3), Minesweeper / *Dark Woods Loop* (OGG). The original source archives and unrelated tracks were not committed.
- Sudoku's approved source is the paid *Quiet Hours* pack. No purchase was made and no preview was bundled; its Reading-family track/stem remains the only music acquisition gap.
- Exact byte sizes, sources/licences and SHA-256 hashes are recorded in the audio and game resource manifests.

**Boundary:** No game source, rules, screens, runtime audio code, dependencies, Gradle files or roadmap status changed. The five game goals remain queued; Goal 07 Maze has not started. The staged tracks have not been device-auditioned or wired into playback.

See [Queued-game resource handoff](architecture/GAME-RESOURCE-HANDOFF.md).

---

## Goal 07 — Amaze GO-style arrow-clearance Maze

**Status:** MERGED TO `main` — [PR #19](https://github.com/partha-0212/HomeHost/pull/19); Android CI passed; owner physical-device review pending  
**Date:** 2026-12-20  
**Merge commit:** [`bd6214c`](https://github.com/partha-0212/HomeHost/commit/bd6214cbbe2186f7896026cd792fb26bd2c1ac69)

### Scope and implementation

- Built the intended arrow-clearance puzzle, not a corridor-navigation maze. An arrow can leave only when all cells between it and the board edge are empty. A blocked tap consumes no move and identifies the first blocking arrow.
- Added the pure-Java `MazeEngine` with deterministic seeded generation, a solver verification pass, Calm (5×5), Standard (6×6) and Tricky (7×7) starts, level-based growth every four levels and a 9×9 maximum.
- Added the native Canvas board and touch-first input. Legal arrows animate out; no visible directional pad is added. TalkBack exposes an accessible custom action for each currently legal arrow.
- Added `MazeStore`, a dedicated `mochi_maze_game` preference file, versioned `MAZE1` save data, strict restore validation, autosave preference handling and local best-move records per difficulty.
- Connected the existing Maze arcade route, Activity recreation state, difficulty/animation settings and shared Mochi companion. Added Maze-specific start, blocked-arrow, arrow-cleared, board-opening and completion reactions.
- Added six Maze-specific source validation assertions and JVM tests for generated-level solvability, blockers, clear rules, one-time removal, save/restore, malformed states, restart, progression and deterministic seeds.

### Open-source and licence decision

Reviewed current Arrow Escape (GPL-3.0) as a gameplay reference, plus MIT and Apache-2.0 Android maze candidates. The GPL implementation was not copied; the MIT and Apache candidates did not match the required arrow-clearance mechanic or carried obsolete dependencies. The delivered engine is independently authored Java and adds no game engine or Gradle dependency. No third-party gameplay code or assets were imported.

### Audio and device boundary

The Maze CC0 SFX and *Moonwell Glade* CC0 music are still staged only. No SoundPool, music player, audio-focus routing or autoplay was added. The tracks have not yet been auditioned on the Redmi Pad, Samsung Galaxy M06 5G or headphones. Physical touch, text scaling, TalkBack and Reduced Motion checks remain pending owner installation.

### Verification

- [Android CI run 50569211744 — success](https://github.com/partha-0212/HomeHost/actions/runs/50569211744).
- Source validation and staged-resource validation passed.
- `testDebugUnitTest`, Java compilation and `assembleDebug` passed.
- Debug APK artifact: [HomeHost-debug-APK](https://github.com/partha-0212/HomeHost/actions/runs/50569211744/artifacts/17341873662).
- Uploaded artifact ZIP SHA-256: `d5c3c4989a45aef5c164b3b3fd3730ce764c52a59d24e46de7812854f5de6e7d`. This is the uploaded ZIP digest, not a raw APK digest.

### Problems encountered and resolutions

1. The initial source scan included conventional maze projects. The required Amaze GO mechanic was confirmed as arrow extraction, so the implementation scope was corrected before gameplay code was written.
2. The first generator draft over-restricted arrow placement and produced overly open boards. The insertion rule was revised so earlier-to-clear arrows may temporarily block later arrows; the reverse insertion order supplies a guaranteed clear sequence, which is independently verified before a level is accepted.
3. GPL-3.0 source code was deliberately not imported. The game stays native, lightweight and dependency-free rather than silently changing repository licence obligations.

**Next queued roadmap goal:** 08 — Tetris. It remains queued until the owner installs and reviews the Goal 07 build and gives explicit **Go**.



---

## Goals 06–07 — Runtime audio integration pass

**Status:** Implemented on the owner-review branch; CI verification and owner device audition pending  
**Date:** 2026-12-20  
**Scope:** Wire runtime audio for the two implemented games and shared public UI through Goal 07. Goal 08 Tetris remains queued and untouched.

### Delivered

- Added `MochiAudioController`: separate four-stream SoundPools for UI/game effects, asynchronous MediaPlayer preparation, looping, 700ms fade-in, exit/background fades, audio-focus pause/duck/resume and release on Activity destruction.
- Connected Soft Arcade cues to control taps, Settings selections and switches, dialog confirm/cancel, navigation transitions, 4096 swipe feedback, the Mochi greeting and startup wink.
- Connected six 4096 effects: slide, small/large merge, undo, first 4096 victory and terminal no-moves. Board gestures use haptic-only feedback so a generic UI click does not stack over dedicated gameplay audio.
- Connected Maze blocked-arrow feedback, successful arrow-step audio and puzzle-completed audio.
- Acquired only the approved *Quiet Gears* OGG member for 4096 from the creator's CC0 pack; no full source archive or unrelated music tracks were added. Maze's approved *Moonwell Glade* OGG and two original Maze effects are copied into Android raw resources.
- Updated Sound settings so global mute, Interface sounds, Game music, Game effects and each implemented game's individual music/effects level apply immediately. Music never autoplays on the arcade home screen.
- Added a runtime audio manifest and validator checks for all 23 Android raw audio resources, file signatures, event routing, volume settings, player lifecycle/focus policy and JVM volume-composition tests.

### Deliberate exclusions

- Tetris, Snake, Sudoku and Minesweeper remain unbuilt; their sounds/tracks remain staged.
- The paid Sudoku *Quiet Hours* pack was not purchased.
- J.A.R.V.I.S. and Cute Mode theme/loading sound families remain outside the public arcade audio pass.
- Android OS notification-channel audio remains separate; the in-app bell sample is loaded for a future app-owned status cue but is not used for OS notifications.
- No audible test on the Redmi Pad, Samsung Galaxy M06 5G or headphones has been claimed. Owner testing must confirm levels, loop seams, focus interruption/resume and sound fit.

### Acceptance and next step

- [ ] Source validator, JVM tests, Java compilation and debug APK build pass in CI.
- [ ] Install the combined APK and test audio in 4096 and Maze.
- [ ] Check global mute, UI/game/music volumes and per-game volume overrides.
- [ ] Check no music on home, music fade on exit/background, focus interruption/resume and both loop boundaries.
- [ ] Check sound balance on tablet speakers, Galaxy M06 5G speakers and headphones.
- [ ] Owner gives a separate explicit **Go** before Goal 08 — Tetris begins.


---

## Audio follow-up — value-aware 4096 merge voice and six-game audio preparation

**Date:** 2026-12-20  
**Status:** Merged into `main` via [PR #21](https://github.com/partha-0212/HomeHost/pull/21); merge commit `7903f34`. **PR CI:** [run 50577985778 — success](https://github.com/partha-0212/HomeHost/actions/runs/50577985778). **Debug APK artifact:** [HomeHost-debug-APK](https://github.com/partha-0212/HomeHost/actions/runs/50577985778), artifact ID `17346178527`.

**Scope:** Correct the remaining audio implementation gap and align current-facing documentation. Do not begin Tetris gameplay or any Nerds Only/device-control milestone.

### Changes

- Replaced the two coarse 4096 merge calls with MergeAudioProfile, using the greatest tile created during the move. Every power-of-two result from 4 through 4096 receives its own monotonically increasing playback rate and intensity multiplier. The 256 boundary changes the source sample from the light merge to the heavier merge. Rate and gain are clamped to safe SoundPool bounds.
- The audio controller now provides one per-game event API for 4096, Maze, Tetris, Snake, Sudoku and Minesweeper. Every game effect uses the shared game-effects bus and its own per-game volume preference.
- Routed Maze's blocked-arrow cue through the game-effects bus instead of the unrelated Interface sounds volume.
- Preloaded the previously staged Tetris, Snake, Sudoku and Minesweeper effects into Android resources and registered their event methods for their later game modules. No fake gameplay events are fired.
- Added the selected Tetris, Snake and Minesweeper soundtrack masters to Android raw resources and the shared music lookup. Playback remains disabled on current handoff placeholders; each track starts only when its actual game screen is implemented. Sudoku remains silent until the paid Quiet Hours source is acquired or a replacement is explicitly approved.
- Extended validation for included WAV/OGG/MP3 signatures, all six game event APIs, music-resource lookup and merge-profile behaviour. Added JVM tests for the full doubling ladder, saturation and invalid values.
- Corrected README current-status and baseline language. Updated the top-level progress control and asset manifests; earlier entries remain historical and are superseded by this follow-up.

### Verification

- [x] Source validator: 124/124 checks passed.
- [x] Game-resource validator: 15 queued-game SFX WAVs and five runtime-ready music masters passed source-copy, SHA-256 and media-signature checks; Sudoku paid BGM remains pending.
- [x] `testDebugUnitTest` passed.
- [x] `assembleDebug` passed and the `HomeHost-debug-APK` artifact was uploaded.
- [ ] Owner device audition of the active 4096/Maze sound system remains pending.

### Remaining acceptance limits

- Tetris, Snake, Sudoku and Minesweeper gameplay modules are still queued. Their audio files and event APIs are ready, but no game events can play until their screens exist.
- Sudoku soundtrack acquisition remains an external dependency; no purchase was made and no licence was bypassed.
- J.A.R.V.I.S. and Cute Mode sound packs still belong to their separate future theme goals.
- CI can verify assets and routing, but cannot judge sound quality. Owner must still test 4096/Maze audio on the Redmi Pad, Galaxy M06 5G and headphones, particularly the 4-to-8-to-16-through-4096 progression and loop seams.

**Next roadmap goal:** 08 — Tetris, still queued. Do not start it until the owner accepts this audio build and gives explicit **Go**.


---

## Goal 08 — Tetris: Mochi Block Party

**Date:** 2026-12-20  
**Branch:** `feature/goal-08-tetris`  
**Status:** Native implementation and automated acceptance checks passed; owner device review pending.

### Delivered in this goal

- Added a pure-Java Tetris rules engine with a 10×20 well, seven-bag randomizer, all seven tetrominoes, collision-aware rotation and wall kicks, horizontal movement, soft/hard drop, one-piece hold, ghost landing, line clearing, score progression and level-based gravity.
- Added device-local high scores per existing Chill / Standard / Fast difficulty and an opt-in-by-setting active-board save that follows the shared Automatic saves preference. The versioned save preserves the board, falling piece, hold, queue and deterministic randomizer state.
- Added a native Canvas play surface with a colour-coded board, ghost piece, hold/next previews, score/lines/level, pause/restart, touch/swipe controls and TalkBack custom actions. The game respects Reduced Motion and its per-game animation setting.
- Connected the existing Tetris Mochi companion copy bank and real event-specific sounds for piece lock, line clear and level-up. The selected *Peak Performance* CC0 soundtrack is now routed only while Tetris is active; global mute, music/effects levels, audio focus and Activity lifecycle remain controlled by the shared audio controller.
- Added Goal 08 JVM tests, a game architecture specification and source-validator coverage. Updated the asset validators so the integrated Tetris MP3 is checked by file signature, exact hash and source/runtime byte equality.

### Decisions and corrections

1. Used the existing native Android/Java architecture rather than adding a game engine or dependency.
2. Kept the original Tetris difficulty values and game Settings route; Tetris settings now accurately describe its local high scores and autosave.
3. A game leaving the foreground pauses the exact falling-piece state and gravity loop. Re-entry requires the player to press Resume, preventing a backgrounded round from advancing unseen.
4. When a line-clear lock occurs, both the piece-land and line-clear cues play; level-up has its own event cue. No generic UI click is layered on top of gameplay actions.

### Acceptance still pending

- [x] Goal 08 source validator: 135/135 checks passed; game-resource validator verified 15 SFX WAVs, three integrated music tracks and two runtime-ready future-game music masters; JVM tests, Java compilation and debug APK assembly passed in CI.
- [ ] Install and play Tetris on the Redmi Pad and Samsung Galaxy M06 5G; confirm board dimensions, preview visibility, touch thresholds and 48dp controls.
- [ ] Verify seven-bag sequence, wall-kick rotation, hold, 1–4 line scoring, level speed-up and game-over handling through real gameplay.
- [ ] Verify pause/resume, leaving/re-entering the route, app background/foreground, Activity recreation and autosave on/off.
- [ ] Check *Peak Performance* loop, landing/line/level sound timing, global mute and per-game music/effects volumes.
- [ ] Owner accepts Goal 08 and gives a separate explicit **Go** before Goal 09 — Snake begins.

**Unchanged scope:** Snake, Sudoku, Minesweeper, Nerds Only, device pairing, communications, monitoring and the browser portal have not been started by this goal. Sudoku's paid music acquisition remains pending.


---

## Goal 09 — Snake Garden

**Date:** 2026-12-20  
**Branch:** `feature/goal-09-snake`  
**Status:** Native implementation and automated acceptance coverage added; CI passed in [run 50583473350](https://github.com/partha-0212/HomeHost/actions/runs/50583473350). Owner device review pending.

### Delivered in this goal

- Added a deterministic, UI-independent 20×22 Snake engine with bounded unbiased food placement, four-segment start, one-turn input queue, reverse-turn protection, +10 food scoring, growth and level progression every five apples, difficulty-based speed curves, wall/self collision, legal tail-vacating movement and a full-board win condition.
- Added a validated versioned save format that preserves ordered body cells, direction and pending direction, food, score, progression, pause/game-over state and PRNG continuation. Invalid, overlapping, disconnected or inconsistent saves are rejected.
- Added a native Canvas garden with a segmented character snake, directional eyes and an apple/leaf drawing; swipe and D-pad steering; keyboard arrows/WASD; TalkBack directional actions; visible score/best/length/level; pause/resume and confirmed new-run controls.
- Added device-local best score and longest length records per Slow / Standard / Fast difficulty. The active run follows the global Automatic saves setting; Activity recreation still preserves the run through saved-instance state.
- Connected Mochi's existing Snake phrase bank to actual food, length milestone, speed-up, near-wall, win and loss events. Mochi stays in its reserved dock below the board.
- Integrated the three prepared Snake CC0 effects into actual events: food pickup, growth milestone and wall collision. Activated the separate *Harmony in the Mists* CC0 soundtrack only while Snake gameplay is active. Shared global mute, category volume, per-game volume, audio focus and lifecycle handling remain in the common controller.
- Updated the game, audio and runtime-resource manifests; source and asset validators; the game Settings record description; the resource handoff; the audio asset register; the companion specification; the architecture index; and this roadmap.

### Decisions and boundaries

1. Kept the existing native Android / Java architecture; no external game engine, third-party code, level pack or unlicensed asset was added.
2. Kept the game focused on classic survival rather than introducing unimplemented modes, boosts or online mechanics.
3. One queued turn is accepted per grid step. Immediate reversal and rapid second queued turns are rejected, preventing double input from reversing the snake before it has moved.
4. Entering the current tail cell is legal only on a non-eating step, because that tail segment vacates the cell in the same tick. A food-eating move cannot use that exception.
5. Sound effects are event-driven: the wall-bump sample is not played for self-collision, and the growth cue is reserved for level/length milestones rather than every generic input.
6. Minesweeper remains runtime-ready but unimplemented. Sudoku remains pending acquisition of the owner-approved paid music source; no purchase or substitute track was made.

### Verification

- [x] [PR #23 CI run 50583473350](https://github.com/partha-0212/HomeHost/actions/runs/50583473350): 137/137 source checks passed; game-asset validation confirmed 15 game SFX WAVs, four integrated music tracks and one future-game runtime-ready master with exact source/archive hashes and format signatures; JVM unit tests, Java compilation, debug APK assembly and artifact upload passed. [Debug APK artifact](https://github.com/partha-0212/HomeHost/actions/runs/50583473350/artifacts/17348995047).
- [ ] Confirm actual touch feel and edge-turn fairness on the Redmi Pad and Samsung Galaxy M06 5G.
- [ ] Check difficulty pacing, growth milestones, wall/self collision, full-board win and keyboard/TalkBack steering.
- [ ] Check save/resume with Automatic saves both on and off, route exit/re-entry, Activity recreation and app background/foreground.
- [ ] Audition the *Harmony in the Mists* loop and all three event effects, including global mute and per-game levels, on both devices and headphones.

**Unchanged scope:** Sudoku, Minesweeper, Nerds Only themes, device pairing, messaging/calls, home monitoring and the third-phone browser portal remain future goals. No physical-device or audible acceptance is claimed by CI.


---

## Goals 10–11 — Sudoku and Minesweeper completed; six-game arcade consolidation

**Date:** 2026-12-20  
**Branch:** `feature/complete-arcade-layer-current-main`  
**Status:** Native game modules, route integration, local records, Mochi event reactions, six-game audio routing and game-icon polish are committed to `main`. Automated source, resource and JVM validation passed; physical-device acceptance remains separate.

### Delivered

- Carried the Sudoku and Minesweeper source drafts forward onto the newer `main` so the already merged Snake goal was preserved.
- Integrated both screens into `ArcadeActivity` and the existing `ArcadeNavigator`: saved-instance board state, route-exit pause/save/shutdown, app lifecycle handling and game-specific soundtrack routing.
- Sudoku includes four unique-solution presets, notes, fixed clues, duplicate prevention, non-conflicting mistake feedback, hints, checks, erase, local elapsed time and best solve-time records.
- Minesweeper includes Beginner 9×9/10, Intermediate 16×16/40 and Expert 16×30/99 boards, a guaranteed safe 3×3 first opening, flood fill, flags, chording, loss/win, local elapsed time, win totals and best clear times.
- Added Mochi companion responses to real Sudoku and Minesweeper gameplay events. Both screens respect global Reduced Motion and their own game-animation preferences.
- Completed the six-game background-music map using six different CC0 sources. Sudoku uses *Slow Stride* by isaiah658 (OpenGameArt, CC0 1.0) rather than the previously considered paid *Quiet Hours* pack. The OGG is 1,980,087 bytes; source and Android runtime copies are byte-identical. SHA-256: `0f2a2217a950f79eb8f41322ecc78e0cf339004968d9f8ebd308a666dc8ca946`.
- Connected the already staged original CC0 Sudoku and Minesweeper event effects and their existing sound APIs. The shared player continues to respect global mute, separate music/effect levels, per-game volume, audio focus and lifecycle fades.
- Redrew all six game tile marks as minimal geometric vectors, with fewer paths, no text glyphs and clearer negative space at small sizes.
- Updated music/effects/resource manifests, CC0 provenance, the sound register, README, architecture notes, JVM tests and source/resource validators.

### Licence and resource decisions

- Included only selected CC0 runtime tracks and original Mochi Hub CC0 procedural effects. The full Sonniss and Kenney libraries were not copied or redistributed; the project uses only assets for which redistribution in the application was verified.
- The Sudoku paid-pack dependency was removed; the free CC0 *Slow Stride* loop is now the chosen soundtrack.
- No external game engine, GPL gameplay code or paid music archive was added.

### Verification boundary

- [x] Route, Activity saved-state and lifecycle integration added for both puzzle games.
- [x] Per-game settings and local-store implementations added.
- [x] Six music tracks and all game-specific event effects mapped in the shared runtime audio layer.
- [x] Six vector marks redrawn.
- [x] Additional Sudoku/Minesweeper JVM test cases and six-game navigation/settings regression tests added.
- [x] `scripts/validate-source.py`: 149/149 checks passed.
- [x] `scripts/validate-game-assets.py`: passed all source/archive/runtime hash and media-signature checks.
- [x] `gradle -p android --no-daemon testDebugUnitTest`: `BUILD SUCCESSFUL`; no APK assembly was run. [Test-only CI run 50586705967](https://github.com/partha-0212/HomeHost/actions/runs/50586705967).
- [ ] Install and play all six games on the Redmi Pad and Samsung Galaxy M06 5G; verify touch, large text, TalkBack, lifecycle, Auto Save and reduced motion.
- [ ] Audition six music loops and all six event-effect families on both device speakers and headphones; verify focus interruption/resume and per-game volume levels.

**Scope boundary:** This goal completes the public game/arcade layer only. The protected Nerds Only device systems, J.A.R.V.I.S./Cute Mode full themes and third-phone portal are separate roadmap work and are not represented as completed here.


---

## Minesweeper board rendering follow-up

**Date:** 2026-12-20  
**Branch:** `main`  
**Status:** Rendering fix committed and CI-verified. Owner recheck on the physical Redmi Pad remains pending.

### Report and fix

- The owner reported that the Minesweeper screen controls and footer rendered, but the entire playfield appeared as a blank gap on the Redmi Pad.
- Hardened `MineBoardView`: its measured dimensions now explicitly follow the selected grid size, drawing is explicitly enabled, and the closed-cell tone is the view background so the playfield has a visible base.
- Isolated a software-rendering compatibility fallback to the Minesweeper board view only. The other five game screens retain the hardware-accelerated Canvas path. Game rules, board data, hit testing, difficulty, saves, controls, Mochi and audio were not changed.
- Updated source validation to enforce the scoped exception rather than incorrectly requiring software rendering to be absent from every screen.

### Verification

- [x] `scripts/validate-source.py`: **155/155 checks passed**.
- [x] CC0 source/runtime asset validation passed.
- [x] `gradle -p android --no-daemon testDebugUnitTest assembleDebug`: **BUILD SUCCESSFUL**.
- [x] Updated debug APK uploaded as [workflow artifact 17351206822](https://github.com/partha-0212/HomeHost/actions/runs/50590011672/artifacts/17351206822); CI run: [50590011672](https://github.com/partha-0212/HomeHost/actions/runs/50590011672).
- [x] Downloaded APK archive integrity checked locally. APK SHA-256: `afa9269742a700521772377d7ff5068e22a4160bb07d54ee5959e75b0e96e6e0`.
- [ ] Install the new APK and confirm the 16×16 Intermediate grid is visible and tappable on the physical Redmi Pad; also spot-check Beginner and Expert and the Samsung Galaxy M06 5G.

**Acceptance boundary:** The code and APK build are verified, but I cannot confirm the visual fix on the physical tablet from CI alone.

---

## Requirements update — unified notes access across both phones

**Date:** 2026-12-20  
**Status:** Requirements recorded; implementation remains queued under Goal 16.

### Added to the product requirements

- One unified notes area must surface text-based notes from either paired phone, including built-in and installed third-party notes apps where a legitimate supported interface exposes the content.
- Add source adapters for documented app APIs/providers, user-selected SAF documents/folders, and explicit share/export/import flows. Preserve source device/app, note metadata and sync freshness.
- Make remote note access read-only by default, with explicit local consent per source and secure, durable synchronisation through the existing device architecture.
- Record the Android platform boundary: another app's sandboxed or encrypted private note database is not generally readable by a normal app. Such sources must be reported as unsupported/export-required, not accessed through root, UI scraping, private APIs or encryption bypasses.
- Expand README Goal 16 so implementation and acceptance tests explicitly include cross-app notes ingestion and reconnect synchronisation.

### Scope and verification boundary

This is a requirements/documentation update only. No app code, permission flow, note adapter, APK or live notes access has been implemented or tested. Goal 16 remains queued and must follow the project's one-goal-at-a-time process.



## Runtime SFX implementation update — 2026-12-20

- Replaced the first-pass Android runtime WAV effects with 33 individually selected PlinkFX OGG files under the same existing `R.raw` resource IDs. The existing `MochiAudioController` event APIs, 4-stream UI/game SoundPools, value-aware 4096 merge progression, global/per-game volume routing and mute behaviour are unchanged.
- Coverage is recorded as 12 shared UI cues; six 4096 events; two Maze events; three each for Tetris, Snake and Sudoku; and four Minesweeper events.
- Source/licence: PlinkFX by Maximilian Feix, CC0-1.0. The selected files are copied individually from the curated Free SFX Library mirror; the full 2,192-file source pack is not bundled. The exact CC0 sound licence is copied into `assets/audio/licenses/plinkfx/LICENSE-SOUNDS.txt`.
- `assets/audio/runtime-sfx/manifest.json` records source paths, SHA-256, Git blob identities, byte lengths, durations and audio format. `scripts/validate-game-assets.py` now verifies all 33 runtime files, source identities, mono 48 kHz OGG format and expected per-game coverage.
- Repository-level cross-check: all 33 destination blobs match their upstream source blobs and catalogue SHA-256 values; the Mochi startup puff and six existing game tracks remain in the tree.
- CI caveat: the push did not produce an Actions run for commit `d319fe825d7a39c3edddfa4b6b0bf2f15b27b3e0`. The Actions web page requires sign-in for manual dispatch; no new APK build is claimed. The most recent attached APK predates this SFX payload refresh.
- Physical audition, relative loudness, loop seam, speaker/headphone balance and Galaxy M06 5G / original Redmi Pad testing remain pending.


---

## Step 1 close-out — arcade runtime audio validation and documentation polish

**Date:** 2026-12-20  
**Pull request:** [#31 — Complete Step 1: fix arcade audio validation and polish runtime contract](https://github.com/partha-0212/HomeHost/pull/31)  
**Status:** Automated acceptance passed; physical-device acceptance remains owner-pending.

### What was completed

- Repaired the source validator after the runtime SFX refresh changed the 33 shared/game effects from WAV payloads to OGG payloads under the same Android resource identifiers. The validator now derives runtime effect expectations from the runtime SFX manifest rather than requiring obsolete `.wav` filenames.
- Validated exactly 33 unique PlinkFX CC0 OGG assets and their mapping to the shared UI and six game event routes. A short invalid-action cue is intentionally reused for blocked Maze movement, so validation compares the unique resource set rather than treating that second route reference as a 34th asset.
- Reconciled `assets/audio/runtime-manifest.json` with the actual OGG filenames, paths, source, creator and licence metadata while preserving the original Mochi startup puff and all six soundtrack routes.
- Added source checks that Sudoku and Minesweeper emit their effects from actual gameplay events, not merely from registered controller methods.
- Rewrote `assets/audio/README.md` and `docs/audio/RUNTIME-AUDIO-CONTRACT.md` to distinguish runtime assets from preserved reference/staging files and to document the real six-game audio routing, 4096 value-aware merge progression, shared volume/mute rules and lifecycle behaviour.
- No game rules, visual layout, remote-access, Firebase, WebRTC or Nerds Only code was changed.

### Verification

- [x] `scripts/validate-source.py`: **158/158 checks passed**.
- [x] `scripts/validate-game-assets.py`: passed all six-game resource, licence/provenance, source/runtime hash and media-signature checks.
- [x] `gradle -p android --no-daemon testDebugUnitTest assembleDebug`: **BUILD SUCCESSFUL**.
- [x] Fresh debug APK uploaded as [HomeHost-debug-APK #17357134324](https://github.com/partha-0212/HomeHost/actions/runs/50606080608/artifacts/17357134324); CI run [#237](https://github.com/partha-0212/HomeHost/actions/runs/50606080608).
- [ ] Install and play all six games on the physical Galaxy M06 5G and original Redmi Pad.
- [ ] Audition each soundtrack and event family on both speakers and headphones; verify the 4096 merge ladder, perceived loudness, loop seams, global mute, per-game volumes and audio-focus interruption/resume.
- [ ] Check touch/layout, TalkBack/focus, reduced motion, autosave/process recreation and battery/thermal behaviour on both devices.

**Acceptance boundary:** The source, asset, JVM and APK build gates are green. The arcade is not marked physically accepted until the owner completes the device checks above. CI cannot substitute for those observations.


---

## Goals 12–14 — Nerds Only gate and both internal themes

**Date:** 2026-12-20  
**Status:** Merged to `main`; post-merge Android and Nerds Only module CI passed on 2026-12-20. Physical-device and theme-audio acceptance remain pending.

### Goal 12 — protected entry and navigation

- Wired the final Nerds Only row in the real `SettingsActivity` to the six-digit local gate.
- Connected the gate library, J.A.R.V.I.S. library, Mochi library and shared device-status module to the production `android/app` Gradle project.
- Successful passcode verification opens the theme chooser; the selected theme then runs its own entry animation.
- Theme selection is stored in app-private preferences and launches the selected non-exported Activity.
- The PBKDF2-HMAC-SHA256 verifier uses a per-install random salt; five failed unlock attempts trigger a 30-second local cooldown. This is a local convenience gate, not strong authentication.
- The preview app remains separate and is not packaged into production.

### Goal 13 — J.A.R.V.I.S. internal theme

- Preserved the midnight-blue/cyan/ice/amber HUD, Orbitron typography, animated core, segmented meters, node map and fine reticle panels.
- Connected Core, Nodes, Data, Notes, Comms and Systems.
- Only a current report is displayed as live; stale and unavailable feeds use warning states.
- Notes metadata comes from the shared SAF source and note bodies open on demand, read-only.
- The power-core entry animation follows theme selection and respects reduced motion.

### Goal 14 — Mochi Mode internal theme

- Expanded the theme to the same six workspaces and route order as J.A.R.V.I.S.
- Added owner-selected, read-only Notes folder selection, metadata list, selectable on-demand reader and honest empty/stale states.
- Added a Systems diagnostics/capability matrix that labels full messaging, screen sharing and remote input as not implemented.
- Added clickable Core workspace cards, six-item navigation and a status header that distinguishes current from stale/unavailable reports.
- Added a separate, reduced-motion-aware warm sparkle entry instead of reusing the J.A.R.V.I.S. warp sequence.
- Device cards show reported manufacturer/model and Android/app version where available.

### Shared source and acceptance boundary

- Both skins use the same immutable device-status snapshot and process-scoped Notes registry; neither maintains a separate Firebase source.
- Notes use only owner-selected Storage Access Framework folder grants. App-private/encrypted Notes databases and protected Android/data or Android/obb paths are not bypassed.
- Full messaging, screen sharing, remote input and later pairing/monitoring services remain outside Goals 12–14.
- The selected theme sound packs are paid sources and have not been purchased or bundled. The visual entry transitions are implemented; theme-specific sound playback remains pending.
- Physical UI review on Samsung Galaxy M06 5G and Redmi Pad has not been performed. CI/build success is not device visual acceptance.


---

## Nerds Only theme UI audio — 2026-12-21

**Status:** Implemented and packaged in source for both protected themes. The earlier paid Lowbit Lab / Eight Lanes packs remain unpurchased; the runtime uses six individually selected CC0 files instead.

### Delivered

- **J.A.R.V.I.S.:** a short Jummit sci-fi click, a Kenney Digital Audio two-tone navigation response, and Pizzaiolo's 4.02-second boot phrase.
- **Cute Mode:** benzix2's 0.12-second rounded pop, followed by Qvantor's music-box Item Get welcome and Sparkle Burst finish.
- The boot/welcome cues start from the actual Warp Drive / Mochi entry transition. Dashboard redraws and feed refreshes remain silent.
- Both dashboards emit feedback only from actual touch listeners. Each theme owns a separate SoundPool; the entry transition cues are held in the feature module to span the Activity hand-off.
- Both themes obey global mute and the existing Nerds Only feedback slider (default 40%). Public arcade/game music and effects remain isolated.
- Only six selected OGG/MP3 files are bundled, not any full third-party pack. The manifest records each source page, licence, byte count, path, upstream mirror and Git blob SHA-1. Courtesy credits and the boot sound's underlying CC-BY attribution are retained in the notices.

### Verification boundary

CI source/resource checks and the production APK build are required for this pass. Build success proves packaging and code integration, not subjective audio quality. Physical listening for default/low volume, boot timing, global mute, background interruption and headphone/speaker balance on Samsung Galaxy M06 5G and Redmi Pad remains the device acceptance check.


### Theme audio no-output correction — 2026-12-21

- Investigated the report of inaudible theme sounds after the first PR build.
- Root cause in the source: the three theme SoundPools used `USAGE_ASSISTANCE_SONIFICATION`, which Android routes to the system-sound volume context. This can be silent when the user's system volume is muted/low even if media volume is up.
- Changed all theme sound pools to `USAGE_GAME` + sonification content type; set the Activity volume-control stream to `STREAM_MUSIC` during Nerds Only entry and both theme dashboards.
- Raised the relative clip gains so the 40% Nerds Only slider default does not produce the excessively quiet initial mix.
- Added validator checks to prevent a future regression to the separate system-sound stream.
- Rebuild and re-test all entry/touch cues on physical devices before closing acceptance. The previous APK is superseded; use the latest PR build after this correction.


---

## Mochi virtual companion expansion — requirements and architecture recorded

**Date:** 2026-12-21  
**Status:** Owner-approved experience and model direction recorded; documentation only. No app code, model download, native bridge, UI, animations or APK changes were made.

### Decisions recorded

- Expand the existing Mochi mascot into a consistent plush, expressive virtual pet while preserving its established brand cues and native lightweight rendering approach.
- Remove the old “little play break” card. Keep the six-game launcher as the focus; add only a compact tappable Mochi/comment area and one-use invitation bell.
- Define Mochi's Little World interactions (pet/rub, feed, tickle, boop, toys/play, cuddle/rest), gentle need/mood state, and non-punitive behaviour.
- Define invited/uninvited game-session rules: invited Mochi enters when the game opens; uninvited Mochi waits for the first accepted move, then arrives with a mock-offended animation/line. The invitation resets after one game.
- Create 18 reusable entrance variations, approximately 40–60 home comments and 100 tagged gameplay comments, with mood-aware win/loss dialogue and repetition control.
- Choose SmolLM2-360M-Instruct GGUF Q4_K_M for short local character replies, Kitten TTS Mini 0.8 **Kiki** for spoken output, and Whisper.cpp Tiny English Q5_1 as the fully local fallback when Android on-device STT is unavailable.
- Use Android's explicitly on-device SpeechRecognizer on API 31+ only when available; never silently use a recogniser path that may stream audio remotely. The project minSdk is 26, so the bundled local fallback remains necessary.
- Keep the Java 17/native Android architecture. Evaluate the Rust kittentts C-FFI port for native Kiki integration; audit and device-test it before adopting. Do not migrate the application to React Native/Flutter for TTS.
- Estimate 386–392 MB for the selected models/audio, and budget approximately 400–450 MB including small runtime/phonemiser files and cache. Keep model downloads optional and outside the normal APK.

### Documentation and implementation sequence

- Added [Mochi — Virtual Companion and Talkback Expansion](architecture/MOCHI-VIRTUAL-COMPANION-EXPANSION.md) with the complete product contract, model sources/licensing, privacy/performance rules and acceptance gates.
- Updated the README expansion section and queued Goals 23–31 in implementation order.
- Added a supersession note to the Goal 03 mascot/home design so the old home-only composition is not mistaken for the new approved target.
- The first implementation task is Goal 23: a native model/runtime feasibility spike on Samsung Galaxy M06 5G and original Redmi Pad. It must not begin until the owner gives explicit **Go**.

### Verification boundary

- [x] README and architecture requirements updated on main.
- [x] Existing game-engine, six-game, save-format and board-placement invariants retained in the new specification.
- [ ] SmolLM2, Kitten Kiki and Whisper fallback not yet integrated or benchmarked.
- [ ] No physical-device acceptance, APK build or runtime test is claimed for this documentation-only update.


---

## Mochi implementation-boundary refinement — React Native Little World and mixed comment speech

**Date:** 2026-12-21  
**Status:** Requirements refinement recorded; documentation only. No React Native runtime, model, TTS assets, speech capture or app code has been added.

### Owner's clarified interaction boundary

- **Little World is a complete React Native feature**, mounted inside the existing native Java Android app using the brownfield/single-screen integration model. All Little World UI, character interactions, needs/moods, microphone capture, STT, response generation, running-joke memory, live Kiki TTS, settings and animations belong to that React Native feature.
- The arcade home, all six games, Settings and Nerds Only remain native Android. Do not convert the whole application to React Native.
- The user can speak to Mochi **only inside Little World**. No microphone, speech recognition, LLM or generated conversation runs on home/game screens.
- Home and game comments are all prewritten. Some appear as silent thought bubbles (“Mochi is thinking but not saying it”); some are spoken using a pre-generated Kiki voice clip. Kiki's live TTS model remains inside Little World only.
- Home/game voice clips are generated from the same selected Kitten TTS Mini 0.8 Kiki voice during content preparation, then compressed and shipped as a fixed audio bank. Native screens only choose and play the matching clip; they do not load Kitten TTS at runtime.
- Cadence target: approximately 35–40% spoken, 60–65% thought-only over eligible home/game comments; ordinarily no more than two thoughts in a row and never two ordinary spoken lines consecutively. Home is limited to at most one spoken comment per fresh visit; active gameplay has an initial 12–18-second ordinary speech gap. Important events may override when voice is enabled. These are tuning targets to validate by listening on both devices.
- The Little World TTS path now prefers the official Kitten React Native SDK (local ONNX, Android support, Kiki voice, developer-preview status) instead of requiring a Rust bridge as the first choice.

### Documentation updated

- Refined [Mochi virtual companion expansion](architecture/MOCHI-VIRTUAL-COMPANION-EXPANSION.md) with the React Native-only Little World boundary, home/game pre-generated voice bank, thought/spoken scheduling, model split and updated implementation gates.
- Updated the README so the feature split, voice cadence, model sizes and Goals 23–31 agree.
- Updated the Goal 03 mascot/home handoff to supersede its earlier “home never speaks” direction.
- Added official references for [React Native brownfield integration](https://reactnative.dev/docs/integration-with-existing-apps/) and the [Kitten React Native SDK](https://docs.kittenml.com/sdks/react-native).

### Verification boundary

- [x] Architecture and roadmap text updated on main.
- [x] Native/React Native responsibility boundaries recorded.
- [x] Existing six game engines and board-safe companion requirements remain unchanged.
- [ ] React Native host integration, Kiki SDK, model inference and STT are not implemented or benchmarked.
- [ ] Pre-generated Kiki line audio bank does not exist yet; size must be measured after asset generation.
- [ ] No APK build or physical-device acceptance is claimed.

### First-run device setup integration — Goal 15 foundation

**Date:** 2026-12-21  
**Status:** MERGED foundation; Goal 15 remains incomplete until mutual approval and revocation are implemented.  
**Pull request:** [#34](https://github.com/partha-0212/HomeHost/pull/34)  
**Merge commit:** [cf10c97](https://github.com/partha-0212/HomeHost/commit/cf10c97af9f436cf9ea0bf0a315398360a75d28d)

**Scope delivered**

- Added a themed **Set up this device** entry to the protected Systems page in J.A.R.V.I.S. and Cute Mode. It opens the existing Firebase account/device setup activity inside the app; the local Nerds Only gate remains in front of it.
- The setup screen now uses device-neutral language and displays the signed-in account state.
- After successful Firebase sign-in, HomeHost now starts the host automatically if shared-storage access is already granted. Otherwise it explains the Android permission, opens the system settings when the owner chooses Continue, and resumes host startup when the owner returns after granting access.
- Kept notification permission, notification history access, camera/microphone standby and Cloudflare TURN settings explicit. TURN remains optional; direct STUN/WebRTC is the default.
- Removed tablet-specific wording and the hard-coded Redmi Pad from the browser companion. The page now refers to the selected Android device.
- Added [docs/LAUNCH-SETUP.md](LAUNCH-SETUP.md), updated the root README and refreshed this progress-control summary.

**Verification**

- [Android CI #50700606175](https://github.com/partha-0212/HomeHost/actions/runs/50700606175): passed source validation, game asset validation, unit tests, Java compilation, debug APK assembly and artifact upload.
- [Nerds Only Module CI #50700606205](https://github.com/partha-0212/HomeHost/actions/runs/50700606205): passed module tests and preview APK packaging.
- [GitHub Pages deployment #50700606154](https://github.com/partha-0212/HomeHost/actions/runs/50700606154): passed dashboard/config verification and deployed the browser companion to https://partha-0212.github.io/HomeHost/.
- Fresh main-branch APK artifact: [HomeHost-debug-APK #17395644165](https://github.com/partha-0212/HomeHost/actions/runs/50700606175).

**Remaining product boundary**

This milestone connects the first-run flow to the existing backend. It does not complete bilateral device approval/revocation, durable chat, resumable transfers, home monitoring, screen sharing, remote input or the final J.A.R.V.I.S. browser redesign. Those remain queued/partial; do not mark them complete based on this setup work.

**Release signing finding**

The Actions workflow currently uses the runner's default debug signing key. The prior working APK artifact and this main-branch APK have different SHA-256 signing-certificate fingerprints, so Android will not accept the new APK as an in-place update. The current debug build is suitable for a fresh install, not a guaranteed update. A stable release keystore must be configured only through protected GitHub Actions secrets before upgradeable releases are distributed. Never commit private signing material. Do not uninstall an existing copy just to apply this APK unless local-only data loss is explicitly accepted.

**Owner acceptance still required**

Firebase Email/Password must be enabled and the RTDB rules from `database.rules.json` must be published in the correct Firebase project. The Android App ID must be entered for each installation. The owner must grant Android's shared-storage and notification permissions. Real two-device browser/file/call tests, process-restart and overnight reliability tests remain unverified by CI.


---

## Goal 24 — Mochi home presence foundation (in progress)

**Date:** 2026-12-21  
**Branch:** `feature/goal-24-mochi-home-presence`  
**Status:** Initial home UI slice implemented in branch; validation/build and owner device review pending. This goal is not complete.

### Implemented in this slice

- Replaced the promotional “A little play break?” home card with a compact Mochi companion panel showing a locally selected thought line, mascot art and a discreet bell.
- Added 50 distinct authored home comments and recent-line avoidance covering the previous three selections.
- Added a persistent one-game invitation toggle with active/inactive artwork, haptic feedback, focus treatment and accessibility descriptions.
- Added JVM tests for comment-bank size/uniqueness, no-repeat selection and fallback behaviour.
- Updated source validation to check the new home panel, comment bank and bell resources.

### Still required before Goal 24 can be accepted

- The stacked Goal 23 branch now adds the brownfield React Native host and connects the home Mochi mascot to its clearly labelled preview Activity. This is only the route/host scaffold; it is not the finished Little World pet room.
- Add the thought-versus-spoken scheduler and matching pre-generated Kiki line clips once the fixed home/game audio bank is built. At this stage the home comment panel is thought-only; no spoken Kiki behaviour is claimed.
- Connect the one-game invitation flag to the shared cross-game session controller in its own companion integration goal so the invitation is consumed exactly once at game launch.
- Run source validation, JVM tests, Android debug build and CI; then inspect on Samsung Galaxy M06 5G and original Redmi Pad.

### Verification boundary

- [x] 50-line no-repeat home comment selector and persistent invitation toggle added.
- [x] Promotional card replaced in the home Activity source.
- [x] New unit tests and static validator checks added.
- [x] Source validation, JVM tests, Android debug APK assembly and artifact upload passed in CI run [50704938032](https://github.com/partha-0212/HomeHost/actions/runs/50704938032).
- [ ] Full Little World React Native pet experience, model/voice runtime, Kiki clip bank and thought/spoken scheduling are not yet implemented; the Goal 23 preview branch is tracked separately.
- [ ] Physical-device visual/touch/accessibility review pending.



---

## Goal 23 — Brownfield React Native Little World host scaffold (in progress)

**Date:** 2026-12-21  
**Branch:** `feature/goal-23-rn-little-world-host`  
**Base:** `feature/goal-24-mochi-home-presence` (stacked on the home-presence foundation)  
**Status:** Single-screen React Native host and home-entry integration implemented; full CI/debug APK passed. Physical-device and model-feasibility acceptance pending.

### Delivered in this slice

- Pinned React Native **0.89.1**, React **19.3.0**, the matching React Native Gradle plugin/Babel/Metro tooling and Node 22.
- Added the Android brownfield host bootstrap (`MainApplication`) and one non-exported `LittleWorldActivity`. It registers the `MochiLittleWorld` React component and uses the standard ReactActivity Back delegate.
- Added a deliberately labelled Little World preview screen. It explicitly says it is an integration shell, not the finished pet room.
- Connected the home Mochi mascot art to that native-hosted RN Activity with a separate accessible click target, ripple, haptic feedback and a return-to-home preservation flag. The invitation bell remains its own independent control.
- Kept ArcadeActivity, the six game screens, Settings and Nerds Only as native Android. The RN JavaScript bundle is launched only through LittleWorldActivity.
- Updated AGP/Gradle/Kotlin/SDK/NDK settings for RN 0.89.1. CI currently compiles against SDK 36/build-tools 36.0.0 because the runner's SDK feed did not resolve the API 37 platform package; app minSdk 26 and targetSdk 34 are preserved.
- Limited Metro's HTTP cleartext allowance to the debug manifest; the production manifest retains `usesCleartextTraffic=false`.
- Configured the debug APK to bundle the JavaScript entry so it can open without a running Metro server.
- Added a dedicated offline static validator and wired npm dependency installation, Android SDK setup, source/resource checks, JVM tests and APK assembly into CI.

### Explicitly not part of this slice

- No SmolLM2/llama.cpp model, Kitten Kiki TTS, Whisper model or STT dependency is integrated.
- No microphone permission request, audio capture, AI reply engine, pet needs/mood persistence or complete Little World interactions are present.
- No generated Kiki home/game clip bank or thought/spoken scheduler is included.
- No game engine or shared game-session controller changes are included.
- A physical Galaxy M06 5G or original Redmi Pad has not been used for runtime, offline, latency, memory or visual acceptance in this pass.

### Verification gates

- [x] CI run [50711849104](https://github.com/partha-0212/HomeHost/actions/runs/50711849104) on final head `3700f7ed54e6eb3d7499b11df6cfad4e1c2976ed` succeeded: original source validator 195/195 checks, game-resource validator, RN boundary validator 22/22 checks, `:device-status:test`, `:nerds-only-access:testDebugUnitTest`, `:app:testDebugUnitTest`, `:app:assembleDebug` and APK artifact upload all passed. [HomeHost-debug-APK artifact #17400059270](https://github.com/partha-0212/HomeHost/actions/runs/50711849104/artifacts/17400059270) (uploaded ZIP: 72,940,282 bytes; SHA-256 `6786e2b5cc44ef775b7ee4e46ff88e78f86d88f319ce691e3f8da3709262f31d`).
- [ ] Install and open the RN preview from the home mascot on both target devices.
- [ ] Verify system Back returns to the existing arcade without resetting the home comment unnecessarily; verify Android Activity recreation and process/lifecycle handling.
- [ ] Measure the standalone APK size, RN cold start, Java heap/native RSS and idle/background behaviour on both target devices.
- [ ] Only after the host preview is stable, proceed to the separate model/voice feasibility checks. No model/device acceptance is inferred from CI.

**Acceptance boundary:** This is the brownfield entry/host foundation only. Goal 23 remains in progress until the selected local inference/STT/TTS stack and physical-device feasibility gates are measured; Goal 25 remains the complete Little World feature build.


---

## Goal 26 — Mochi game invasions: invited and uninvited entry (in progress)

**Date:** 2026-12-21  
**Branch:** `feature/goal-26-mochi-game-invasions`  
**Base:** `feature/goal-24-mochi-home-presence`  
**Status:** Shared session/controller, eighteen entrance profiles, six accepted-action hooks and invitation-tone outcome dialogue implemented in source; CI and physical-device acceptance pending.

### Delivered in this slice

- Added one shared `MochiGameSessionController` that consumes the existing home invitation exactly once for a newly opened game session.
- **Invited:** Mochi enters as soon as the game route opens with excited entrance dialogue and one of nine excited entrance animations.
- **Not invited:** Mochi remains hidden and inaccessible until the game engine accepts the first state-changing player action. Invalid/no-op inputs do not trigger her; the entrance is mock-offended and uses one of nine reluctant animations.
- Added eighteen distinct motion profiles and kept the companion in the existing lower dock beneath each board.
- Added invitation-tone-specific success/failure reactions for each game, keeping the session's tone for the whole round.
- Saved/restored the session's invitation tone, animation variation and entry progress with the active game route across Activity recreation.
- Connected hooks to 4096 changed moves, Maze arrow clears, accepted Tetris controls, Snake direction input, Sudoku digit/erase/hint changes and Minesweeper flag/reveal changes.
- Added JVM tests for both entry paths, one-time behaviour, serialisation, all eighteen profiles and tone-specific dialogue. Added a dedicated static validator and CI step.

### Boundaries

- No game rules, scoring, board geometry, input controls, save formats or audio resources were modified.
- A new board/reset within an open game screen does not create another invitation session. Leaving the route ends that session; the next game route consumes the next invitation.
- Little World models, microphone, STT, live TTS and the React Native pet room are outside this goal.
- Physical-device layout, touch and accessibility acceptance remains separate from CI.

### Verification gates

- [ ] New validator, existing source checks, game-resource validation, JVM tests and debug APK assembly pass in CI.
- [ ] Ring the bell and verify immediate entrance on all six games; verify the bell resets after exactly one game launch.
- [ ] Without ringing, verify Mochi stays hidden through rejected/no-op input and enters once after the first accepted move.
- [ ] Verify all eighteen entrances remain in the lower dock, never overlap the board or steal input, and obey Reduced Motion.
- [ ] Verify invited/uninvited success and failure reactions in applicable games.
- [ ] Verify Activity recreation, route exit/re-entry and new-board/reset behaviour.
- [ ] Owner reviews on Samsung Galaxy M06 5G and original Redmi Pad.

**Acceptance boundary:** The source implementation is present. Goal 26 remains in progress until CI and physical-device acceptance complete.


---

## Mochi seven-character cast and dialogue integration

**Date:** 2026-12-21  
**Branch:** feature/mochi-character-cast-integration  
**Base:** feature/goal-28-kiki-voice-on-rn-plus-invasions (home presence, RN host and game sessions integrated)  
**Status:** Native companion and Little World cast code integrated into one voice-free branch. Combined CI and target-device visual acceptance are the remaining gates.

### Cast and roles

- **Mochi:** lead companion and host; retains the selected Kiki voice identity.
- **Pip:** scout and messenger; handles invitations and brings back route observations.
- **Nori:** caretaker and comfort keeper; offers gentle support and rest cues.
- **Sunny:** celebration spark; reacts to milestones and wins.
- **Miso:** quiet planner; notices patterns and encourages patient thinking.
- **Berry:** playmaker and comic relief; provides harmless mischief and jokes.
- **Matcha:** puzzle scout and clue spotter; notices clues without revealing puzzle answers.

### Native companion and home/game dialogue

- Added a reusable native Canvas mascot renderer for the seven silhouettes, expressions and accessories.
- Added event-led emotion states with coordinated speech bubble/halo palettes while keeping each character's base identity stable.
- Added constrained random accessories; the previous accessory is avoided where the character has alternatives.
- Expanded home comments from 50 to **100** unique lines and added stable home.mochi.NNN IDs with speaker and emotion metadata.
- Added approximately 250 cast-aware variants across the existing six-game event banks, taking the contextual bank from roughly 250 to **roughly 500** available variants.
- Added chooseDialogue() as an additive API returning stable game line ID, text and character presentation state. Existing chooseLine() callers still receive a String.
- The 280-line cold-start welcome bank is unchanged.

### React Native Little World cast preview

- Replaced the flower placeholder with a selectable seven-character roster and a featured-character card.
- Added a lightweight React Native avatar system for Mochi (cat-like), Pip (chick), Nori (hamster) and the four coloured blob friends.
- Added **28** authored preview thoughts (four per character), stable littleworld.SPEAKER.NNN IDs, mood tags, coordinated colours and per-character accessories.
- Added controls to cycle the selected character's thoughts and shuffle the crew's accessories.
- This remains a cast preview and RN host integration shell, not the complete virtual pet room. Pet needs/state, all room interactions and conversational memory remain separate work.

### Voice boundary

- No TTS runtime, voice model, generated audio clip, audio controller, audio manifest, microphone/STT path or voice scheduler is added by this change.
- Mochi retains Kiki. Supporting characters remain voice-pending; no one is silently assigned Mochi's voice.
- Stable speaker and line identifiers are available for the existing separate voice work to bind audio later.
- The 35–40% spoken / 60–65% thought cadence remains a future scheduler requirement; this branch does not implement it.

### Validation and remaining acceptance

- [x] Original native cast PR passed source validation, cast/game/resource validators, JVM tests and debug APK assembly in run 50720773214.
- [x] Little World cast PR passed source, game-resource, RN-host and cast validators plus debug APK assembly in run 50721811588.
- [ ] Run the combined integration branch's source, game-invasion, resource, RN-host, native-cast and Little World-cast validators, JVM tests and debug APK assembly.
- [ ] Inspect expression contrast, accessory placement, TalkBack labels, lower-dock layout and touch clearance on Samsung Galaxy M06 5G and original Redmi Pad.
- [ ] Review the character-specific line tone, repetition and emotion mapping.
- [ ] Keep the Kiki voice implementation as a separate follow-on change.

**Acceptance boundary:** The complete seven-character written/visual cast is prepared in both native game companion and RN preview. Voice generation, pet-room behaviour and physical-device acceptance are not claimed complete.


---

## Consolidation: drafts unified into one mainline workstream

**Date:** 2026-12-21  
**Branch:** chore/consolidate-all-workstreams  
**Purpose:** reconcile overlapping drafts, retain the strongest compatible implementations, and distinguish product code from isolated prototypes.

### Integrated additions

- Added the secure remote-access foundation under remote-access/: capability policy, crypto/signature primitives, signed command envelopes, replay guard, chunk/resume transfer primitives, browser signing helpers, Worker source, threat model, protocol and staged implementation plan.
- Kept the alternate DurableCommunicationStore under remote-access/prototypes/ only. It is not wired into the production application, not compiled by the app build and is not accepted as durable messaging or notes sync.
- Added the standalone remote-control-lab Android test application and its own workflow. It is isolated from the production app ID and data paths. Target owner approval, Android MediaProjection consent, the visible foreground service and user-enabled gesture-only accessibility remain mandatory.
- Added the more recognisable 4096, Maze, Sudoku and Minesweeper artwork while retaining the current Tetris and Snake art.
- Added Standard / Mochi Cuteness Lab product flavours. Standard remains the default app and remains voice-silent. The Lab is a parallel install with unnecessary network, camera, microphone, storage-management, host-service and notification-listener permissions removed by its manifest overlay.
- Integrated the local pre-generated Kiki OGG playback path, persistent thought/spoken cadence, stable IDs for startup/home/game lines, optional voice preferences, speaking-mouth animation, audio focus handling and local clip cleanup.
- Added a manually dispatched Kiki voice-bank generation workflow using a pinned Kitten TTS Mini 0.8.1 wheel and Python 3.12. This is developer asset preparation; it does not make runtime TTS part of the app.
- Added CI steps to build/test both Standard and Mochi Cuteness Lab Android variants, plus isolated remote-access and remote-control workflows.

### Deliberate conflict resolutions

- Current six native games, Settings, Nerds Only themes, RN 0.89.1 host, current React Native cast screen, shared game session controller and seven-character native renderer were retained. Older snapshots were not allowed to roll them back.
- Current main browser code was retained instead of the older remote-foundation-review snapshot because main contains the richer existing notes viewer and later browser work.
- Current six-game sound/music asset set and manifests were retained instead of older draft audio snapshots.
- Newer recognisable art was selected only for the four icons that the dedicated draft improved.
- The standalone remote-control app was kept separate; it is a test bench, not merged into the production APK.
- Remote-access security/protocol primitives were kept under their own foundation folder and explicitly remain unintegrated.
- The more complete Kiki clip player/scheduler was selected over the transcript-only draft's weaker scheduling approach. Android audio-focus/ducking and async-preparation handling were incorporated without replacing the game/cast implementation.
- Standard is silent and has no Kiki voice settings or Kiki OGG bank. Lab plays only a matching packaged OGG clip; missing clips remain thoughts. No live TTS, STT, microphone capture or LLM was added.
- The selected character identities remain Mochi (lead), Pip (scout/messenger), Nori (caretaker), Sunny (celebration), Miso (planner), Berry (playmaker/comic relief) and Matcha (puzzle scout).

### Current acceptance boundaries

- [ ] Combined CI passes Standard and Lab unit tests/APK builds.
- [ ] Kiki voice-bank generation succeeds on the pinned Python/Kitten/FFmpeg environment and generated OGG manifest/checksums validate.
- [ ] Remote-access policy/crypto/transfer and Worker checks pass.
- [ ] Standalone remote-control app builds and passes its own tests.
- [ ] Both app flavours install and behave correctly on the Redmi Pad and Samsung Galaxy M06 5G.
- [ ] Kiki audio focus/interruption/mute/cancel lifecycle and generated clip quality are auditioned on physical speakers/headphones.
- [ ] Remote-control lab receives physical two-phone acceptance with target approval and visible Android screen-capture indicators.
- [ ] Secure remote-access backend deployment and production integration remain later goals; the Worker has no production secrets and is not deployed.
- [ ] Stable release signing, upgrades and full device/network/security acceptance remain outstanding.

**Status:** sources and test projects are consolidated on the integration branch. No prototype or source-level primitive is described as production-complete merely because it is present in the tree.

---

## 2026-12-21 — Agent 5: initial project preservation inventory

**Branch:** `docs/nerds-only-bundle-direction`  
**Base:** `main` at `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** Initial branch/PR metadata inventory recorded. File-level content equivalence and cleanup review remain open.

### Recorded work

- Added `docs/PROJECT-PRESERVATION-INVENTORY.md` with the current merger ownership, high-risk workstreams, closed-unmerged PR dispositions, preservation rules and audit limitations.
- Added `docs/PROJECT-PRESERVATION-BRANCH-REGISTER.md` with the exact head SHA and GitHub `main...branch` ahead/behind/path result for every one of the **59** branch refs.
- Refreshed the PR register: **49** PRs returned; PRs **#45–#49** remain open drafts and must be retained.
- The live compare returned **43 branches ahead**, **15 branches with no commits ahead**, and **main identical** to the comparison base. Ahead/path counts are ancestry metadata, not proof that code is missing from main. Squash merges and later consolidation require content-level comparison.
- Reviewed the earlier `docs/WORKSTREAM-PRESERVATION-MAP.md` from `docs/agent-5-in-app-plugin-readme` and superseded its stale branch counts and agent ownership labels in the new inventory.
- Corrected the workstream ownership section above: Agent 1 owns README/coordination; Agent 2 owns Android core; Agent 3 owns the plugin bundle; Agent 4 owns integration QA; Agent 5 owns charter, progress and preservation inventory.

### Verification and remaining gates

- GitHub confirms PR #48 remains open as a draft against `main` at `b540d092ff689cc877a6120f72238e9239523a39`.
- PR #48 now includes the two new preservation documents plus the existing charter and progress-log changes.
- No branch was merged, deleted, force-pushed or rewritten in this pass.
- No push-triggered workflow run was returned for the latest documentation commit at the time checked.
- **Not yet complete:** inspect actual patches and binary hashes for ahead branches; determine which branch-only items are already retained, ported, superseded or unresolved; verify post-merge commits on merged PR branches; rerun the branch snapshot before any cleanup. CI and physical-device acceptance remain separate.

### Relevant commits on the Agent 5 branch

- Inventory index: `2c37b3cb6c699a9b6ac36a45de1639fb7965160b`
- Full branch register: `6979321ad6c7cd277359b23e32d8f3fea17adb16`
- Ownership correction: `97113ecdc333bc867e98e587646eacad5a1b1b9c`


---

## 2026-12-21 — Agent 5: updated 68-branch preservation and PR audit

**Branch:** `docs/nerds-only-bundle-direction`  
**Base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** Current inventory/register refreshed; selected blob equivalence and current PR/CI states reconciled. No implementation merge or branch cleanup performed.

### Current repository snapshot

- GitHub returned **68 branch refs / 58 total PRs**.
- **13 PRs are open**: #45, #46, #47, #48, #49, #50, #51, #52, #53, #55, #56, #57 and #58. Four are ready (#47/#52/#53/#57); nine remain Draft.
- GitHub reports 37 merged and eight closed-unmerged PRs. #54 is closed/unmerged historical QA; #58 is a separate, newer temporary QA harness which is open and not intended to merge.
- Branch compare roll-up: **52 ahead**, **15 behind-only**, **1 identical**; the ahead set includes 15 ahead-only and 37 diverged refs. These are ancestry results, not unique-file counts.
- Added Agent 8's `agent8/rc-lab-02-data-only-webrtc` to the branch register. It is 37 commits ahead of main, 10 commits ahead of #56's base and changes six paths in that comparison. It has no PR/CI and Agent 1 has instructed Agent 8 to pause because this extension began without owner GO.

### Agent handoff updates

- **Agent 6 / #57:** game/resource QA now has a numbered PR, is ready for review, and exact-head Game Layer validation #50782110878 plus Android CI #50782110566 both passed. Physical testing remains NOT RUN.
- **Agent 7 / #51:** newest JS pet repository now wires/selects the native `HomeHostPetStorage` adapter and retains a memory fallback. Exact-head Android CI #50782400254 passed. Physical process-restart/restore remains NOT RUN; Goal 25 remains partial.
- **Agent 8 / #50/#55/#56:** staged teardown, encoder feasibility and host/controller discovery branches remain CI-passing; actual two-phone acceptance and device performance measurements remain NOT RUN. RC-LAB-02 is explicitly paused.
- **Agent 9 / #52:** the branch advanced beyond the previous successful run; latest checked Remote Access Foundation run #50783282383 is still in progress and Android CI #50783282440 is queued on the preceding head. Do not report the latest branch head as green.
- **Agent 10 / #53:** latest Pages validation #50783047834 passed; Android CI #50783047959 remains in progress on the latest listed branch head.
- **Nerds Only #45/#46:** #45's last confirmed failure is on an earlier head (legacy Notes assertion); #46's latest Android run #50782638905 is in progress. Earlier archive rollback failures must not be called fixed until the new run completes.
- **Agent 4 / #58:** current combined negative-control QA run #50783234902 is queued; plugin and Android runs #50783234914/#50783234945 are in progress. Do not confuse this with old PR #54's 183/183 result.

### Verified content-level preservation outcomes

- The CC0 source ZIP is an exact blob match between main and the old audio library branch.
- The four selected game icon vectors match main byte-for-byte by Git blob SHA.
- The old DurableCommunicationStore source exists in main under `remote-access/prototypes/`; it remains unintegrated.
- The Remote Control Lab lifecycle change differs from main and is real unmerged work.
- Six major remote-access source files from closed PR #26 match main; the old README and receipt still differ.
- Main already contains the current six-game engines/screens/stores/tests; older Sudoku/Minesweeper snapshots must not roll back those implementations.

### Remaining preservation decisions

- Continue retaining #28 alternate audio, #39 residual Lab/Kiki changes and #43 post-#41 RN Kiki voice code until focused licence/content review.
- Preserve #54 as historical QA evidence, and #58 only until its current test output is recorded; #58 is not product code.
- No branch merge, deletion, force-push or history rewrite was performed. Physical acceptance is still outstanding.

---

## 2026-12-21 — Agent 5: final current-head preservation refresh (69 branches / 60 PRs)

**Branch:** `docs/nerds-only-bundle-direction`  
**Base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** Exact branch census, PR state, newly stacked RC-LAB-02 PR, current temporary QA and current CI metadata recorded. No merge or cleanup performed.

### Current repository census

- **69 branch refs / 60 PRs** at the refresh. Main remains `b540d092ff689cc877a6120f72238e9239523a39`.
- **14 open PRs**: two ready for review (#47 and #57); 12 Draft. GitHub reports 37 merged and nine closed-unmerged.
- Branch comparisons: **53 ahead**, **15 behind-only**, **1 identical**; 16 ahead-only and 37 diverged. These are ancestry counts, not unique-file counts.
- Agent 8's RC-LAB-02 work now has Draft PR #59 stacked on #56. It remains data-only WebRTC probing, not full screen control. No physical P2P/TURN acceptance is claimed.
- Temporary PR #60 replaces intermediate QA PRs #54/#58 for current combined source validation. Its pinned static contract job passed **230/230** with the three negative controls rejected as expected. Its Android and bundle CI were still queued.

### Current CI and project handoff

- #45 current Android CI failed the legacy Mochi Notes assertion (194/195); its bundle workflow passed.
- #46 Android CI remains in progress; earlier rollback failures must not be treated as fixed until current run completes.
- #47's current head Android CI remains in progress; prior head passed.
- #51 current native pet-storage adapter selection is in its JS code and exact-head Android CI passed. Physical process restart/restore is NOT RUN.
- #52's latest remote-access Foundation and Android runs are queued on the latest checked head.
- #53 latest Pages and Android checks are still in progress.
- #57 exact-head resource/spec and Android CI both passed; physical device QA remains NOT RUN.
- #59 Android CI is in progress; live STUN-only/TURN-only two-phone trials are NOT RUN.
- #60 static contract passed 230/230; bundle and Android workflows remain queued.

### Updated content dispositions

Previous checks still hold: CC0 source ZIP and four selected icon vectors are identical blobs on main; DurableCommunicationStore is retained as an unintegrated prototype; current remote-access primitives have substantial overlap with main; and current six-game source should not be rolled back to old draft branches.

Remaining alternatives (#28 audio, #39 Lab/Kiki diffs, #43 post-#41 RN Kiki) remain preserved for focused review. Agent 8's #59 is still Draft and does not authorize another lab goal without explicit owner GO.

No branches were deleted, no code was merged, no history was rewritten and no physical-device acceptance was performed by Agent 5.

---

## 2026-12-21 — Agent 5: PR #60 closure and current PR-state correction

- GitHub reports **69 branches / 60 PRs / 13 open / 37 merged / 10 closed-unmerged**. PR #60 closed without merging; PR #59 remains open/Draft.
- Exact branch heads and comparisons were refreshed for Agent 4 #47 (`fc359cf...`, 43 ahead), Agent 9 #52 (`ad99244...`, 101 ahead) and Agent 1 #49 (`44a79c9...`, 23 ahead). RC-LAB-02 #59 remains `abfb0c8...`, 44 ahead.
- PR #60's static contract passed **230/230**, with all three negative controls rejected at expected boundaries. Bundle CI passed; Android CI was still running when PR #60 closed. Keep it as temporary QA evidence only.
- PR #59's Remote Control Lab Android CI #50784247898 passed, but direct STUN-only/TURN-only two-device trials remain NOT RUN. PR #59 remains Draft; no next RC-LAB goal without explicit owner GO.
- PR #45 Android CI failed the legacy Mochi Notes assertion (194/195); #46 remains in progress; #47 and #52 current-head CI are in progress/queued; #53 Pages/Android remain in progress.
- No merge, branch deletion, force-push or history rewrite was performed by Agent 5.
