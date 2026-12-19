package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

import java.util.List;

/** Creates the Firebase app from values entered once in HomeHost settings. */
public final class FirebaseRuntime {
    private static final String PREFS = "homehost";
    private FirebaseRuntime() {}

    public static final class Config {
        public final String apiKey;
        public final String projectId;
        public final String databaseUrl;
        public final String androidAppId;

        public Config(String apiKey, String projectId, String databaseUrl, String androidAppId) {
            this.apiKey = clean(apiKey);
            this.projectId = clean(projectId);
            this.databaseUrl = clean(databaseUrl);
            this.androidAppId = clean(androidAppId);
        }

        public boolean isValid() {
            return !apiKey.isEmpty() && !projectId.isEmpty() &&
                    !databaseUrl.isEmpty() && !androidAppId.isEmpty() &&
                    databaseUrl.startsWith("https://");
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public static void saveConfig(Context context, Config config) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("firebase_api_key", config.apiKey)
                .putString("firebase_project_id", config.projectId)
                .putString("firebase_database_url", config.databaseUrl)
                .putString("firebase_android_app_id", config.androidAppId)
                .apply();
    }

    public static Config loadConfig(Context context) {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new Config(
                p.getString("firebase_api_key", ""),
                p.getString("firebase_project_id", ""),
                p.getString("firebase_database_url", ""),
                p.getString("firebase_android_app_id", "")
        );
    }

    public static FirebaseApp getApp(Context context) {
        Config c = loadConfig(context);
        if (!c.isValid()) throw new IllegalStateException("Save the Firebase configuration first.");

        List<FirebaseApp> apps = FirebaseApp.getApps(context.getApplicationContext());
        for (FirebaseApp app : apps) {
            if (FirebaseApp.DEFAULT_APP_NAME.equals(app.getName())) return app;
        }

        FirebaseOptions options = new FirebaseOptions.Builder()
                .setApiKey(c.apiKey)
                .setProjectId(c.projectId)
                .setDatabaseUrl(c.databaseUrl)
                .setApplicationId(c.androidAppId)
                .build();
        FirebaseApp app = FirebaseApp.initializeApp(context.getApplicationContext(), options);
        if (app == null) throw new IllegalStateException("Firebase could not be initialised. Check the values you entered.");
        return app;
    }

    public static String deviceId(Context context) {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = p.getString("device_id", null);
        if (id == null || id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString().replace("-", "");
            p.edit().putString("device_id", id).apply();
        }
        return id;
    }

    public static void setCallStandbyUntil(Context context, long untilMillis) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("call_standby_until", untilMillis).apply();
    }

    public static long callStandbyUntil(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("call_standby_until", 0L);
    }

    public static boolean isCallStandbyEnabled(Context context) {
        long until = callStandbyUntil(context);
        return until > System.currentTimeMillis();
    }

    public static boolean hostEnabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("host_enabled", false);
    }

    public static void setHostEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("host_enabled", enabled).apply();
    }
}
