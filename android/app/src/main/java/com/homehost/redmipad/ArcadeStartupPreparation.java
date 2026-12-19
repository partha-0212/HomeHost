package com.homehost.redmipad;

import android.content.Context;
import android.util.Log;

/**
 * Best-effort, local-only preparation performed during the Mochi splash.
 *
 * This class deliberately does not initialize Firebase/network sessions, request
 * permissions, inspect shared storage, or start foreground/system services.
 * Those future tasks must be added behind their own saved opt-in and Android
 * permission/lifecycle gates.
 */
public final class ArcadeStartupPreparation {
    private static final String TAG = "MochiStartupPrep";

    private ArcadeStartupPreparation() { }

    public static void start(Context context) {
        Context appContext = context.getApplicationContext();
        Thread worker = new Thread(() -> prepareLocalState(appContext),
                "mochi-arcade-preparation");
        worker.setDaemon(true);
        worker.setPriority(Thread.NORM_PRIORITY);
        worker.start();
    }

    private static void prepareLocalState(Context context) {
        try {
            SettingsStore.getTextSize(context);
            SettingsStore.reducedMotion(context);
            SettingsStore.hapticsEnabled(context);
            SettingsStore.getBoolean(context, SettingsStore.AUTO_SAVE, true);
            SettingsStore.getBoolean(context, SettingsStore.OFFLINE_PLAY, true);

            SettingsCatalog.categories();
            SettingsCatalog.entries("games");
            SettingsCatalog.gamePreferences("4096");

            Game4096Store.bestScore(context);
            MochiWelcomePhrases.phraseCount();
        } catch (RuntimeException exception) {
            Log.w(TAG, "Local arcade preparation was incomplete.", exception);
        }
    }
}
