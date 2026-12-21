# Remote Control Lab

**Status:** standalone Android prototype code is now present under `remote-control-lab/`. This document is the staged implementation and acceptance plan; it is not evidence of physical-device acceptance.

**Canonical source:** `remote-control-lab/`  
**Integration:** consolidated into the repository as an isolated test application. The product APK and production data remain separate.

## Purpose

Build a deliberately small, separate Android test application whose only job is to prove that HomeHost can deliver a genuinely responsive, full-screen remote-control experience between two Android devices.

This is a technology test bench, not a redesign of Mochi Hub and not the production Nerds Only implementation. It must not alter the arcade, existing J.A.R.V.I.S./Mochi themes, production Firebase device records, current browser portal, or production release configuration.

Install the **same prototype APK on both phones**. The user signs in on each device. One device is started as the **Host** (the phone being controlled); the other is used as the **Controller** (the phone displaying and controlling the Host). Roles can be reversed by starting the other device in the opposite role.

The first prototype deliberately uses an Android controller app rather than the future NEXUS browser. This isolates screen capture, encoding, WebRTC transport, input dispatch and latency from browser UI work. Once proven, the stable transport and control components can be integrated into Nerds Only and exposed through NEXUS.

## The user experience

### Host phone

1. Install and open Remote Control Lab.
2. Sign in with the existing HomeHost Firebase account.
3. Choose **Start hosting**.
4. Enable the built-in Remote Input accessibility service once through Android Settings.
5. Grant Android's screen-capture consent for that session.
6. Leave the app and open the application to be operated, if desired. A visible, correctly declared foreground service maintains the active capture session.
7. The host appears as available to the authenticated controller.

### Controller phone

1. Install and open the same Remote Control Lab APK.
2. Sign in to the same account.
3. Select the available host device.
4. Connect and enter a full-screen remote display.
5. Touch, swipe, type and navigate the remote device.
6. Disconnect to stop video capture/encoding and release the session resources.

For this first prototype, a new screen-capture consent may be required whenever the capture session ends or Android revokes it. Automatic recovery across reboot, unattended projection re-arming, macros, messaging, calls, file transfer, camera monitoring and the NEXUS website are intentionally out of scope.

## Proposed technical design

### Android application

A single Android application with two clear modes:

- **Host mode:** authenticated device presence, explicit start/stop controls, a user-enabled AccessibilityService, Android MediaProjection capture, a foreground service and a WebRTC publisher.
- **Controller mode:** authenticated host discovery, WebRTC connection setup, a full-screen video surface, low-latency touch/keyboard input and a compact connection diagnostics overlay.

The prototype should be intentionally plain: login, device/role selection, start/stop hosting, connect/disconnect and the full-screen controller. No arcade, themes, mascot, settings catalogue or unrelated product features.

Use a distinct application ID and app label (for example, `com.homehost.remotecontrollab` / **Remote Control Lab**) so it can be installed beside Mochi Hub without replacing or changing production data.

### Authentication and signalling

- Reuse Firebase Email/Password Authentication so no second account system is needed.
- Give the prototype its own device IDs and a dedicated `remoteControlLab` data namespace beneath the authenticated user's data. Do not write to production `devices`, `deviceStatus` or `sessions` records.
- Keep signalling in Firebase Realtime Database; use WebRTC for the actual video and input transport.
- Require both endpoints to be signed in to the same account for this initial private test.
- Before any live test, review the database rules for the prototype namespace and ensure unauthenticated users cannot read or write it. Do not weaken the existing production rules to make the prototype work.
- Do not put service-account keys, private TURN credentials or other server secrets in the APK or repository.

### Screen capture and video

- Use Android MediaProjection after explicit OS consent for each new capture session.
- Feed screen frames into a WebRTC video track using a hardware-accelerated encoder where supported.
- Prefer direct peer-to-peer ICE paths; use configured TURN relay only when necessary and report which route is active.
- Start capture and encoding only for an active remote-control session. No permanent screen capture, encoder or video stream while idle.
- Stop capture and dispose of projection, virtual display, EGL, encoder and peer resources deterministically when the session ends or is revoked.
- Clearly represent secure/protected content that Android does not permit to be captured; do not attempt to defeat secure-window protections.

### Remote input

Use a dedicated, explicitly user-enabled Android AccessibilityService for the prototype's supported gesture and UI interaction. It must not attempt to bypass the keyguard, system authentication, protected permission prompts or secure windows.

Keep input independent of the video pipeline:

- A reliable, ordered channel for discrete actions such as tap down/up, key press/release, text-entry requests and navigation commands.
- A low-latency channel for high-frequency pointer/drag/scroll movement. Coalesce obsolete movement updates rather than queueing a long trail of stale coordinates.
- Sequence IDs, duplicate suppression and acknowledgements for discrete actions.
- Correct screen-to-view coordinate transforms, including aspect ratio, rotation, system insets and display changes.
- Immediate local feedback for controller touches; never wait for a video frame or file transfer acknowledgement before dispatching input.

Only supported, user-visible interactions are in scope. Some apps or system screens expose limited accessibility actions; secure screens remain protected.

## Performance goals

The goal is to feel like operating a nearby device or a low-latency Android emulator—not watching a video call. Responsiveness takes priority over visual fidelity.

### Desired ceiling and quality

- **Peak video bitrate ceiling:** 40 Mbps. This is an upper limit, not a reserved rate or a minimum requirement.
- **Target maximum display:** 1920 × 1080.
- **Target maximum frame rate:** 60 FPS, only where both source hardware and the chosen encoder/decoder actually sustain it.
- **Encoding:** hardware accelerated by default; report any software fallback.
- **Congestion adaptation:** automatically adjust bitrate, resolution and frame rate to available network capacity.
- **Weak network behaviour:** keep input responsive, shed stale frames, reduce resolution/bitrate quickly and avoid building latency in capture, encoder, WebRTC or renderer queues.
- **Good network behaviour:** raise quality progressively when the link and device thermal/performance headroom support it.
- **No fixed 40 Mbps sending:** the sender must not overwhelm the link simply because the cap is available.

A provisional adaptation ladder for experiments (not fixed guarantees):

| Link condition | Candidate video mode | Candidate video bitrate |
|---|---|---:|
| Excellent | Up to 1080p60 | 15–40 Mbps |
| Good | 1080p30 or 720p60 | 8–15 Mbps |
| Moderate | 720p30 | 3–8 Mbps |
| Weak | 480p–540p, 20–30 FPS | 1–3 Mbps |
| Very weak | 360p, 10–15 FPS | 0.5–1.5 Mbps |

The adaptation logic must be driven by measured WebRTC statistics and actual hardware limits, not signal-bar labels alone. When conditions deteriorate, preserve input delivery and fresh frames rather than trying to maintain a high-resolution image at the cost of interaction delay.

### Mandatory encoder feasibility check

Before building the full streaming implementation, inspect the **exact** `io.github.webrtc-sdk:android:150.7871.10` AAR/source revision already used in the production app and verify:

- Which hardware encoders are exposed on both target phones.
- Whether the bundled hardware encoder has a frame-rate clamp or other restrictions relevant to 60 FPS.
- Which codecs and profiles are shared by both endpoints.
- Whether screen-content tuning, hardware surface encoding and dynamic bitrate/framerate/resolution changes work in practice.
- Whether the browser or Android decoder (for later NEXUS integration) can sustain the selected stream.

Do not assume 60 FPS is possible merely because the display capture API can request it. If the existing SDK cannot meet the goal, compare a maintained WebRTC build/custom encoder integration against the cost and maintenance of a fork. Do not silently patch vendored WebRTC internals without documenting the fork, licence and upgrade path.

## Network and latency design

- WebRTC carries media and input; Firebase is signalling/control-plane infrastructure only.
- Prefer direct ICE connectivity. Use TURN relay as a fallback and expose the active route in diagnostics.
- Keep input and video application queues separate.
- Never queue obsolete pointer positions or stale video frames merely to preserve every update.
- Apply bounded queues and backpressure. A slow consumer must not create seconds of interaction lag.
- Stop or deprioritise bulk/non-interactive traffic during a remote-control session.
- Request a fresh keyframe after recovery from a material video interruption.
- Make reconnection and session termination explicit and deterministic.

### Measurements

Instrument each session with:

- Captured and rendered resolution.
- Capture, encode, decode and rendered FPS.
- Actual video bitrate and target bitrate.
- WebRTC round-trip time, jitter, packet loss and selected ICE candidate route.
- Frames dropped before encoding, in the encoder, in transport and at the renderer where measurable.
- Encoder implementation (hardware/software), codec and negotiated profile.
- Input sent, host received, accessibility dispatch completed and acknowledgement timestamps.
- Estimated input-to-visible-response latency using a repeatable test target.
- Device thermal state, CPU use and battery impact during a fixed test interval.

Report median and 95th-percentile input-to-visible-response latency. FPS or network RTT alone is not an acceptance test.

## Test matrix

At minimum, test both directions between the actual target devices, plus:

- Same Wi-Fi / direct P2P.
- Different networks (Wi-Fi to mobile data).
- TURN-forced relay.
- Strong, moderate and deliberately constrained bandwidth.
- Added latency, jitter and packet loss.
- Rapid tap sequences, long presses, swipes, fast scrolling and sustained typing.
- Rotation, changing display dimensions, system navigation and app switching.
- Secure-window content and accessibility-limited screens.
- Screen lock, capture permission revocation, host service termination, browser/controller app backgrounding and session disconnect/reconnect.
- Sustained sessions long enough to reveal heat, battery drain, memory growth and encoder stalls.

The first test target should be interaction responsiveness and correctness. Visual quality is tuned only after input is reliably prompt.

## Current implementation checkpoints (21 December 2026)

### RC-LAB-00 — source review and per-device inventory
- The exact `io.github.webrtc-sdk:android:150.7871.10` source revision has been reviewed; see [ENCODER-FEASIBILITY.md](ENCODER-FEASIBILITY.md).
- The app now exports an on-device MediaCodec/WebRTC encoder inventory before sign-in, with share-sheet output and no account/device identifier fields.
- Dedicated CI run [#50762955195](https://github.com/partha-0212/HomeHost/actions/runs/50762955195) completed successfully: unit tests, debug APK assembly and artifact upload all passed.
- **Not physically complete:** the inventory has not yet been collected from either phone, and sustained encode FPS/bitrate/thermal/latency are not measured. Treat the stock hardware encoder path as 30-FPS-capped until a separately tested alternative is chosen.

### RC-LAB-01 — authenticated device discovery and explicit roles
- Firebase email/password sign-in and stable per-installation identity remain in use. Presence and discovery are confined to `/users/{uid}/remoteControlLab/devices`; production device/session paths are not used.
- Host Mode is an explicit, device-local preference. When enabled, the device publishes `hostAvailable=true` and starts listening for same-account requests; it does not start screen capture by itself. Disabling it clears availability, cancels pending requests and stops the host capture service.
- Controller Mode lists registered devices with distinct OFFLINE, ONLINE · HOST MODE OFF and AVAILABLE · HOST MODE ON states. A CONTROL action is shown only for the available state, and availability is re-read before creating a request.
- Firebase on-disconnect presence clears both `online` and `hostAvailable`. If the app process is killed, the target must be reopened before it is advertised again; no push wake-up service is included.
- Five unit tests cover device-availability classification. Dedicated CI run [#50764598317](https://github.com/partha-0212/HomeHost/actions/runs/50764598317) passed the Gradle tests, debug APK assembly and artifact upload at the recorded head; the latest documentation-only checkpoint is rerun separately. **Physical two-phone validation remains NOT RUN.**

### RC-LAB-02 — data-only WebRTC signalling and session lifecycle

- Added a separate **data-only probe Activity** for the first peer-connection acceptance gate. It does not start MediaProjection, screen capture, video encoding, Accessibility or remote input.
- Controller requests and host approval use the existing authenticated lab session namespace. The host still approves each test in-app.
- The probe exchanges SDP offer/answer and trickle ICE candidates through the lab Firebase session record, then opens an ordered WebRTC data channel and exchanges periodic ping/pong packets.
- Separate network policies are exposed in the device list: **STUN-only direct P2P** (TURN excluded) and **TURN-only relay** (relay transport policy enforced). The relay test requires valid TURN credentials on both phones; it does not silently fall back to direct.
- The host claims a transactional single-probe lease. The probe has a 3-minute approval timeout, a 35-second host-slot/connection/data-channel timeout and a 10-second ICE-disconnect recovery window. Peer/channel cleanup and host-lease release occur on disconnect, terminal state and timeout.
- The existing full-screen capture service ignores sessions marked `data_probe_v1`, so the isolated test cannot accidentally start a screen/video peer inside that service.
- Four protocol unit tests cover mode recognition, terminal states, ping/pong IDs and timeout bounds.
- **Implementation status:** source and documentation are present on draft PR [#59](https://github.com/partha-0212/HomeHost/pull/59), stacked on RC-LAB-01 PR #56. CI status is pending/not yet reported for this head; no local Android SDK/device build was run in this environment.
- **Physical acceptance status: NOT RUN.** Direct P2P and forced TURN relay still need to be tested on the two intended phones, in both directions. Record results from both policies and both orientations. A displayed data-channel RTT is not screen input-to-display latency and does not accept the complete remote-control system.

## Next goals

The prototype is intentionally split into bounded implementation goals. Complete and verify each goal before starting the next.

1. **RC-LAB-00 — Prototype prerequisites and encoder feasibility**
   - The isolated Android Gradle skeleton, unique application ID, dependency resolution and permission declarations already exist.
   - Exact pinned WebRTC AAR source and stock encoder policy have been reviewed; see [ENCODER-FEASIBILITY.md](ENCODER-FEASIBILITY.md).
   - The pre-login device report now inventories Android MediaCodec encoders and WebRTC factory codecs, including advertised resolution and 18/30/60 FPS capabilities.
   - Dedicated CI passed at [run #50762955195](https://github.com/partha-0212/HomeHost/actions/runs/50762955195).
   - **Exit status:** source review, report implementation and reproducible CI build are complete. Physical codec inventory on both phones and sustained real-session measurements remain unmeasured acceptance tasks; do not claim a final device-specific codec choice until those reports exist.

2. **RC-LAB-01 — Login and authenticated device discovery**
   - Firebase email/password sign-in and stable per-installation device identity are implemented.
   - Presence and device discovery use the isolated lab namespace under the authenticated UID.
   - Explicit Host Mode controls whether this device is advertised as available; Controller Mode shows offline, online-but-host-disabled and available states.
   - The controller rechecks target availability before writing a request; the host rejects pending requests while Host Mode is disabled or changing.
   - **Exit status:** implementation and availability-state unit tests are present; dedicated CI run #50764598317 passed at source head `68866cbae1906e6fa216b51db91c6a7a0c3b1b97`. Real two-phone tests are still required before acceptance.

3. **RC-LAB-02 — WebRTC signalling and session lifecycle**
   - The isolated data-only probe, offer/answer/ICE exchange, ordered ping/pong channel, bounded timeouts, teardown and one-host-session lease are implemented on draft PR #59.
   - CI still needs to pass on the final PR head, and the actual phones must complete STUN-only direct and TURN-only relay tests in both device directions.
   - **Exit:** stable, repeatable data-only test connection in both directions on direct P2P and forced TURN relay, with recorded RTT results and clean disconnect/retry. Do not start RC-LAB-03 until this gate has been accepted.

4. **RC-LAB-03 — Native screen capture and full-screen viewer**
   - Implement MediaProjection consent, foreground capture service, screen capturer, hardware encoder and WebRTC video track.
   - Build the controller's immersive full-screen video view.
   - Implement deterministic cleanup on stop, revoke, lock and process loss.
   - **Exit:** controller can view the host display with measured resolution/FPS/bitrate on both devices.

5. **RC-LAB-04 — Remote input**
   - Implement the built-in, user-enabled AccessibilityService.
   - Add reliable discrete input and low-latency movement channels.
   - Add coordinate transforms, rotation handling and input acknowledgements.
   - **Exit:** repeatable tap, swipe, keyboard and navigation tests succeed without input/video queue coupling.

6. **RC-LAB-05 — Low-latency adaptive streaming**
   - Enforce the 40 Mbps video ceiling.
   - Add quality adaptation driven by congestion and receiver/encoder statistics.
   - Prioritise fresh frames and responsive input during degraded network conditions.
   - Add performance diagnostics and the repeatable latency test target.
   - **Exit:** recorded results across strong and degraded network profiles; no unbounded queue growth; verified hardware/thermal limits.

7. **RC-LAB-06 — Reliability, hardening and prototype acceptance**
   - Stress teardown/reconnect, permission revocation, orientation and background transitions.
   - Validate security boundaries and database rules.
   - Measure battery/thermal/memory use during idle and active sessions.
   - Document limitations and results, then produce a test APK.
   - **Exit:** two-device test report with measured performance and reproducible known limitations.

8. **Production handoff (only after lab acceptance)**
   - Review the prototype implementation and measurements.
   - Extract reusable, tested capture, transport, input and adaptation components.
   - Integrate them into Nerds Only without copying the prototype UI or polluting production data.
   - Expose the capabilities through both native themes and the later NEXUS browser portal.
   - This handoff is a separate approved project goal; the prototype is not production code.

## Explicit non-goals for the lab

- No arcade, games, Mochi mascot or dual-theme UI.
- No NEXUS redesign.
- No messages, calls, notifications, notes, file transfer or room monitoring.
- No reboot automation, lock-screen bypass, unattended credential entry or automated protected OS consent.
- No attempt to capture or control secure-window content.
- No production HomeHost device/session record writes.
- No automatic merge or integration into `main`.

## Completion rule

A successful APK build is not proof of a working remote-control system. Each exit criterion requires real behaviour on both phones and recorded measurements. The prototype is accepted only when remote input remains responsive under weak-network conditions, video adapts without accumulating stale frames, resources are released correctly, and the measured limitations are documented.

The prototype's job is to answer one question:

**Can this exact pair of Android devices deliver a reliable, low-latency, full-screen remote-control experience with adaptive video and independently prioritised input?**
