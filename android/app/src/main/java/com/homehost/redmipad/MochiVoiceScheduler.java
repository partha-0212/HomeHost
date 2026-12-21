package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.util.Random;

/** Shared thought/spoken cadence for fixed home and game lines. */
final class MochiVoiceScheduler {
    static final long MIN_GAP_MS = 15_000L;
    static final int SPOKEN_TARGET_PERCENT = 40;
    private static final String PREFS = "mochi_voice_cadence";
    private static final String LAST_SPEECH = "last_speech";
    private static final String LAST_WAS_SPOKEN = "last_was_spoken";
    private static final String SILENT_STREAK = "silent_streak";
    private static final String LAST_HOME_SPEECH = "last_home_speech";

    private MochiVoiceScheduler() { }

    static boolean shouldSpeak(Context context, String lineId,
                               boolean eligible, boolean priority) {
        if (!BuildConfig.MOCHI_CUTENESS_LAB || context == null || !eligible
                || !SettingsStore.getBoolean(context, SettingsStore.MOCHI_VOICE_ENABLED, true)
                || SettingsStore.getBoolean(context, SettingsStore.MASTER_MUTE, false)) {
            return false;
        }
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = SystemClock.elapsedRealtime();
        long last = prefs.getLong(LAST_SPEECH, 0L);
        boolean cooldown = last > 0L && now >= last && now - last < MIN_GAP_MS;
        boolean previousSpoken = prefs.getBoolean(LAST_WAS_SPOKEN, false);
        int silentStreak = prefs.getInt(SILENT_STREAK, 0);
        boolean speak = decide(true, false, true, priority, previousSpoken,
                silentStreak, cooldown, new Random().nextInt(100));
        record(prefs, now, speak);
        return speak;
    }

    /** Home has at most one spoken comment during a short home visit. */
    static boolean shouldSpeakHome(Context context, String lineId, boolean eligible) {
        if (context == null) return false;
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = SystemClock.elapsedRealtime();
        long lastHome = prefs.getLong(LAST_HOME_SPEECH, 0L);
        if (lastHome > 0L && now >= lastHome && now - lastHome < 60_000L) return false;
        boolean speak = shouldSpeak(context, lineId, eligible, false);
        if (speak) prefs.edit().putLong(LAST_HOME_SPEECH, now).apply();
        return speak;
    }

    static boolean decide(boolean enabled, boolean muted, boolean eligible, boolean priority,
                          boolean previousSpoken, int silentStreak, boolean cooldown,
                          int rollPercent) {
        if (!enabled || muted || !eligible || cooldown) return false;
        if (previousSpoken && !priority) return false;
        if (priority) return true;
        int roll = Math.max(0, Math.min(99, rollPercent));
        return silentStreak >= 2 || roll < SPOKEN_TARGET_PERCENT;
    }

    private static void record(SharedPreferences prefs, long now, boolean spoken) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(LAST_WAS_SPOKEN, spoken);
        if (spoken) {
            editor.putLong(LAST_SPEECH, now);
            editor.putInt(SILENT_STREAK, 0);
        } else {
            editor.putInt(SILENT_STREAK, Math.min(10, prefs.getInt(SILENT_STREAK, 0) + 1));
        }
        editor.apply();
    }
}
