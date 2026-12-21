package com.homehost.remotelab;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Firebase bootstrap for the standalone lab, pointed at the existing HomeHost project. */
public final class RemoteLabFirebase {
    private static final String PREFS = "remote_control_lab";
    private static final String KEY_HOST_MODE_ENABLED = "host_mode_enabled";
    private static FirebaseApp app;

    // Firebase client configuration is public project metadata, not a password or server key.
    // Database access is still protected by Firebase Authentication and Security Rules.
    private static final Config BUILT_IN_CONFIG = new Config(
            "AIzaSyD1EkAQdIhyH32oXDThpCpqO5TQV6otcus",
            "homehost-928ed",
            "https://homehost-928ed-default-rtdb.asia-southeast1.firebasedatabase.app",
            "1:403274955185:web:76cb7fd4e2b8608e43a590"
    );

    private RemoteLabFirebase() { }

    public static final class Config {
        public final String apiKey;
        public final String projectId;
        public final String databaseUrl;
        public final String appId;

        public Config(String apiKey, String projectId, String databaseUrl, String appId) {
            this.apiKey = clean(apiKey);
            this.projectId = clean(projectId);
            this.databaseUrl = clean(databaseUrl);
            this.appId = clean(appId);
        }

        public boolean valid() {
            return !apiKey.isEmpty() && !projectId.isEmpty() &&
                    !databaseUrl.isEmpty() && !appId.isEmpty() &&
                    databaseUrl.startsWith("https://");
        }
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }

    public static Config loadConfig(Context context) {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Config saved = new Config(p.getString("api_key", ""), p.getString("project_id", ""),
                p.getString("database_url", ""), p.getString("app_id", ""));
        return saved.valid() ? saved : BUILT_IN_CONFIG;
    }

    public static void saveConfig(Context context, Config config) {
        if (!config.valid()) throw new IllegalArgumentException("Incomplete Firebase configuration.");
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("api_key", config.apiKey)
                .putString("project_id", config.projectId)
                .putString("database_url", config.databaseUrl)
                .putString("app_id", config.appId)
                .apply();
        app = null;
    }

    public static synchronized FirebaseApp app(Context context) {
        if (app != null) return app;
        Config c = loadConfig(context);
        if (!c.valid()) throw new IllegalStateException("Firebase configuration is invalid.");
        List<FirebaseApp> apps = FirebaseApp.getApps(context.getApplicationContext());
        for (FirebaseApp existing : apps) {
            if (FirebaseApp.DEFAULT_APP_NAME.equals(existing.getName())) {
                app = existing;
                return app;
            }
        }
        FirebaseOptions options = new FirebaseOptions.Builder()
                .setApiKey(c.apiKey)
                .setProjectId(c.projectId)
                .setDatabaseUrl(c.databaseUrl)
                .setApplicationId(c.appId)
                .build();
        app = FirebaseApp.initializeApp(context.getApplicationContext(), options);
        if (app == null) throw new IllegalStateException("Firebase initialization failed.");
        return app;
    }

    public static FirebaseAuth auth(Context context) {
        return FirebaseAuth.getInstance(app(context));
    }

    public static FirebaseDatabase database(Context context) {
        return FirebaseDatabase.getInstance(app(context), loadConfig(context).databaseUrl);
    }

    public static boolean isHostModeEnabled(Context context) {
        return preferences(context).getBoolean(KEY_HOST_MODE_ENABLED, false);
    }

    public static void setHostModeEnabled(Context context, boolean enabled) {
        preferences(context).edit().putBoolean(KEY_HOST_MODE_ENABLED, enabled).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String deviceId(Context context) {
        SharedPreferences p = preferences(context);
        String id = p.getString("device_id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString().replace("-", "");
            p.edit().putString("device_id", id).apply();
        }
        return id;
    }

    public static DatabaseReference deviceRef(Context context, String uid, String deviceId) {
        return database(context).getReference().child("users").child(uid)
                .child("remoteControlLab").child("devices").child(deviceId);
    }

    public static Map<String, Object> devicePresence(Context context, boolean online) {
        Map<String, Object> data = new HashMap<>();
        data.put("online", online);
        data.put("deviceId", deviceId(context));
        data.put("name", Build.MANUFACTURER + " " + Build.MODEL);
        data.put("model", Build.MODEL);
        data.put("platform", "Android");
        data.put("sdk", Build.VERSION.SDK_INT);
        data.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        return data;
    }
}
