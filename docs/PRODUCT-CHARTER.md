# Mochi Hub Product Charter

**Status:** Authoritative product requirements  
**Last updated:** 2026-12-21  
**Scope:** This document defines the product constraints against which every roadmap goal is reviewed. A roadmap item is not implemented merely because it appears here.

## 1. Product identity and information architecture

Mochi Hub is a game-first Android application with an optional protected Nerds Only extension. The extension is delivered as a signed `.hhplugin` bundle imported into the same HomeHost app; it is not a separately installed Android application or APK.

### 1.1 Arcade entry

The first screen after normal app launch is the game arcade. It contains only the game library, game-related summaries that directly help select a game, and a discreet route to the single Settings destination. It must not expose device monitoring, messaging, calls, files, notification access, remote controls or account/device administration.

The Android launcher icon is a cute game-zone mascot. This remains the same regardless of the internal Nerds Only theme.

### 1.2 Game library

The six initial games are:

1. **4096** — sliding and merging number tiles, with 4096 as the target tile.
2. **Amaze-style Maze** — a polished maze/puzzle game; inspect the intended reference before choosing a source project.
3. **Tetris** — falling-block puzzle game.
4. **Snake** — grid-based movement and growth.
5. **Sudoku** — number-placement puzzles with pencil marks and difficulty options.
6. **Minesweeper** — grid-based deduction with flags and difficulty options.

Each game is an isolated module with its own engine/state, UI, settings, saved data and test coverage. The shared arcade shell supplies consistent navigation and presentation. Game rules and saved progress must not depend on the selected Nerds Only theme.

### 1.3 One Settings application

There is exactly one Settings entry. It uses a familiar Android-style information hierarchy:

- Landing page with categories, search and concise summaries.
- Each category opens a separate page.
- Settings that need finer control open their own sub-pages.
- Back navigation preserves the user's position.
- Preferences persist and have sensible defaults.
- Destructive actions are clearly distinguished and reversible where possible.

Ordinary settings include display, appearance, typography, accessibility, sound, haptics, input, game library and individual games, difficulty, animations, scores, saves, offline play, notifications, performance, assets, game data/storage, support, credits, updates and recovery.

**Nerds Only is the final destination**, below all ordinary settings. No other part of the app may expose its device-system controls.

### 1.4 Nerds Only

Nerds Only is the protected, optional in-app extension for non-game systems. Its planned scope remains the full six-workspace utility suite:

- Mission overview and paired-device status.
- Device identities, pairing approvals and revocation.
- Home security and live camera monitoring.
- Camera/microphone controls and permissions.
- Notification listener access and history.
- Shared-storage access, remote file browsing and transfers.
- Messaging, a unified notes view and source-specific notes integrations.
- Audio/video calls.
- Peer-to-peer connection status, signalling and relay fallback.
- Storage, message queues and synchronisation.
- Security settings, sessions and device keys.
- Reports for Nerds: resource telemetry, network diagnostics, logs and export.

Access and delivery boundary:
- Nerds Only remains the final destination in the ordinary Settings hierarchy, below all game settings.
- Before a bundle is imported, this route opens a polished **Developer & Beta Tester Access** page. It states that a verified Nerds Only plugin and a safety key are both required, and provides download/import actions.
- The downloadable plugin is a signed `.hhplugin` ZIP bundle. HomeHost verifies the pinned signing identity, manifest, file hashes, compatibility, archive paths and size limits, stages extraction in app-private storage, and activates it atomically.
- The UI runs inside HomeHost through a restricted local WebView and a narrow, versioned, origin-scoped in-process bridge. It is not a second app, APK, launcher or inter-package ContentProvider.
- Android permissions and privileged operations remain host-controlled. The bundle must not load DEX/JAR/APK/native code, access arbitrary files, or navigate to untrusted external content.
- The plugin presents the safety-key gate. Native host code validates and rate-limits the key; no usable safety key is stored in or recoverable from the public bundle. The previous six-digit core Settings passcode is not a competing gate and must not be presented before the plugin.
- A compatible plugin update must not require a HomeHost APK update. A direct download URL remains unavailable until a production-signed artifact exists and its public key is pinned in the host.

The plugin packaging change is a delivery decision only. It does not remove the six workspaces, either theme, or any planned capability from the project scope.

## 2. Visual and interaction architecture

### 2.1 Shared arcade and ordinary Settings design

The arcade and ordinary Settings use one coherent visual identity: cute, polished game-zone styling. It must remain consistent across screens and games. Define and reuse semantic design tokens for:

- Colour roles and contrast.
- Type scale and text hierarchy.
- Spacing, grid, radii and elevation.
- Icon style and illustration rules.
- Focus, pressed, disabled, loading, error and empty states.
- Motion duration, easing and transition hierarchy.
- Haptics and sound-event mapping.

Do not invent one-off styling for an individual screen unless the design system is intentionally extended and documented.

### 2.2 Two Nerds Only themes

The theme selector lives inside Nerds Only. It offers:

- **J.A.R.V.I.S.** — sophisticated technical command-centre language: dark materials, precise information hierarchy, restrained cyan/electronic accents and purposeful instrument-like details.
- **Cute Mode** — warm, playful and carefully composed: teddy/heart motifs, soft colour relationships, friendly illustrations and gentle transitions.

Both themes must be complete across every internal screen. They share behaviour and navigation contracts but may use distinct visual expression. Do not ship a partially themed screen, missing dialog, inconsistent error screen or fallback component that breaks the selected theme.

The theme choice applies to all of Nerds Only, including overview, pairing, camera, chat, calls, files, settings, diagnostics, dialogs, notifications shown in-app and all system states. The two themes also have distinct touch and loading audio identities: J.A.R.V.I.S. uses restrained high-tech relays and a deliberate power-up / charging sequence; Cute Mode uses separate adorable rounded pops, mallet/bell notes and a gentle sparkle sequence. They must not be the same sounds pitch-shifted.

### 2.3 Craftsmanship rules

- Visual richness is welcome; decorative clutter is not.
- Avoid generic generated-looking screens, placeholder copy, meaningless badges, uncoordinated gradients and unnecessary layers.
- Do not call a screen complete until reviewed at multiple resolutions/densities and in all required theme states.
- Prefer clear, fast feedback and stable layout over gratuitous motion.
- Support reduced motion, scalable text, adequate touch targets and readable contrast.
- Keep animation and rendering costs low enough for mid-range Android hardware.

## 3. Sound and haptics charter

Sound assets must be deliberately selected and audibly tested. Popularity alone is not evidence of quality.

### 3.1 Asset selection

For every sound, record:

- Asset name and intended UI/game event.
- Direct source URL and creator/source studio.
- Exact license and required attribution.
- Original and edited filename, format, duration, channel layout and sample rate.
- Any trimming, gain adjustment, compression or conversion performed.
- Audition results on tablet speakers, phone speakers and headphones.
- Approval status and the commit that introduced it.

Prefer reputable, well-documented libraries and sound designers with clear licensing. CC0 or permissive licenses are preferred when quality and fit are comparable. No asset is approved until its exact license and provenance have been checked.

### 3.2 Quality and consistency

Evaluate:

- Clean onset and decay; no clicks, abrupt cuts or clipping.
- Tonal character and frequency balance appropriate to the event.
- Short duration and low fatigue for repeated interaction.
- Intelligibility on small speakers and headphones.
- Coherence within a sound family.
- Appropriate loudness relative to speech, calls and other UI events.
- Low memory, decode and storage overhead.

Create coordinated sound families for navigation, selection, confirmation, success, failure, alerts and game actions. J.A.R.V.I.S. may use restrained electronic cues; Cute Mode may use warm, gentle playful cues. Both themes must preserve the same event semantics and accessibility behaviour.

Provide global mute plus independent UI, game music, game effects, notification and Nerds Only theme-feedback volume controls. Respect Android audio focus, media/silent settings and call audio. Do not play needless ambience or repeated loud effects. J.A.R.V.I.S. and Cute Mode each need separately sourced touch and loading effects; no shared/pitch-shifted sound skin. Loading is a meaningful state cue, not a repeated spinner sound.

## 4. Two-device identity, pairing and trust

- Both phones authenticate using the same account credentials.
- Each physical device has a distinct device identity and cryptographic key material.
- A device is not trusted merely because it knows the shared account password.
- Each side must explicitly approve the pairing.
- Permissions are granted locally on each phone; a remote user cannot grant permissions on its behalf.
- Pairing can be revoked, and revocation invalidates new access from that device.
- Either device can initiate an allowed session. No fixed host/viewer role.
- Show which device is connected, which capabilities it offers and which local permissions are unavailable.
- Do not expose secrets or private content in logs.

### 4.1 Third-phone web control portal

A third phone must be able to open the existing web companion in its browser and use it as a remote-control surface for **both** Android phones. No native app installation is required on the third phone.

- Reuse the existing `web/` application and its Firebase Authentication, Firebase Realtime Database signalling, WebRTC transport and configured STUN/TURN path. Extend the working core; do not replace it with a new backend, a parallel transport stack or an unnecessary new protocol.
- Both Android phones remain separately identified records under the same authenticated account. The browser portal shows both phones and their states and lets the owner choose either phone and switch between them without another sign-in or setup flow.
- The first version may operate one selected phone at a time. Both phones must remain visible/selectable in the same browser session; simultaneous concurrent live sessions are not a requirement unless later justified by use and device tests.
- Treat the browser as a third controller session, not a third Android host. Keep browser authentication session-scoped by default and provide an obvious sign-out. Do not silently enrol the browser as an Android device.
- The web portal has **J.A.R.V.I.S. styling only**. Do not add Cute Mode, a web theme picker or duplicated theme settings. Keep it simple: sign in, see two devices, select one, use its available controls, return to the device list.
- Rework the current browser UI as a mobile-first, polished J.A.R.V.I.S. command console that scales to desktop. Reuse the visual/audio language without trying to reproduce every native Android screen in the browser.
- Preserve device-local permission boundaries. A browser cannot grant camera, microphone, notification or storage permissions on a phone. It can use only capabilities already granted/armed and currently available on that phone.
- Camera viewing remains subject to the local owner's explicit arming, required Android foreground-service state and platform privacy indicators. Browser login must not bypass those rules.
- Claim a capability only when the selected phone advertises it and the action succeeds. Show offline, unavailable, connecting, reconnecting and failure states truthfully.

### 4.2 Existing foundation to extend

The current repository already contains the correct broad architecture to build upon:
- Android `HostService` runs the device-side foreground host service and gives it the signed-in Firebase UID and device ID.
- `WebRtcHost` registers the Android device under `users/{uid}/devices/{deviceId}`, listens for Firebase session records and negotiates browser-to-phone WebRTC sessions. File data travels over a WebRTC DataChannel when a direct route is available.
- `CloudflareTurnManager` supplies the current STUN/TURN configuration path and relay status/usage safeguards.
- `web/app.js` uses Firebase Authentication with browser-session persistence, lists the account's registered device records, creates a browser WebRTC session and currently exposes remote file operations, notification-history retrieval and browser-side video/audio calling for a selected phone.
- The current browser can enumerate multiple device records, but its connection flow disconnects the active target before connecting to another; it is therefore a one-selected-device-at-a-time console, not yet the finished two-phone dashboard.
- The existing `web/index.html` and `web/styles.css` are a functional baseline with generic blue styling and tablet-specific wording. The portal goal must redesign the UI and neutralise device naming/copy without discarding the authentication, signalling and transport core.

The portal must preserve this Firebase/WebRTC architecture and extend its device selection, browser-session lifecycle, capability discovery, mobile UI and permission-aware actions. Do not describe the future portal as implemented until both phones have been verified from a third phone's browser.

## 5. Messaging, calls and data transport

Use direct peer-to-peer transport for suitable live sessions and large transfers whenever network conditions allow. A relay path such as TURN is required for networks where direct connectivity fails.

P2P does not itself provide offline delivery. Messages and notes need durable local storage and a synchronisation/forwarding strategy. Large offline attachments require retained sender outbox data or encrypted remote storage. Document storage retention, retry, duplicate handling and deletion semantics.

Call and transfer interfaces must expose useful states: connecting, connected, reconnecting, failed, sending, paused, completed and retry available. Never show a success state before the underlying operation succeeds.


### 5.1 Unified notes access across both paired phones

The Nerds Only notes area must provide one searchable, source-aware view of text-based notes from **either paired Android phone**, with access from the Android control suite and the authenticated third-phone J.A.R.V.I.S. portal wherever the relevant source has been explicitly enabled.

- **Coverage target:** include each phone's built-in Notes app and installed third-party notes apps when their content is exposed through a supported, user-authorised integration. Also support text notes and exports stored in user-selected shared folders or document providers, including plain-text and Markdown files and other text formats the app can safely parse.
- **Source adapters, not filesystem guessing:** use documented public interfaces supplied by the notes app or storage provider, such as a public ContentProvider/API, Android Sharesheet or export flow, a supported cloud/export API, or the Storage Access Framework (SAF) and its user-selected document URIs. Build device/OEM-specific adapters only after confirming the app exposes a legitimate supported route.
- **Do not promise impossible universal access:** Android does not provide a generic permission that lets one app read every other app's private notes database. App-private directories may be sandboxed, and note stores may be encrypted or proprietary. When a notes app exposes no supported read/export interface, mark that source as unavailable or export-required and provide a user-initiated share/export/import route. Never imply that every installed notes app is automatically readable.
- **No bypasses:** do not use root, exploit private APIs, scrape another app's UI with Accessibility, bypass encryption, extract private databases, or evade Android storage restrictions. Do not request broad all-files access merely to reach private app data.
- **Explicit per-device consent:** each phone owner enables each notes source locally and can review or revoke it. Explain whether a source is live-linked, periodically refreshed, or imported as a snapshot. The remote phone or browser cannot grant permissions on behalf of the source phone.
- **Preserve provenance and freshness:** show the originating device, notes app/provider, note title, last-updated information where exposed, and last successful sync/import time. Keep source identifiers where available, avoid duplicate copies, and clearly label stale, unavailable, export-required and sync-error states.
- **Read-only by default:** remote viewing and search must not silently alter or delete original notes. Editing or write-back is allowed only through a documented source API that supports it, after a separate explicit user opt-in and conflict handling. Deleting a remote cache must not delete the original source note.
- **Durable, private synchronisation:** reuse the existing authenticated device identity and encrypted transport architecture. Queue authorised note updates while offline and reconcile them after reconnect without duplicate notes or silent overwrites. Encrypt retained note content at rest and in transit; never place note bodies in analytics, diagnostics or routine logs. Revoking a source must stop future reads/sync and clear remote cached copies according to the documented retention policy.
- **Acceptance evidence:** test the source adapters on both supported phones and record app name/version, device/Android version, access method, read/import behaviour, refresh behaviour and limitations. A source is not marked supported based solely on being installed or listed.

Android implementation references:
- [Storage Access Framework and document providers](https://developer.android.com/guide/topics/providers/document-provider)
- [Android storage privacy and app-private-directory restrictions](https://developer.android.com/about/versions/11/privacy/storage)
- [Receiving shared text/content from other apps](https://developer.android.com/develop/ui/compose/sharing/receive)

## 6. Home-monitoring and Android permission boundary

The intended user experience is persistent, remotely accessible home monitoring after a local owner deliberately arms the feature and grants the required permissions. A paired device should not need a new local confirmation for every viewing session while the monitoring service remains active and the camera is available.

Implementation must stay within Android's foreground-service, camera, microphone, background-start and reboot rules:

- Explain the camera and microphone purpose at setup.
- Start camera foreground service only through a supported user-visible flow.
- Maintain the required foreground-service notification and platform privacy indicators.
- Show truthful armed/available/unavailable states.
- Handle process death, reboot, permission revocation, thermal constraints, battery restrictions and network loss explicitly.
- Never hide capture, bypass platform indicators, or claim guaranteed 24/7 access where Android/device firmware does not allow it.
- Investigate advanced legitimate deployment modes (for example, dedicated-device/device-owner provisioning) as a separate documented decision, not as a supposed runtime permission.

## 7. Engineering, compatibility and security

- Keep source code first-class in Git. Do not store release source archives at repository root.
- Preserve the existing application ID unless an explicit migration is planned and tested.
- Prefer modular, testable components with clear boundaries between game logic, shared UI, themes, account/device services, browser controller sessions and platform capabilities.
- Build the third-phone browser portal on the existing Firebase Authentication/Realtime Database and WebRTC/STUN/TURN foundation. Improve and extend the existing `web/` client; do not perform an unnecessary backend rewrite.
- Keep the browser controller J.A.R.V.I.S.-only and deliberately simple. Cute Mode remains an Android Nerds Only theme, not a web portal theme.
- Inspect source, maintenance, dependencies, licence and transitive dependencies before adapting third-party projects.
- Store secrets outside the public repository. Review all new files and build outputs before publishing.
- Validate on multiple Android sizes, orientations, densities and performance classes.
- Measure memory, battery, CPU/GPU and network behaviour for expensive features.
- Use automated checks where possible and retain real-device acceptance tests for camera, notifications, permissions, pairing, calls and transfers.

## 8. Definition of done for every goal

A goal is complete only when all applicable items below are true:

1. Scope and explicit exclusions are recorded.
2. The feature works end-to-end; no dead controls or placeholder interactions remain.
3. Relevant automated tests and static checks pass.
4. UI review covers representative screen sizes and states.
5. Nerds Only screens are checked in both J.A.R.V.I.S. and Cute Mode.
6. Sound and haptics are checked, muted and accessible where applicable.
7. Performance and lifecycle behaviour are checked at the level appropriate to the feature.
8. Regressions against the existing baseline are checked.
9. Known limitations, decisions and third-party attributions are documented.
10. README roadmap and progress log are updated with the commit and verification evidence.
11. The owner is given a clear summary and the next goal is not started until they explicitly say **Go**.

A passing build alone does not satisfy this definition.
