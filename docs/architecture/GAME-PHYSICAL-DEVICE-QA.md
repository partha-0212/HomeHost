# Six-game physical-device QA run sheet

**Owner:** HomeHost project owner / assigned hands-on tester  
**Scope:** Six native Soft Arcade games, game UI/accessibility, audio and device performance.  
**Target hardware:** Samsung Galaxy M06 5G and original Xiaomi Redmi Pad.  
**Current result:** **NOT RUN on both devices.** This document is a repeatable test procedure, not proof of acceptance.

## 1. How to use this run sheet

1. Create one run record for each physical device and each APK build. Do not reuse a prior result after the app commit or APK changes.
2. Install the same HomeHost commit and APK variant on both devices when comparing them. Record the exact APK SHA-256.
3. Keep each result as one of: `NOT RUN`, `PASS`, `FAIL`, `BLOCKED` or `NOT APPLICABLE`. Every PASS/FAIL must have a short observation and evidence reference.
4. A source inspection, JVM test, emulator run or screenshot does not count as physical-device acceptance. Only mark a row after reproducing it on the named device.
5. Record defects without silently changing game rules or audio selections. Route Android source defects to Agent 2; route resource/provenance defects to Agent 6; route a product/acceptance ambiguity to Agent 1 and the owner.
6. Use a disposable test profile where possible. Do not clear unrelated personal app data to make a test pass.

**Default result for every row below is NOT RUN.** Replace it only after a real device run. A device that is unavailable remains NOT RUN, not PASS.

## 2. Device and build record

Complete one copy of this table per device and per tested APK.

| Field | Samsung Galaxy M06 5G | Original Xiaomi Redmi Pad |
|---|---|---|
| Exact model / model code from device settings | NOT RECORDED | NOT RECORDED |
| Android version and API level | NOT RECORDED | NOT RECORDED |
| Build number / fingerprint | NOT RECORDED | NOT RECORDED |
| Security patch date | NOT RECORDED | NOT RECORDED |
| RAM / storage variant | NOT RECORDED | NOT RECORDED |
| Display resolution / density | NOT RECORDED | NOT RECORDED |
| Refresh-rate setting during test | NOT RECORDED | NOT RECORDED |
| System font scale | NOT RECORDED | NOT RECORDED |
| TalkBack version / state | NOT RECORDED | NOT RECORDED |
| HomeHost commit SHA installed | NOT RECORDED | NOT RECORDED |
| APK variant (for example `standardDebug`) | NOT RECORDED | NOT RECORDED |
| App version name / version code | NOT RECORDED | NOT RECORDED |
| APK SHA-256 | NOT RECORDED | NOT RECORDED |
| CI run URL for that exact SHA | NOT RECORDED | NOT RECORDED |
| Install source (CI artifact / local build) | NOT RECORDED | NOT RECORDED |
| Test date, tester and run ID | NOT RECORDED | NOT RECORDED |
| Battery at start / end | NOT RECORDED | NOT RECORDED |
| Brightness and battery-saver state | NOT RECORDED | NOT RECORDED |
| Audio route and volume setup | NOT RECORDED | NOT RECORDED |
| Notes / environmental conditions | NOT RECORDED | NOT RECORDED |

The design reference in the repository describes the M06 as the narrow 720 × 1600 phone baseline and the original Redmi Pad as a 2000 × 1200 tablet baseline. Those published display references do not replace recording the actual device values above.

## 3. Per-game launch, play, restart and save/restore

Run all four checks for every game on each device. Use the current documented control scheme and save contract; do not infer behaviour from another game.

| Test ID | Game and manual scenario | Galaxy M06 5G | Original Redmi Pad |
|---|---|---|---|
| 4096-01 | Launch: open 4096 from the arcade hub; confirm the board, score and controls appear and accept input. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| 4096-02 | Play: make directional moves; exercise a real pair merge and undo; check that one move does not chain-merge a newly formed tile and that score/input feedback stays in sync. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| 4096-03 | Restart: restart the run and confirm the new board/session is clean without leaving stale score or input state. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| 4096-04 | Save/restore: play several moves, leave the game, force-stop/reopen HomeHost and verify the current documented Auto Save behaviour, board and score. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MAZE-01 | Launch: open Maze and confirm the arrow-clearance board and its accessibility/control affordances are visible. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MAZE-02 | Play: clear an available arrow and attempt a blocked arrow; verify the board responds as arrow clearance, not corridor navigation, and blocked feedback identifies the first blocker. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MAZE-03 | Restart: restart the puzzle, then use next/progression where available; confirm the board and move counter reset or advance according to the current rules. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MAZE-04 | Save/restore: leave a partially cleared puzzle, force-stop/reopen HomeHost and verify the documented seed, board, moves and progression state are restored. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| TETRIS-01 | Launch: open Tetris and confirm the 10×20 playfield, piece preview and controls fit the display. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| TETRIS-02 | Play: rotate, move, soft/hard drop and hold a piece; play until a line clear; check pause/resume and that visible controls do not cover the board. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| TETRIS-03 | Restart: restart after a partial run or game-over; confirm score, board and piece state are reset. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| TETRIS-04 | Save/restore: leave a live game with a non-empty board/hold state, force-stop/reopen HomeHost and verify the expected board, queue, hold and score state. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SNAKE-01 | Launch: open Snake and confirm the board, direction controls and pause control fit and respond. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SNAKE-02 | Play: steer through queued right-angle turns, attempt an immediate reversal, eat food and grow; continue until a wall/body collision or other end state. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SNAKE-03 | Restart: restart the run and confirm snake, food, score and timer return to the new-run state. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SNAKE-04 | Save/restore: leave a live run, force-stop/reopen HomeHost and verify the documented body/direction/food/score/timing state and that input resumes correctly. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SUDOKU-01 | Launch: open Sudoku; confirm a complete 9×9 board appears, fixed clues are distinguishable and the keypad/actions fit. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SUDOKU-02 | Play: select cells, enter digits, use pencil notes and the documented hint/check actions; confirm fixed clues remain protected and the timer behaves through normal interaction. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SUDOKU-03 | Restart: start a replacement puzzle or restart using the current UI; confirm the new board is valid and the prior board is not partially mixed into it. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| SUDOKU-04 | Save/restore: leave a partially completed puzzle with notes and elapsed time, force-stop/reopen HomeHost and verify the puzzle, notes, elapsed time and best-time state. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MINES-01 | Launch: open Minesweeper at each available preset; check Beginner, Intermediate and Expert board dimensions and usable controls. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MINES-02 | Play: verify the first opening is safe, switch Reveal/Flag modes, place/remove a flag, reveal a region and test chording where a valid setup occurs. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MINES-03 | Restart: restart after a partial board and after an end state; confirm the new board/timer/flags are clean and Expert remains scrollable. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| MINES-04 | Save/restore: leave a partially revealed/flagged board, force-stop/reopen HomeHost and verify the documented board, flags, timer and record state. | NOT RUN — evidence: — | NOT RUN — evidence: — |

For each save/restore case, also record whether global Auto Save was enabled. Do not mark a result PASS if it only works while the game Activity remains alive.

## 4. Shared layout, input and accessibility checks

| Test ID | Manual scenario | Galaxy M06 5G | Original Redmi Pad |
|---|---|---|---|
| UX-01 | Narrow-phone / tablet layout: verify controls, score/status and board placement at the phone width and tablet width; no unintended clipping or overlap. Expert Minesweeper may scroll within its documented board. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-02 | Orientation and resize: test portrait and landscape where supported; verify board bounds, touch mapping and controls remain usable after rotation/resize. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-03 | Text scaling: increase Android font scale from the recorded default; verify headings, buttons, labels and status text remain readable and do not hide essential controls. Record the actual scale. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-04 | TalkBack: navigate from game entry through board, status and actions; verify spoken names/state, sensible traversal order and custom actions for the current game. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-05 | Focus actions: with TalkBack and, where available, a keyboard/switch device, move focus and activate the documented directional/game actions without relying on colour alone. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-06 | Reduced motion: enable the app/system reduced-motion setting; verify motion is reduced without hiding state changes or disabling essential actions. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-07 | High-frequency touch: perform a controlled burst of rapid taps/swipes on each board and controls; watch for duplicate moves, stuck pressed states, missed releases, crashes or out-of-board actions. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-08 | Lifecycle: background and resume each active game; test screen lock/unlock and route away/back; verify timer, pause state, save state and input recover according to the spec. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| UX-09 | Repeated navigation: enter and exit several games in sequence; confirm the correct game opens and old touch/audio state does not leak into the next route. | NOT RUN — evidence: — | NOT RUN — evidence: — |

## 5. Audio and audio-focus checks

Test all six game tracks and the relevant gameplay cues. Record speaker and headphone observations separately; do not treat a successful asset validator as proof of audible output.

| Test ID | Manual scenario | Galaxy M06 5G | Original Redmi Pad |
|---|---|---|---|
| AUD-01 | Home/route behaviour: confirm no game music autoplays on the arcade home screen; opening a playable game starts only that game's soundtrack; leaving the game stops/fades it as specified. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-02 | Route switching: move directly between two games; verify the previous track is stopped/faded and the new track plays without unintended overlap. Repeat across the six games. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-03 | Global mute: toggle global mute while a soundtrack and gameplay effects are active; verify all in-app arcade audio is silenced and restored only after unmuting. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-04 | Per-game volume: change Game Music and Game Effects levels independently for at least two games; verify the selected game's levels are respected and other game settings remain independent. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-05 | Audio focus: interrupt playback with a phone call, assistant/system audio or another media app; verify the game yields/resumes or remains paused according to the current audio-focus contract, without stuck streams. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-06 | Output route: audition through the built-in speaker and available wired/Bluetooth headphones; connect/disconnect while a game is active and record any level, balance or route-switch defect. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-07 | Loop seams and mix: listen to each of the six soundtrack loops across at least three loop boundaries at low and normal listening levels; record clicks, gaps, abrupt restarts, clipping or inconsistent perceived loudness. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| AUD-08 | Event cues: trigger at least one representative gameplay effect for each game and shared UI cues; verify the cue is audible, correctly timed and does not stack an unrelated generic tap over a distinct game event. | NOT RUN — evidence: — | NOT RUN — evidence: — |

Track identity reference: 4096 — *Quiet Gears*; Maze — *Moonwell Glade*; Tetris — *Peak Performance*; Snake — *Harmony in the Mists*; Sudoku — *Slow Stride*; Minesweeper — *Dark Woods Loop*.

## 6. Battery, thermal and frame-pacing checks

For a repeatable comparison, use the same APK, brightness, refresh policy, audio route and approximate workload on both devices. A suggested baseline is a continuous **10-minute representative play session per game**. Record actual duration and conditions if the full baseline cannot be completed. Do not invent pass/fail thresholds during the run; report measured observations for owner review.

| Test ID | Manual scenario | Galaxy M06 5G | Original Redmi Pad |
|---|---|---|---|
| PERF-01 | Frame pacing/input response: observe each game during the standard play session; record visible jank, delayed input, dropped frames, stutter during animation and the measurement method/tool used. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| PERF-02 | Battery: record battery percentage before/after each timed session, brightness, refresh setting, audio route and whether the device was charging. Avoid comparing runs with materially different conditions. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| PERF-03 | Thermal: record starting and ending device temperature if a trustworthy reading is available, thermal warnings/throttling and user-visible slowdown. Do not infer internal temperature from touch alone. | NOT RUN — evidence: — | NOT RUN — evidence: — |
| PERF-04 | Memory/stability: after the game rotation, check for crashes, low-memory reloads, audio streams left active or failure to restore the expected route/save state. Record any available memory evidence. | NOT RUN — evidence: — | NOT RUN — evidence: — |

No numeric acceptance threshold is set by this sheet. The owner should review actual measurements before defining one.

## 7. Defect and evidence log

Create one row per reproducible issue. Include the run ID and exact game/test ID.

| Run ID | Device and OS build | Game / Test ID | Commit / APK SHA | Steps to reproduce | Expected | Actual | Evidence reference | Severity / owner |
|---|---|---|---|---|---|---|---|---|
| — | — | — | — | — | — | — | — | — |

Evidence may include a short screen recording, logs, audio sample/observation notes or a profiler capture. Screenshots alone do not establish audio, lifecycle, performance or accessibility behaviour. Redact personal information before sharing evidence.

## 8. Acceptance summary and sign-off

Complete separately for each device/build.

| Acceptance gate | Galaxy M06 5G | Original Redmi Pad |
|---|---|---|
| All six games: launch/play/restart/save/restore | NOT RUN | NOT RUN |
| Layout, text scaling, input and accessibility | NOT RUN | NOT RUN |
| Audio routing, controls, focus and loop seams | NOT RUN | NOT RUN |
| Battery, thermal, frame pacing and stability | NOT RUN | NOT RUN |
| Known defects reviewed and assigned | NOT RUN | NOT RUN |
| Owner acceptance | PENDING | PENDING |

**Do not change any result to PASS until the physical test is completed on the actual named device with its exact model, OS/build, HomeHost SHA, APK variant and APK hash recorded.**
