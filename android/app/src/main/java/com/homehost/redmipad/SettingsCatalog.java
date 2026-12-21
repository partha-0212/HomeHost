package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Declarative source for the ordinary Settings hierarchy and game preferences. */
public final class SettingsCatalog {
    public enum Kind { TOGGLE, CHOICE, SLIDER, INFO, ACTION, GAME }

    public static final class Category {
        public final String id;
        public final String title;
        public final String summary;
        public final int icon;

        Category(String id, String title, String summary, int icon) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.icon = icon;
        }
    }

    public static final class Entry {
        public final String id;
        public final String title;
        public final String summary;
        public final Kind kind;
        public final String storageKey;
        public final String[] choices;
        public final int defaultVolume;
        public final String information;

        Entry(String id, String title, String summary, Kind kind, String storageKey,
              String[] choices, int defaultVolume, String information) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.kind = kind;
            this.storageKey = storageKey;
            this.choices = choices == null ? new String[0] : choices.clone();
            this.defaultVolume = defaultVolume;
            this.information = information == null ? "" : information;
        }
    }

    private static final List<Category> CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            new Category("display", "Display & appearance",
                    "Typography and the Soft Arcade look.", R.drawable.ic_settings_display),
            new Category("accessibility", "Accessibility & input",
                    "Motion, haptics, focus and comfortable controls.", R.drawable.ic_settings_accessibility),
            new Category("sound", "Sound & haptics",
                    "Independent levels for interface and game audio.", R.drawable.ic_settings_sound),
            new Category("companion", "Mochi & Kiki voice",
                    "Choose when Mochi speaks and adjust her voice.", R.drawable.ic_settings_sound),
            new Category("games", "Game library",
                    "Individual difficulty, animation and audio preferences.", R.drawable.ic_settings_games),
            new Category("saves", "Saves & offline play",
                    "Local progress, autosave and offline preferences.", R.drawable.ic_settings_saves),
            new Category("notifications", "Notifications & performance",
                    "Android notification controls and performance notes.", R.drawable.ic_settings_notifications),
            new Category("assets", "Assets & storage",
                    "Curated media, installed assets and app storage.", R.drawable.ic_settings_assets),
            new Category("support", "Support, credits & recovery",
                    "Version information, project credits and preference recovery.", R.drawable.ic_settings_support)
    ));

    private SettingsCatalog() { }

    public static List<Category> categories() {
        if (BuildConfig.MOCHI_CUTENESS_LAB) return CATEGORIES;
        List<Category> visible = new ArrayList<>(CATEGORIES);
        visible.removeIf(category -> "companion".equals(category.id));
        return Collections.unmodifiableList(visible);
    }

    public static Category category(String id) {
        for (Category category : categories()) if (category.id.equals(id)) return category;
        return null;
    }

    public static List<Entry> entries(String categoryId) {
        switch (categoryId) {
            case "display":
                return Arrays.asList(
                        choice("text_size", "Text size", "Choose the comfortable reading size used across the app.",
                                SettingsStore.TEXT_SIZE, new String[]{"standard", "large"}, "standard"),
                        info("arcade_appearance", "Soft Arcade appearance",
                                "The public arcade and ordinary Settings share one warm visual system.",
                                "Mochi Hub uses a warm ivory canvas, plum text and six coordinated game colours. The mascot and launcher identity remain the same whichever future Nerds Only theme is selected.")
                );
            case "accessibility":
                return Arrays.asList(
                        toggle("reduced_motion", "Reduce motion", "Use immediate screen changes instead of page fades.",
                                SettingsStore.REDUCED_MOTION, false),
                        toggle("haptics", "Touch haptics", "Use a light Android touch response on supported controls.",
                                SettingsStore.HAPTICS, true),
                        info("focus_input", "Keyboard & switch access", "Navigation remains usable with focus and accessible labels.",
                                "Game tiles, Settings rows and controls expose standard Android focus and accessibility semantics. Use a hardware keyboard, DPAD or switch-access service to move between actions. Game-specific control remapping appears with the individual game modules.")
                );
            case "sound":
                List<Entry> sound = new ArrayList<>(Arrays.asList(
                        toggle("master_mute", "Mute all Mochi Hub audio", "Keep all app sound channels silent.",
                                SettingsStore.MASTER_MUTE, false),
                        slider("ui_volume", "Interface sounds", "Live level for button taps, selection, toggles and navigation feedback.",
                                SettingsStore.UI_VOLUME, 55),
                        slider("game_music", "Game music", "Live soundtrack level for 4096 and Maze. Other games activate their tracks with their game goals.",
                                SettingsStore.GAME_MUSIC, 75),
                        slider("game_effects", "Game effects", "Live effect level for 4096 and Maze. Other games activate their effects with their game goals.",
                                SettingsStore.GAME_EFFECTS, 75),
                        slider("nerds_feedback", "Nerds Only feedback", "Live volume for J.A.R.V.I.S. and Cute Mode touch and entry sounds.",
                                SettingsStore.NERDS_FEEDBACK, 40),
                        info("sound_status", "Audio asset status", "Soft Arcade feedback and the 4096 / Maze soundtracks are installed.",
                                "The public arcade cues, six game tracks and game events are bundled as app resources. J.A.R.V.I.S. and Cute Mode also ship their own separate touch and entry cues in the protected theme modules. The Nerds Only feedback slider controls those theme sounds; global mute still overrides them. Device-speaker and headphone audition is still required.")
                ));
                if (BuildConfig.MOCHI_CUTENESS_LAB) {
                    sound.removeIf(entry -> "nerds_feedback".equals(entry.id));
                }
                return sound;
            case "companion":
                if (!BuildConfig.MOCHI_CUTENESS_LAB) return Collections.emptyList();
                return Arrays.asList(
                        toggle("voice_enabled", "Mochi's spoken comments",
                                "Let Mochi occasionally speak her existing prewritten lines.", 
                                SettingsStore.MOCHI_VOICE_ENABLED, true),
                        slider("voice_volume", "Kiki voice volume",
                                "Adjust the volume of Mochi's pre-generated voice clips.",
                                SettingsStore.MOCHI_VOICE_VOLUME, 55),
                        action("voice_audition", "Try Kiki voice",
                                "Open the official Kitten TTS audition page.",
                                "On the Hugging Face demo, select 0.8 Mini and Kiki. The app uses Kiki from Kitten TTS Mini 0.8; it does not use Kitten TTS 2."),
                        info("voice_bank", "Offline voice bank",
                                "Spoken comments are pre-generated and played locally.",
                                "This build never synthesises speech on the device. Missing clips stay as silent thoughts. Run the developer voice-bank generator after auditioning the selected Kiki voice to install the complete offline clip bank.")
                );
            case "games":
                return gameEntries();
            case "saves":
                return Arrays.asList(
                        toggle("offline_play", "Allow offline play", "Set the default offline-play preference for games as they are released.",
                                SettingsStore.OFFLINE_PLAY, true),
                        toggle("auto_save", "Automatic saves", "Set the default autosave preference for games that support it.",
                                SettingsStore.AUTO_SAVE, true),
                        info("save_data", "Saved game data", "Game save slots appear when the game modules are added.",
                                "Your ordinary Settings preferences are stored locally on this device. Game scores, save slots, backups and export/import become available as the individual games and recovery features are implemented. No cloud sync or backup is claimed by this Settings milestone.")
                );
            case "notifications":
                return Arrays.asList(
                        action("app_notifications", "Android app notifications", "Open Android's notification controls for Mochi Hub.",
                                "Choose which notifications Android allows this app to display."),
                        info("performance", "Performance", "The arcade shell uses lightweight vector artwork and restrained motion.",
                                "Reduced Motion is available under Accessibility & input. Game-specific frame pacing, battery and rendering options will be added with each game after it can be measured on real devices.")
                );
            case "assets":
                return Arrays.asList(
                        info("curated_assets", "Curated audio assets", "Source and creator selections are recorded in the project asset register.",
                                "Each game has a distinct soundtrack source. J.A.R.V.I.S. and Cute Mode have separately sourced CC0 touch and loading sounds, bundled as individual offline resources. No paid pack archive is bundled."),
                        action("app_storage", "App storage details", "Open Android's app information page to inspect storage and permissions.",
                                "Android owns the app's storage and permission controls. Game cache and downloadable-asset management will appear when those assets exist.")
                );
            case "support":
                return Arrays.asList(
                        info("about", "About Mochi Hub", "A small game-first arcade with a carefully separated private suite.",
                                "Mochi Hub is the planned evolution of HomeHost. The public-facing part is a six-game arcade. Device systems belong only inside the protected Nerds Only area."),
                        info("credits", "Credits", "Original Mochi mascot and icon artwork; selected music and sound creators are documented.",
                                "Mochi, the mascot and the six arcade icon illustrations are original project artwork. Music and sound creators, source links and license notes are recorded in docs/audio/SOUND-ASSET-REGISTER.md. Third-party credits are shown in-app when a distributable asset is actually included."),
                        info("updates", "Updates", "Installed version information and Android update guidance.",
                                "This source build does not have a configured in-app update service or public store listing. Install updates from the project's trusted release channel. The installed version is shown below."),
                        action("reset_preferences", "Reset ordinary preferences", "Restore the default game-zone preferences on this device.",
                                "This resets only Mochi Hub's ordinary Settings values. It does not erase Firebase sign-in, encrypted Cloudflare credentials, host-service state or Android permissions.")
                );
            default:
                return Collections.emptyList();
        }
    }

    public static List<Entry> gameEntries() {
        return Arrays.asList(
                game("4096", "4096", R.drawable.ic_game_4096, "Classic number merging with a 4096 target."),
                game("maze", "Maze", R.drawable.ic_game_maze, "An Amaze-style route and maze puzzle."),
                game("tetris", "Tetris", R.drawable.ic_game_tetris, "A falling-block puzzle."),
                game("snake", "Snake", R.drawable.ic_game_snake, "A grid-based grow-and-avoid game."),
                game("sudoku", "Sudoku", R.drawable.ic_game_sudoku, "Number-placement puzzles."),
                game("minesweeper", "Minesweeper", R.drawable.ic_game_minesweeper, "A classic grid deduction puzzle.")
        );
    }

    public static List<Entry> gamePreferences(String gameId) {
        String title = gameTitle(gameId);
        String prefix = "game." + gameId + ".";
        String[] difficulty = difficultyChoices(gameId);
        String scoreSummary = "4096".equals(gameId)
                ? "Current score and local best score appear in the game."
                : "maze".equals(gameId)
                    ? "Best clear-count records are stored locally for each difficulty."
                    : "tetris".equals(gameId)
                        ? "High score and cleared-line records are stored locally for each difficulty."
                        : "snake".equals(gameId)
                            ? "Best score and longest-snake records are stored locally for each difficulty."
                            : "sudoku".equals(gameId)
                                ? "Fastest solve times are stored locally for each difficulty."
                                : "minesweeper".equals(gameId)
                                    ? "Fastest clear times and total wins are stored locally for each difficulty."
                                    : "Your records are stored locally on this device.";
        String scoreInformation = "4096".equals(gameId)
                ? "The live score, best score and one-step undo are available in the 4096 game. The current board follows the global Automatic saves preference; the best score remains on this device."
                : "maze".equals(gameId)
                    ? "Maze tracks the fewest successful arrow clears for Calm, Standard and Tricky. The active puzzle follows the global Automatic saves preference; best-move records remain on this device."
                    : "tetris".equals(gameId)
                        ? "Tetris stores the highest score locally for Chill, Standard and Fast. The exact active board, hold piece and next queue follow the global Automatic saves preference; best scores remain on this device."
                        : "snake".equals(gameId)
                            ? "Snake stores the best score and longest length locally for Slow, Standard and Fast. The exact active run follows the global Automatic saves preference; personal records remain on this device."
                            : "sudoku".equals(gameId)
                                ? "Sudoku stores the fastest solve time for Beginner, Medium, Hard and Expert. The active grid, pencil notes and elapsed time follow the global Automatic saves preference; best times remain on this device."
                                : "minesweeper".equals(gameId)
                                    ? "Minesweeper stores the fastest clear time and total wins for each difficulty. The exact mine layout, flags, revealed cells and timer follow the global Automatic saves preference; records remain on this device."
                                    : "Scores, personal records and saved boards are stored locally on this device.";
        return Arrays.asList(
                choice("difficulty", "Difficulty", "Choose the default challenge for " + title + ".",
                        prefix + "difficulty", difficulty, difficulty[Math.min(1, difficulty.length - 1)]),
                toggle("animations", "Game animations", "Allow motion and transitions inside " + title + ".",
                        prefix + "animations", true),
                slider("music_volume", "Game music", "Preferred soundtrack level for " + title + ".",
                        prefix + "music_volume", 75),
                slider("effects_volume", "Game effects", "Preferred gameplay-effect level for " + title + ".",
                        prefix + "effects_volume", 75),
                info("scores", "Scores & records", scoreSummary, scoreInformation)
        );
    }

    public static String gameTitle(String gameId) {
        switch (gameId) {
            case "4096": return "4096";
            case "maze": return "Maze";
            case "tetris": return "Tetris";
            case "snake": return "Snake";
            case "sudoku": return "Sudoku";
            case "minesweeper": return "Minesweeper";
            default: return "Game";
        }
    }

    public static String[] difficultyChoices(String gameId) {
        switch (gameId) {
            case "4096": return new String[]{"Relaxed", "Classic", "Challenge"};
            case "maze": return new String[]{"Calm", "Standard", "Tricky"};
            case "tetris": return new String[]{"Chill", "Standard", "Fast"};
            case "snake": return new String[]{"Slow", "Standard", "Fast"};
            case "sudoku": return new String[]{"Beginner", "Medium", "Hard", "Expert"};
            case "minesweeper": return new String[]{"Beginner", "Intermediate", "Expert"};
            default: return new String[]{"Standard"};
        }
    }

    public static Entry findEntry(String categoryId, String itemId) {
        List<Entry> entries = categoryId.startsWith("game_")
                ? gamePreferences(categoryId.substring(5))
                : entries(categoryId);
        for (Entry entry : entries) if (entry.id.equals(itemId)) return entry;
        return null;
    }

    private static Entry game(String id, String title, int icon, String summary) {
        return new Entry(id, title, summary, Kind.GAME, null, null, 0,
                "icon:" + icon);
    }

    private static Entry toggle(String id, String title, String summary, String key, boolean fallback) {
        return new Entry(id, title, summary, Kind.TOGGLE, key, null, fallback ? 1 : 0, "");
    }

    private static Entry choice(String id, String title, String summary, String key,
                                String[] choices, String fallback) {
        return new Entry(id, title, summary, Kind.CHOICE, key, choices, 0, fallback);
    }

    private static Entry slider(String id, String title, String summary, String key, int fallback) {
        return new Entry(id, title, summary, Kind.SLIDER, key, null, fallback, "");
    }

    private static Entry info(String id, String title, String summary, String information) {
        return new Entry(id, title, summary, Kind.INFO, null, null, 0, information);
    }

    private static Entry action(String id, String title, String summary, String information) {
        return new Entry(id, title, summary, Kind.ACTION, null, null, 0, information);
    }
}
