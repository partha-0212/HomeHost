# Goal 04 — Arcade shell and reusable navigation

**Status:** Runtime shell, shared arcade component kit and navigation implemented; game and Settings destinations intentionally remain future-goal handoffs.  
**Android entry:** `ArcadeActivity`  
**Navigation:** `ArcadeNavigator`

## Runtime structure

- `ArcadeActivity` is the sole exported launcher Activity. It renders the Mochi Hub home and the route handoff surface.
- `ArcadeNavigator` owns route identity and a back stack independent of Android Views. HOME is the root; SETTINGS and six typed game routes are child destinations.
- The Activity serializes the current route and route history into saved instance state. System Back and the visible Back affordance pop the same stack.
- The route model is deliberately small. A future Settings or game module can replace its handoff screen without introducing another competing navigation stack.

## Arcade home contract

- Header: 46dp Mochi mark, “Mochi Hub” wordmark and one 48dp Settings target.
- Main prompt: “Choose a game”.
- Below 600dp: two equal columns; 600dp and wider: three equal columns. The six entries remain balanced with equal card geometry.
- Page insets adapt from 16–20dp on narrow phones to 40dp on large windows. Grid gaps adapt from 12dp to 24dp. The content width is bounded and centred.
- Each game card reuses its Goal 02 semantic background/foreground pair, Goal 03 VectorDrawable artwork, standard 18dp card radius and system rounded type.
- Game labels are 18sp on narrow phones and 20sp from 600dp upward; all labels remain separate scalable text.
- A card is one accessible “Open [game]” focus/click target. It has a visible focus stroke and a bounded ripple. The Settings destination uses one 48dp header target with the same visible focus treatment.
- No profile, stats, account panel, device status, files, messages, calls, camera, notification history or remote controls appear on the arcade surface. The single Settings entry opens the internal `SettingsActivity`.

## Shared component foundation

`ArcadeComponents.java` is the shared view-building layer for the public arcade and ordinary Settings. It exposes:
- `text(...)` for scalable, consistently styled text;
- `roundedSurface(...)` and `ripple(...)` for token-driven shapes and pressed feedback;
- `iconAction(...)` for accessible, focusable icon actions with a 48dp touch target and visible keyboard/DPAD focus;
- `gameTile(...)` for one coherent game-card implementation with artwork, independent text, focus outline, ripple and accessible action label.

Activities own page composition and route decisions; the shared component factory owns common presentation and interaction behaviour. Goal 05 should use these building blocks instead of creating a second card/button visual system.

## Mochi character refinement

The shell includes a modest welcome panel between the wordmark header and game grid:
- a soft selected-surface panel with the eyebrow “MOCHI'S ARCADE”;
- the short message “A little play break?” and a restrained supporting line;
- a larger Mochi illustration inside a warm circular art well, with one small sparkle mark.

This gives the home screen a stronger mascot-led identity while keeping the six game tiles as the dominant choices. There is no idle animation, autoplay, noisy background pattern or extra destination.

## Launcher identity

The manifest uses the Mochi Hub label and adaptive icon resources (`ic_launcher` / `ic_launcher_round`). The foreground is a transparent vector; the solid plum background is separate. Character artwork is scaled to the central 66% safe region to account for launcher masks. A separate monochrome vector is provided for supported system theming. The mascot itself does not change with either future Nerds Only theme.

## Navigation handoff behaviour

The shell is implemented before the destination features by design. Selecting a game opens a named handoff that says the route is connected but gameplay belongs to that game's dedicated milestone. Settings opens a separate handoff that identifies Goal 05 as the implementation milestone. These screens have a working Back path and do not claim that a game or Settings page is already usable.

This is a temporary honest boundary, not a release claim that the six games or Settings app are complete. Goals 06–11 supply game engines and their own UI/state; Goal 05 replaces the Settings handoff with the nested Settings app. Nerds Only remains under Settings and is not linked directly from the arcade.

## Legacy host console boundary

The previous Firebase/account/hosting screen remains in `MainActivity` unchanged. It is declared non-exported and is no longer the launcher. No host, camera, notification, storage, Cloudflare or account control has been copied into `ArcadeActivity`. Later Nerds Only work must introduce an explicit local access gate before exposing these existing systems.

## Accessibility and lifecycle

- Game cards and Settings target are at least 48dp, focusable and have concise accessible descriptions.
- Tile focus is visible with the shared focus-ring token; game labels remain real scalable TextViews.
- Navigation uses the Android system Back path and an in-screen Back affordance. The stack and home scroll position are restored after Activity recreation.
- Page content scrolls vertically when the window is short; the game grid remains two columns on narrow phones and three columns on larger windows.
- A short 150ms fade is used for route changes only when Android animator duration scale is enabled. There are no idle animations or auto-playing sounds.

## Verification

- Local JVM unit tests cover: HOME as unpoppable root, Settings back navigation, typed game identity and duplicate-route suppression.
- The Android CI workflow runs `testDebugUnitTest` and `assembleDebug`.
- The source validator checks manifest launcher/export rules, required launcher/vector assets and the route-test contract.
- CI does not prove real-device display cutout, DPAD, TalkBack or launcher-mask rendering. Those remain part of final multi-device acceptance.

## Scope exclusions

- Nested Settings, preferences, search and category pages: Goal 05.
- Playable 4096, Maze, Tetris, Snake, Sudoku and Minesweeper modules: Goals 06–11.
- Nerds Only access gate, themes and device controls: Goals 12–19.
- third-phone portal: Goal 20.
- Audio/haptic runtime asset integration: later applicable sound/game goals.
