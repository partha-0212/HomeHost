# HomeHost Workstream Preservation Map

**Snapshot:** 2026-12-21  
**Baseline:** `main`  
**Purpose:** Prevent useful game, companion, voice, audio, Nerds Only, and remote-access work from being lost during branch consolidation.

This is a branch-triage inventory, not an endorsement to merge every branch wholesale. The comparison records below were gathered with GitHub's `main...branch` commit comparison. `ahead` is the number of commits on that branch that are not in `main`'s commit history; `behind` is the number of commits on `main` after the merge base. The changed-path count is the comparison API's file count for the branch side.

A branch can contain changes that were later copied or reimplemented elsewhere, so an ahead count is a **review requirement**, not proof that every line is still needed. Conversely, do not delete a branch with ahead commits until its unique content has been inspected, retained in main or explicitly marked superseded.

## Current merger lanes

| Workstream | Current branch / PR | Scope to preserve |
|---|---|---|
| Games-only HomeHost core | `feat/games-only-core`, draft [PR #46](https://github.com/partha-0212/HomeHost/pull/46) | Six-game app, ordinary settings, optional Nerds Only destination, signed-bundle import, verification, restricted in-app runtime and host-owned bridge. |
| Nerds Only bundle | `feat/nerds-only-standalone-plugin`, draft [PR #45](https://github.com/partha-0212/HomeHost/pull/45) | Signed `.hhplugin` bundle, manifest, local J.A.R.V.I.S./Mochi UI, plugin SDK/contract, bundle validator and dedicated CI. The branch name is stale: the agreed architecture is **not** a standalone APK. |
| Integration / QA | `agent3/nerds-only-integration-qa` | Cross-PR protocol contract, static compatibility validator and integration acceptance document. |
| Product / progress docs | `docs/nerds-only-bundle-direction` | Root README, product charter and progress status. |
| Preservation inventory | This document | Branch-level retention and cleanup triage only. |

**Architecture guardrail:** one HomeHost Android app; Nerds Only is a signed `.hhplugin` imported into private app storage and rendered inside a restricted local WebView. The host owns signature/manifest/hash/size/path validation, safe staging and activation, safety-key verification and the narrow allow-listed in-process bridge. No second plugin APK, launcher, external provider or arbitrary DEX/native-code loading. The broader project remains in scope: six games, Mochi character/dialogue/game-companion work, Kiki voice experiments, both Nerds Only themes and dashboards, the Remote Control Lab, and the Remote Access Foundation.

**Important integration check:** the current changed-file list for PR #46 still includes the old `NerdsOnlyBridgeProvider` / signature-permission implementation. The owner's later pivot explicitly supersedes that cross-package design. Confirm it is removed/replaced by the in-process host bridge before PR #46 is considered merge-ready. Keep #45 and #46 draft until integrated checks pass.

## Branches with no commits ahead of `main`

These 15 branches have `ahead = 0` in the comparison snapshot. Their committed history is already contained in `main`; they are **cleanup candidates**, subject to checking for open PRs, active agent work, protected refs or other operational use. No code needs to be merged from them based on commit ancestry alone.

| Branch | Behind main | Triage |
|---|---:|---|
| `audio-integration-through-goal07` | 320 | Cleanup candidate; no branch-only commits. |
| `chore/consolidate-all-workstreams` | 2 | Cleanup candidate; no branch-only commits. |
| `feature/complete-arcade-layer-current-main` | 254 | Cleanup candidate; no branch-only commits. |
| `feature/device-status-contract` | 141 | Cleanup candidate; no branch-only commits. |
| `feature/goal-23-rn-little-world-host` | 108 | Cleanup candidate; no branch-only commits. |
| `feature/goal-24-mochi-home-presence` | 111 | Cleanup candidate; no branch-only commits. |
| `feature/goal-26-mochi-game-invasions` | 105 | Cleanup candidate; no branch-only commits. |
| `feature/goal-27-mochi-voice-lines` | 105 | Cleanup candidate; no branch-only commits. |
| `feature/jarvis-theme` | 283 | Cleanup candidate; no branch-only commits. |
| `feature/mochi-character-cast-dialogue` | 77 | Cleanup candidate; no branch-only commits. |
| `feature/mochi-character-cast-integration` | 42 | Cleanup candidate; no branch-only commits. |
| `feature/mochi-cute-theme` | 293 | Cleanup candidate; no branch-only commits. |
| `feature/mochi-little-world-cast-preview` | 98 | Cleanup candidate; no branch-only commits. |
| `feature/nerds-only-access-gate` | 296 | Cleanup candidate; no branch-only commits. |
| `research/nerds-only-theme-resource-reserve` | 311 | Cleanup candidate; no branch-only commits. |

## Branches with commits ahead of `main`

The following 42 branches have commits outside `main)'s history in the comparison snapshot. **Do not bulk-delete or merge them blindly.** Review their changed paths and content against current `main`; cherry-pick or port only the still-useful work, and record an explicit superseded decision for the rest.

| Branch | Ahead | Behind | Changed paths | Observed area / preservation note |
|---|---:|---:|---:|---|
| `chore/fix-existing-code-audit` | 6 | 328 | 6 | 4096 engine/tests, audio README, game architecture and validator; inspect for fixes not already in main. |
| `chore/stage-remaining-game-resources` | 4 | 329 | 33 | Audio manifest and game sound resources; preserve assets, sources and licensing notices. |
| `feat/games-only-core` | 24 | 0 | 16 | Active PR #46; keep core host work, but remove the obsolete external provider/signature-permission path. |
| `feat/nerds-only-standalone-plugin` | 68 | 0 | 14 | Active PR #45; retain signed bundle, local UI, SDK/contract and validator; do not restore standalone APK packaging. |
| `feature/complete-arcade-layer` | 32 | 314 | 14 | Sudoku/Minesweeper engines, screens, stores and tests; verify parity with current integrated games before pruning. |
| `feature/remote-access-foundation` | 27 | 313 | 20 | Capability policy, authorization, signed commands, transfer and Worker foundation; retain as staged/security work, not production-complete. |
| `feature/remote-access-foundation-v2` | 1 | 204 | 1 | `DurableCommunicationStore.java`; compare against current prototype status before disposition. |
| `feature/remote-access-foundation-review` | 152 | 254 | 54 | Broad remote-access review/foundation snapshot; inspect carefully before deletion because it has the largest non-active unique history. |
| `feature/mochi-cross-game-companion` | 15 | 338 | 21 | Cross-game Mochi companion, sizing, typewriter and game integration; preserve compatible companion behaviour. |
| `feature/goal-28-kiki-voice-on-rn-plus-invasions` | 1 | 101 | 14 | Kiki voice controllers/cadence plus invasion integration; retain useful local playback work and tests. |
| `feature/premium-arcade-touch-ui` | 4 | 334 | 15 | Arcade touch UI and game tile artwork; compare with current shell and artwork. |
| `feature/theme-ui-audio-feedback` | 4 | 135 | 22 | Theme sound feedback, runtime audio contract, asset registry and validator; preserve license/provenance. |
| `feature/mochi-number-garden-startup-v2` | 3 | 341 | 14 | Mochi startup welcome timing/phrases, colors and tests; check against current startup behaviour. |
| `feature/mochi-welcome-five-second-reveal` | 5 | 345 | 7 | Welcome reveal timing, tests and startup design notes; retain the best non-conflicting timing. |
| `feature/mochi-welcome-timing` | 4 | 348 | 4 | Welcome timing implementation and tests; compare with the current startup branch. |
| `feature/mochi-random-welcome` | 15 | 349 | 10 | Random welcome phrases, Mochi expression assets and home design docs; preserve content and visual work. |
| `feature/mochi-final-look-pause-800ms` | 2 | 340 | 6 | Final-look pause/timing implementation and docs; compare with the chosen startup timing. |
| `feature/first-run-device-setup` | 4 | 129 | 9 | First-run setup and web entry changes; review carefully for old Nerds Only assumptions. |
| `feature/value-aware-arcade-audio` | 6 | 319 | 30 | Game-specific music/SFX and audio controller changes; keep assets and value-aware mappings that remain valid. |
| `feature/audio-asset-library` | 3 | 330 | 10 | Audio library, manifests and third-party notices; preserve license/provenance metadata. |
| `goal-02-arcade-system` | 40 | 359 | 13 | Arcade foundation, design tokens, charter/progress and docs/assets; compare against current integrated shell. |
| `goal-03-mascot-home` | 2 | 357 | 6 | Mascot/home concepts, SVG assets and docs; retain approved art/concepts. |
| `goal-04-arcade-shell` | 2 | 355 | 24 | Arcade shell/navigation, settings, manifest and game artwork; inspect for any missing UI details. |
| `goal-04-component-kit-refinement` | 2 | 353 | 5 | Shared arcade components and design-system notes. |
| `goal-05-settings-and-arcade-character` | 2 | 351 | 26 | Settings, arcade character and app-shell integration; compare current settings before porting. |
| `goal-06-4096` | 6 | 343 | 12 | 4096 engine, screen, store and tests; verify parity with main's 4096 implementation. |
| `goal-07-amaze-arrow-escape` | 18 | 327 | 13 | Maze engine/screen/store, companion behaviour and tests; compare with current Maze game. |
| `goal-08-tetris-progressive-audio` | 1 | 319 | 1 | Game asset validator adjustment; inspect before pruning. |
| `goal-10-11-sudoku-minesweeper-drafts` | 32 | 314 | 14 | Sudoku/Minesweeper engines, screens, stores and tests; preserve any refinements missing from main. |
| `mochi-hub-foundation` | 10 | 368 | 38 | Older hub consolidation snapshot, including release ZIPs; inspect archive contents and build scripts before deletion. |
| `prototype/remote-control-lab` | 1 | 122 | 1 | Remote Control Lab prototype README; compare with the current lab docs. |
| `experiment/remote-control-lab` | 40 | 122 | 16 | Separate two-phone remote-control app, manifest, accessibility/input and Firebase prototype; preserve as an isolated lab, not as core app code. |
| `chore/community-audio-refresh` | 4 | 212 | 47 | Large batch of game music/SFX, sources and controller changes; preserve asset files plus source/license records. |
| `fix/arcade-step1-closeout` | 3 | 199 | 6 | Audio runtime manifest/contract, docs and validator; cross-check with current audio integration. |
| `fix/mochi-companion-accessibility-layout` | 2 | 336 | 2 | Companion and 4096 layout accessibility fixes; inspect and port if not already present. |
| `feature/goal-08-tetris` | 3 | 315 | 16 | Tetris engine/screen/store/tests and audio manifests; compare against current Tetris implementation. |
| `feature/goal-09-snake` | 4 | 314 | 22 | Snake engine/screen/store/tests and audio manifests; compare against current Snake implementation. |
| `feature/mochi-cuteness-test-lab` | 53 | 77 | 21 | Mochi Lab and offline Kiki voice path; preserve the separate test flavour and local clip workflow. |
| `fix/recognisable-game-tile-art` | 1 | 135 | 4 | Recognisable 4096/Maze/Minesweeper/Sudoku icon artwork; compare the actual vectors with current resources. |
| `agent3/nerds-only-integration-qa` | 5 | 0 | 2 | Active Agent 3 work; preserve the integration acceptance document and contract validator. |
| `docs/nerds-only-bundle-direction` | 4 | 0 | 3 | Active Agent 4 work; preserve README, product charter and progress updates. |

## Cleanup and merge order

1. **Keep the active merger refs.** Do not delete `feat/games-only-core`, `feat/nerds-only-standalone-plugin`, `agent3/nerds-only-integration-qa` or `docs/nerds-only-bundle-direction` while their PR/work packages are active.
2. **Review the 42 ahead branches by theme.** Start with large or high-risk areas: remote-access review (`+152)), Mochi Lab/Kiki (`+53)), arcade system (`+40)), Remote Control Lab (`+40)), Sudoku/Minesweeper (`+32)), complete arcade (`+32)), and game/audio resource batches. Compare actual files to current main; do not merge old snapshots wholesale.
3. **Port and verify.** Move only still-missing features/assets/tests/docs into the chosen final implementation, run the relevant unit tests/validators/builds, then mark each branch as retained, ported, or superseded.
4. **Prune the 15 no-ahead candidates** only after confirming there is no open PR, active agent, release dependency or protected-ref reason to keep them.
5. **Delete the remaining branches last**, after their useful work has been incorporated or explicitly superseded and all PRs are closed/merged. Keep `main` as the sole long-lived branch once the merger is accepted.

## Limitations of this audit

- Commit comparison does not prove that an ahead change is still useful, nor that its content is absent from main; a cherry-pick or manual port can make the same content exist under different commit ancestry.
- File counts and representative paths describe the compare result, not a full code review or build result.
- This inventory does not perform merges, branch deletions, release signing, physical-device tests or product acceptance.
- Re-run comparisons immediately before pruning because active agents may push new commits after this snapshot.
