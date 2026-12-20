package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local Snake records and optional active-run storage. */
public final class SnakeStore {
    private static final String FILE = "mochi_snake_game";
    private static final String KEY_ACTIVE = "active_game";
    private static final String KEY_BEST_SCORE_PREFIX = "best.score.";
    private static final String KEY_BEST_LENGTH_PREFIX = "best.length.";

    private SnakeStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static SnakeEngine loadSavedGame(Context context) {
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) return null;
        String encoded = prefs(context).getString(KEY_ACTIVE, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return SnakeEngine.restore(encoded);
        } catch (IllegalArgumentException ignored) {
            prefs(context).edit().remove(KEY_ACTIVE).apply();
            return null;
        }
    }

    public static void saveProgress(Context context, SnakeEngine engine) {
        if (engine == null) return;
        SharedPreferences preferences = prefs(context);
        String difficulty = SnakeEngine.normalizeDifficulty(engine.difficulty());
        String scoreKey = KEY_BEST_SCORE_PREFIX + difficulty;
        String lengthKey = KEY_BEST_LENGTH_PREFIX + difficulty;
        long bestScore = preferences.getLong(scoreKey, 0L);
        int bestLength = preferences.getInt(lengthKey, 4);
        SharedPreferences.Editor editor = preferences.edit();
        if (engine.score() > bestScore) editor.putLong(scoreKey, engine.score());
        if (engine.length() > bestLength) editor.putInt(lengthKey, engine.length());

        if (SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            editor.putString(KEY_ACTIVE, engine.serialize());
        } else {
            editor.remove(KEY_ACTIVE);
        }
        editor.apply();
    }

    public static long bestScore(Context context, String difficulty) {
        return prefs(context).getLong(KEY_BEST_SCORE_PREFIX
                + SnakeEngine.normalizeDifficulty(difficulty), 0L);
    }

    public static int bestLength(Context context, String difficulty) {
        return prefs(context).getInt(KEY_BEST_LENGTH_PREFIX
                + SnakeEngine.normalizeDifficulty(difficulty), 4);
    }

    public static void clearActiveGame(Context context) {
        prefs(context).edit().remove(KEY_ACTIVE).apply();
    }
}
