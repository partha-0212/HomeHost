package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local Tetris score and optional active-board storage. */
public final class TetrisStore {
    private static final String FILE = "mochi_tetris_game";
    private static final String KEY_ACTIVE = "active_game";
    private static final String KEY_BEST_PREFIX = "best.";

    private TetrisStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static TetrisEngine loadSavedGame(Context context) {
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) return null;
        String encoded = prefs(context).getString(KEY_ACTIVE, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return TetrisEngine.restore(encoded);
        } catch (IllegalArgumentException ignored) {
            prefs(context).edit().remove(KEY_ACTIVE).apply();
            return null;
        }
    }

    public static void saveProgress(Context context, TetrisEngine engine) {
        if (engine == null) return;
        SharedPreferences preferences = prefs(context);
        String bestKey = KEY_BEST_PREFIX + engine.difficulty();
        long previousBest = preferences.getLong(bestKey, 0L);
        SharedPreferences.Editor editor = preferences.edit();
        if (engine.score() > previousBest) editor.putLong(bestKey, engine.score());

        if (SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            editor.putString(KEY_ACTIVE, engine.serialize());
        } else {
            editor.remove(KEY_ACTIVE);
        }
        editor.apply();
    }

    public static long bestScore(Context context, String difficulty) {
        return prefs(context).getLong(KEY_BEST_PREFIX
                + TetrisEngine.normalizeDifficulty(difficulty), 0L);
    }

    public static void clearActiveGame(Context context) {
        prefs(context).edit().remove(KEY_ACTIVE).apply();
    }
}
