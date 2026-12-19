# Mochi Hub Progress Log

This file is the chronological project record. Add a new dated entry after each bounded goal. Do not rewrite history to make a step appear smoother than it was.

## Current control

- **Active goal:** 02 — arcade design system and sound/haptic curation.
- **Current state:** REVIEW — design resources, licensed candidate research and automated checks are complete; target-device sound audition and owner sign-off remain open.
- **Next queued goal:** 03 — cute arcade mascot, icon family and home-screen visual design. It has not started.
- **Execution rule:** one goal per job. Do not begin the next goal until the owner reviews the current result and says **Go**.
- **No background work:** the roadmap is checked at the beginning/end of each active session; no unseen or asynchronous implementation is implied.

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

## Active goal — Goal 02: Arcade design system and sound/haptic curation

**Status:** REVIEW — sound audition and owner sign-off pending  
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
- A rating-led Freesound shortlist was selected for audition. Every candidate is CC0 according to its individual item page; the asset register records the creator, rating snapshot, technical metadata and source URLs.
- No sound has been copied into the app or labelled approved until a real listening check is complete. Ratings are a filter, not a quality guarantee.

### Work delivered so far

- `android/app/src/main/res/values/colors.xml` — semantic arcade palette and six game-card colour pairs.
- `android/app/src/main/res/values/dimens.xml` — spacing, radii, layout and touch-target tokens.
- `android/app/src/main/res/values/integers.xml` — shared motion-duration tokens.
- `docs/architecture/ARCADE-DESIGN-SYSTEM.md` — visual direction, responsive rules, components, typography, motion, contrast and accessibility.
- `docs/audio/SOUND-ASSET-REGISTER.md` — rating-led CC0 candidates, provenance, implementation plan and pending audition table.
- `docs/audio/HAPTIC-AND-MOTION-MAP.md` — semantic event map and Android haptic/motion rules.
- Static source validator extended to parse resource XML, check required tokens, verify 48dp minimum touch target and calculate text/game-tile contrast.

### Verification evidence

- [Android CI run 50502620912](https://github.com/partha-0212/HomeHost/actions/runs/50502620912) completed successfully.
- The source validator passed, including the new palette contrast, XML token, sound-register and haptic-spec checks.
- Android debug APK compilation passed. The generated artifact is available from the run for 14 days (artifact: `HomeHost-debug-APK`).
- PR [#2 — Define the Mochi Hub arcade design and feedback foundation](https://github.com/partha-0212/HomeHost/pull/2) is open as a draft and has no changes merged into `main`.

### Known limits / remaining work inside this goal

1. The listed sound pages are verified for CC0 and metadata, but the samples have not yet been auditioned on the Redmi Pad, second phone or headphones.
2. The XML tokens are foundations only; they are not yet wired into a visible app theme. This is deliberate so that no partial UI conversion is presented.
3. Haptic feel varies by actuator and vendor firmware. The event map is specified, but physical haptic feel cannot be approved until the interaction layer exists on both devices.
4. The sound shortlist must be narrowed after listening. A highly rated effect can still be too comic, too bright, too long or tiring for repeated use.

### Exit criteria

- [ ] Source validator passes palette contrast and XML checks.
- [ ] Android CI debug build passes with the new resources.
- [ ] Candidate sound samples are auditioned on tablet, phone and headphones.
- [ ] The final small sound set and its tonal role mapping are approved.
- [ ] Any selected files have recorded original and processed SHA-256 hashes and attribution/license metadata.
- [ ] Motion/haptic event semantics are reviewed against real controls once the first shell is implemented.

**Do not start Goal 03 until these checks are closed and the owner approves the result.**

---

## Active / queued goals

| Order | Goal | Status | Exit condition |
|---:|---|---|---|
| 01 | Product charter and progress discipline | **COMPLETE — owner approved by starting Goal 02** | Public README, detailed charter, roadmap and progress log committed and verified |
| 02 | Arcade visual system + sound/haptic curation | **ACTIVE** | Tokens, component rules, motion/audio guide, candidate asset register, target-device audition and final shortlist approval |
| 03 | Cute arcade mascot, icon family and home-screen visual design | QUEUED | Approved icon and complete responsive arcade-screen specification |
| 04 | Arcade shell and shared navigation foundation | QUEUED | Functional game-first launcher and reusable shared components |
| 05 | Nested Android-style Settings experience | QUEUED | Full settings hierarchy with final Nerds Only destination |
| 06 | 4096 game module | QUEUED | Complete gameplay, preferences, save state, animations and tests |
| 07 | Amaze-style Maze module | QUEUED | Source choice/licence audit, complete gameplay and tests |
| 08 | Tetris module | QUEUED | Complete gameplay, controls, settings, save/score state and tests |
| 09 | Snake module | QUEUED | Complete gameplay, settings and tests |
| 10 | Sudoku module | QUEUED | Puzzle logic, notes, difficulty, validation and tests |
| 11 | Minesweeper module | QUEUED | Board generation, flags, difficulty, state and tests |
| 12 | Nerds Only gate and navigation | QUEUED | Protected entry and complete internal route map |
| 13 | J.A.R.V.I.S. internal theme | QUEUED | All internal views/states polished and visually verified |
| 14 | Cute Mode internal theme | QUEUED | All internal views/states polished and visually verified |
| 15 | Shared-account device identity and mutual pairing | QUEUED | Independent device identities, bilateral approval, revocation and permission checks |
| 16 | Durable chat and notes | QUEUED | Local persistence, offline queue, sync, delivery/read states and tests |
| 17 | Calls, P2P and resumable file transport | QUEUED | Direct negotiation, TURN fallback, lifecycle, retry and tests |
| 18 | Notifications, storage and bidirectional device access | QUEUED | Local permission flows and symmetric capability tests |
| 19 | Home-monitoring service | QUEUED | Explicit arming, transparent camera service, remote viewing while active, lifecycle/OS-limit tests |
| 20 | Security, accessibility and performance hardening | QUEUED | Threat review, regression, device matrix and optimisation evidence |
| 21 | Final release and repository privacy review | QUEUED | Final APK, installation checks, multi-device acceptance and privacy review |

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
