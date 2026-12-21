package com.homehost.redmipad;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 42;
    private static final int REQUEST_CALL_PERMISSIONS = 43;
    private static final String SETUP_PREFS = "homehost_device_setup";
    private static final String KEY_AUTO_START_AFTER_STORAGE = "auto_start_after_storage";

    private EditText apiKeyField, projectIdField, databaseUrlField, androidAppIdField;
    private EditText emailField, passwordField;
    private EditText cfAccountField, cfKeyIdField, cfKeySecretField, cfAnalyticsTokenField;
    private TextView statusView, folderView, notificationAccessView, callStandbyView, accountView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        loadSavedValues();
        updateFolderLabel();
        refreshAccountStatus();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(28));
        scroll.addView(root);

        TextView title = text("HomeHost", 30, true);
        root.addView(title);
        TextView subtitle = text("Connect this device to your private HomeHost account.", 15, false);
        subtitle.setPadding(0, dp(4), 0, dp(20));
        root.addView(subtitle);

        root.addView(section("1 · Firebase connection"));
        root.addView(text("These values come from your own Firebase project. They are app configuration values, not your password.", 13, false));
        apiKeyField = field("Firebase Web API key"); root.addView(apiKeyField);
        projectIdField = field("Firebase project ID"); root.addView(projectIdField);
        databaseUrlField = field("Realtime Database URL (https://…)"); root.addView(databaseUrlField);
        androidAppIdField = field("Android app ID (1:…:android:…)"); root.addView(androidAppIdField);
        Button saveConfig = button("Save Firebase configuration");
        saveConfig.setOnClickListener(v -> saveConfig());
        root.addView(saveConfig);

        root.addView(section("2 · Your account"));
        emailField = field("Email address"); emailField.setInputType(33); root.addView(emailField);
        passwordField = field("Password"); passwordField.setInputType(129); root.addView(passwordField);
        Button signIn = button("Sign in");
        signIn.setOnClickListener(v -> authenticate(false)); root.addView(signIn);
        Button create = button("Create my account");
        create.setOnClickListener(v -> authenticate(true)); root.addView(create);
        accountView = text("Account: signed out", 13, true);
        accountView.setPadding(0, dp(7), 0, dp(8)); root.addView(accountView);

        root.addView(section("3 · Shared storage"));
        root.addView(text("Grant HomeHost access to shared internal storage so you can browse files across folders without copying them into one place. Android still blocks protected app-private folders such as Android/data and Android/obb.", 13, false));
        Button allFiles = button("Grant access to shared storage");
        allFiles.setOnClickListener(v -> requestStorageAccessAndContinue()); root.addView(allFiles);
        folderView = text("All-files access: not enabled", 13, false);
        folderView.setPadding(0, dp(7), 0, dp(8)); root.addView(folderView);

        root.addView(section("4 · Notification history"));
        root.addView(text("HomeHost can keep a private, encrypted local history of notifications received after you grant Notification Access. It cannot recover old notifications or read private app databases.", 13, false));
        notificationAccessView = text("Notification access: not enabled", 13, true);
        notificationAccessView.setPadding(0, dp(7), 0, dp(6)); root.addView(notificationAccessView);
        Button notifications = button("Enable / manage notification access");
        notifications.setOnClickListener(v -> openNotificationSettings()); root.addView(notifications);

        root.addView(section("5 · Camera and call standby"));
        root.addView(text("Enable this while HomeHost is open and the tablet is with you. It starts a visible camera/microphone foreground-service mode for up to 8 hours. The sensors are opened only when you place a remote call. Disable it when you no longer need it.", 13, false));
        callStandbyView = text("Remote call standby: disabled", 13, true);
        callStandbyView.setPadding(0, dp(7), 0, dp(6)); root.addView(callStandbyView);
        Button enableCalls = button("Enable remote camera and calls (8 hours)");
        enableCalls.setOnClickListener(v -> requestCallPermissions()); root.addView(enableCalls);
        Button disableCalls = button("Disable remote camera and calls");
        disableCalls.setOnClickListener(v -> disableCallStandby()); root.addView(disableCalls);

        root.addView(section("6 · Optional Cloudflare TURN relay"));
        root.addView(text("Direct WebRTC is tried first. TURN is used only when networks prevent a direct path. Enter a dedicated Cloudflare TURN key and a read-only Account Analytics token. The app checks account egress before enabling TURN and blocks it at 250 GB/month. Keep these values private; they are encrypted with Android Keystore on this device.", 13, false));
        cfAccountField = field("Cloudflare account ID"); root.addView(cfAccountField);
        cfKeyIdField = field("Cloudflare TURN key ID"); root.addView(cfKeyIdField);
        cfKeySecretField = field("Cloudflare TURN key secret (k1…)"); cfKeySecretField.setInputType(129); root.addView(cfKeySecretField);
        cfAnalyticsTokenField = field("Cloudflare Account Analytics read-only API token"); cfAnalyticsTokenField.setInputType(129); root.addView(cfAnalyticsTokenField);
        Button saveTurn = button("Save encrypted TURN settings");
        saveTurn.setOnClickListener(v -> saveTurnSettings()); root.addView(saveTurn);
        Button clearTurn = button("Remove TURN settings (STUN-only mode)");
        clearTurn.setOnClickListener(v -> clearTurnSettings()); root.addView(clearTurn);

        root.addView(section("7 · Hosting"));
        Button start = button("Start HomeHost");
        start.setOnClickListener(v -> startHosting()); root.addView(start);
        Button stop = button("Stop HomeHost");
        stop.setOnClickListener(v -> stopHosting()); root.addView(stop);
        Button battery = button("Open battery optimisation settings");
        battery.setOnClickListener(v -> openBatterySettings()); root.addView(battery);

        statusView = text("Status: not connected", 14, true);
        statusView.setPadding(0, dp(18), 0, dp(4)); root.addView(statusView);
        TextView note = text("Keep this app's foreground notification visible while hosting. On Xiaomi devices, also allow Auto-start and set Battery saver to No restrictions for HomeHost.", 12, false);
        note.setPadding(0, dp(10), 0, 0); root.addView(note);
        setContentView(scroll);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(0xFF202534);
        return t;
    }

    private TextView section(String value) {
        TextView t = text(value, 18, true);
        t.setPadding(0, dp(22), 0, dp(10));
        return t;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(true); e.setTextSize(14); e.setHint(hint);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.bottomMargin = dp(7); e.setLayoutParams(lp);
        return e;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5); lp.bottomMargin = dp(5); b.setLayoutParams(lp);
        return b;
    }

    private void loadSavedValues() {
        FirebaseRuntime.Config c = FirebaseRuntime.loadConfig(this);
        apiKeyField.setText(c.apiKey);
        projectIdField.setText(c.projectId);
        databaseUrlField.setText(c.databaseUrl);
        androidAppIdField.setText(c.androidAppId);
        cfAccountField.setHint(SecretStore.get(this, "cf_account_id").isEmpty() ? "Cloudflare account ID" : "Cloudflare account ID (saved encrypted)");
        cfKeyIdField.setHint(SecretStore.get(this, "cf_turn_key_id").isEmpty() ? "Cloudflare TURN key ID" : "Cloudflare TURN key ID (saved encrypted)");
        cfKeySecretField.setHint(SecretStore.get(this, "cf_turn_key_secret").isEmpty() ? "Cloudflare TURN key secret (k1…)" : "TURN key secret (saved encrypted; leave blank to keep)");
        cfAnalyticsTokenField.setHint(SecretStore.get(this, "cf_analytics_token").isEmpty() ? "Cloudflare Account Analytics read-only API token" : "Analytics token (saved encrypted; leave blank to keep)");
    }

    private void saveConfig() {
        FirebaseRuntime.Config c = new FirebaseRuntime.Config(
                apiKeyField.getText().toString(), projectIdField.getText().toString(),
                databaseUrlField.getText().toString(), androidAppIdField.getText().toString());
        if (!c.isValid()) { toast("Please fill all four Firebase fields. The database URL must start with https://"); return; }
        FirebaseRuntime.saveConfig(this, c);
        try {
            FirebaseRuntime.getApp(this);
            setStatus("Firebase configuration saved.");
            toast("Firebase configuration saved.");
        } catch (Exception ex) {
            setStatus("Firebase setup error: " + ex.getMessage());
        }
    }

    private void authenticate(boolean createAccount) {
        saveConfigSilently();
        FirebaseAuth auth;
        try { auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(this)); }
        catch (Exception ex) { toast("Save valid Firebase configuration first: " + ex.getMessage()); return; }

        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        if (email.isEmpty() || password.length() < 8) { toast("Enter your email and a password of at least 8 characters."); return; }
        setStatus(createAccount ? "Creating account…" : "Signing in…");
        if (createAccount) {
            auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) onAuthenticated("Account created.");
                else setStatus("Account creation failed: " + readable(task.getException()));
            });
        } else {
            auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) onAuthenticated("Signed in.");
                else setStatus("Sign-in failed: " + readable(task.getException()));
            });
        }
    }

    private void saveConfigSilently() {
        FirebaseRuntime.saveConfig(this, new FirebaseRuntime.Config(
                apiKeyField.getText().toString(), projectIdField.getText().toString(),
                databaseUrlField.getText().toString(), androidAppIdField.getText().toString()));
    }

    private String readable(Exception e) { return e == null ? "unknown error" : e.getMessage(); }

    private void onAuthenticated(String message) {
        DeviceStatusRuntime.startIfAuthenticated(this);
        passwordField.setText("");
        refreshAccountStatus();
        toast(message);
        if (FileTreeAccess.hasAccess(this)) {
            setStatus(message + " Starting this device host.");
            startHosting();
            return;
        }
        setStatus(message + " One Android permission is needed before this device can host files.");
        new AlertDialog.Builder(this)
                .setTitle("Finish device setup")
                .setMessage("To make this device's shared files available to your other signed-in devices, Android must grant HomeHost shared-storage access. You will approve this in Android Settings; HomeHost cannot grant it for you.")
                .setPositiveButton("OPEN ANDROID SETTINGS", (dialog, which) -> requestStorageAccessAndContinue())
                .setNegativeButton("LATER", (dialog, which) -> {
                    getSharedPreferences(SETUP_PREFS, MODE_PRIVATE).edit()
                            .putBoolean(KEY_AUTO_START_AFTER_STORAGE, false).apply();
                    setStatus("Signed in. Hosting will start after shared-storage access is granted.");
                })
                .show();
    }

    private void refreshAccountStatus() {
        if (accountView == null) return;
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(this));
            if (auth.getCurrentUser() == null) {
                accountView.setText("Account: signed out");
            } else {
                String email = auth.getCurrentUser().getEmail();
                accountView.setText("Account: signed in" + (email == null || email.isEmpty() ? "" : " · " + email));
            }
        } catch (Exception ignored) {
            accountView.setText("Account: Firebase setup required");
        }
    }

    private void requestStorageAccessAndContinue() {
        if (isSignedIn()) {
            getSharedPreferences(SETUP_PREFS, MODE_PRIVATE).edit()
                    .putBoolean(KEY_AUTO_START_AFTER_STORAGE, true).apply();
        }
        openAllFilesAccessSettings();
    }

    private boolean isSignedIn() {
        try {
            return FirebaseAuth.getInstance(FirebaseRuntime.getApp(this)).getCurrentUser() != null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void resumeHostSetupAfterPermission() {
        boolean pending = getSharedPreferences(SETUP_PREFS, MODE_PRIVATE)
                .getBoolean(KEY_AUTO_START_AFTER_STORAGE, false);
        if (!pending || !FileTreeAccess.hasAccess(this)) return;
        getSharedPreferences(SETUP_PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_AUTO_START_AFTER_STORAGE, false).apply();
        setStatus("Shared-storage access granted. Starting HomeHost on this device.");
        startHosting();
    }

    private void openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            toast("All-files access requires Android 11 or newer.");
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception ex) {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
            catch (Exception fallback) { toast("Could not open All files access settings: " + fallback.getMessage()); }
        }
    }

    private void updateFolderLabel() {
        folderView.setText(FileTreeAccess.hasAccess(this)
                ? "All-files access: enabled · shared internal storage"
                : "All-files access: not enabled · tap the button above");
    }

    private void startHosting() {
        if (!FileTreeAccess.hasAccess(this)) { toast("Allow HomeHost to manage all files in Android Settings first."); return; }
        try {
            if (FirebaseAuth.getInstance(FirebaseRuntime.getApp(this)).getCurrentUser() == null) {
                toast("Sign in first."); return;
            }
        } catch (Exception ex) { toast("Save Firebase configuration and sign in first."); return; }

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        FirebaseRuntime.setHostEnabled(this, true);
        Intent intent = new Intent(this, HostService.class).setAction(HostService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent); else startService(intent);
        setStatus("Host start requested. Keep the persistent notification enabled.");
    }

    private void stopHosting() {
        FirebaseRuntime.setHostEnabled(this, false);
        startService(new Intent(this, HostService.class).setAction(HostService.ACTION_STOP));
        setStatus("HomeHost stopped.");
    }

    private void openNotificationSettings() {
        try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
        catch (Exception ex) { toast("Could not open Notification Access settings: " + ex.getMessage()); }
    }

    private void saveTurnSettings() {
        String account = cfAccountField.getText().toString().trim();
        String keyId = cfKeyIdField.getText().toString().trim();
        String keySecret = cfKeySecretField.getText().toString().trim();
        String analytics = cfAnalyticsTokenField.getText().toString().trim();
        boolean any = !account.isEmpty() || !keyId.isEmpty() || !keySecret.isEmpty() || !analytics.isEmpty();
        boolean all = !account.isEmpty() && !keyId.isEmpty() && !keySecret.isEmpty() && !analytics.isEmpty();
        if (any && !all) { toast("Fill all four Cloudflare fields, or leave all four blank."); return; }
        try {
            if (all) {
                SecretStore.put(this, "cf_account_id", account);
                SecretStore.put(this, "cf_turn_key_id", keyId);
                SecretStore.put(this, "cf_turn_key_secret", keySecret);
                SecretStore.put(this, "cf_analytics_token", analytics);
                toast("TURN settings saved encrypted on this tablet. Restart HomeHost to check the account quota and issue temporary credentials.");
            } else {
                toast("No new values entered. Existing encrypted settings were kept.");
            }
            cfKeySecretField.setText("");
            cfAnalyticsTokenField.setText("");
            loadSavedValues();
        } catch (Exception ex) { toast("Could not encrypt settings: " + ex.getMessage()); }
    }

    private void clearTurnSettings() {
        try {
            SecretStore.put(this, "cf_account_id", "");
            SecretStore.put(this, "cf_turn_key_id", "");
            SecretStore.put(this, "cf_turn_key_secret", "");
            SecretStore.put(this, "cf_analytics_token", "");
            cfAccountField.setText(""); cfKeyIdField.setText(""); cfKeySecretField.setText(""); cfAnalyticsTokenField.setText("");
            toast("TURN settings removed. HomeHost will use STUN-only mode after restart.");
        } catch (Exception ex) { toast("Could not remove TURN settings: " + ex.getMessage()); }
    }

    private void requestCallPermissions() {
        String[] permissions = new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO};
        boolean cameraGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        boolean micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (cameraGranted && micGranted) { enableCallStandby(); return; }
        requestPermissions(permissions, REQUEST_CALL_PERMISSIONS);
    }

    private void enableCallStandby() {
        if (!FirebaseRuntime.hostEnabled(this) || !FileTreeAccess.hasAccess(this)) {
            toast("Start HomeHost hosting and grant shared storage access first. Then enable call standby.");
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            toast("Camera and microphone permissions are required."); return;
        }
        long until = System.currentTimeMillis() + 8L * 60L * 60L * 1000L;
        FirebaseRuntime.setCallStandbyUntil(this, until);
        Intent intent = new Intent(this, HostService.class).setAction(HostService.ACTION_ENABLE_CALLS);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent); else startService(intent);
        refreshAccessStatus();
        setStatus("Remote call standby enabled for up to 8 hours. Keep the HomeHost foreground notification visible.");
    }

    private void disableCallStandby() {
        FirebaseRuntime.setCallStandbyUntil(this, 0L);
        Intent intent = new Intent(this, HostService.class).setAction(HostService.ACTION_DISABLE_CALLS);
        // This action only tears down an existing call session. Do not start a new FGS
        // when no host is running; Android requires startForeground() promptly after
        // startForegroundService(), and there may be no foreground work to retain.
        startService(intent);
        refreshAccessStatus();
        toast("Remote camera and calls disabled.");
    }

    private void refreshAccessStatus() {
        if (notificationAccessView != null) {
            notificationAccessView.setText(NotificationHistoryService.hasAccess(this)
                    ? "Notification access: enabled · new notifications are being stored locally"
                    : "Notification access: not enabled");
        }
        if (callStandbyView != null) {
            long until = FirebaseRuntime.callStandbyUntil(this);
            if (until > System.currentTimeMillis()) {
                long minutes = (until - System.currentTimeMillis()) / 60000L;
                callStandbyView.setText("Remote call standby: enabled · about " + (minutes / 60) + "h " + (minutes % 60) + "m left");
            } else callStandbyView.setText("Remote call standby: disabled");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        updateFolderLabel();
        refreshAccessStatus();
        refreshAccountStatus();
        resumeHostSetupAfterPermission();
    }

    private void openBatterySettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception ex) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void setStatus(String value) {
        statusView.setText("Status: " + value);
    }

    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (Build.VERSION.SDK_INT < 33 || (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)) startHosting();
            else toast("Allow notifications so Android can show the hosting service status.");
        } else if (requestCode == REQUEST_CALL_PERMISSIONS) {
            boolean granted = grantResults.length == 2 && grantResults[0] == PackageManager.PERMISSION_GRANTED && grantResults[1] == PackageManager.PERMISSION_GRANTED;
            if (granted) enableCallStandby();
            else toast("Camera and microphone permissions were not both granted. Remote calls remain disabled.");
        }
    }
}
