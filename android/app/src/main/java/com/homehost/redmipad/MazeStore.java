package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local active puzzle and best-move records for the Maze game. */
public final class MazeStore {
    private static final String FILE = "mochi_maze_game";
    private static final String KEY_ACTIVE_GAME = "active_game_v1";

    private MazeStore() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static MazeEngine loadSavedGame(Context context) {
        SharedPreferences prefs = preferences(context);
        if (!SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            prefs.edit().remove(KEY_ACTIVE_GAME).apply();
            return null;
        }
        String encoded = prefs.getString(KEY_ACTIVE_GAME, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return MazeEngine.restore(encoded);
        } catch (IllegalArgumentException exception) {
            prefs.edit().remove(KEY_ACTIVE_GAME).apply();
            return null;
        }
    }

    public static void saveProgress(Context context, MazeEngine engine) {
        if (engine == null) return;
        SharedPreferences prefs = preferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        if (SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true)) {
            editor.putString(KEY_ACTIVE_GAME, engine.serialize());
        } else {
            editor.remove(KEY_ACTIVE_GAME);
        }
        if (engine.isSolved()) {
            String key = bestKey(engine.difficulty());
            int currentBest = prefs.getInt(key, 0);
            if (currentBest == 0 || engine.moves() < currentBest) {
                editor.putInt(key, engine.moves());
            }
        }
        editor.apply();
    }

    public static int bestMoves(Context context, String difficulty) {
        return Math.max(0, preferences(context).getInt(bestKey(difficulty), 0));
    }

    public static void clearActiveGame(Context context) {
        preferences(context).edit().remove(KEY_ACTIVE_GAME).apply();
    }

    private static String bestKey(String difficulty) {
        if ("Calm".equals(difficulty)) return "best_moves_calm";
        if ("Tricky".equals(difficulty)) return "best_moves_tricky";
        return "best_moves_standard";
    }
}
