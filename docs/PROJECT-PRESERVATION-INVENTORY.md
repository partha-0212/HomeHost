# HomeHost — Project Preservation Inventory

**Snapshot:** 2026-12-21 live GitHub refresh  
**Repository:** `partha-0212/HomeHost`  
**Comparison base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** Branch census and selected content-equivalence review updated. Unmerged alternatives remain where content, licensing or physical acceptance is unresolved. This is not permission to merge or delete branches.

## 1. Executive result

GitHub returned **68 branch refs** and **58 pull requests**. The branch comparison roll-up is **52 ahead**, **15 behind-only**, and **1 identical (`main`)**. Of the ahead refs, 15 are ahead-only and 37 are diverged. These are ancestry counts, not counts of unique or missing files.

There are **13 open PRs**: four marked ready for review (#47, #52, #53, #57) and nine marked Draft (#45, #46, #48, #49, #50, #51, #55, #56, #58). GitHub reports 37 merged and eight closed-unmerged PRs. PR #54 is closed/unmerged and retained as historical test evidence; PR #58 is a newer temporary QA PR still open and explicitly not intended to merge.

**No branch has been deleted, merged, force-pushed or rewritten by Agent 5.** Agent 1 owns the root README and coordination. Agent 5 owns the product charter, progress record and preservation documents only; no README edit is included here.

## 2. Active workstreams to retain

| PR / branch | Owner | Current disposition |
|---|---|---|
| [#45](https://github.com/partha-0212/HomeHost/pull/45) `feat/nerds-only-standalone-plugin` | Agent 3 | Signed in-app `.hhplugin` bundle, J.A.R.V.I.S./Mochi bundle UI, SDK, builder, validator and hostile-archive tests. Despite the historical branch name, the selected architecture is an imported extension inside HomeHost, not a separate APK. The latest branch-list head is `4fc2265ddbd0a585e878d542822ad93161190eac`. The latest confirmed Android failure we inspected was on a preceding head (`b7932df...`) for one legacy Mochi Notes source assertion; bundle CI passed on that preceding head. No confirmed CI result for the latest `4fc226...` SHA. Keep Draft. |
| [#46](https://github.com/partha-0212/HomeHost/pull/46) `feat/games-only-core` | Agent 2 | Android games-only host, Settings placeholder, SAF import, signature/archive verification, private atomic plugin install/rollback, restricted WebView and native bridge. It also adds a narrow app-private React Native pet-storage bridge. Latest branch-list head `d9fdbc4950b9d3873ecd105ffcffaf29042ec885`; Android CI run #50782638905 was **in progress** at that head when checked. An older head failed two `PluginBundleStore` rollback tests. Keep Draft and do not mark green until latest run completes. |
| [#47](https://github.com/partha-0212/HomeHost/pull/47) `agent3/nerds-only-integration-qa` | Agent 4 | Static cross-PR contract validator and acceptance document. Earlier combined test PR #54 passed 183/183 on its pinned source snapshot; PR #58 is a new combined snapshot and negative-control run currently queued/in progress. Latest branch-list head `c61054b9...`; the last confirmed Android success was on the preceding head `f2d1f6d...`. Static checks do not prove runtime crypto, WebView instrumentation, signing or device acceptance. Keep. |
| [#48](https://github.com/partha-0212/HomeHost/pull/48) `docs/nerds-only-bundle-direction` | Agent 5 | Product charter, chronological progress record, full branch register and content-level preservation inventory. No README edits. |
| [#49](https://github.com/partha-0212/HomeHost/pull/49) `merger/agent-1-control-plane` | Agent 1 | Root `README.md` and merger coordination only. No other agent edits this path. |
| [#50](https://github.com/partha-0212/HomeHost/pull/50) `agent8/remote-control-lab-session-lifecycle` | Agent 8 | Stops screen capture/foreground service when last controller exits; releases MediaProjection/encoder resources and requires fresh Android capture consent on reconnect. Dedicated lab CI passed. It is the prerequisite for #55/#56. |
| [#51](https://github.com/partha-0212/HomeHost/pull/51) `agent-7/goal-25-pet-interactions` | Agent 7 | Six pet-care actions, deterministic needs/mood, bounded elapsed-time progression, versioned JS persistence contract and corruption/future-version tests. Latest head `cdf959b...` now includes selection/wiring for `NativeModules.HomeHostPetStorage` with a memory fallback when native storage is unavailable. Exact-head Android CI #50782400254 **SUCCESS**; physical relaunch/restore on both target devices NOT RUN. Goal 25 remains partial/unaccepted. |
| [#52](https://github.com/partha-0212/HomeHost/pull/52) `agent-9/remote-access-foundation` | Agent 9 | Capability policy, P-256 cross-platform signing, replay/fail-closed authorisation, crash-safe resumable transfers and Worker tests. Latest branch-list head `f49bda9...`; the latest run IDs checked were still in progress/queued on the preceding `745338...` head. No completed CI is confirmed for the latest listed head. Production DataChannel integration, Worker deployment/secrets and physical network acceptance remain NOT RUN. |
| [#53](https://github.com/partha-0212/HomeHost/pull/53) `feat/agent-10-nexus-browser-portal` | Agent 10 | Mobile-first NEXUS portal, Firebase path and rule tests, strict payload normalisation, session epochs, cleanup and PR-safe Pages validation. Latest Pages run #50783047834 **SUCCESS**; Android run #50783047959 was **in progress** on the listed head. Live Firebase/CSP/RTC and physical device acceptance remain NOT RUN. |
| [#55](https://github.com/partha-0212/HomeHost/pull/55) `agent8/rc-lab-00-encoder-feasibility` | Agent 8 | Stacked on #50. Pins WebRTC SDK/source, documents the stock hardware encoder rate-allocation clamp at 30 FPS and ignored `ScreenCapturerAndroid.startCapture()` frame-rate parameter; adds pre-login codec inventory. CI passed; neither target phone's codec report/benchmark has been collected. |
| [#56](https://github.com/partha-0212/HomeHost/pull/56) `agent8/rc-lab-01-host-controller-discovery` | Agent 8 | Stacked on #55. Adds explicit Host Mode, authenticated availability, gated incoming-request listener and re-check before session creation. CI passed; actual two-phone host/controller/consent/reconnect tests NOT RUN. |
| [#57](https://github.com/partha-0212/HomeHost/pull/57) `agent-6-game-resource-qa` | Agent 6 | Six-game spec/resource/audio reconciliation, stronger asset validator, 16 offline tests, dedicated Python-only game-layer CI, and physical device test sheet. Exact-head resource/spec workflow #50782110878 and Android CI #50782110566 both **SUCCESS**. Every physical case remains NOT RUN. Ready for review; no Android source/workflow ownership was crossed. |
| [#58](https://github.com/partha-0212/HomeHost/pull/58) | Agent 4 / temporary QA | Disposable combined static contract and negative-control harness pinned to exact earlier PR heads #45 `b7932df...`, #46 `d9fdbc4...`, #47 `f2d1f6d...`. It is explicitly not intended to merge. Current QA workflow is queued, plugin CI and Android CI in progress; no result yet. Do not treat as a product branch. |

### Agent 8 — additional unapproved branch to preserve and pause

`agent8/rc-lab-02-data-only-webrtc` currently exists at `6de00d53e906a7ea32cc52ecb5a3563cd3fa4ff4`. It has **37 commits ahead of main**; compared with the #56 base it is **10 commits ahead** and changes six paths, including a new `RemoteLabDataProbeActivity`, a data-only probe protocol and tests. It has no PR and no CI run was returned. Agent 1 explicitly reported that this branch began without owner GO and instructed Agent 8 to pause. Preserve the exact branch snapshot unchanged; do not approve, merge, expand or delete it unless the owner explicitly authorises that next stage. This does not change the agreed one-goal-at-a-time rule.

## 3. Current source baseline on `main`

Source presence is not physical acceptance:

- **Six native games:** 4096, Maze, Tetris, Snake, Sudoku and Minesweeper engines/screens/stores/JVM tests are in the current Android app tree. The curated runtime OGG SFX and six soundtrack set are distinct from the original 70-WAV source archive and 15 reference extracts.
- **Mochi/cast:** home presence, invitations/game sessions, seven-character cast and React Native Little World host/preview are integrated. Goal 25 needs/actions are still in Agent 7's unmerged PR.
- **Kiki voice:** main contains offline, pre-generated OGG playback/scheduling for the Lab flavour. This is not live TTS/LLM/STT. The older post-#41 RN Kiki work in closed-unmerged PR #43 remains a distinct alternative requiring focused review.
- **Nerds Only:** main still has the previous embedded theme modules/gate. PRs #45/#46 are an in-app imported-plugin delivery pivot; until joint acceptance, imported-plugin delivery is not shipped.
- **Remote Control Lab:** a separate prototype app/workflow exists on main. It is not production HomeHost remote control. PRs #50–#56 are staged lab work; #57 only has source QA, not device acceptance.
- **Remote access:** `remote-access/**` stores isolated source/protocol/crypto/transfer/Worker primitives. No production receiver/DataChannel integration, Worker deployment or real network acceptance is claimed.
- **Third-phone browser portal:** `web/**` contains the existing client. PR #53 hardens it but does not establish live Firebase/CSP/WebRTC acceptance.

## 4. Verified content-level dispositions

| Work item | Verified evidence | Disposition |
|---|---|---|
| Original 70-WAV `SFX-Library-CC0.zip` from `feature/audio-asset-library` | Git blob SHA `567162445af61ede04ab8c46cfa5b0da2dc8ac63` matches on that branch and main. | Exact binary already retained in main; do not duplicate the archive. |
| Four vector icons from `fix/recognisable-game-tile-art` | 4096 `0da65743995790f86fe76cb759442ae48a932557`; Maze `130dce974035685be22044c11f88db4bbd015523`; Minesweeper `5efb9fc1cae443e3b3c4f174d00cffbb17908938`; Sudoku `6b19ca65af0487423a016514267f5ec61ef95816`. Branch and main blobs match. | Icon art already retained in main. This says nothing about unrelated docs/validator edits on the old branch. |
| `DurableCommunicationStore.java` from `feature/remote-access-foundation-v2` | Blob SHA `1e68ba435c6413a7a1170c33b5e0f5a06975133e` exists in main at `remote-access/prototypes/DurableCommunicationStore.java`. | Exact source retained as a prototype only; not compiled into production app and not proof durable sync shipped. |
| Remote Control Lab lifecycle | Main `ScreenShareService.java` SHA `bbfb5f88e8fb6289fb14c3c338509c9355333778`; PR #50 revision SHA `1207cf0598dfc043255989d5bd276539df1d600e`. | Genuine unmerged last-controller teardown change. Keep #50 as prerequisite to #55/#56. |
| Old PR #26 remote-access review branch | Six inspected core blobs (policy, trust store, handshake, resumable sender, Worker index, threat model) match main; `remote-access/README.md` and `FileTransferReceipt.java` differ. | Much of the core is already retained; do not merge the complete old snapshot. Review residual docs/receipt separately. |
| Old Sudoku/Minesweeper drafts | Current main contains complete six-game engines/screens/stores/tests. The two old draft refs share the same historical head SHA `b075b70...`. | Do not overwrite current game implementation with the historical draft snapshot. Preserve non-code research/docs pending review. |

### Residual unmerged work not yet reconciled

- **#28 / community audio:** different WAV/OGG/music blobs and research/manifests remain. Preserve until provenance, licensing, technical quality and manifest alignment are compared. Do not bulk-replace the curated six-game runtime library.
- **#39 / Mochi Cuteness Lab:** all audited paths exist on main but 23 existing file blobs differed in the earlier compare. #44 selected later Lab/Kiki code, but residual scripts/tests/source should be reviewed at line-level before declaring superseded.
- **#43 / Goal 28:** one post-#41 commit, with RN Kiki controller/cadence/test/docs/build-script files not verified in main. Keep for separate review; earlier #41 merge does not cover later commit.
- **#26 / remote-access review:** some source matches main; README and receipt still differed. #52 is the current hardening line, not a reason to blindly merge old PR #26.
- **#54 / old QA:** closed/unmerged; static combined contract run #50764507759 passed 183/183 on its pinned source snapshot. It remains historical evidence.
- **#58 / current temporary QA:** open and queued/in progress on its pinned PR #45/#46/#47 snapshots. It is a disposable QA harness, not intended for merge.
- **RC-LAB-02:** unapproved branch, preserve and pause as above.
- **Agent 5 old preservation-map branch:** `docs/agent-5-in-app-plugin-readme` remains a historical draft; this updated inventory supersedes it.

## 5. Closed-unmerged PR disposition

| PR | Branch | Finding |
|---:|---|---|
| #26 | `feature/remote-access-foundation-review` | Most inspected primitives match main; README and receipt differ. |
| #28 | `chore/community-audio-refresh` | Alternate non-identical assets/research; retain pending licensing/provenance review. |
| #33 | `fix/recognisable-game-tile-art` | Four intended game icon files match main exactly. |
| #38 | `feature/mochi-character-cast-dialogue` | Zero commits ahead; seven-character integration followed in #42. |
| #39 | `feature/mochi-cuteness-test-lab` | Partial later Lab content retained in #44; residual file differences not fully reconciled. |
| #40 | `feature/mochi-little-world-cast-preview` | Zero commits ahead; cast integration followed in #42. |
| #43 | `feature/goal-28-kiki-voice-on-rn-plus-invasions` | Later one-commit RN Kiki work remains distinct from earlier #41 merge. |
| #54 | `qa/nerds-only-combined-validation` | Old temporary combined QA, closed/unmerged; run #50764507759 passed 183/183. |

## 6. Branches requiring particular caution

- **Stacked lab work:** #50 → #55 → #56. Keep base dependencies intact.
- **Unapproved RC-LAB-02:** no PR/CI; pause pending owner GO.
- **Nerds Only host/bundle:** #45/#46 must pass current-head CI and cross-PR/runtime gates before merge. The latest known #46 CI is in progress; #45's latest confirmed failure is from a preceding head.
- **Agent 7 persistence:** latest branch wires a native adapter and has exact-head Android CI passed, but physical process restart/restore remains NOT RUN.
- **Agent 9/10 latest heads:** new commits were pushed after previously recorded successful runs. Current latest heads have in-progress/queued CI; don't carry over older green statuses.

## 7. CI and verification record (exact-head scope)

- **#45:** latest confirmed bundle CI #50782246744 SUCCESS and Android CI #50782246752 FAILURE on preceding head `b7932df...`; one legacy Notes assertion (194/195) failed. Current branch-list head `4fc2265...` has no confirmed run in this audit.
- **#46:** current branch head `d9fdbc4...`; Android CI #50782638905 IN PROGRESS when checked. An older head failed two plugin-store activation/rollback tests with IOExceptions. Do not mark green until current run concludes.
- **#47:** run #50782819796 SUCCESS on preceding head `f2d1f6...`; current branch-list head `c61054b...` was not yet confirmed green.
- **#48:** documentation-only branch; no production/runtime test is claimed.
- **#50:** Remote Control Lab CI #50756406299 SUCCESS.
- **#51:** exact-head Android CI #50782400254 SUCCESS; validators and Standard/Mochi Lab build tasks passed. Physical-device relaunch/restore NOT RUN.
- **#52:** current branch-list head `f49bda9...`; latest checked Remote Access Foundation run #50783282383 was IN PROGRESS and Android CI #50783282440 QUEUED on preceding head `745338...`. Do not claim current-head green.
- **#53:** latest Pages validation #50783047834 SUCCESS; Android CI #50783047959 IN PROGRESS on the current branch-list head.
- **#55/#56:** dedicated Remote Control Lab CI #50762955195 / #50764884821 SUCCESS. No device codec reports or two-phone acceptance run.
- **#57:** exact-head resource/spec validation #50782110878 SUCCESS and Android CI #50782110566 SUCCESS. Physical QA sheet remains NOT RUN on both devices.
- **#58:** workflow #50783234902 QUEUED; plugin bundle CI #50783234914 and Android CI #50783234945 IN PROGRESS when checked. No result recorded.
- **#54:** old temporary contract validator #50764507759 passed 183/183; do not apply that result to #58.
- **RC-LAB-02:** no PR or CI run returned. It remains unapproved and paused.

## 8. Before any merge or cleanup

1. Do not merge/delete from ahead/behind counts or filenames alone.
2. Preserve all current open PR branches and stacked base links. Keep #58 only as temporary QA evidence, then close it after recording the result; do not merge it.
3. Confirm the exact latest CI for #45/#46/#47/#52/#53/#58 and update their ledger before merge decisions.
4. Keep #28 alternative audio, #39 residual Lab/Kiki diffs, #43 RN Kiki work, and the RC-LAB-02 snapshot until owner-approved content review.
5. Agent 8 must not continue RC-LAB-02 without explicit owner GO.
6. Physical-device acceptance for Galaxy M06 5G and original Redmi Pad is a separate owner gate.
7. Only Agent 1/owner coordinates merges and deletions; Agent 5 records evidence and does not execute cleanup.

## 9. Audit limits

This pass verified the 68 branch refs, current PR state, all exact head SHAs listed in the branch register, selected file blob equivalence, current CI metadata and selected job logs. It is not a line-by-line review of every changed file or a byte-for-byte audit of every binary across all refs. Every CI statement is tied to the exact head noted; later pushes invalidate older results for current-head acceptance. No branch was deleted, no code merged and no physical device tested by Agent 5.
