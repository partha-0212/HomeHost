# Mochi Hub — Arcade Design System

**Version:** 0.3 — Premium game marks, swipe-first Number Garden and tactile motion  
**Status:** Soft Arcade foundation and revision 0.3 premium-game-mark/swipe-first refinement merged to `main`; CI passed; owner device review pending  
**Applies to:** Arcade, all six game surfaces, and ordinary Settings.  
**Does not apply to:** Nerds Only, which will have its own two complete themes.

This document defines the visual contract for the public-facing portion of the app. The goal is a polished, warm, tactile game-zone identity: colourful and expressive, but organised and quiet enough to use every day. It must not look like six unrelated games glued together.

## 1. Visual direction

**Working direction: Soft Arcade.**

The base canvas is warm ivory, with white and pale-tinted surfaces, dark plum-ink text, and a restrained set of jewel-like accents. The six game cards each receive an identity colour family, but use the same card geometry, typography, icon treatment and interaction behaviour.

Avoid:
- rainbow gradients used as decoration without meaning
- random glassmorphism or heavy blur
- excessive drop shadows, outlines and nested containers
- different corner radii on every screen
- emoji as the primary icon system
- game-specific typography that breaks the shared shell
- tiny labels or low-contrast pastel text
- animation that delays access to a game

The identity should feel friendly and considered, not babyish. Cute illustrations belong in the mascot and game artwork; the entire interface should not be covered in teddy bears.

## 2. Semantic colour tokens

The authoritative Android token definitions live in:
- `android/app/src/main/res/values/colors.xml`
- `android/app/src/main/res/values/dimens.xml`
- `android/app/src/main/res/values/integers.xml`

Do not copy hex values into Java view code. Use the semantic resources.

| Role | Token | Value | Use |
|---|---|---:|---|
| Canvas | `arcade_background` | `#FAF4F0` | Main page background |
| Surface | `arcade_surface` | `#FFFFFF` | Cards and settings surfaces |
| Subtle surface | `arcade_surface_subtle` | `#F2E7F1` | Group backgrounds |
| Selected surface | `arcade_surface_selected` | `#EBDDEB` | Selected/pressed emphasis |
| Primary text | `arcade_ink` | `#302936` | Titles and body copy |
| Secondary text | `arcade_ink_muted` | `#625A67` | Supporting text |
| Outline | `arcade_outline` | `#DED0DC` | Quiet separators |
| Primary action | `arcade_accent_primary` | `#684A91` | Main CTA and active controls |
| Secondary accent | `arcade_accent_secondary` | `#B84770` | Warm highlight |
| Teal accent | `arcade_accent_teal` | `#277A72` | Secondary action/status |
| Warm accent | `arcade_accent_warm` | `#8A5A16` | Progress/highlight |
| Error | `arcade_state_error` | `#B33A42` | Destructive/error states |
| Success | `arcade_state_success` | `#26734D` | Successful state |
| Focus | `arcade_focus_ring` | `#395E9B` | Keyboard/accessibility focus |

### Game-card colour families

| Game | Background | Foreground | Minimum contrast |
|---|---:|---:|---:|
| 4096 | `#E9DFF4` | `#443155` | 9.0:1 |
| Maze | `#D6EAE4` | `#234F48` | 7.3:1 |
| Tetris | `#DAE7F7` | `#2D476C` | 7.5:1 |
| Snake | `#DCEBDD` | `#315530` | 6.9:1 |
| Sudoku | `#F5E7CB` | `#60451E` | 7.3:1 |
| Minesweeper | `#F3DDE5` | `#61364B` | 7.6:1 |

Contrast ratios were calculated using the WCAG relative-luminance formula for each foreground/background pair. The intended threshold is at least 4.5:1 for ordinary text. These are palette-level calculations; actual rendered components still need testing for opacity, overlays, disabled state and text size.

### Colour rules

- Colour never carries meaning by itself. Pair status/selection colours with labels, icons or shape.
- Do not use the warm accent for long body text on white unless the contrast check passes.
- Disabled controls use both reduced emphasis and a non-interactive state; do not rely on opacity alone.
- Focus indication must remain visible against both the canvas and tinted cards.
- The Nerds Only theme palette is a separate decision and must not reuse this palette as a skin.

## 3. Typography

Use Android system fonts to keep APK size small and rendering consistent.

| Role | Family | Size | Weight |
|---|---|---:|---|
| Arcade wordmark / hero | `sans-serif-rounded` | 30sp | Bold |
| Screen title | `sans-serif-rounded` | 24sp | Bold |
| Section heading | `sans-serif-medium` | 18sp | Medium |
| Game title | `sans-serif-rounded` | 18sp | Bold |
| Body | `sans-serif` | 16sp | Regular |
| Supporting text | `sans-serif` | 14sp | Regular |
| Metadata | `sans-serif-medium` | 12sp | Medium |

Rules:
- Use scalable `sp`, never fixed pixel sizes.
- Keep line-height comfortable and avoid all-caps for normal navigation.
- Use tabular numerals for scores, timers and statistics where alignment matters.
- Do not put essential labels inside illustrations.
- Support system font scaling without clipping game cards or Settings rows.

## 4. Spacing, shape and elevation

A four-point base grid is used. The defined sequence is 4, 8, 12, 16, 20, 24, 32 and 40dp.

- Page horizontal inset: 20dp baseline; adapt to available width.
- Game-card inner padding: 16dp.
- Game-grid gap: 12dp.
- Control corners: 12dp.
- Standard card corners: 18dp.
- Feature-card corners: 24dp.
- Dialog corners: 28dp.
- Minimum interactive touch target: 48 × 48dp.
- Icons: 20dp small, 24dp standard, 32dp feature.

Use surface separation and spacing before adding shadows. Standard cards should have no more than a restrained 1–2dp elevation unless the component is actively raised. Avoid stacking cards inside cards.

## 5. Layout and responsive behaviour

The layout adapts to the available content width, not a hard-coded device model.

- Narrow portrait: two game columns.
- Wider portrait / compact tablet: three columns when each tile remains comfortably readable.
- Landscape / large tablet: three or four columns based on available width and the artwork's legibility.
- Constrain text and control widths; avoid stretching a single game card across a tablet screen.
- Preserve a clear page inset and consistent gutters.
- Respect status/navigation bars, display cut-outs, edge-to-edge insets and keyboard resizing.
- Scroll only the content region that needs scrolling; keep primary navigation and page identity stable.

The first arcade screen contains game tiles plus one discreet Settings entry. It must not contain device status, chat, camera, file or remote-control surfaces.

## 6. Component contracts

### Game tile

One reusable component for all six games:
- same card geometry, image/illustration area, title baseline and internal padding
- game-specific accent family from the token set
- one clear accessible label and click/focus state
- artwork remains separate from text so scaling and localisation do not break it
- selected/pressed state uses a restrained colour/elevation change and short press-in/glide-out response, not a large bounce
- no dead controls or “coming soon” tiles in a finished arcade

### Settings row

- minimum height 64dp, with at least a 48dp effective touch target
- one leading icon, title, optional single-line explanation/value, trailing navigation/status affordance
- clicking opens a distinct sub-page where applicable
- do not expose every setting under a category heading on the landing page
- use consistent row order, indentation and back-navigation state

### Buttons and controls

- one primary filled action per screen where possible
- secondary actions use tonal/outlined treatment
- destructive actions are labelled plainly and visually distinct
- switches and sliders retain Android accessibility semantics
- pressed, focused, disabled, loading and error states are defined centrally

### Icons and illustrations

- use one coherent vector icon family; consistent stroke weight, optical size and baseline
- game marks should use layered silhouettes, restrained shading and one clear focal symbol; avoid the bare outline/prototype look
- keep each mark recognisable at compact phone sizes and larger tablet tiles
- use custom illustration only where it helps identify a game or add character
- keep game artwork's palette subordinate to text and control contrast
- avoid platform emoji as replacement icons
- use vector drawables for common icons and compressed raster art for complex illustration

## 7. Motion system

Motion is functional: it explains hierarchy, state change and navigation. It must not slow down launching a game.

| Token | Duration | Use |
|---|---:|---|
| Micro | 100ms | Press/highlight response |
| Short | 150ms | Small state change |
| Standard | 200ms | Selection and control transitions |
| Container | 250ms | Card expansion / local content change |
| Large | 300ms | Page or sheet transition |
| Emphasized | 350ms | One deliberate hero transition only |

Easing:
- Standard movement: Material standard curve, approximately cubic-bezier(0.2, 0, 0, 1).
- Entering content: decelerate into place.
- Exiting content: accelerate away.
- No spring overshoot on core game controls, Settings toggles or error states.

Rules:
- Animate transform/alpha/colour rather than repeatedly rebuilding complex layouts.
- Never animate a control in a way that moves its hit target away from its visual position.
- Stop or simplify motion when the app is backgrounded.
- Respect Android animator duration scale and reduced-motion/accessibility settings.
- Avoid continuous idle animations; no heavy particle systems or background video on the arcade home screen.
- Target stable 60fps on mid-range devices. Avoid allocations in custom drawing paths and keep view hierarchies shallow.

The chosen duration family follows the semantic short/medium scale documented by the Android Material Components motion system. We deliberately use only the short-to-medium portion for routine interactions.

## 8. Accessibility and quality gates

- Text contrast: at least 4.5:1 for ordinary text.
- Large text and important non-text affordances: check the relevant WCAG contrast thresholds.
- Minimum touch target: 48dp.
- TalkBack: meaningful labels, logical traversal order, no duplicate announcements.
- Support font scaling and landscape/large-screen constraints.
- Respect reduced motion and system haptic settings.
- Never communicate success/error through colour or sound alone.
- Inspect every screen at narrow phone and tablet widths before acceptance.
- Profile real-device frame pacing and memory before adding decorative effects.

## 9. Implementation boundary for this goal

The original foundation defined the reusable tokens and quality rules. Version 0.2 activates a game-specific visual layer inside the existing Soft Arcade language; it does not create a second overall theme or alter Nerds Only.

## 10. Public arcade design tree — revision 0.3

<pre>
Mochi Hub
├── Cold start · Mochi's welcome
│   ├── Open-eyed Mochi + local preparation
│   ├── Random greeting · 4.8s reading window
│   ├── Quiet look-at-Mochi pause
│   ├── Final wink
│   └── Fade reveals arcade home
├── Arcade home
│   ├── Six game tiles
│   └── Ordinary Settings entry
└── Game surfaces · shared Soft Arcade foundation
    └── 4096 · Mochi's Number Garden
        ├── Compact game toolbar + target badge
        ├── Unified score / personal-best ribbon
        ├── Larger 4×4 board + value-colour ladder
        ├── Mochi companion docked below the board
        ├── Undo / new-board actions
        ├── Touch-only directional swipes
        └── Win / continue / no-moves states
</pre>

The tree is a design hierarchy, not a permission map. The private device-control area remains a separate Settings destination and is not part of this public game surface.

## 11. 4096 visual language — Mochi's Number Garden

The 4096 page keeps the same system type and spacing, with a slightly clearer colour hierarchy and swipe-first touch interaction:

- **Floating companion dock:** original Mochi artwork sits below the board with a speech bubble above its head. Mochi reacts to confirmed game events; no mascot animation runs continuously.
- **Score ribbon:** current score and personal best share one surface with a clear divider. Tabular numerals keep them stable as numbers grow.
- **Board tray:** a softly tinted lavender frame gives the 4×4 board a visible home without competing with the tiles.
- **Value ladder:** tile values move through coordinated lavender, rose, peach, honey, sage and teal surfaces. The 4096 tile uses the primary plum accent with light text. The ladder is semantic Android colour resources, not inline Java hex values.
- **Input:** the board is the sole visible directional movement surface. Swipe in four directions to move; no arrow pad or keyboard hint is shown. Undo and New board remain separate labelled actions. TalkBack receives non-visual directional custom actions on the board.
- **Character feedback:** Mochi's short line changes for ordinary shifts, small merges, large merges, undo, victory and no-moves states. The board remains the main visual focus.

### 4096 value ladder tokens

| Tile | Token |
|---:|---|
| Empty | game4096_cell_empty |
| 2 / 4 / 8 | game4096_cell_2, _4, _8 |
| 16 / 32 / 64 | game4096_cell_16, _32, _64 |
| 128 / 256 / 512 | game4096_cell_128, _256, _512 |
| 1024 / 2048 / 4096+ | game4096_cell_1024, _2048, _4096 |

Every numbered surface uses arcade_ink except 4096 and larger, which use arcade_on_accent. The palette is checked for at least 4.5:1 text contrast by the source validator.

## 12. Cold-start sequence and preparation boundary

The cold-start sequence is intentionally longer than a conventional splash because it now has two jobs: let local app preparation happen without blocking the UI thread, then give Mochi a readable greeting and a final character beat.

| Time from fresh launch | Visual / system phase |
|---:|---|
| 0.0–3.2s | Mochi stays visible with open eyes; a quiet preparation indicator runs while local preferences, Settings/game catalog metadata and local 4096 best-score metadata are warmed on a worker thread. |
| 3.2–8.0s | The random speech bubble appears with Mochi open-eyed and remains readable for 4.8 seconds. |
| 8.0–8.8s | The speech bubble clears; Mochi remains open-eyed for a deliberate look pause. |
| 8.8–9.7s | Mochi winks and holds the expression for 0.9 seconds. |
| 9.7–10.3s | A 0.6-second fade reveals the already-built arcade home. |

The 10.3-second schedule is a minimum choreography, not a claim that every task consumes the whole interval. Preparation is asynchronous and best-effort; failures in optional local warm-up do not hold launch or crash the Activity. Reduced Motion suppresses spatial/alpha animation but preserves the ordered story beats and the same minimum duration.

### Future Android startup tasks

The worker is an extension point, not permission to start every Android capability when the launcher opens.

- Safe startup candidates: local preference reads, static catalog preparation, lightweight local metadata, and UI-asset readiness.
- Any future service task must first confirm a saved explicit opt-in, the required current Android permissions, OS lifecycle eligibility and the required persistent notification behaviour.
- Camera/microphone capture, notification-history access, broad storage access/scanning, Firebase/network sessions and HostService are **not** started by this splash.
- No permission prompt is shown during the greeting. Denied or unavailable capabilities remain unavailable until the user enters their dedicated flow.
- Startup tasks must be idempotent, bounded, cancellable/deferable and non-blocking. The UI must continue to home even if optional preparation fails.

This keeps the splash useful as an initialization window without disguising a permission or background-service transition as a cosmetic loading screen.


## 13. Premium arcade interaction refinement

- The six home-game marks use a shared illustration grammar: dimensional silhouettes, consistent outline weight, layered light/shadow facets and one clear focal detail. The art remains vector-based so it scales cleanly.
- The colour balance moves one step deeper: game-card fills are slightly more distinct, outlines are easier to see, and muted text is darker. Semantic foreground colours remain within the WCAG text-contrast target.
- Home tiles and icon actions use a 90ms press-in and 210ms glide-out response. Route changes use a 260ms entering transform and 150ms exiting transform with standard cubic easing.
- Number Garden is swipe-first. The directional pad and keyboard movement are removed; the board grows to 520dp where available and Mochi moves to the lower dock so the board does not share its width with a side rail.
- TalkBack keeps four non-visual directional custom actions attached to the board. These do not render as buttons and do not change the visual swipe-only interaction model.
- Board contact uses a small 0.6% press response. Tile arrival uses a restrained 200ms stagger rather than a pronounced bounce. All effects respect Reduced Motion/system animator scale.


The revision 0.3 game-card contrast pairs above use the current Android palette tokens and the WCAG relative-luminance formula. Their text contrast remains comfortably above the 4.5:1 ordinary-text target; actual composited/disabled states still require rendered UI inspection.
