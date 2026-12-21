package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Device-local storage for ordinary Mochi Hub preferences only. */
public final class SettingsStore {
    private static final String FILE = "mochi_hub_settings";

    public static final String TEXT_SIZE = "text_size";
    public static final String REDUCED_MOTION = "reduced_motion";
    public static final String HAPTICS = "haptics";
    public static final String MASTER_MUTE = "master_mute";
    public static final String UI_VOLUME = "ui_volume";
    public static final String GAME_MUSIC = "game_music";
    public static final String GAME_EFFECTS = "game_effects";
    public static final String MOCHI_VOICE_ENABLED = "mochi_voice_enabled";
    public static final String MOCHI_VOICE_VOLUME = "mochi_voice_volume";
    public static final String NERDS_FEEDBACK = "nerds_feedback";
    public static final String OFFLINE_PLAY = "offline_play";
    public static final String AUTO_SAVE = "auto_save";

    private SettingsStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean getBoolean(Context context, String key, boolean fallback) {
        return prefs(context).getBoolean(key, fallback);
    }

    public static void putBoolean(Context context, String key, boolean value) {
        prefs(context).edit().putBoolean(key, value).apply();
    }

    public static int getVolume(Context context, String key, int fallback) {
        return clampVolume(prefs(context).getInt(key, fallback));
    }

    public static void putVolume(Context context, String key, int value) {
        prefs(context).edit().putInt(key, clampVolume(value)).apply();
    }

    public static String getChoice(Context context, String key, String fallback) {
        return prefs(context).getString(key, fallback);
    }

    public static void putChoice(Context context, String key, String value) {
        if (value != null) prefs(context).edit().putString(key, value).apply();
    }

    public static String getTextSize(Context context) {
        return normalizeTextSize(getChoice(context, TEXT_SIZE, "standard"));
    }

    public static float textScale(Context context) {
        return "large".equals(getTextSize(context)) ? 1.12f : 1f;
    }

    public static boolean reducedMotion(Context context) {
        return getBoolean(context, REDUCED_MOTION, false);
    }

    public static boolean hapticsEnabled(Context context) {
        return getBoolean(context, HAPTICS, true);
    }

    public static void performTapHaptic(View view) {
        if (view == null) return;
        MochiAudioController.playUiTap(view.getContext());
        performHapticOnly(view);
    }

    public static void performHapticOnly(View view) {
        if (view != null && hapticsEnabled(view.getContext())) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    public static String gameKey(String gameId, String preferenceId) {
        return "game." + gameId + "." + preferenceId;
    }

    public static int clampVolume(int value) {
        return Math.max(0, Math.min(100, value));
    }

    public static String normalizeTextSize(String value) {
        return "large".equals(value) ? "large" : "standard";
    }

    public static String normalizeChoice(String[] options, String value, String fallback) {
        if (options == null || options.length == 0) return fallback;
        if (value != null) {
            for (String option : options) if (option.equals(value)) return value;
        }
        if (fallback != null) {
            for (String option : options) if (option.equals(fallback)) return fallback;
        }
        return options[0];
    }

    public static void resetOrdinaryPreferences(Context context) {
        // This file contains only game-zone preferences. FirebaseRuntime,
        // SecretStore credentials and host-service state remain untouched.
        prefs(context).edit().clear().apply();
    }
}
