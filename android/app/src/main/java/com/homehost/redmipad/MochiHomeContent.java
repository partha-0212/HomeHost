package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Local home-only Mochi comments and the one-game invitation toggle. */
final class MochiHomeContent {
    private static final String PREFS = "mochi_home_companion";
    private static final String INVITE_NEXT_GAME = "invite_next_game";
    private static final int RECENT_COUNT = 3;

    private static final String[] COMMENTS = {
        "Hmm. What's the plan today?",
        "I was having a very important nap.",
        "You took your time. I noticed.",
        "I vote for something with puzzles.",
        "Do we have snacks? Asking for a friend.",
        "I have a suspiciously good feeling.",
        "Let's see what your brain does today.",
        "I'm ready. Mostly.",
        "That game tile is looking at me.",
        "Can we call it strategy if it works?",
        "I'm not choosing favourites. Yet.",
        "Today's agenda: cause a little trouble.",
        "I stretched. That counts as preparation.",
        "You seem like you need a tiny victory.",
        "I have absolutely no ulterior motive.",
        "Pick carefully. I will be watching.",
        "My paws are ready.",
        "I wonder what happens if we tap that.",
        "I have a plan. It is mostly vibes.",
        "Let's make something interesting happen.",
        "You may proceed, human.",
        "I shall supervise with great dignity.",
        "I was definitely not sleeping.",
        "Are we playing, or admiring the tiles?",
        "I could solve this. Probably.",
        "Today feels like a clever-move kind of day.",
        "I brought my best thinking face.",
        "One tiny game? For science?",
        "I'm in a very competitive mood.",
        "I promise to be only a little distracting.",
        "That was a suspiciously long pause.",
        "You know I have excellent taste in games.",
        "Let's give those little squares a purpose.",
        "I'm rooting for you. Loudly, internally.",
        "I found a comfy spot. Let's begin.",
        "I have questions. Mostly about snacks.",
        "If this goes wrong, we blame gravity.",
        "You first. I need to look mysterious.",
        "A good plan starts with a good tap.",
        "I can feel a clever move approaching.",
        "I polished my paws for this.",
        "I shall try not to judge your moves.",
        "Is it too early for a victory dance?",
        "Let's make this one count.",
        "I'm very good at being supportive.",
        "Did you bring your best brain today?",
        "I have been practicing my serious face.",
        "This looks like a job for tiny paws.",
        "I vote we surprise ourselves.",
        "Well? Shall we?",
        "Pip has delivered a map. It is upside down again.",
        "Nori reserved the comfiest cushion for you.",
        "Sunny is warming up a very small victory dance.",
        "Miso has a plan and a backup plan for the plan.",
        "Berry says today needs at least one harmless surprise.",
        "Matcha is investigating a suspiciously interesting leaf.",
        "The crew voted for a little adventure. I voted for snacks.",
        "I found a tiny hat. It may have chosen me.",
        "My tail has opinions about today's schedule.",
        "Pip says the fastest route is probably the scenic one.",
        "Nori says a pause can be part of a good plan.",
        "Sunny has assigned a sparkle to your next good move.",
        "Miso has organised the clouds. Very efficient.",
        "Berry is practising an innocent expression. I'm unconvinced.",
        "Matcha found three clues and one very suspicious pebble.",
        "I think our little world needs a fresh story.",
        "The crew is here. The snacks are under review.",
        "I've been saving a joke. It is still under construction.",
        "Pip packed for a five-minute trip. We may be gone all day.",
        "Nori says we should start gently.",
        "Sunny believes in you and also in confetti.",
        "Miso made a list. The list has a list.",
        "Berry has challenged the sofa to a staring contest.",
        "Matcha says curiosity is a very useful compass.",
        "I am wearing my serious face. It is mostly cheeks.",
        "Our tiny crew has excellent timing.",
        "I heard a little adventure calling. It sounded polite.",
        "Pip found a shortcut. It leads to the snack cupboard.",
        "Nori says your comfy break is officially approved.",
        "Sunny is treating this ordinary day like a festival.",
        "Miso spotted a pattern in the wallpaper. Of course.",
        "Berry says the rules are friendlier when you smile.",
        "Matcha has labelled this moment 'worth investigating'.",
        "I could nap, or I could be charming. Difficult choice.",
        "Someone left a flower by the window. Probably Berry.",
        "Pip wants to tell you something. It involves a map.",
        "Nori has a blanket ready for low-energy adventures.",
        "Sunny brought extra sunshine. Just in case.",
        "Miso says the best move is sometimes a patient one.",
        "Berry promises this plan is only a little chaotic.",
        "Matcha is checking the clues before making a guess.",
        "The little world feels brighter when the crew is together.",
        "I have a new idea. It needs a tiny amount of courage.",
        "Pip is practising a grand entrance behind that cushion.",
        "Nori says no rush. We'll be right here.",
        "Sunny is already celebrating the possibility of a win.",
        "Miso has a tidy explanation. Berry has a louder one.",
        "Matcha found a mystery. It may just be my missing button.",
        "Let's do something small, clever and a bit lovely.",
        "The crew is ready. I only need to finish this stretch.",
    };

    private MochiHomeContent() { }

    static final class HomeLine {
        final String id;
        final String text;
        final String speakerId;
        final MochiCharacterCast.Emotion emotion;

        HomeLine(String id, String text, String speakerId, MochiCharacterCast.Emotion emotion) {
            this.id = id;
            this.text = text;
            this.speakerId = speakerId;
            this.emotion = emotion;
        }
    }

    static String nextComment(Context context) {
        return nextLine(context).text;
    }

    /** Additive metadata contract for the separate spoken/thought home scheduler. */
    static HomeLine nextLine(Context context) {
        SharedPreferences preferences = preferences(context);
        int[] recent = new int[RECENT_COUNT];
        for (int i = 0; i < RECENT_COUNT; i++) {
            recent[i] = preferences.getInt("recent_" + i, -1);
        }
        int chosen = chooseIndex(COMMENTS.length, recent, new Random());
        SharedPreferences.Editor editor = preferences.edit();
        for (int i = RECENT_COUNT - 1; i > 0; i--) {
            editor.putInt("recent_" + i, recent[i - 1]);
        }
        editor.putInt("recent_0", chosen).apply();
        return lineForTest(chosen);
    }

    static HomeLine lineForTest(int index) {
        if (index < 0 || index >= COMMENTS.length) {
            throw new IllegalArgumentException("Home line index is out of range");
        }
        String id = "home.mochi." + String.format(java.util.Locale.ROOT, "%03d", index + 1);
        return new HomeLine(id, COMMENTS[index], "mochi", emotionFor(COMMENTS[index]));
    }

    private static MochiCharacterCast.Emotion emotionFor(String line) {
        String value = line == null ? "" : line.toLowerCase(java.util.Locale.ROOT);
        if (value.contains("nap") || value.contains("sleep") || value.contains("blanket")
                || value.contains("cushion") || value.contains("comfy")) {
            return MochiCharacterCast.Emotion.SLEEPY;
        }
        if (value.contains("snack") || value.contains("food")) {
            return MochiCharacterCast.Emotion.HUNGRY;
        }
        if (value.contains("victory") || value.contains("celebrat") || value.contains("festival")
                || value.contains("confetti") || value.contains("win")) {
            return MochiCharacterCast.Emotion.DELIGHTED;
        }
        if (value.contains("plan") || value.contains("puzzle") || value.contains("pattern")
                || value.contains("brain") || value.contains("clue") || value.contains("list")) {
            return MochiCharacterCast.Emotion.FOCUSED;
        }
        if (value.contains("trouble") || value.contains("chaotic") || value.contains("mischief")
                || value.contains("judge") || value.contains("surprise")) {
            return MochiCharacterCast.Emotion.PLAYFUL;
        }
        if (value.contains("wonder") || value.contains("curious") || value.contains("mystery")
                || value.contains("investigat") || value.contains("question")) {
            return MochiCharacterCast.Emotion.CURIOUS;
        }
        return MochiCharacterCast.Emotion.CALM;
    }

    static int chooseIndex(int count, int[] recent, Random random) {
        if (count <= 0) throw new IllegalArgumentException("count must be positive");
        if (random == null) throw new IllegalArgumentException("random must not be null");
        List<Integer> candidates = new ArrayList<>();
        for (int candidate = 0; candidate < count; candidate++) {
            boolean recentlyUsed = false;
            if (recent != null) {
                for (int previous : recent) {
                    if (candidate == previous) {
                        recentlyUsed = true;
                        break;
                    }
                }
            }
            if (!recentlyUsed) candidates.add(candidate);
        }
        if (candidates.isEmpty()) {
            for (int candidate = 0; candidate < count; candidate++) candidates.add(candidate);
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    static boolean isInvitedToNextGame(Context context) {
        return preferences(context).getBoolean(INVITE_NEXT_GAME, false);
    }

    static boolean toggleNextGameInvitation(Context context) {
        SharedPreferences preferences = preferences(context);
        boolean next = !preferences.getBoolean(INVITE_NEXT_GAME, false);
        preferences.edit().putBoolean(INVITE_NEXT_GAME, next).apply();
        return next;
    }

    /** Called by the shared game-session controller when the next game actually starts. */
    static boolean consumeNextGameInvitation(Context context) {
        SharedPreferences preferences = preferences(context);
        boolean invited = preferences.getBoolean(INVITE_NEXT_GAME, false);
        preferences.edit().remove(INVITE_NEXT_GAME).apply();
        return invited;
    }

    static String[] commentsForTest() {
        return COMMENTS.clone();
    }

    static int commentCount() {
        return COMMENTS.length;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(
                PREFS, Context.MODE_PRIVATE);
    }
}
