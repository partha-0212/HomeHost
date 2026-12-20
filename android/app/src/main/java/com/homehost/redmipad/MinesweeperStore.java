package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local Minesweeper board state, win counts and best clear times. */
public final class MinesweeperStore {
    private static final String FILE = "mochi_minesweeper_game";
    private static final String KEY_ACTIVE = "active_game_v1";
    private static final String KEY_ELAPSED = "active_elapsed_seconds";

    private MinesweeperStore() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static MinesweeperEngine loadSavedGame(Context context) {
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            clearActiveGame(context);
            return null;
        }
        String encoded = preferences(context).getString(KEY_ACTIVE, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return MinesweeperEngine.restore(encoded);
        } catch (IllegalArgumentException exception) {
            clearActiveGame(context);
            return null;
        }
    }

    public static long loadElapsedSeconds(Context context) {
        return Math.max(0L, preferences(context).getLong(KEY_ELAPSED, 0L));
    }

    public static void saveProgress(Context context, MinesweeperEngine engine,
                                    long elapsedSeconds) {
        if (engine == null) return;
        SharedPreferences prefs = preferences(context);
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)
                || engine.isGameOver()) {
            clearActiveGame(context);
            return;
        }
        prefs.edit().putString(KEY_ACTIVE, engine.serialize())
                .putLong(KEY_ELAPSED, Math.max(0L, elapsedSeconds)).apply();
    }

    public static void recordWin(Context context, MinesweeperEngine engine,
                                 long elapsedSeconds) {
        if (engine == null || !engine.isWon()) return;
        SharedPreferences prefs = preferences(context);
        String suffix = MinesweeperEngine.normalizeDifficulty(engine.difficulty()) + ".";
        long elapsed = Math.max(1L, elapsedSeconds);
        long best = prefs.getLong("best_seconds." + suffix, 0L);
        int wins = prefs.getInt("wins." + suffix, 0);
        SharedPreferences.Editor editor = prefs.edit().putInt("wins." + suffix, wins + 1);
        if (best == 0L || elapsed < best) editor.putLong("best_seconds." + suffix, elapsed);
        editor.apply();
        clearActiveGame(context);
    }

    public static long bestTimeSeconds(Context context, String difficulty) {
        String key = "best_seconds."
                + MinesweeperEngine.normalizeDifficulty(difficulty) + ".";
        return Math.max(0L, preferences(context).getLong(key, 0L));
    }

    public static int wins(Context context, String difficulty) {
        String key = "wins." + MinesweeperEngine.normalizeDifficulty(difficulty) + ".";
        return Math.max(0, preferences(context).getInt(key, 0));
    }

    public static void clearActiveGame(Context context) {
        preferences(context).edit().remove(KEY_ACTIVE).remove(KEY_ELAPSED).apply();
    }
}
