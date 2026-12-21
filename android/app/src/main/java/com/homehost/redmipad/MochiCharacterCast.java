package com.homehost.redmipad;

import java.util.Random;

/**
 * The seven-character Mochi cast. This is presentation metadata only:
 * it does not own speech synthesis, audio playback, or game state.
 */
final class MochiCharacterCast {
    enum CharacterId { MOCHI, PIP, NORI, SUNNY, MISO, BERRY, MATCHA }

    enum Emotion {
        NEUTRAL, DELIGHTED, CURIOUS, SMUG, PLAYFUL, SLEEPY, HUNGRY,
        BASHFUL, CONFUSED, DISAPPOINTED, MOCK_OFFENDED, FOCUSED,
        CALM, SUPPORTIVE, CONCERNED, WINK
    }

    enum Accessory {
        TEAL_SPARK, PLUM_SCARF, BELL,
        SATCHEL, FEATHER_CLIP, TINY_MAP,
        SOFT_SCARF, PAJAMA_CAP, BOW,
        STAR_CLIP, SUN_PIN,
        GLASSES, BOOK, LEAF_PIN,
        FLOWER_CLIP, HEART_PIN,
        DETECTIVE_CAP, MAGNIFIER
    }

    static final class Profile {
        final CharacterId id;
        final String name;
        final String role;
        final String personality;
        final int body;
        final int outline;
        final int blush;
        final Accessory[] accessories;

        Profile(CharacterId id, String name, String role, String personality,
                int body, int outline, int blush, Accessory... accessories) {
            this.id = id;
            this.name = name;
            this.role = role;
            this.personality = personality;
            this.body = body;
            this.outline = outline;
            this.blush = blush;
            this.accessories = accessories;
        }
    }

    static final class Palette {
        final int bubble;
        final int outline;
        final int accent;
        final int ink;
        final int halo;

        Palette(int bubble, int outline, int accent, int ink, int halo) {
            this.bubble = bubble;
            this.outline = outline;
            this.accent = accent;
            this.ink = ink;
            this.halo = halo;
        }
    }

    static final class State {
        final Profile profile;
        final Emotion emotion;
        final Accessory accessory;
        final Palette palette;

        State(Profile profile, Emotion emotion, Accessory accessory, Palette palette) {
            this.profile = profile;
            this.emotion = emotion;
            this.accessory = accessory;
            this.palette = palette;
        }

        State withEmotion(Emotion next) {
            return new State(profile, next, accessory, paletteFor(next));
        }
    }

    private static final Profile[] PROFILES = {
        new Profile(CharacterId.MOCHI, "Mochi", "Main companion and host",
                "The emotional centre of Little World; welcomes the player and anchors the game crew.",
                color("#FFF7EA"), color("#60405B"), color("#F2A9B7"),
                Accessory.TEAL_SPARK, Accessory.PLUM_SCARF, Accessory.BELL),
        new Profile(CharacterId.PIP, "Pip", "Scout and messenger",
                "Carries invitations, spots new paths and brings news between little places.",
                color("#FFE36D"), color("#81502B"), color("#F5A58F"),
                Accessory.SATCHEL, Accessory.FEATHER_CLIP, Accessory.TINY_MAP),
        new Profile(CharacterId.NORI, "Nori", "Caretaker and comfort keeper",
                "Looks after rest, food and cosy moments; offers gentle support after a rough round.",
                color("#FFF5E9"), color("#815B4B"), color("#F1B0A5"),
                Accessory.SOFT_SCARF, Accessory.PAJAMA_CAP, Accessory.BOW),
        new Profile(CharacterId.SUNNY, "Sunny", "Celebration spark",
                "Turns milestones, wins and small progress into warm celebrations.",
                color("#FFD85A"), color("#89512E"), color("#F5A18B"),
                Accessory.STAR_CLIP, Accessory.SUN_PIN, Accessory.BOW),
        new Profile(CharacterId.MISO, "Miso", "Quiet planner",
                "Thinks before acting, keeps the crew grounded and notices patterns without spoiling puzzles.",
                color("#FFF0D8"), color("#765244"), color("#EFB7A9"),
                Accessory.GLASSES, Accessory.BOOK, Accessory.LEAF_PIN),
        new Profile(CharacterId.BERRY, "Berry", "Playmaker and comic relief",
                "Starts harmless mischief, invents games and gives cheeky—but kind—reactions.",
                color("#F58E9E"), color("#7B3D43"), color("#FFD0C6"),
                Accessory.FLOWER_CLIP, Accessory.BOW, Accessory.HEART_PIN),
        new Profile(CharacterId.MATCHA, "Matcha", "Puzzle scout and clue spotter",
                "Looks for routes, clues and logical patterns; never gives away a puzzle solution.",
                color("#AFC36D"), color("#5B5733"), color("#E5A18E"),
                Accessory.DETECTIVE_CAP, Accessory.MAGNIFIER, Accessory.LEAF_PIN)
    };

    private MochiCharacterCast() { }

    static Profile profile(CharacterId id) {
        if (id == null) return PROFILES[0];
        for (Profile profile : PROFILES) if (profile.id == id) return profile;
        return PROFILES[0];
    }

    static Profile[] profilesForTest() {
        return PROFILES.clone();
    }

    static State choose(MochiCompanionBrain.Game game, MochiCompanionBrain.Event event,
                        boolean invited, Random random, Accessory previousAccessory) {
        Random source = random == null ? new Random() : random;
        CharacterId character = chooseCharacter(game, event, invited, source);
        Emotion emotion = emotionFor(event, invited);
        Profile profile = profile(character);
        Accessory accessory = chooseAccessory(profile, source, previousAccessory);
        return new State(profile, emotion, accessory, paletteFor(emotion));
    }

    static CharacterId chooseCharacter(MochiCompanionBrain.Game game,
                                       MochiCompanionBrain.Event event,
                                       boolean invited, Random random) {
        Random source = random == null ? new Random() : random;
        if (event == MochiCompanionBrain.Event.INVITED_ENTRANCE) return CharacterId.PIP;
        if (event == MochiCompanionBrain.Event.UNINVITED_ENTRANCE) return CharacterId.BERRY;

        if (isOutcome(event)) {
            boolean won = isWin(event);
            if (won && invited) return CharacterId.SUNNY;
            if (!won && invited) return CharacterId.NORI;
            if (won) return source.nextBoolean() ? CharacterId.MOCHI : CharacterId.MISO;
            return CharacterId.BERRY;
        }

        if (event == MochiCompanionBrain.Event.FOOD_EATEN
                || event == MochiCompanionBrain.Event.SNAKE_LONG
                || event == MochiCompanionBrain.Event.CONTINUE
                || event == MochiCompanionBrain.Event.NEW_BOARD
                || event == MochiCompanionBrain.Event.UNDO) return CharacterId.BERRY;

        if (event == MochiCompanionBrain.Event.HINT_USED
                || event == MochiCompanionBrain.Event.NUMBER_CLUE
                || event == MochiCompanionBrain.Event.DEAD_END
                || event == MochiCompanionBrain.Event.PATH_FOUND
                || event == MochiCompanionBrain.Event.NEAR_EXIT
                || event == MochiCompanionBrain.Event.EXIT_REACHED
                || event == MochiCompanionBrain.Event.ARROW_CLEARED
                || event == MochiCompanionBrain.Event.ARROW_BLOCKED
                || event == MochiCompanionBrain.Event.BOARD_OPENING
                || event == MochiCompanionBrain.Event.CORRECT_ENTRY
                || event == MochiCompanionBrain.Event.REGION_COMPLETE
                || event == MochiCompanionBrain.Event.FINAL_CELLS
                || event == MochiCompanionBrain.Event.SAFE_REVEAL
                || event == MochiCompanionBrain.Event.FLAG_PLACED
                || event == MochiCompanionBrain.Event.LAST_MINES) {
            return source.nextBoolean() ? CharacterId.MATCHA : CharacterId.MISO;
        }

        if (event == MochiCompanionBrain.Event.WALL_DANGER
                || event == MochiCompanionBrain.Event.MINE_HIT
                || event == MochiCompanionBrain.Event.GAME_OVER
                || event == MochiCompanionBrain.Event.STACK_HIGH
                || event == MochiCompanionBrain.Event.BOARD_CROWDED) return CharacterId.NORI;

        if (event == MochiCompanionBrain.Event.SPAWN_FOUR
                || event == MochiCompanionBrain.Event.MERGE_LARGE
                || event == MochiCompanionBrain.Event.HIGH_TILE
                || event == MochiCompanionBrain.Event.FOUR_LINE_CLEAR
                || event == MochiCompanionBrain.Event.LINE_CLEAR
                || event == MochiCompanionBrain.Event.LEVEL_UP
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED) return CharacterId.SUNNY;

        if (game == MochiCompanionBrain.Game.TETRIS
                || event == MochiCompanionBrain.Event.PIECE_LANDED
                || event == MochiCompanionBrain.Event.SPEED_UP) return CharacterId.PIP;
        if (game == MochiCompanionBrain.Game.SNAKE) return CharacterId.BERRY;
        if (game == MochiCompanionBrain.Game.MAZE
                || game == MochiCompanionBrain.Game.SUDOKU
                || game == MochiCompanionBrain.Game.MINESWEEPER) return CharacterId.MATCHA;
        if (game == MochiCompanionBrain.Game.NUMBER_GARDEN) return CharacterId.MISO;
        return CharacterId.MOCHI;
    }

    static Emotion emotionFor(MochiCompanionBrain.Event event, boolean invited) {
        if (event == MochiCompanionBrain.Event.INVITED_ENTRANCE) return Emotion.DELIGHTED;
        if (event == MochiCompanionBrain.Event.UNINVITED_ENTRANCE) return Emotion.MOCK_OFFENDED;
        if (isOutcome(event)) return isWin(event) ? Emotion.DELIGHTED : Emotion.SUPPORTIVE;
        if (event == MochiCompanionBrain.Event.FOOD_EATEN
                || event == MochiCompanionBrain.Event.SPEED_UP
                || event == MochiCompanionBrain.Event.CONTINUE) return Emotion.PLAYFUL;
        if (event == MochiCompanionBrain.Event.HINT_USED
                || event == MochiCompanionBrain.Event.UNDO
                || event == MochiCompanionBrain.Event.BOARD_OPENING
                || event == MochiCompanionBrain.Event.PATH_FOUND) return Emotion.CALM;
        if (event == MochiCompanionBrain.Event.WALL_DANGER
                || event == MochiCompanionBrain.Event.MINE_HIT
                || event == MochiCompanionBrain.Event.GAME_OVER
                || event == MochiCompanionBrain.Event.STACK_HIGH
                || event == MochiCompanionBrain.Event.BOARD_CROWDED
                || event == MochiCompanionBrain.Event.LAST_MINES) return Emotion.CONCERNED;
        if (event == MochiCompanionBrain.Event.DEAD_END
                || event == MochiCompanionBrain.Event.ARROW_BLOCKED
                || event == MochiCompanionBrain.Event.NUMBER_CLUE
                || event == MochiCompanionBrain.Event.NEAR_EXIT) return Emotion.CURIOUS;
        if (event == MochiCompanionBrain.Event.GAME_START
                || event == MochiCompanionBrain.Event.PROGRESS) return Emotion.CURIOUS;
        if (event == MochiCompanionBrain.Event.SPAWN_TWO
                || event == MochiCompanionBrain.Event.SPAWN_FOUR
                || event == MochiCompanionBrain.Event.MERGE_SMALL
                || event == MochiCompanionBrain.Event.MERGE_LARGE
                || event == MochiCompanionBrain.Event.HIGH_TILE
                || event == MochiCompanionBrain.Event.FOUR_LINE_CLEAR
                || event == MochiCompanionBrain.Event.LINE_CLEAR
                || event == MochiCompanionBrain.Event.LEVEL_UP
                || event == MochiCompanionBrain.Event.SNAKE_LONG
                || event == MochiCompanionBrain.Event.REGION_COMPLETE
                || event == MochiCompanionBrain.Event.SAFE_REVEAL
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED
                || event == MochiCompanionBrain.Event.EXIT_REACHED) return Emotion.DELIGHTED;
        return Emotion.NEUTRAL;
    }

    static Palette paletteFor(Emotion emotion) {
        if (emotion == null) emotion = Emotion.NEUTRAL;
        switch (emotion) {
            case DELIGHTED:
                return palette("#FFF2C6", "#DFAE47", "#F2C45A", "#4D3B35", "#FFFFE1A3");
            case CURIOUS:
                return palette("#E4F4EE", "#79AFA0", "#69A998", "#344943", "#FFD1EEE4");
            case PLAYFUL:
                return palette("#FFE5EC", "#D8879C", "#E78AA5", "#523A45", "#FFFFD5E0");
            case MOCK_OFFENDED:
                return palette("#FFE3DA", "#D47C70", "#DF9383", "#573D39", "#FFFFC6B5");
            case SUPPORTIVE:
                return palette("#E8EDF7", "#8B9ABC", "#9DACCE", "#3E465C", "#FFD8E0F4");
            case CONCERNED:
                return palette("#E5F0F8", "#7DABC7", "#86B4CF", "#364A5B", "#FFD2E8F6");
            case FOCUSED:
                return palette("#E9F0DF", "#8CA56D", "#9DBA7C", "#424A35", "#FFDDE9CC");
            case CALM:
                return palette("#F0EAF8", "#A08CC6", "#B3A2D5", "#4D435E", "#FFE5DAF5");
            case SLEEPY:
                return palette("#ECECF7", "#9DA3CA", "#B0B6DD", "#42445D", "#FFDFE3F6");
            case HUNGRY:
                return palette("#FFEBDD", "#D39B6D", "#E3AD78", "#594538", "#FFFFE0C5");
            case BASHFUL:
                return palette("#FCE8EE", "#D695AA", "#E8A4B6", "#59404B", "#FFFFD9E5");
            case CONFUSED:
                return palette("#F0E8F4", "#AB8BB8", "#B99BC8", "#4E4055", "#FFE6D8EF");
            case DISAPPOINTED:
                return palette("#E8EDF3", "#8A9AAA", "#9CAEBE", "#3D4A55", "#FFDCE5EE");
            case SMUG:
                return palette("#F7E8F1", "#B77D9C", "#D08EAF", "#513A4A", "#FFEED4E3");
            case WINK:
                return palette("#FCE8EE", "#D695AA", "#E8A4B6", "#59404B", "#FFFFD9E5");
            default:
                return palette("#FFF3E8", "#D7BDB0", "#E7B4A9", "#51413B", "#FFF3E8");
        }
    }

    static Accessory chooseAccessory(Profile profile, Random random, Accessory previous) {
        Random source = random == null ? new Random() : random;
        Accessory[] choices = profile == null ? new Accessory[]{Accessory.TEAL_SPARK}
                : profile.accessories;
        if (choices.length <= 1) return choices[0];
        Accessory selected = choices[source.nextInt(choices.length)];
        if (selected == previous) selected = choices[(indexOf(choices, selected) + 1) % choices.length];
        return selected;
    }

    static String speakerId(CharacterId id) {
        return id == null ? "mochi" : id.name().toLowerCase(java.util.Locale.ROOT);
    }

    static String voiceStatus(CharacterId id) {
        return id == CharacterId.MOCHI ? "existing-kiki-selection" : "voice-pending";
    }

    private static int indexOf(Accessory[] choices, Accessory value) {
        for (int i = 0; i < choices.length; i++) if (choices[i] == value) return i;
        return -1;
    }

    private static boolean isOutcome(MochiCompanionBrain.Event event) {
        return event == MochiCompanionBrain.Event.WIN
                || event == MochiCompanionBrain.Event.GAME_OVER
                || event == MochiCompanionBrain.Event.EXIT_REACHED
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED
                || event == MochiCompanionBrain.Event.MINE_HIT;
    }

    private static boolean isWin(MochiCompanionBrain.Event event) {
        return event == MochiCompanionBrain.Event.WIN
                || event == MochiCompanionBrain.Event.EXIT_REACHED
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED;
    }

    private static Palette palette(String bubble, String outline, String accent, String ink, String halo) {
        return new Palette(color(bubble), color(outline), color(accent), color(ink), color(halo));
    }

    // Pure Java parsing keeps this data class usable in local JVM unit tests.
    private static int color(String value) {
        String hex = value.startsWith("#") ? value.substring(1) : value;
        long parsed = Long.parseLong(hex, 16);
        if (hex.length() == 6) parsed |= 0xFF000000L;
        if (hex.length() != 6 && hex.length() != 8) {
            throw new IllegalArgumentException("Expected #RRGGBB or #AARRGGBB");
        }
        return (int) parsed;
    }
}