# HomeHost — Complete Branch-Head Register

**Snapshot:** 2026-12-21 live GitHub refresh  
**Comparison base:** `main` = `b540d092ff689cc877a6120f72238e9239523a39`

`A/B/P` = commits ahead / behind / compare-endpoint changed paths. Full SHAs are exact branch heads read from GitHub. Paths are not a count of unique files. See `PROJECT-PRESERVATION-INVENTORY.md` for triage and limitations.

## Complete branch-head register

`A/B/P` = commits ahead / commits behind / changed paths returned by `main...branch`. Every SHA is the exact branch head read from GitHub. All comparisons used the base `main` SHA shown above.

| # | Branch | Head SHA | A/B/P | PR / state |
|---:|---|---|---:|---|
| 1 | `agent3/nerds-only-integration-qa` | `376a44924b9e81aaf67e8ca64ad48e6660a32058` | 9/0/2 | #47 draft |
| 2 | `audio-integration-through-goal07` | `ff101b7b4623ddd5f481db0f23b3aaf96df16ad6` | 0/320/0 | #20 merged |
| 3 | `chore/community-audio-refresh` | `1c1b43e019df95208c52061c53bfee2e9383d9d6` | 4/212/47 | #28 closed-unmerged |
| 4 | `chore/consolidate-all-workstreams` | `ead0c41076ddc5f77f8da2779e816b9f41a03e3a` | 0/2/0 | #44 merged |
| 5 | `chore/fix-existing-code-audit` | `8c0f435da9977d1c2a0c57dc74237f79f3dfaa82` | 6/328/6 | #18 merged |
| 6 | `chore/stage-remaining-game-resources` | `a4ae9b2bf7cff39a27af882aadbb61517d4479c2` | 4/329/33 | #17 merged |
| 7 | `docs/agent-5-in-app-plugin-readme` | `18e1ee54d66af52d8e9226472449ddd91b994de3` | 3/0/1 | No PR; old preservation-map draft |
| 8 | `docs/nerds-only-bundle-direction` | `cacbf0582e1d222d834a7475cf123dbc10772fa5` | 5/0/2 | #48 draft; Agent 5 |
| 9 | `experiment/remote-control-lab` | `9e171d1842f61cd7653f6f867d9f96b50d6d1519` | 40/122/16 | No PR; isolated prototype |
| 10 | `feat/games-only-core` | `932ddb1561b3a2b0532afdf4ef192304509911af` | 24/0/16 | #46 draft; Agent 2 |
| 11 | `feat/nerds-only-standalone-plugin` | `3e1dfae90458f108f1943d6ab82daf4f24209350` | 83/0/15 | #45 draft; Agent 3; branch name stale |
| 12 | `feature/audio-asset-library` | `bb0f16cc26f5d37c07b0e3f621feb310ba8b8d3f` | 3/330/10 | #16 merged |
| 13 | `feature/complete-arcade-layer` | `b075b70b6493879fbe58362fe8fbe7d65f66cc3a` | 32/314/14 | No direct PR; Sudoku/Minesweeper line |
| 14 | `feature/complete-arcade-layer-current-main` | `3d97405ad585bb6e9a41e3a1fa1cc9831bf90ee6` | 0/254/0 | No direct PR |
| 15 | `feature/device-status-contract` | `8a8cce1ce59392e1e990372bc881b717aaf4e16f` | 0/141/0 | #30 merged |
| 16 | `feature/first-run-device-setup` | `4c876e2b489ee5e4ffe791033545236a3242765e` | 4/129/9 | #34 merged |
| 17 | `feature/goal-08-tetris` | `70e0e5762b5242dddf200c57b526db74f9e5c141` | 3/315/16 | #22 merged |
| 18 | `feature/goal-09-snake` | `130c5de3b838f439ff4453da31a56143da5aa4dd` | 4/314/22 | #23 merged |
| 19 | `feature/goal-23-rn-little-world-host` | `a21a7c51542344ee16889a2400c590a28d7a14a2` | 0/108/0 | #36 merged |
| 20 | `feature/goal-24-mochi-home-presence` | `d1b26f721fb2681f6b6d24c7d6e81948ee1a24e4` | 0/111/0 | #35 merged |
| 21 | `feature/goal-26-mochi-game-invasions` | `8f8f70bbc01e7fa9f516bd2d3fad26c0c1c649c0` | 0/105/0 | #37 merged |
| 22 | `feature/goal-27-mochi-voice-lines` | `8f8f70bbc01e7fa9f516bd2d3fad26c0c1c649c0` | 0/105/0 | No direct PR; same SHA as #21 |
| 23 | `feature/goal-28-kiki-voice-on-rn-plus-invasions` | `45188da2fe1aed20da463abc9182763219492b15` | 1/101/14 | #41 merged earlier; #43 closed-unmerged at current head |
| 24 | `feature/jarvis-theme` | `8fc13357caa388dbf12a8f9587fbff5810786008` | 0/283/0 | #29 merged |
| 25 | `feature/mochi-character-cast-dialogue` | `35ca93937f40182f380076419212f90f6363a6d2` | 0/77/0 | #38 closed-unmerged; later #42 integration |
| 26 | `feature/mochi-character-cast-integration` | `69a122a0e2249f871da3d2e07dc6c1e00fb60026` | 0/42/0 | #42 merged |
| 27 | `feature/mochi-cross-game-companion` | `069905e4f93a0f6c743554f6a212c9d9a4f15969` | 15/338/21 | #13 merged |
| 28 | `feature/mochi-cute-theme` | `25b5d414cf420ae723ede0dfbe4bab4074a1ba5c` | 0/293/0 | #27 merged |
| 29 | `feature/mochi-cuteness-test-lab` | `3ddeea3c4c7da9849bce73b7724f867a4d299ebd` | 53/77/21 | #39 closed-unmerged; some work in #44 |
| 30 | `feature/mochi-final-look-pause-800ms` | `ae35085b528c6a2788de07379839b376bbaab39b` | 2/340/6 | #12 merged |
| 31 | `feature/mochi-little-world-cast-preview` | `81870088ac28a0cc4f835e06124346db98003e78` | 0/98/0 | #40 closed-unmerged; later #42 integration |
| 32 | `feature/mochi-number-garden-startup-v2` | `46e46d60266108e38e9222e82768f36c6c2d3379` | 3/341/14 | #11 merged |
| 33 | `feature/mochi-random-welcome` | `b3a89e8c08d47ae4556052f4cb899f474a8a48ae` | 15/349/10 | #7 merged |
| 34 | `feature/mochi-welcome-five-second-reveal` | `985bdf677816c81e00279ff6fb760a47fa9504c5` | 5/345/7 | #9 merged |
| 35 | `feature/mochi-welcome-timing` | `ce6a4a0df19abf132fb8b6d201f71edbd446034f` | 4/348/4 | #8 merged |
| 36 | `feature/nerds-only-access-gate` | `1ba7276375a4d5be161d1c8df594a7aee4e1e915` | 0/296/0 | #25 merged |
| 37 | `feature/premium-arcade-touch-ui` | `f4caeb8285ff59a91d89f78c2e67995fe14e14ce` | 4/334/15 | #15 merged |
| 38 | `feature/remote-access-foundation` | `1e36041cd996f8fe25fde1a8ceefcf3e7df73295` | 27/313/20 | No direct PR; foundation branch |
| 39 | `feature/remote-access-foundation-review` | `bfee2ee2d2842dbe8e590f33dec678448b730c9f` | 152/254/54 | #26 closed-unmerged; security workstream |
| 40 | `feature/remote-access-foundation-v2` | `5ee74f52bfc53fd48d301fdfd1bd912214c0e6fc` | 1/204/1 | No PR; DurableCommunicationStore prototype |
| 41 | `feature/theme-ui-audio-feedback` | `bbf9cf9daf75d280d9a460e2a80bdb6331e9b513` | 4/135/22 | #32 merged |
| 42 | `feature/value-aware-arcade-audio` | `7b2c982611f2d5c41377419f9f7e2b4a947402f3` | 6/319/30 | #21 merged |
| 43 | `fix/arcade-step1-closeout` | `dc3677c493143f5996567275a4960af2ec5c9483` | 3/199/6 | #31 merged |
| 44 | `fix/mochi-companion-accessibility-layout` | `67ba11cd45daef2b7f9ab34cff8f7df2205480e0` | 2/336/2 | #14 merged |
| 45 | `fix/recognisable-game-tile-art` | `7d0d7b4fb9cf6099e7254294fb3e7c8fd80c6f0e` | 1/135/4 | #33 closed-unmerged; selected art in #44 |
| 46 | `goal-02-arcade-system` | `e739c1aaa1d2e7c456251c0f355efb8f12e692b4` | 40/359/13 | #2 merged |
| 47 | `goal-03-mascot-home` | `206849e6cb20a610433544ac68b6afa78816c362` | 2/357/6 | #3 merged |
| 48 | `goal-04-arcade-shell` | `4e2ba91bb8583119d025f4a4a85465d071fdacc6` | 2/355/24 | #4 merged |
| 49 | `goal-04-component-kit-refinement` | `3f2087fd36279b5be563057bd82138d7eb47b21a` | 2/353/5 | #5 merged |
| 50 | `goal-05-settings-and-arcade-character` | `b8762207efc2ae8fa51d465e3925928f9f3c717a` | 2/351/26 | #6 merged |
| 51 | `goal-06-4096` | `3b543e653c8d49d09ffef160ad164ee186f143c0` | 6/343/12 | #10 merged |
| 52 | `goal-07-amaze-arrow-escape` | `02a7510b3b0e0812954c7df7f0ac85b3aa487721` | 18/327/13 | #19 merged |
| 53 | `goal-08-tetris-progressive-audio` | `1119be2f007d66298b7c9faa4ed36c3e05ef6ed9` | 1/319/1 | No PR; validator change |
| 54 | `goal-10-11-sudoku-minesweeper-drafts` | `b075b70b6493879fbe58362fe8fbe7d65f66cc3a` | 32/314/14 | No direct PR; game draft line |
| 55 | `merger/agent-1-control-plane` | `07336a474815679f67ed3b0d919e94b681f1a606` | 8/0/1 | #49 draft; Agent 1 |
| 56 | `mochi-hub-foundation` | `dcba06f6566d9b65bddeab0ce2714f32fc423f2c` | 10/368/38 | #1 merged; source-first foundation |
| 57 | `prototype/remote-control-lab` | `59130f949e246264d0003250bbd4559b2ff1775a` | 1/122/1 | No PR; prototype README |
| 58 | `research/nerds-only-theme-resource-reserve` | `479fe7e8ca69a761bc6484ca83663e5cbeb67143` | 0/311/0 | #24 merged |
| 59 | `main` | `b540d092ff689cc877a6120f72238e9239523a39` | 0/0/0 | Baseline |

