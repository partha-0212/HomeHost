# Goal 03 — Mochi Hub mascot, icon family and arcade home screen

**Status:** Design package complete; runtime UI/game implementation is not included.  
**Branch:** `goal-03-mascot-home`

## Identity

The public-facing mascot is **Mochi**, a small cloud-foxling: soft ivory silhouette, short asymmetrical ears, curled plum tail, dark-plum eyes, rose cheeks and a teal four-point spark. The tail curl and forehead spark make the silhouette recognisable at small sizes. It is warm and curious, not babyish or hyperactive.

The wordmark is plain “Mochi Hub” text using the system rounded sans family. The launcher mark is the mascot alone—no text. It remains identical irrespective of which Nerds Only theme is selected.

## Mascot and launcher mark

Editable source: [identity-sheet.svg](../assets/arcade/identity-sheet.svg#mochi-mascot) (symbol `#mochi-mascot`).

For later Android adaptive-icon integration:
- separate flat plum background (`#684A91`) and transparent mascot foreground;
- keep ears, eyes, cheeks, tail and spark within the central 66% adaptive-icon safe zone;
- do not bake in OS mask, rounded-square corners, drop shadow or notification badge;
- prepare monochrome artwork separately for system theming;
- do not change legacy HomeHost launcher metadata in this design goal.

## Six-game icon family

The editable master source [identity-sheet.svg](../assets/arcade/identity-sheet.svg) contains symbols `#game-4096`, `#game-maze`, `#game-tetris`, `#game-snake`, `#game-sudoku` and `#game-minesweeper`, all with 160 × 160 viewBoxes and independent vector geometry.

| Game | Visual metaphor | Token family |
|---|---|---|
| 4096 | Three merging number tiles; front tile carries 4096 | Purple |
| Maze | Visible route threads a compact maze to its goal | Teal |
| Tetris | Falling tetromino cells in a stacked arrangement | Blue |
| Snake | Curved segmented snake with a readable head | Green |
| Sudoku | 3 × 3 number grid with one focused cell | Warm sand |
| Minesweeper | Classic radial mine and small flag | Rose/plum |

All share rounded geometry, common optical centre, consistent outline weight and a single secondary highlight. The art has no baked card background, label or shadow. Meaningful numerals are the only lettering inside game art.

## Arcade home screen

**Purpose: one glance, choose a game.** The home surface contains only the Mochi Hub identity, six game tiles and one discreet Settings destination.

- Header: 44–48dp mascot mark and “Mochi Hub” wordmark at left; a 48dp Settings gear target at right.
- Heading: “Choose a game”, left aligned below the header.
- Phone portrait: two equal columns and three rows.
- Tablet landscape: three equal columns and two balanced rows.
- No bottom navigation, profile, stats, streak, remote-device status, messages, camera, file controls, advertisements, promotional carousel or secondary shortcuts.

Visual handoff: [home-concepts.svg](../assets/arcade/home-concepts.svg) shows both device compositions.

## Responsive layout contract

| Available width | Columns | Page inset | Grid gap | Card behaviour |
|---:|---:|---:|---:|---|
| 320–599dp | 2 | 16–20dp | 12dp | Equal columns; square-to-1.08 card ratio |
| 600–839dp | 3 | 24dp | 16dp | Three balanced columns; cap tile width at 240dp |
| 840–1199dp | 3 | 32dp | 20dp | Three balanced columns; centred max-width content |
| 1200dp+ landscape | 3 | 40dp | 24dp | Three columns; max content width 1,188dp |

Six games intentionally remain two balanced rows on tablets. Narrow landscape phones may scroll vertically, but remain two columns.

## Tile and Settings contracts

- Same 20–22dp rounded card geometry, artwork slot and label baseline for every game.
- Reuse the Goal 02 surface/foreground colour pairs in `colors.xml`; do not add a second palette.
- Art is approximately 88–104dp on phones and 108–124dp on tablets.
- Label is separate real text, 18sp on phones and 20–22sp on tablets, and remains available to TalkBack.
- Each whole card is one accessible target labelled “Open [game name]”, with a minimum 48dp effective hit target.
- Press state: restrained tint/scale, 100–150ms, one ripple; no large bounce or idle animation.
- Keyboard/DPAD focus uses Goal 02 focus-ring token. Selection is not conveyed through colour alone.
- Settings is the only non-game home destination: one 48 × 48dp top-right gear with accessible label “Settings”; no duplicate bottom item.

## Accessibility and implementation handoff

- Preserve at least 4.5:1 text contrast using Goal 02 token pairs.
- Support font scaling, TalkBack, switch access, keyboard/DPAD and visible focus.
- Respect reduced motion; no automatic mascot animation is required.
- Keep SVG artwork separate from real UI text.
- Goal 04 should port the vector symbols to Android VectorDrawable/adaptive-icon resources, wire tokens and implement responsive layout.
- Do not modify `MainActivity`, current `AppTheme`, manifest label or launcher resource in Goal 03. The complete arcade shell is Goal 04.

## Goal 03 acceptance

- [x] One distinct mascot and stable launcher-mark direction.
- [x] Six original matching game-icon vectors.
- [x] Portrait and tablet home compositions.
- [x] Responsive breakpoints, tile geometry, Settings affordance and accessibility contract.
- [x] No device-control surfaces or extra home destinations.
- [x] Existing HomeHost runtime identity and UI untouched.


## Cold-start welcome refinement

A separate arcade-shell polish pass adds Mochi's one-shot cold-start greeting: a locally selected cute/flirty line appears in a speech bubble while Mochi pops in and winks once. The 280-line bank is restricted to general welcomes and harmless arcade-game jokes; it contains no references to private communications, device capabilities or the protected Nerds Only area. Returning from Settings does not replay it, reduced-motion preferences suppress movement, and the previous phrase index is stored locally to avoid immediate repetition. See [Mochi startup welcome](MOCHI-STARTUP-WELCOME.md) for the implementation and privacy boundary. This refinement does not begin Goal 06.


## Approved Mochi home-presence expansion

The original Goal 03 layout remains the implemented baseline. The planned Goal 24 expansion in [Mochi — Virtual Companion and Talkback Expansion](MOCHI-VIRTUAL-COMPANION-EXPANSION.md) supersedes the earlier “six tiles plus Settings only” home composition in one narrow way: add a compact, tappable Mochi character with one short prewritten comment/pose and a discreet one-game invitation bell. Remove the old “little play break” card rather than replacing it with another dashboard or promotional surface. The six-game grid and Settings remain the primary launcher destinations. A shared scheduler sometimes presents Mochi's comment as a silent thought and sometimes speaks it with a pre-generated Kiki clip; home has no microphone, live speech recognition or generated conversation. This is a future requirement; it is not implemented by this documentation update.
