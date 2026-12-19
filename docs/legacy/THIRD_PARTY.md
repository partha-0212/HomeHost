# Third-party software and source reuse — HomeHost Release 2

HomeHost uses maintained libraries for complex infrastructure rather than implementing cryptography, authentication, or WebRTC protocol handling itself.

## Dependencies actually used by this source

- **WebRTC Android SDK** — `io.github.webrtc-sdk:android:150.7871.10`, BSD 3-Clause. Maven Central package: https://central.sonatype.com/artifact/io.github.webrtc-sdk/android
- **Firebase Android SDK** — Firebase BoM `35.3.0`; the release notes list this as the current December 2026 BoM. Firebase Android libraries are Apache License 2.0. https://firebase.google.com/support/release-notes/android
- **Firebase JavaScript SDK** — version `13.5.1`; Apache License 2.0. https://github.com/firebase/firebase-js-sdk
- **AndroidX Core** and **AndroidX DocumentFile** — Apache License 2.0.

## Open-source projects reviewed as implementation references

- **PairDrop** — GPL-3.0. https://github.com/schlagmichdoch/pairdrop
- **droidVNC-NG** — GPL-2.0-only. https://github.com/bk138/droidVNC-NG
- **noVNC** — MPL-2.0 for its core JavaScript library. https://github.com/novnc/noVNC
- **KDE Connect Android** — GPL-2.0-or-later. https://github.com/KDE/kdeconnect-android

No application source files from PairDrop, droidVNC-NG, noVNC, or KDE Connect are copied into this release. PairDrop's signalling/server assumptions and noVNC's VNC protocol do not drop directly into this WebRTC app. droidVNC-NG's screen-control implementation is out of scope for this release. Their licences differ and must be reviewed before copying any source code. Preserve notices and comply with the source project's applicable licence if code is integrated in a later release.

The app's notification history, Android service lifecycle, SAF file adapter, Cloudflare TURN quota guard, and dashboard integration are HomeHost code. The WebRTC and Firebase SDKs are the actual reusable dependencies.
