# Goal 05 — Unified Android-style Settings

**Status:** Implemented. Ordinary preferences are persisted locally; integrations that depend on future game/audio/internal modules are explicitly identified as saved defaults.  
**Entry:** `SettingsActivity`  
**Navigation:** `SettingsNavigator`  
**Catalog:** `SettingsCatalog`  
**Persistence:** `SettingsStore`

## Information architecture

The arcade still has exactly one Settings entry. It opens a separate internal Activity with a searchable landing page and eight ordinary categories:

1. **Display & appearance** — Standard/Large typography and the shared Soft Arcade visual identity.
2. **Accessibility & input** — Reduced motion, touch haptics, keyboard/DPAD focus and switch-access guidance.
3. **Sound & haptics** — Master mute and separate interface, game-music, game-effects and Nerds Only feedback levels.
4. **Game library** — Six individual game preference pages: 4096, Maze, Tetris, Snake, Sudoku and Minesweeper.
5. **Saves & offline play** — Offline-play and autosave defaults, with an honest description of the save-data boundary.
6. **Notifications & performance** — A direct handoff to Android's app-notification settings and performance guidance.
7. **Assets & storage** — Curated-audio status and a direct handoff to Android's app details/storage page.
8. **Support, credits & recovery** — About, creator/source notes, installed version and a scoped reset action.

**Nerds Only** appears after all ordinary categories as the final destination. It opens a clear boundary page explaining that the protected gate and internal navigation belong to Goal 12. It does not expose host, camera, files, messages, calls, notification history or remote-device controls.

## Nested navigation and search

- Each category opens a separate category page.
- Each preference that needs configuration opens its own detail page; there is no single long page of mixed controls.
- Every game has a separate page with its own difficulty, animation, music and effects preferences, plus a clear score/save availability note.
- The search field matches category names, category summaries, preference names, game names and preference descriptions. A result opens its category or the matched detail directly.
- Back navigation returns through the actual route stack. The landing search query and each page's scroll position are retained while navigating deeper and back.
- Current route and route history are saved across Activity recreation.

## Preference behaviour and honest availability

`SettingsStore` uses the dedicated app-private SharedPreferences file `mochi_hub_settings`. It does not store or clear Firebase authentication data, encrypted Cloudflare TURN credentials or host-service state.

The following choices have immediate effects:
- Standard/Large text size applies to both the arcade and Settings UI.
- Reduced Motion suppresses the app's page fades.
- Touch haptics are respected by the shared game-tile and icon-action components and by Settings rows/actions.

The audio levels, master mute, per-game difficulty/animation/audio defaults, offline-play preference and autosave preference are persisted for their future consumers. They are explicitly described as saved preferences that become active as the corresponding game or audio channel is integrated. The Settings screen does not pretend that game engines, scores, downloadable assets or runtime audio files already exist.

Notification and app-storage rows open Android's own per-app settings screens. They do not grant permissions or bypass Android controls.

## Recovery boundary

“Reset ordinary preferences” requires an explicit confirmation. It clears only `mochi_hub_settings`. It does not erase:
- Firebase configuration or the signed-in account;
- encrypted TURN credentials in `SecretStore`;
- host-service enabled state or call-standby state;
- Android permissions, notification access or system settings.

There is no cloud backup, cross-device Settings sync, game-save export or game-data deletion in this goal.

## Visual and interaction design

- Uses the Goal 02 Soft Arcade tokens and the reusable `ArcadeComponents` factory.
- Category and preference rows use consistent surfaces, 40–46dp icon wells, real text labels, trailing navigation affordances and a minimum 64dp row height.
- Settings has its own Mochi welcome strip, matching the arcade's character without turning the pages into a decorative poster.
- Radio buttons, switches and sliders use native Android controls; touch surfaces have ripple and keyboard/DPAD focus treatment.
- Text uses the saved typography scale. The page is vertically scrollable and centred with a bounded width on larger screens.

## Verification and remaining limits

- JVM tests cover Settings route/back-stack behaviour, state restoration, choice/volume normalisation and the required catalog/game structure.
- CI runs the source validator, Settings and Arcade navigation/model unit tests, and the Android debug APK build.
- CI does not replace device acceptance. TalkBack, switch access, actual keyboard/DPAD operation, screen-size review and app-notification-settings behaviour still need real-device checks.
- Goal 12 remains responsible for the actual Nerds Only gate and protected internal navigation. Goals 06–11 remain responsible for playable games, score history and live game preference consumers.
