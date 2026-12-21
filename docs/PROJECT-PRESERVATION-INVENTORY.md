# HomeHost — Project Preservation Inventory

**Snapshot:** 2026-12-21, live GitHub refresh  
**Repository:** `partha-0212/HomeHost`  
**Compare base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** Initial branch/PR inventory complete; file-level deduplication is still pending. This is not merge approval or permission to delete branches.

## 1. Executive result

GitHub returned **59 branches** and **49 pull requests**. Comparing every branch with `main` at the base SHA above produced **43 ahead**, **15 behind with no ahead commits**, and **1 identical (`main`)**. “Ahead” is an ancestry signal, not proof of missing code: squash merges and later consolidation mean some branch changes already exist on `main` under different commit IDs. The path counts below are compare-endpoint path counts, not counts of files unique to that branch.

PRs **#45–#49 are still open drafts** and must be retained. Agent 5 owns only `docs/PRODUCT-CHARTER.md`, `docs/PROGRESS.md` and this inventory. Agent 1 owns `README.md` and merger coordination. Do not edit README from this branch. No branch cleanup may start until content-level review and owner handoff are complete.

## 2. Complete branch register

The exact head SHA and `main...branch` ahead/behind/path result for all 59 refs are in [the complete branch-head register](PROJECT-PRESERVATION-BRANCH-REGISTER.md). Each comparison used base `main` SHA `b540d092ff689cc877a6120f72238e9239523a39`. The detailed register identifies each direct PR/state where found.

## 3. Active merger work to retain

| PR | Owner | Branch | Owned paths / work |
|---:|---|---|---|
| #45 | Agent 3 | `feat/nerds-only-standalone-plugin` | `workbench/nerds-only/**`, plugin bundle manifest/UI/SDK, builder/validator and bundle CI. The branch name is stale: this is an in-app `.hhplugin`, not a standalone APK. |
| #46 | Agent 2 | `feat/games-only-core` | `android/**`, `scripts/validate-source.py`, Android workflow; games-only app, importer, verification, restricted WebView and in-process bridge. Remove the obsolete external Provider/signature-permission approach. |
| #47 | Agent 4 | `agent3/nerds-only-integration-qa` | Integration acceptance doc and static cross-PR validator; static checks do not prove runtime crypto, WebView instrumentation, release signing or physical-device behaviour. |
| #48 | Agent 5 | `docs/nerds-only-bundle-direction` | Product charter, progress log and this inventory. No README edits. |
| #49 | Agent 1 | `merger/agent-1-control-plane` | Root README and merger coordination only. |

All five were open drafts and their PR base SHA was `b540d092ff689cc877a6120f72238e9239523a39` in the refreshed metadata. Re-fetch head SHAs before integration.

## 4. High-risk candidate work requiring preservation review

- **Remote access:** `feature/remote-access-foundation-review` (152 ahead / 54 paths, PR #26 closed-unmerged) contains pairing/crypto/key validation, signed commands/replay protection, chunked/resumable transfer, Worker signalling and security/protocol documentation. Some foundation was retained by #44, but this branch is not production-complete. `feature/remote-access-foundation` adds a 27-commit predecessor snapshot; `feature/remote-access-foundation-v2` adds only `DurableCommunicationStore.java`, a prototype not wired into production.
- **Remote Control Lab:** `experiment/remote-control-lab` (40/16) is a separate Android test app with Accessibility input, MediaProjection screen share, Firebase/RTC and TURN configuration. Keep it isolated from the ordinary HomeHost APK. `prototype/remote-control-lab` adds a README-only record.
- **Audio/assets:** `chore/community-audio-refresh` (47 paths, PR #28 closed-unmerged), `chore/stage-remaining-game-resources` (33 paths), `feature/value-aware-arcade-audio` (30), `feature/theme-ui-audio-feedback` (22), and `feature/audio-asset-library` (10) contain media/manifests/controllers/research. Preserve licences, third-party notices and provenance with any asset retained.
- **Games:** `feature/complete-arcade-layer` and `goal-10-11-sudoku-minesweeper-drafts` each show 32 ahead / 14 paths with Sudoku/Minesweeper engines, screens, stores, tests and draft docs. Compare with the current six native games before pruning or porting. Old Tetris/Snake/4096/Maze branches have merged PRs and should not be merged wholesale over main.
- **Mochi/Kiki:** `feature/mochi-cuteness-test-lab` (53/21, PR #39 closed-unmerged) contains Kiki clip catalog/player/scheduler, tests, Lab manifest and voice-bank scripts. #44 says selected offline pre-generated Kiki playback was retained; verify every remaining file. `feature/goal-28-kiki-voice-on-rn-plus-invasions` has one post-#41 commit at current head and PR #43 closed-unmerged; review it separately. This voice path is offline clip playback, not live TTS, LLM, STT or microphone capture.
- **Artwork and cast:** #33's four icon vectors were later selectively adopted by #44; verify hashes. #38 and #40 are closed-unmerged but currently have zero commits ahead; their cast work is described as carried into #42. Keep the integrated #42 result rather than restoring old snapshots.
- **Earlier foundation:** Goals 02–07 and `mochi-hub-foundation` are merged history. Their high ahead counts mostly reflect ancestry divergence after squash merges; retain approved assets/tests and history, not old code snapshots wholesale.

## 5. Closed-unmerged PR dispositions

| PR | Branch | Preservation status to verify |
|---:|---|---|
| #26 | `feature/remote-access-foundation-review` | Broad remote-access branch; some staged foundation made #44, remainder unresolved. |
| #28 | `chore/community-audio-refresh` | 47-path audio batch; preserve any missing media, research and licensing records. |
| #33 | `fix/recognisable-game-tile-art` | #44 selected art later; verify exact vector contents. |
| #38 | `feature/mochi-character-cast-dialogue` | No ahead commits; cast integration carried into #42. |
| #39 | `feature/mochi-cuteness-test-lab` | Selected Kiki work retained by #44; audit remaining tests/scripts/Lab files. |
| #40 | `feature/mochi-little-world-cast-preview` | No ahead commits; cast preview carried into #42. |
| #43 | `feature/goal-28-kiki-voice-on-rn-plus-invasions` | Same branch as merged #41 but current head contains later unmerged commit; inspect post-#41 work. |

Closed-unmerged does not mean discarded; follow-up PRs may retain selected work. Equally, partial retention does not prove every branch path was retained.

## 6. Prior Agent 5 draft

A preliminary map exists on branch `docs/agent-5-in-app-plugin-readme` at `docs/WORKSTREAM-PRESERVATION-MAP.md` (file blob SHA `ae3852ec86a89d523c2459fafcda9635eb31ec76`). This inventory supersedes its stale counts and assignment labels. The old map reported a different branch count and misattributed some current roles; this live snapshot confirms the current ownership in Section 3 and **43/15/1** compare totals. Keep the old branch until this replacement is accepted and the branch's one document is accounted for.

## 7. Rules before cleanup

1. Do not delete branches in this stage. This is a metadata/path inventory, not yet a line-by-line or binary-hash equivalence audit.
2. Keep active PR branches #45–#49 until each owner reports the final head SHA, exact paths, CI/tests and unresolved gaps.
3. For each ahead branch without a fully merged PR, inspect its actual patches and file contents against main. Mark each item `retained on main`, `ported elsewhere`, `superseded`, `prototype retained separately` or `unresolved`.
4. For merged PR branches, check for commits pushed after the merged PR head. Ahead counts alone are not cleanup criteria.
5. Preserve audio/art assets, source research, third-party notices, provenance, builder scripts, test fixtures, archives and experiment notes.
6. Re-fetch the full branch list and compare immediately before cleanup. Branch heads may move.
7. Reconcile this inventory with Agent 5's charter/progress updates and Agent 1's README/control-plane record, then obtain owner approval before pruning.

## 8. Audit limits

The 59 branch heads, compare counts/path counts, main base SHA and 49-PR register were read from GitHub. This pass did not download/hash every binary, inspect every patch line, replay all historical CI, or perform physical-device acceptance. `No direct PR` means no exact branch-head mapping was found in PRs #1–#49; it does not prove the branch was unused. CI status and PR merge state do not prove runtime correctness. Preserve this uncertainty until file-level review is complete.
