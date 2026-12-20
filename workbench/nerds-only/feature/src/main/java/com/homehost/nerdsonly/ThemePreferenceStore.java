package com.homehost.nerdsonly;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores only the Nerds Only theme choice, separate from ordinary Settings. */
public final class ThemePreferenceStore {
    private static final String FILE = "nerds_only_workspace";
    private static final String KEY_SELECTED_THEME = "selected_theme";

    private ThemePreferenceStore() { }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Returns null until the user has selected a theme. */
    public static NerdsOnlyTheme getSelectedTheme(Context context) {
        String key = preferences(context).getString(KEY_SELECTED_THEME, null);
        return NerdsOnlyTheme.fromKey(key);
    }

    public static void saveSelectedTheme(Context context, NerdsOnlyTheme theme) {
        if (theme == null) return;
        preferences(context).edit().putString(KEY_SELECTED_THEME, theme.key()).apply();
    }

    public static void clearSelectedTheme(Context context) {
        preferences(context).edit().remove(KEY_SELECTED_THEME).apply();
    }
}
