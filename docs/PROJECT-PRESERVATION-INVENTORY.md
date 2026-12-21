# HomeHost — Project Preservation Inventory

**Snapshot:** 2026-12-21 live GitHub refresh  
**Repository:** `partha-0212/HomeHost`  
**Comparison base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`  
**Status:** 69-branch census, selected content-level equivalence, current PR states and CI evidence recorded. Remaining alternatives and prototypes are preserved where content, licence or device acceptance is unresolved. This is not permission to merge or delete.

## 1. Executive result

GitHub returned **69 branch refs** and **60 PRs**. The compare roll-up is **53 ahead**, **15 behind-only**, and **1 identical (`main`)**. Of the ahead refs, 16 are ahead-only and 37 are diverged. These are commit ancestry metrics, not unique-file counts.

There are **14 open PRs**: two marked ready for review (#47, #57) and 12 marked Draft (#45, #46, #48, #49, #50, #51, #52, #53, #55, #56, #59, #60). GitHub reports 37 merged and nine closed-unmerged PRs. #54 and #58 are historical temporary QA snapshots; #60 is the current temporary QA run and is explicitly not intended to merge.

**No branch has been deleted, merged, force-pushed or rewritten by Agent 5.** Agent 1 owns the root README and merger coordination. Agent 5 owns the product charter, progress log and preservation documents only. The README was not changed.

## 2. Open workstreams to retain

| PR / branch | Owner | Current disposition |
|---|---|---|
| [#45](https://github.com/partha-0212/HomeHost/pull/45) `feat/nerds-only-standalone-plugin` | Agent 3 | Signed in-app `.hhplugin` bundle, theme UIs, SDK, builder, validator and hostile archive tests. Despite the historical branch name, this is an imported extension inside HomeHost, not a separate APK. Current head `3ec245250989d062e75e0af2ccc0c1d7ade7b379`: bundle CI #50783819935 **SUCCESS**; Android CI #50783819900 **FAILURE**. The failure is the legacy assertion “Mochi Notes are folder-granted, read-only and on-demand” (194/195 checks). Keep Draft. |
| [#46](https://github.com/partha-0212/HomeHost/pull/46) `feat/games-only-core` | Agent 2 | Games-only Android core, Settings placeholder, SAF plugin import, signed archive verifier, private atomic installer/rollback, restricted WebView and native bridge. Includes the app-private React Native pet-storage module. Current head `d9fdbc4950b9d3873ecd105ffcffaf29042ec885`; Android CI #50782638905 remained **IN PROGRESS** when last checked. Earlier heads failed two rollback tests. Keep Draft; do not mark green until current CI completes. |
| [#47](https://github.com/partha-0212/HomeHost/pull/47) `agent3/nerds-only-integration-qa` | Agent 4 | Static cross-PR contract validator and acceptance document. Current head `826159c0f14d0075a62296d80573f7a99331c154`; Android CI #50784210225 **IN PROGRESS**. The preceding head `c61054b...` passed #50783545074. PR #60's pinned earlier source snapshot passed its separate static contract; not current-head Android acceptance. |
| [#48](https://github.com/partha-0212/HomeHost/pull/48) `docs/nerds-only-bundle-direction` | Agent 5 | Product charter, progress, 69-branch register and preservation inventory. This PR owns documentation only; no README edits. |
| [#49](https://github.com/partha-0212/HomeHost/pull/49) `merger/agent-1-control-plane` | Agent 1 | Root `README.md` and merger coordination only. |
| [#50](https://github.com/partha-0212/HomeHost/pull/50) `agent8/remote-control-lab-session-lifecycle` | Agent 8 | Stops screen capture/foreground service when last controller exits; releases MediaProjection/encoder resources and requires fresh capture consent on reconnect. Dedicated lab CI passed. Prerequisite to #55/#56. |
| [#51](https://github.com/partha-0212/HomeHost/pull/51) `agent-7/goal-25-pet-interactions` | Agent 7 | Six pet-care actions, deterministic needs/mood, bounded elapsed-time progression, schema-v1 state repository and native `HomeHostPetStorage` adapter selection with memory fallback. Current head `cdf959b...`; exact-head Android CI #50782400254 **SUCCESS**. Physical process restart/restore acceptance remains NOT RUN; Goal 25 remains partial. |
| [#52](https://github.com/partha-0212/HomeHost/pull/52) `agent-9/remote-access-foundation` | Agent 9 | Capability policy, P-256 cross-platform signing, fail-closed authorisation/replay guards, crash-safe resumable transfers and tested TURN Worker source. Current head `73cb4fa2f19b82a282ec84408619e3e8e59ee704`; Remote Access Foundation #50784347311 and Android CI #50784347764 were **QUEUED**. Worker deployment, production DataChannel integration and physical network acceptance NOT RUN. Keep Draft. |
| [#53](https://github.com/partha-0212/HomeHost/pull/53) `feat/agent-10-nexus-browser-portal` | Agent 10 | Mobile-first NEXUS console, Firebase path/rule tests, strict data normalization, session epochs and cleanup, PR-safe Pages validation. Current head `58add73257c3c38cea7835ac2377e5988a067fc6`; Pages #50784250817 and Android #50784250829 were both **IN PROGRESS**. Earlier Pages run #50783930185 passed on the preceding head. Real Firebase/CSP/RTC tests NOT RUN. Keep Draft. |
| [#55](https://github.com/partha-0212/HomeHost/pull/55) `agent8/rc-lab-00-encoder-feasibility` | Agent 8 | Stacked on #50. Pins WebRTC SDK/source, documents stock hardware encoder 30-FPS rate-allocation limit and ignored capture FPS argument; adds pre-login device codec inventory. CI passed; actual target-device codec reports/benchmarks NOT RUN. |
| [#56](https://github.com/partha-0212/HomeHost/pull/56) `agent8/rc-lab-01-host-controller-discovery` | Agent 8 | Stacked on #55. Explicit Host Mode, authenticated device availability, gated request listener, re-check before session creation. CI passed; physical two-phone acceptance NOT RUN. |
| [#57](https://github.com/partha-0212/HomeHost/pull/57) `agent-6-game-resource-qa` | Agent 6 | Six-game specification/resource/audio reconciliation, stronger validator, 16 offline tests, dedicated Python-only CI and physical-device QA sheet. Exact-head resource/spec validation #50782110878 and Android CI #50782110566 both **SUCCESS**. All physical cases remain NOT RUN. Ready for review. |
| [#59](https://github.com/partha-0212/HomeHost/pull/59) `agent8/rc-lab-02-data-only-webrtc` | Agent 8 | Stacked on #56. Adds a data-only WebRTC probe in an isolated session namespace: offer/answer/trickle ICE, ordered data channel ping/pong RTT, separate STUN-only/TURN-only policies, bounded approval/negotiation/recovery and a per-host lease. No MediaProjection, capture service or Accessibility permission is used by this probe. Current head `abfb0c888c311928f171fe5ab7f38a96686ae834`; lab Android CI #50784247898 **IN PROGRESS**. Direct P2P and TURN relay on both phones are NOT RUN. PR creation does not equal owner GO; do not merge or proceed to another RC-LAB goal without explicit owner authorization. |
| [#60](https://github.com/partha-0212/HomeHost/pull/60) | Agent 4 / temporary QA | Disposable exact-source combined Nerds Only validator/negative-control harness. Current head `bf6bd956fb03bacfef657bd8ebb9576583aea722` pinned PR #45 `3ec245...`, #46 `d9fdbc...`, #47 `c61054...` at its creation. Its static contract run #50784302916 passed **230/230**, and all three intentionally incomplete/legacy snapshots failed at their expected boundary. Plugin Bundle CI #50784302479 and Android CI #50784302569 were QUEUED. It is not intended to merge. PR #47 has since advanced again, so this QA snapshot is not proof of the newest PR #47 head. |

## 3. Latest source boundaries on `main`

- **Six native games:** 4096, Maze, Tetris, Snake, Sudoku and Minesweeper engines/screens/stores/JVM tests are already in the current Android app tree. Curated runtime OGG effects and six soundtracks are distinct from the original 70-WAV source archive and 15 reference extracts.
- **Mochi/cast:** home presence, invitations/game sessions, seven-character cast and React Native Little World host/preview are integrated. Goal 25 remains partial in Agent 7's unmerged PR.
- **Kiki voice:** main contains offline, pre-generated OGG playback/scheduling for the Lab flavour. This is not live TTS/LLM/STT. Post-#41 RN Kiki code in closed-unmerged #43 remains a distinct alternative requiring review.
- **Nerds Only:** main still includes the previous embedded modules/gate. #45/#46 pivot to an imported signed plugin; it is not shipped until joint acceptance.
- **Remote Control Lab:** separate prototype app/workflow on main; not production HomeHost control. #50–#59 are staged lab work, while physical acceptance remains pending.
- **Remote access:** `remote-access/**` has isolated source/protocol/crypto/transfer/Worker primitives; production receiver integration and Worker deployment are not done.
- **Third-phone portal:** existing client in `web/**`; #53 hardens it but does not establish live Firebase/CSP/WebRTC acceptance.

## 4. Verified content-level dispositions

| Work item | Evidence | Disposition |
|---|---|---|
| Original 70-WAV `SFX-Library-CC0.zip` | Git blob SHA `567162445af61ede04ab8c46cfa5b0da2dc8ac63` matches main and old audio branch. | Exact binary retained on main; no duplicate copy needed. |
| Four icon vectors from `fix/recognisable-game-tile-art` | 4096 `0da65743995790f86fe76cb759442ae48a932557`; Maze `130dce974035685be22044c11f88db4bbd015523`; Minesweeper `5efb9fc1cae443e3b3c4f174d00cffbb17908938`; Sudoku `6b19ca65af0487423a016514267f5ec61ef95816`. Branch/main blobs match. | Selected icons retained on main. |
| `DurableCommunicationStore.java` from remote-access-v2 | Blob SHA `1e68ba435c6413a7a1170c33b5e0f5a06975133e` is in main at `remote-access/prototypes/DurableCommunicationStore.java`. | Retained as explicitly unintegrated prototype, not production sync. |
| Remote Control Lab lifecycle | Main service SHA `bbfb5f88e8fb6289fb14c3c338509c9355333778`; PR #50 SHA `1207cf0598dfc043255989d5bd276539df1d600e`. | Real unmerged stop-after-last-controller fix. |
| Old PR #26 remote-access review | Six inspected core blobs (policy, trust store, handshake, resumable sender, Worker entry, threat model) match main; README and receipt differ. | Most core retained; do not merge the old whole-branch snapshot. |
| Old Sudoku/Minesweeper drafts | Main includes current six-game engines/screens/stores/tests; both old draft refs point to the same historic head `b075b70...`. | Do not replace current source with those older snapshots. |

### Residual unmerged work

- **#28 community audio:** non-identical WAV/OGG/music blobs, manifests and research. Preserve pending provenance, licensing and quality review; do not bulk-replace the curated runtime set.
- **#39 Mochi Cuteness Lab:** previous review found 23 different blobs on paths that exist in main. Review residual code/scripts/tests before marking all superseded.
- **#43 Goal 28:** one post-#41 commit with RN Kiki controller/cadence/tests/docs/build script not verified on main; keep.
- **#26 remote-access review:** README/receipt differ; #52 is the newer active hardening line.
- **#54 and #58:** older temporary QA branches, closed/unmerged. #54's static check was 183/183; #58 was intermediate combined QA.
- **#60:** latest temporary QA; 230/230 on its pinned sources but not the newest #47 branch head. Keep only as audit evidence, then close under Agent 4's instructions.

## 5. Closed-unmerged PRs

| PR | Branch | Finding |
|---:|---|---|
| #26 | `feature/remote-access-foundation-review` | Most checked primitives now match main; README and receipt differ. |
| #28 | `chore/community-audio-refresh` | Alternate assets/research remain unresolved. |
| #33 | `fix/recognisable-game-tile-art` | Four intended icon blobs match main. |
| #38 | `feature/mochi-character-cast-dialogue` | Zero commits ahead; follow-up #42 merged. |
| #39 | `feature/mochi-cuteness-test-lab` | Some later Lab content retained, residual diffs unresolved. |
| #40 | `feature/mochi-little-world-cast-preview` | Zero commits ahead; follow-up #42 merged. |
| #43 | `feature/goal-28-kiki-voice-on-rn-plus-invasions` | Post-#41 RN voice work remains distinct. |
| #54 | `qa/nerds-only-combined-validation` | Old temporary QA; 183/183 on pinned source snapshot. |
| #58 | `qa/nerds-only-combined-validation` | Intermediate temporary QA; closed/unmerged after #60 superseded it. |

## 6. CI snapshot and acceptance limits

- **#45:** exact head #50783819900 Android CI FAILED on the legacy Mochi Notes assertion (194/195); bundle CI #50783819935 SUCCESS.
- **#46:** Android CI #50782638905 IN PROGRESS at last check.
- **#47:** exact latest head #50784210225 IN PROGRESS; preceding head #50783545074 SUCCESS.
- **#51:** exact-head Android CI #50782400254 SUCCESS; physical restart/restore NOT RUN.
- **#52:** exact latest head `73cb4fa...` Foundation CI #50784347311 and Android CI #50784347764 QUEUED.
- **#53:** exact latest head `58add732...` Pages #50784250817 and Android #50784250829 IN PROGRESS.
- **#55/#56:** dedicated lab CI passed; real device codec inventory and two-phone acceptance NOT RUN.
- **#57:** resource/spec #50782110878 and Android #50782110566 SUCCESS; physical QA NOT RUN.
- **#59:** lab Android CI #50784247898 IN PROGRESS; direct P2P/TURN test on devices NOT RUN.
- **#60:** static validator #50784302916 SUCCESS with 230/230 checks and three expected negative-control rejections; bundle #50784302479 and Android #50784302569 QUEUED.
- **Physical devices:** Galaxy M06 5G and original Redmi Pad acceptance remains NOT RUN. No production Worker/Pages deployment, Firebase rules deployment or release signing is claimed.

## 7. Before merge or cleanup

1. Do not merge/delete based on ahead/behind counts, file names or closed-PR status alone.
2. Keep PR dependencies intact: #50 → #55 → #56 → #59. The data-only probe remains distinct from screen capture.
3. Keep #60 temporary; do not merge it. Close after its queued checks are recorded.
4. Resolve #45's legacy Notes assertion and let #46/#47/#52/#53 current-head CI finish before human merge review.
5. Preserve #28 audio alternatives, #39 Lab diffs and #43 RN Kiki work until focused content/licence review.
6. Do not extend RC-LAB beyond #59 without explicit owner GO.
7. Agent 1/owner coordinates merges and branch deletion. Agent 5 records evidence; no cleanup performed here.

## 8. Audit limitations

This snapshot verifies all 69 branch refs, 60 PR states, exact head SHAs and the comparisons in the branch register, selected Git blob equivalence, current CI metadata and selected job logs. It is not a line-by-line audit of every changed source file or a byte-for-byte comparison of every binary across all refs. CI results are SHA-specific; subsequent commits invalidate earlier green status as current-head proof. No branch was deleted, no implementation merged and no physical device tested by Agent 5.
