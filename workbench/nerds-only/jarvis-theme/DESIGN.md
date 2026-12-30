# J.A.R.V.I.S. — Android visual skin

## Design objective

A cinematic personal systems console that still behaves like a readable phone interface. It should evoke the engineering instrumentation and spatial interfaces associated with Tony Stark's labs, not reproduce a particular Marvel screen, logo, movie frame, character, proprietary typeface, voice or soundtrack.

This is a native Android View skin backed by the shared read-only device-status and Notes access contracts. Device, transfer, call, permission and Notes values are supplied by the host/service layer. The skin never invents live state.

## Reference study and what was learned

The reference study used published screen-graphics work and interviews/production notes:

1. **Iron Man 2 — Perception / Marvel Studios.** Perception's case-study summary identifies the Stark smart phone, coffee table and mirror, plus extensive J.A.R.V.I.S. hologram development. It says the team's challenge was to balance sophistication with familiarity and realistic technology. That leads to a mobile-first information hierarchy rather than desktop-sized decorative HUD clutter. Reference: https://www.commarts.com/project/33506/iron-man-2 and https://www.youtube.com/watch?v=bilx8jswWcg
2. **Avengers: Age of Ultron — Territory Studio / Marvel Studios.** Territory describes evolving Stark Lab's visual language around engineering, robotics, AI, avionics and architecture, with authentic props and suit diagnostics. The UI was personality-led and grounded in researched technical disciplines. Reference: https://territorystudio.com/project/marvels-avengers-age-of-ultron/ and https://vimeo.com/126618429
3. **The Avengers — Cantina Creative.** The screen-design interview discusses multiple suit HUD modes, including diagnostic, battle and flight, and radar/environment representations that expand from 2D into spatial 3D. That suggests task-specific modes and progressive disclosure instead of putting every instrument on one phone screen. Reference: https://www.provideocoalition.com/marvels_the_avengers_taking_the_hud_to_new_heights/
4. **Iron Man interface analysis.** The HUDS+GUIS breakdown highlights the difference between the workshop's manipulable engineering projections and the suit's glanceable HUD. They should not be treated as one identical UI. Reference: https://www.hudsandguis.com/home/2011/02/13/ironman-hud-part-2

### Translation into this product

- Engineering language, not fake military clutter: node maps, diagnostics, transfer state, permission boundaries and activity logs each appear only where they explain a real feature.
- One hero instrument: the home dashboard gets one concentric core visualization; it does not compete with every card.
- Task-specific pages: Core, Nodes, Data, Notes, Comms and Systems divide different jobs; the same underlying status and read-only Notes source feed the relevant workspaces.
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
- JarvisMeterView: segmented track; callers pass measured storage/battery values and a textual equivalent. The view never supplies a default demonstration percentage.
- Shared Lucide-derived outline vectors: consistent 24-unit grid, rounded cap/join and tintable white master path.
- Cards, labels, navigation, meters, dialogs and forms will share the same semantic token and spacing contract. The theme changes visual treatment only, not actions, routes or permission meaning.

## Current preview routes

1. Core — live fleet metrics, registered-node summary, service readiness and workspace shortcuts.
2. Nodes — actual host identity, heartbeat, active browser sessions, permissions and relay reports.
3. Data — measured storage capacity, real transfer progress and host-confirmed transfer outcomes.
4. Notes — user-selected SAF folder sources, readable text-document metadata and on-demand read-only contents.
5. Comms — call standby, active call/session state and notification-access status.
6. Systems — diagnostics and a capability matrix that distinguishes working features from unavailable or not-yet-built surfaces.

The standalone workbench preview has no signed-in host or SAF folder grants, so it displays unavailable/unknown states. The production host supplies actual data through shared contracts; the skin never synthesises device names, file rows, note counts or transfer progress.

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

## Companion interface

The Core dashboard now opens a dedicated J.A.R.V.I.S. companion surface inside the protected theme module.

- An original schematic hologram assembles from cyan particles, resolves into a wireframe intelligence silhouette, and settles into rotating orbital rings, a luminous centre emitter, faint scan sweeps and restrained amber telemetry accents.
- The hologram has distinct idle, listening, analysis and speaking motion states. The assembly sequence runs once per view attachment; continuous motion stops when the view detaches or Android disables animations.
- The companion greets the owner with "Welcome back, sir." Spoken output uses Android TextToSpeech, preferring an available en-GB voice and a lower-pitch, measured cadence. It is a locally configured system voice, not a recording or clone of a film performer; exact timbre depends on the installed Android TTS engine and voice.
- Voice input is push-to-talk only. The microphone is not opened until the user taps LISTEN and grants Android's RECORD_AUDIO permission. Android's configured speech-recognition service performs recognition; offline recognition depends on the installed engine. No wake-word listener or background microphone service is added.
- Typed requests always remain available. The current local command set can report the shared device-status snapshot and navigate the six existing workspaces. It does not pretend to be a general AI model or issue remote device actions.
- Spoken output respects the app-wide mute and Nerds Only feedback-volume preferences, and has an independent voice on/off control.

The visual language is inspired by the supplied blue hologram / rotating-core reference, but its avatar and drawing are original project artwork. No video frames, film-derived suit artwork, recorded voice line, logos or soundtrack are bundled.

## Later integration contract

The future J.A.R.V.I.S. workspace should pass actual feature state to these UI components. Examples:

- Node cards receive real device identity, heartbeat, connection and per-session state.
- Trust panels receive account-authorisation and Android runtime-permission reports.
- Data rows and meters receive measured storage capacity and actual transfer events.
- Notes receive user-granted document-tree access; bodies are read on demand and never stored in Firebase.
- Calls show actual standby, permissions and active-session state. The dashboard itself does not open the camera.
- Message history appears only if a real messaging service is added; notification history remains distinct.

A label such as ONLINE, SECURE, CONNECTED or 68% must never be inferred from animation or hard-coded demonstration data in the production app. Notes are discoverable only through explicitly selected, persisted Android document-tree READ grants; private app databases and encrypted stores are never bypassed.

## Performance and accessibility

- Remain native Android Views; do not add Compose, React, WebView, Lottie or MotionLayout for this skin.
- Only one focal core animation runs on the active page. It stops when detached or reduced-motion is enabled.
- Avoid software blur and full-screen particle fields; rely on native gradients, strokes and a single hardware-accelerated custom view.
- Maintain readable contrast, TalkBack labels for actual controls, minimum 48dp action targets and support for font scaling.
- Test on the Galaxy M06 5G and Redmi Pad before production integration. The current source/CI build is not physical-device QA.
