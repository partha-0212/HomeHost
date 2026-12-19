# Mochi Hub — Arcade Design System

**Version:** 0.1 foundation  
**Status:** Defined in design resources; not yet connected to a visible screen  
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
| Canvas | `arcade_background` | `#FFF8F3` | Main page background |
| Surface | `arcade_surface` | `#FFFFFF` | Cards and settings surfaces |
| Subtle surface | `arcade_surface_subtle` | `#F6EDF5` | Group backgrounds |
| Selected surface | `arcade_surface_selected` | `#F0E5F3` | Selected/pressed emphasis |
| Primary text | `arcade_ink` | `#302936` | Titles and body copy |
| Secondary text | `arcade_ink_muted` | `#6D6472` | Supporting text |
| Outline | `arcade_outline` | `#E8DDE5` | Quiet separators |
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
| 4096 | `#EEE7F8` | `#46345D` | 9.1:1 |
| Maze | `#DDEFEA` | `#24564F` | 7.0:1 |
| Tetris | `#DEEAF9` | `#2F496C` | 7.5:1 |
| Snake | `#E1F0DF` | `#315831` | 6.9:1 |
| Sudoku | `#F8EBD2` | `#63481F` | 7.2:1 |
| Minesweeper | `#F6E1E8` | `#65394B` | 7.5:1 |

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
- selected/pressed state uses a restrained colour/elevation change, not a large bounce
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

This goal adds semantic Android colour, dimension and duration resources and the design documentation only. The current HomeHost settings screen remains unchanged. The tokens are not activated through the manifest theme until the arcade shell is built as a complete, reviewable UI. No placeholder arcade screen is being shipped in this milestone.
