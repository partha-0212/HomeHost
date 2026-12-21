# RC-LAB-00 — Prototype prerequisites and encoder feasibility

**Checkpoint:** source/dependency review complete; per-device capability collection is implemented; physical-device results are still required.

## Exact dependency and source identity

The lab currently declares:

`io.github.webrtc-sdk:android:150.7871.10`

The published `v150.7871.10` release identifies its upstream source as `livekit/libwebrtc@45da21b2e48019b9b7c4ef158e73aad7cfb7793e`. The release is an Android AAR distributed from Maven Central under the WebRTC project's BSD-style licence.

- [Published Android SDK release](https://github.com/webrtc-sdk/android/releases/tag/v150.7871.10)
- [Pinned HardwareVideoEncoder.java](https://github.com/livekit/libwebrtc/blob/45da21b2e48019b9b7c4ef158e73aad7cfb7793e/sdk/android/src/java/org/webrtc/HardwareVideoEncoder.java)
- [Pinned HardwareVideoEncoderFactory.java](https://github.com/livekit/libwebrtc/blob/45da21b2e48019b9b7c4ef158e73aad7cfb7793e/sdk/android/api/org/webrtc/HardwareVideoEncoderFactory.java)
- [Pinned DefaultVideoEncoderFactory.java](https://github.com/livekit/libwebrtc/blob/45da21b2e48019b9b7c4ef158e73aad7cfb7793e/sdk/android/api/org/webrtc/DefaultVideoEncoderFactory.java)
- [Pinned ScreenCapturerAndroid.java](https://github.com/livekit/libwebrtc/blob/45da21b2e48019b9b7c4ef158e73aad7cfb7793e/sdk/android/api/org/webrtc/ScreenCapturerAndroid.java)

The lab's existing CI successfully resolved this dependency and assembled the lab APK in the earlier lifecycle PR. This review is tied to the exact upstream source revision listed by the artifact release, not to an unpinned current-main source snapshot.

## Findings that affect the design

### 1. Stock WebRTC hardware encoder path is capped at 30 FPS

In the pinned `HardwareVideoEncoder.java`, `MAX_VIDEO_FRAMERATE` is 30. Its `setRateAllocation(..., framerate)` method clamps a negotiated/requested rate above that value before configuring the bitrate adjuster. Therefore the current stock hardware rate-allocation path must be treated as 30-FPS-capped; a 60-FPS target is not achieved by merely asking WebRTC for 60.

The same implementation bounds its encoder output queue at two frames and drops new frames when that queue is full. That is a useful latency-preserving behaviour, but it does not prove a particular end-to-end latency.

### 2. Default encoder factory prefers hardware, then has software fallback

The lab constructs `DefaultVideoEncoderFactory(eglContext, true, true)`. In the pinned implementation, the factory combines hardware and software encoders. When both can handle a negotiated codec, it wraps the hardware encoder as primary and software as fallback. It does not promise to switch to software simply to exceed the hardware path's 30-FPS cap.

The hardware factory enumerates codecs from Android's `MediaCodecList`; codec availability, supported profiles, sizes and rate ranges are device/OS dependent. The source's Android-Q-and-later path uses Android's `isHardwareAccelerated()` classification. A codec advertised by a device still needs to succeed when actually initialized and sustain the target load.

### 3. The current capture-rate argument is not a frame-rate limiter

The pinned `ScreenCapturerAndroid.startCapture(width, height, ignoredFramerate)` names the parameter as ignored and does not use it. The existing lab call `startCapture(screenWidth, screenHeight, 18)` must not be interpreted as a hard 18-FPS capture limit or as evidence that 18 FPS is achieved. The source cadence and the encoder determine the delivered stream.

### 4. Decision for the first usable prototype

Keep `150.7871.10` and the existing hardware-first factory for the first usable two-phone prototype. Treat **30 FPS as the current stock-hardware path ceiling**, not 60. Do not fork WebRTC or replace the encoder before the actual target devices have reported their available codecs and passed a real-session test.

A 60-FPS experiment requires a separate, evidence-based implementation decision: either explicitly selecting software encoding and measuring its CPU/thermal cost, or maintaining/rebuilding a WebRTC version with a changed hardware encoder policy and testing that policy on both devices. Neither option is claimed as implemented here.

## Device report added

The app now exposes **Export encoder capability report** on its initial screen, before account sign-in. It gathers:

- Android manufacturer/model, release/API, ABI and display geometry.
- WebRTC hardware, software and combined-factory advertised codec lists.
- Android encoder component names, codec MIME types, hardware/software/vendor classification where the OS exposes it, surface-input support and maximum concurrent instances.
- Advertised supported width/height and frame-rate ranges.
- `areSizeAndRateSupported` checks at 18, 30 and 60 FPS for the current portrait target size (576×1280 after the lab's long-edge cap), 720p and 1080p sizes.

The report intentionally omits the Firebase UID, account email, password and the app's stable device ID. It is inventory, not a benchmark: a supported size/rate declaration does not prove that frames can be encoded continuously at that rate.

## What remains to close RC-LAB-00

Run **Export encoder capability report** on both intended phones and retain the two reports. Then perform a live session on each device direction and record actual negotiated codec, encoder implementation, capture/encoded/rendered FPS, bitrate, frame drops, resolution, temperature and input-to-visible latency. The environment available to this agent does not include either phone's ADB/device session, so those device-specific results are deliberately marked **NOT MEASURED** rather than guessed.

**Exit status:** the Gradle app skeleton, app ID, dependency resolution and build gate are already present; exact SDK source policy has been reviewed and a repeatable on-device inventory path is now included. The per-device codec choice and sustained-performance measurements remain pending physical collection.
