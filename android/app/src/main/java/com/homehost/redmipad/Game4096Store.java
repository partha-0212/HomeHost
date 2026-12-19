package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Random;

/** Device-local save boundary for 4096; separate from ordinary Settings and host credentials. */
public final class Game4096Store {
    private static final String FILE = "mochi_4096_game";
    private static final String KEY_ACTIVE_GAME = "active_game_v1";
    private static final String KEY_BEST_SCORE = "best_score";

    private Game4096Store() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /**
     * Returns the interrupted board only when the owner's global autosave preference is on.
     * Corrupt or obsolete local data is discarded instead of crashing the game.
     */
    public static Game4096Engine loadSavedGame(Context context, Random random,
                                                int fourTileChancePercent) {
        SharedPreferences preferences = preferences(context);
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            preferences.edit().remove(KEY_ACTIVE_GAME).apply();
            return null;
        }
        String encoded = preferences.getString(KEY_ACTIVE_GAME, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return Game4096Engine.restore(encoded, random, fourTileChancePercent);
        } catch (IllegalArgumentException exception) {
            preferences.edit().remove(KEY_ACTIVE_GAME).apply();
            return null;
        }
    }

    /** Best score is retained even when active-board autosaving is disabled. */
    public static void saveProgress(Context context, Game4096Engine engine) {
        if (engine == null) return;
        SharedPreferences preferences = preferences(context);
        long best = Math.max(preferences.getLong(KEY_BEST_SCORE, 0L), engine.score());
        SharedPreferences.Editor editor = preferences.edit().putLong(KEY_BEST_SCORE, best);
        if (SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            editor.putString(KEY_ACTIVE_GAME, engine.serialize());
        } else {
            editor.remove(KEY_ACTIVE_GAME);
        }
        editor.apply();
    }

    public static long bestScore(Context context) {
        return Math.max(0L, preferences(context).getLong(KEY_BEST_SCORE, 0L));
    }

    public static void clearActiveGame(Context context) {
        preferences(context).edit().remove(KEY_ACTIVE_GAME).apply();
    }
}
