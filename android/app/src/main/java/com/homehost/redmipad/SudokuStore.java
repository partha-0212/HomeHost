package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local Sudoku resume state and personal-best solve times. */
public final class SudokuStore {
    private static final String FILE = "mochi_sudoku_game";
    private static final String KEY_ACTIVE = "active_game_v1";
    private static final String KEY_ELAPSED = "active_elapsed_seconds";

    private SudokuStore() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static SudokuEngine loadSavedGame(Context context) {
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            clearActiveGame(context);
            return null;
        }
        String encoded = preferences(context).getString(KEY_ACTIVE, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return SudokuEngine.restore(encoded);
        } catch (IllegalArgumentException exception) {
            clearActiveGame(context);
            return null;
        }
    }

    public static long loadElapsedSeconds(Context context) {
        return Math.max(0L, preferences(context).getLong(KEY_ELAPSED, 0L));
    }

    public static void saveProgress(Context context, SudokuEngine engine, long elapsedSeconds) {
        if (engine == null) return;
        SharedPreferences prefs = preferences(context);
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            clearActiveGame(context);
            return;
        }
        prefs.edit().putString(KEY_ACTIVE, engine.serialize())
                .putLong(KEY_ELAPSED, Math.max(0L, elapsedSeconds)).apply();
    }

    public static void recordSolved(Context context, SudokuEngine engine, long elapsedSeconds) {
        if (engine == null || !engine.isSolved()) return;
        SharedPreferences prefs = preferences(context);
        String key = "best_seconds." + engine.difficulty();
        long best = prefs.getLong(key, 0L);
        long elapsed = Math.max(1L, elapsedSeconds);
        if (best == 0L || elapsed < best) prefs.edit().putLong(key, elapsed).apply();
        clearActiveGame(context);
    }

    public static long bestTimeSeconds(Context context, String difficulty) {
        String normalized = SudokuEngine.normalizeDifficulty(difficulty);
        return Math.max(0L, preferences(context).getLong("best_seconds." + normalized, 0L));
    }

    public static void clearActiveGame(Context context) {
        preferences(context).edit().remove(KEY_ACTIVE).remove(KEY_ELAPSED).apply();
    }
}
