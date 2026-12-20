# Nerds Only — J.A.R.V.I.S. and Cute Mode theme resource reserve

**Status:** Source/licence reserve retained as provenance for the implemented themes (2026-12-20). The protected gate and both six-workspace themes were implemented and merged into `main` through PRs #25, #27, #29 and #30. This reserve remains outside Android Gradle source sets; adopted fonts are copied byte-for-byte into the theme modules.

## 1. Product boundary — preserve the existing decision

The two complete themes belong only inside the protected **Nerds Only** area, which remains the final destination at the bottom of the single nested Android-style Settings experience.

- Entering Nerds Only is the only place where the user chooses **J.A.R.V.I.S.** or **Cute Mode**.
- Once chosen, the theme covers the entire internal control suite: navigation, device overview, cards, forms, actions, status, dialogs, permission explanations, loading, empty, unavailable, error, success, diagnostics, and theme-specific touch/loading feedback.
- Do not recolour the arcade, ordinary Settings, game screens, or launcher icon.
- The third-phone browser portal remains J.A.R.V.I.S.-only. It has no Cute Mode selector and continues to reuse the existing Firebase Authentication, Realtime Database signalling and WebRTC core.
- The themes are different visual identities with the same information architecture, security rules, controls, accessibility meaning, and event semantics. A disabled camera means the same thing in both themes; only the visual and sound expression changes.

The theme chooser appears only after the owner opens the protected Nerds Only entry in ordinary Settings and passes the local gate. Goals 12–14 are now implemented and merged. The J.A.R.V.I.S. and Mochi dashboards expose the same Core, Nodes, Data, Notes, Comms and Systems workspaces; later pairing, durable messaging, screen sharing, remote input and home-monitoring services remain outside these goals.

## 2. Current Android architecture — build for what exists

Repository inspection on 2026-12-20 confirms:

- Native Android application written in **Java 17**.
- Android View hierarchy and custom Java UI classes (for example `SettingsActivity`, `SettingsCatalog`, `SettingsNavigator`, `SettingsStore`, and the existing custom game screens).
- `minSdk 26`, `compileSdk 35`, `targetSdk 34`.
- Current app dependencies include AndroidX Core 1.15.0, Firebase Auth/Database, and the WebRTC SDK. There is no Jetpack Compose, Material Components, Lottie, or MotionLayout dependency in the app module today.

### Recommended approach

Keep the existing View-based Java architecture for these theme goals. Implement the themes as a separate Nerds Only visual layer using:

- Android native styles and themes, semantic resource values, `ColorStateList`, `StateListDrawable`, `RippleDrawable`, `VectorDrawable`, and existing View components.
- A single semantic token contract for both themes, with independent theme-token values.
- A small set of shared internal components whose colours, surface, shape, typography, icon tint, motion and feedback are supplied by the selected theme.
- Android `ViewPropertyAnimator` and `AnimatedVectorDrawable` for simple interactions and state changes.
- Optional MotionLayout only if a multi-view transition genuinely benefits from it; optional Lottie only if an original, properly licensed vector animation cannot be made cleanly with native primitives.

Do **not** add a second UI framework or convert the whole app to Compose merely to skin the protected area. The upstream Material Components for Android project now explicitly labels its Views library as **maintenance mode**, with no planned feature releases. Compose is the current Android direction, but a migration of this existing Java app is a separate architectural project, not a prerequisite for these themes.

References:
- Android styles and themes for Views: https://developer.android.com/develop/ui/views/theming/themes
- Android theme design guidance: https://developer.android.com/design/ui/mobile/guides/styles/themes
- Android MotionLayout guidance: https://developer.android.com/develop/ui/views/animations/motionlayout
- AndroidX ConstraintLayout / MotionLayout source and Apache-2.0 license: https://github.com/androidx/constraintlayout
- Material Components for Android maintenance-mode notice: https://github.com/material-components/material-components-android

## 3. Visual direction

The implemented palettes live in the two theme modules. These directions record the design rationale; the runtime source of truth is `JarvisPalette` for J.A.R.V.I.S. and `MochiPalette` for Mochi Mode.

### J.A.R.V.I.S. — precise, technical, restrained

- Deep ink / graphite / midnight surfaces; cool white and pale blue text; restrained cyan or ice-blue accents.
- Clear instrument-panel hierarchy: one strong page title, compact status labels, readable data values, carefully grouped control cards, and precise section dividers.
- Use subtle grid geometry, thin outlines, short scan/charge transitions and selective glow only where they explain focus or state.
- Use Orbitron only for short display headings or a handful of key telemetry values. Use a conventional Android sans-serif for long paragraphs, help, legal, status explanations and small labels.
- The J.A.R.V.I.S. web portal should share the palette and icon semantics but remain a simpler mobile-first command console, not a native-screen clone.
- Avoid fake dashboards, meaningless numbers, constant radar sweeps, excessive bloom, tiny low-contrast labels, and sound on every touch.

### Cute Mode — warm, soft, tactile

- Warm cream / oat / blush / muted rose / lavender / mint accents, with deep plum or cocoa text for legibility.
- Rounded but disciplined cards and controls, layered surfaces, gentle shadows, soft illustrated touches, and small Mochi/teddy moments where they help explain a state.
- Use Fredoka for selected headings and Nunito for readable body and form text. Keep labels calm and functional.
- Use small sparkle or bounce accents only on meaningful events; the loading sequence can be gentle and expressive, but must not hold up the operation.
- Avoid low-contrast pastel text, childish clutter, stickers over every surface, loud cartoon sound, and excessive animation.

## 4. Shared semantic component system

The themes share one information architecture and the same read-only device-status and Notes contracts. Their presentation components remain theme-specific: J.A.R.V.I.S. uses the HUD/Orbitron language, while Mochi uses its own warm surfaces, Fredoka/Nunito typography and original Mochi/Pip drawings.

Suggested token roles:

- **Surfaces:** `canvas`, `surface`, `surfaceRaised`, `surfaceInteractive`, `surfaceSelected`, `overlay`.
- **Text:** `textPrimary`, `textSecondary`, `textDisabled`, `textOnAccent`.
- **Edges and focus:** `outline`, `outlineSubtle`, `focusRing`, `divider`.
- **Actions:** `accentPrimary`, `accentSecondary`, `accentMuted`.
- **States:** `stateSuccess`, `stateWarning`, `stateError`, `stateInfo`.
- **Typography:** `display`, `heading`, `body`, `bodyEmphasis`, `label`, `numeric`.
- **Shape and spacing:** shared semantic corner, spacing, component height, and icon-size roles; each theme may tune expression but not destroy layout consistency.
- **Motion and feedback:** `tap`, `toggle`, `open`, `close`, `confirm`, `reject`, `loadingStart`, `loadingReady`, `loadingStop`.

Required reusable components include:

1. Nerds Only entry/selection and theme identity header.
2. Device overview, paired-device card, capability and connection status.
3. Navigation bar/rail, page header, back action, breadcrumbs where necessary.
4. Section card, key/value row, event/diagnostic row, status chip and progress indicator.
5. Primary, secondary, quiet and destructive buttons.
6. Switch, slider, text entry, search, segmented choice and permission explanation.
7. Dialog, confirmation, bottom sheet, inline warning and retry surface.
8. Loading, empty, offline, permission missing, permission denied, unsupported, success and failure states.

A component must have coherent default, pressed, focused, selected, disabled, loading, error and unavailable states as applicable. No fake or dead controls.

## 5. Resource reserve — what is actually in Git

The reserve files live under `assets/themes/`, outside Android Gradle source sets. The three font source masters are copied byte-for-byte into the respective theme module's `res/font/` directories and are packaged from there with their notices. The Lucide SVG collection remains a source reserve; selected native theme vector resources are maintained in the module.

### Fonts — adopted from pinned source masters

- **Orbitron Variable** — J.A.R.V.I.S. display only.
- **Fredoka Variable** — Cute Mode headings.
- **Nunito Variable** — Cute Mode body and form text.

The original SIL Open Font License 1.1 files are stored beside each source master and copied into the matching theme module's third-party notices. Orbitron's licence states a Reserved Font Name, so its file remains unchanged. The three module font files were confirmed to have the same Git blob IDs as the reserve masters. The Google Fonts source commit and upstream blob IDs are in `assets/themes/resource-manifest.json`.

### Icons — staged with license

Twenty original Lucide SVG icons are staged under `assets/themes/icons/lucide/`, with the full ISC license and a README. The source revision and individual upstream blob IDs are recorded. The icons cover device, security, camera, microphone, storage, network, calls, messaging, notifications and diagnostics. They remain source masters; the entire icon set is not shipped. The J.A.R.V.I.S. module contains selected native vector assets, while Mochi uses its own original Canvas-drawn icon language and illustrations.

### Optional visual references — links only, not downloaded

- **Kenney UI Pack** — https://kenney-assets.itch.io/ui-pack — CC0 1.0. The publisher page describes 400+ sprites, five colour variations and separate/vector source files. It is a generic game UI/HUD reference kit, not a finished J.A.R.V.I.S. or Cute Mode design system. It is a name-your-own-price download; confirm a zero-price option before acquisition.
- **ambientCG** — https://ambientcg.com/ — the publisher states its asset files are CC0 1.0. This is optional texture material for mockups only; use native drawables/vector surfaces by default and avoid large full-screen textures on phones.

### Optional animation libraries — evaluated, not added

- **Native Android animation** is the default: property animators and AnimatedVectorDrawable avoid a new runtime dependency.
- **MotionLayout** from AndroidX ConstraintLayout is Apache-2.0 and works with Android Views. Consider it only for complex multi-view transitions; it is not currently in the app dependencies.
- **Lottie Android** is Apache-2.0 (the inspected upstream release metadata identifies 6.7.1). It is a possible View-based animation renderer, not an asset license. Every downloaded Lottie JSON animation needs its own creator/license review.
- **Material Components for Android (Views)** is not recommended as a new base dependency because its upstream repo announces maintenance mode. Do not confuse this with the separate Jetpack Compose Material 3 libraries.

### Free sound references — candidates only

`assets/themes/audio/README.md` records individually checked CC0 Freesound candidates for both theme identities. No sound binaries have been copied and none have been approved for runtime use. The current preferred theme-specific sources are Lowbit Lab's Sci-Fi UI & Hologram pack for J.A.R.V.I.S. and Eight Lanes' Bubble Mallet UI SFX for Mochi; both full packs are paid and have not been acquired. The CC0 links are a separate no-cost fallback pool only. Runtime sound integration and playback testing remain pending.

## 6. Licensing and reproducibility rules

This reserve prefers permissive/open licences: **CC0 1.0, ISC, Apache-2.0, and SIL OFL 1.1**. These allow personal use and generally permit redistribution with required notices. We are intentionally avoiding assets marked NonCommercial, assets with unclear provenance, and packs whose individual files have mixed or missing terms.

For every asset eventually used:

1. Verify the exact source page and the licence attached to that exact file.
2. Pin the upstream Git commit/tag or exact asset URL and preserve the source file's blob ID/checksum.
3. Keep the required copyright/licence notice. CC0 does not require credit, but keep creator/source information in the asset register anyway.
4. Preserve the unmodified original. If processing is needed, record tool/version, parameters, edits, and both original and processed SHA-256.
5. Bundle only the small set of resources actually used. No runtime dependence on a CDN or an internet connection.
6. Record font and icon notices in the app's third-party notices if the files are included in a release.
7. Re-check current licence terms at actual acquisition time; a research snapshot is not a perpetual guarantee that a remote page or pack will never change.

The reserve does not include paid content, film/game screenshots, trademark logos, proprietary soundtracks, or copied movie dialogue.

## 7. Implementation status and remaining work

Goals 12–14 have been implemented and merged into production Android source:

1. **Goal 12 — gate/navigation:** ordinary Settings opens the six-digit local passcode gate; successful verification opens the theme chooser; the selected, non-exported theme Activity launches.
2. **Goal 13 — J.A.R.V.I.S.:** the midnight-blue/cyan/ice/amber HUD and Orbitron visual language cover Core, Nodes, Data, Notes, Comms and Systems.
3. **Goal 14 — Mochi Mode:** the warm cream/rose/mint/lilac visual system, Fredoka/Nunito type and original Mochi/Pip illustrations cover the same six workspaces.
4. Both themes consume the same live device-status and owner-granted, read-only Notes contracts. The third-device dashboard also receives Notes through the authenticated WebRTC data channel.
5. Production Android CI and the separate Nerds Only module CI pass on the merged main branch.

The remaining acceptance is deliberately separate from implementation: review both themes on the physical Samsung Galaxy M06 5G and Redmi Pad, including TalkBack/focus, responsive layouts, text scaling, reduced motion, battery/memory/frame timing and audio. Theme-specific UI sound effects are not yet bundled: the two preferred full packs are paid and no purchase is assumed; the free CC0 list remains an alternate audition pool.

The third-phone portal expansion, mutual pairing, durable messaging, screen sharing, remote input and home-monitoring service belong to later roadmap goals. Do not silently claim these services are implemented merely because the themes expose a Comms or Systems workspace.

## 8. Theme acceptance checklist

- [x] Theme chooser is reachable only through the protected Nerds Only entry in ordinary Settings.
- [x] The J.A.R.V.I.S. and Mochi themes do not recolour the public arcade, ordinary Settings, launcher icon or game surfaces.
- [x] Both themes expose the same six workspaces in the same order: Core, Nodes, Data, Notes, Comms and Systems.
- [x] Both themes use the same device-status and Notes sources and preserve current/stale/unknown/denied/unavailable distinctions.
- [x] Camera, microphone, storage and notification states are shown only from host reports/Android permissions; missing values are not treated as granted or zero.
- [x] Reduced-motion preference is respected by both theme-entry animations.
- [x] Read-only Notes use owner-selected Storage Access Framework folders; private/encrypted app databases and protected Android/data or Android/obb paths are not bypassed.
- [x] Third-party font and icon licences/notices are retained with the packaged module assets; the reserve records exact upstream provenance.
- [ ] Physical-device review of TalkBack labels/state descriptions, DPAD/focus, 48dp touch targets, text scaling and contrast on both target devices.
- [ ] Physical-device review of narrow/large layouts, battery/memory/frame timing and animation smoothness.
- [ ] Theme UI sound selection, licence verification at acquisition, independent theme sound controller, volume/focus/lifecycle behaviour and phone/tablet/headphone playback.
- [ ] Any wider third-phone portal redesign remains a separate later goal; the current Notes reader integration does not claim full bidirectional control of both phones.

Full messaging, screen sharing and remote input are explicitly marked **not implemented** in the current capability matrix.
