# Nerds Only — J.A.R.V.I.S. and Cute Mode theme resource reserve

**Status:** Research and source-reservation handoff only (2026-12-20). No visible UI, theme selector, app dependency, game code, or runtime behaviour is changed by this work.

## 1. Product boundary — preserve the existing decision

The two complete themes belong only inside the protected **Nerds Only** area, which remains the final destination at the bottom of the single nested Android-style Settings experience.

- Entering Nerds Only is the only place where the user chooses **J.A.R.V.I.S.** or **Cute Mode**.
- Once chosen, the theme covers the entire internal control suite: navigation, device overview, cards, forms, actions, status, dialogs, permission explanations, loading, empty, unavailable, error, success, diagnostics, and theme-specific touch/loading feedback.
- Do not recolour the arcade, ordinary Settings, game screens, or launcher icon.
- The third-phone browser portal remains J.A.R.V.I.S.-only. It has no Cute Mode selector and continues to reuse the existing Firebase Authentication, Realtime Database signalling and WebRTC core.
- The themes are different visual identities with the same information architecture, security rules, controls, accessibility meaning, and event semantics. A disabled camera means the same thing in both themes; only the visual and sound expression changes.

The theme chooser must not appear in the arcade or ordinary Settings. This work only prepares resources and an implementation handoff; the already queued theme goals remain queued.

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

These are design directions, not final locked hex palettes. The final colour, shape, texture and animation tokens should be reviewed in the theme implementation goals rather than silently imposed by this research branch.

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

The themes should not fork the app's functionality or build two separate versions of every screen. Define semantic roles once and resolve their appearance through the selected theme.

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

The staged resources live under `assets/themes/`, outside `android/app/src/main/res/`; therefore the Android build does not automatically package them.

### Fonts — staged with notices

- **Orbitron Variable** — J.A.R.V.I.S. display only.
- **Fredoka Variable** — Cute Mode headings.
- **Nunito Variable** — Cute Mode body and form text.

The original SIL Open Font License 1.1 files are stored beside each font. Orbitron's license states a Reserved Font Name, so the font is kept unchanged. The Google Fonts source commit, paths and Git blob IDs are in `assets/themes/resource-manifest.json`.

### Icons — staged with license

Twenty original Lucide SVG icons are staged under `assets/themes/icons/lucide/`, with the full ISC license and a README. The source revision and individual upstream blob IDs are recorded. The icons cover device, security, camera, microphone, storage, network, calls, messaging, notifications and diagnostics. They are source masters for later selected conversion to Android VectorDrawable; the entire icon set should not be shipped in the app.

### Optional visual references — links only, not downloaded

- **Kenney UI Pack** — https://kenney-assets.itch.io/ui-pack — CC0 1.0. The publisher page describes 400+ sprites, five colour variations and separate/vector source files. It is a generic game UI/HUD reference kit, not a finished J.A.R.V.I.S. or Cute Mode design system. It is a name-your-own-price download; confirm a zero-price option before acquisition.
- **ambientCG** — https://ambientcg.com/ — the publisher states its asset files are CC0 1.0. This is optional texture material for mockups only; use native drawables/vector surfaces by default and avoid large full-screen textures on phones.

### Optional animation libraries — evaluated, not added

- **Native Android animation** is the default: property animators and AnimatedVectorDrawable avoid a new runtime dependency.
- **MotionLayout** from AndroidX ConstraintLayout is Apache-2.0 and works with Android Views. Consider it only for complex multi-view transitions; it is not currently in the app dependencies.
- **Lottie Android** is Apache-2.0 (the inspected upstream release metadata identifies 6.7.1). It is a possible View-based animation renderer, not an asset license. Every downloaded Lottie JSON animation needs its own creator/license review.
- **Material Components for Android (Views)** is not recommended as a new base dependency because its upstream repo announces maintenance mode. Do not confuse this with the separate Jetpack Compose Material 3 libraries.

### Free sound references — candidates only

`assets/themes/audio/README.md` records individually checked CC0 Freesound candidates for both theme identities. No sound binaries have been copied and none have been approved for runtime use. Existing owner-approved J.A.R.V.I.S. and Cute Mode audio-source decisions remain untouched; these links are a no-cost alternative pool only.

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

## 7. Implementation sequence after the game layer

The current project roadmap still governs when implementation begins:

1. Finish the remaining queued game modules and their applicable acceptance checks.
2. Build the protected Nerds Only entry, gate and internal navigation.
3. Implement the complete J.A.R.V.I.S. Android theme as its own goal.
4. Implement the complete Cute Mode Android theme as its own goal.
5. Test both themes across every internal route and state, then complete the cross-device/security/accessibility/performance hardening that the roadmap assigns later.
6. Redesign the third-phone browser portal separately as J.A.R.V.I.S.-only, retaining the existing Firebase/WebRTC architecture.

Do not start theme implementation as part of this research reserve or quietly mix it into a game milestone.

## 8. Theme acceptance checklist

- [ ] Theme chooser is only inside Nerds Only.
- [ ] No J.A.R.V.I.S./Cute Mode styling leaks into the arcade, ordinary Settings, launcher icon or game surfaces.
- [ ] Every internal destination and every state has both theme variants.
- [ ] Both themes preserve the same actions, route stack, permission boundaries, data, status meaning and error handling.
- [ ] No camera, microphone, storage, notification, network or remote-device capability appears available unless the real device-side permission/service state supports it.
- [ ] TalkBack labels/state descriptions, keyboard/DPAD focus, 48dp minimum touch targets, text scaling and contrast are checked.
- [ ] Reduced-motion settings suppress nonessential theme animation; animation never delays or misrepresents an operation.
- [ ] UI sound, game sound, notifications and global mute remain separate; theme sound does not compete with calls.
- [ ] No asset is added to the APK without exact license, attribution/notice, source and checksum.
- [ ] Device tests cover narrow phones and larger screens, with battery/memory/frame-time checks for decorative effects.
- [ ] The web portal is J.A.R.V.I.S.-only and still works with both Android phones.

