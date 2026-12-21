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
        "Well? Shall we?"
    };

    private MochiHomeContent() { }

    static String nextComment(Context context) {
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
        return COMMENTS[chosen];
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
