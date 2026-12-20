# J.A.R.V.I.S. — Android visual skin

## Design objective

A cinematic personal systems console that still behaves like a readable phone interface. It should evoke the engineering instrumentation and spatial interfaces associated with Tony Stark's labs, not reproduce a particular Marvel screen, logo, movie frame, character, proprietary typeface, voice or soundtrack.

This is a presentation-only Android View skin. Real device, file-transfer, camera, message, call, permission and authentication state must be supplied by the existing feature/service layer later. Sample values in the preview are never live device state.

## Reference study and what was learned

The reference study used published screen-graphics work and interviews/production notes:

1. **Iron Man 2 — Perception / Marvel Studios.** Perception's case-study summary identifies the Stark smart phone, coffee table and mirror, plus extensive J.A.R.V.I.S. hologram development. It says the team's challenge was to balance sophistication with familiarity and realistic technology. That leads to a mobile-first information hierarchy rather than desktop-sized decorative HUD clutter. Reference: https://www.commarts.com/project/33506/iron-man-2 and https://www.youtube.com/watch?v=bilx8jswWcg
2. **Avengers: Age of Ultron — Territory Studio / Marvel Studios.** Territory describes evolving Stark Lab's visual language around engineering, robotics, AI, avionics and architecture, with authentic props and suit diagnostics. The UI was personality-led and grounded in researched technical disciplines. Reference: https://territorystudio.com/project/marvels-avengers-age-of-ultron/ and https://vimeo.com/126618429
3. **The Avengers — Cantina Creative.** The screen-design interview discusses multiple suit HUD modes, including diagnostic, battle and flight, and radar/environment representations that expand from 2D into spatial 3D. That suggests task-specific modes and progressive disclosure instead of putting every instrument on one phone screen. Reference: https://www.provideocoalition.com/marvels_the_avengers_taking_the_hud_to_new_heights/
4. **Iron Man interface analysis.** The HUDS+GUIS breakdown highlights the difference between the workshop's manipulable engineering projections and the suit's glanceable HUD. They should not be treated as one identical UI. Reference: https://www.hudsandguis.com/home/2011/02/13/ironman-hud-part-2

### Translation into this product

- Engineering language, not fake military clutter: node maps, diagnostics, transfer state, permission boundaries and activity logs each appear only where they explain a real feature.
- One hero instrument: the home dashboard gets one concentric core visualization; it does not compete with every card.
- Task-specific pages: Core, Nodes, Data and Comms divide different jobs, so each can have its own appropriate controls later.
- Layered glass-like depth: dark blue surfaces, fine cyan edges, small reticle corners and subtle gradients. No constant scanline overlays or blinking text.
- Readable at phone scale: hierarchy, 44–48dp control hit areas, 12sp+ body copy and larger primary values. Small monospace labels are metadata only, never the sole communication of status.
- Motion has a job: the core rotates slowly as a focal visual and stops when detached, paused or system animations are disabled. No animated background loop, no fake activity and no decorative motion that delays an action.

## Semantic palette

| Role | Token | Value |
|---|---|---|
| App background | Canvas | #050C15 |
| Base panel | Surface | #0A1724 |
| Raised panel | Surface raised | #0E2030 |
| Instrument panel | Surface blue | #10283A |
| Hairline edge | Outline | #1A4056 |
| Focus edge | Outline bright | #28657C |
| Primary signal | Cyan | #35DDF4 |
| Bright signal | Cyan bright | #9AF4FF |
| Main text | Ice | #E0F5FC |
| Secondary text | Muted | #7895AA |
| Caution | Amber | #E6B36F |
| Success | Green | #5EE0B4 |
| Error | Red | #FF7583 |

Do not use cyan glow as the default border for every surface. Accent colour is reserved for selection, focus, active state and important information.

## Typography

- Orbitron Variable is used selectively for the theme title, major numeric values and concise headings.
- System sans-serif is used for readable explanatory body copy.
- System monospace is used for compact metadata, IDs, timestamps and technical labels.
- Orbitron is bundled unchanged; its OFL notice includes the Reserved Font Name "Orbitron". Do not modify the font file or rename its family.

## Component rules

- HudPanel: dark gradient surface, one-pixel perimeter and short corner reticles. No heavy bevel or glow.
- JarvisCoreView: original concentric rings, ticks and a soft radial centre. Decorative only; never presented as a literal battery, power source or system health reading.
- JarvisMeterView: segmented track; later callers must pass a real measured value and a textual equivalent.
- Shared Lucide-derived outline vectors: consistent 24-unit grid, rounded cap/join and tintable white master path.
- Cards, labels, navigation, meters, dialogs and forms will share the same semantic token and spacing contract. The theme changes visual treatment only, not actions, routes or permission meaning.

## Current preview routes

1. Core — central instrumentation, node summary, module shortcuts and sample activity log.
2. Nodes — device identity cards and trust/permission state.
3. Data — file rows, storage meters and a transfer-progress treatment.
4. Comms — Home Watch, messages and calls presentation.

The bottom navigation between these static samples is interactive. Every device, storage, progress, camera and communication value is labelled as preview/mock/sample. Buttons are intentionally inert. No protocol, permission, API or service is called from the theme.

## Open-source resource choices

### Orbitron Variable — SIL Open Font License 1.1

- Upstream project: https://github.com/theleagueof/orbitron
- Staged source revision: Google Fonts mirror commit ba5b6e57f9ba58c967fbe54dafb5eaa12fcc77c9
- Staged original blob SHA-1: 1fc54ce7116a6ec549f37358466bcc92f9a72c33
- Bundled file: src/main/res/font/orbitron_variable.ttf
- Notice: src/main/assets/third_party/Orbitron-OFL.txt
- Kept unchanged to respect the license's Reserved Font Name.

### Lucide icons — ISC License

- Upstream project: https://github.com/lucide-icons/lucide
- Source revision: 800d7ece06c5849706e449a2de95437cdc769bf8
- Bundled output: selected Android VectorDrawable paths in src/main/res/drawable/ic_jarvis_*.xml
- Notice: src/main/assets/third_party/Lucide-ISC-LICENSE.txt
- Only the small semantic set needed for the mobile prototype is included.

### Community UI project review

- masterdeepak15/jarvis-ui documents an MIT-licensed React HUD component kit. Its component taxonomy (panels, status labels, radial meters and mode-specific controls) informed the design audit, but its React package is not imported because this product is native Android Views/Java. Source: https://github.com/masterdeepak15/jarvis-ui
- eadmin2/jarvis_ai is MIT-licensed and demonstrates a local voice/HUD control-centre composition, but it depends on a Hermes Agent, a Python service and optional ElevenLabs voice. It is not a suitable UI dependency for this mobile-only aesthetic slice. Source: https://github.com/eadmin2/jarvis_ai
- Fan repositories without a verifiable license were not copied or bundled. No film-derived images, Marvel logos, Iron Man marks, voice lines or soundtrack assets are used.

## Later integration contract

The future J.A.R.V.I.S. workspace should pass actual feature state to these UI components. Examples:

- Node cards receive real paired-device identity, last-seen time and connection state.
- Trust panels receive server/account authorisation and Android runtime permission states.
- Data rows and meters receive file metadata and actual transfer events.
- Home Watch renders the actual camera permission, consent and stream lifecycle.
- Messages and calls show the actual session, connection and mute state.

A label such as ONLINE, SECURE, CONNECTED or 68% must never be inferred from animation or hard-coded demonstration data in the production app.

## Performance and accessibility

- Remain native Android Views; do not add Compose, React, WebView, Lottie or MotionLayout for this skin.
- Only one focal core animation runs on the active page. It stops when detached or reduced-motion is enabled.
- Avoid software blur and full-screen particle fields; rely on native gradients, strokes and a single hardware-accelerated custom view.
- Maintain readable contrast, TalkBack labels for actual controls, minimum 48dp action targets and support for font scaling.
- Test on the Galaxy M06 5G and Redmi Pad before production integration. The current source/CI build is not physical-device QA.
