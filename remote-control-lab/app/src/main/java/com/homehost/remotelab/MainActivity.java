package com.homehost.remotelab;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final int REQUEST_MEDIA_PROJECTION = 7101;
    private static final int REQUEST_NOTIFICATIONS = 7102;

    private EditText apiKeyField, projectField, databaseField, appIdField, emailField, passwordField;
    private LinearLayout root, deviceList;
    private TextView accountStatus, inputStatus, shareStatus, shareCodeView;
    private Button shareButton, stopButton;
    private FirebaseAuth auth;
    private DatabaseReference devicesRef, ownDeviceRef;
    private ValueEventListener devicesListener;
    private String uid;
    private String deviceId;
    private boolean notificationPromptPending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        deviceId = RemoteLabFirebase.deviceId(this);
        getWindow().setStatusBarColor(0xff101b2a);
        getWindow().setNavigationBarColor(0xff101b2a);
        buildAuthUi();
        loadSavedConfig();
        try {
            auth = RemoteLabFirebase.auth(this);
            if (auth.getCurrentUser() != null) onAuthenticated(auth.getCurrentUser());
        } catch (Exception ignored) { }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshInputStatus();
    }

    private void buildAuthUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(24));
        root.setBackgroundColor(0xff0b1320);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("REMOTE CONTROL LAB", 25, 0xff9ccaff, true));
        root.addView(label("One app • two phones • both can control or share", 14, 0xffaebed1, false),
                margins(0, 5, 0, 18));

        section("1 · Firebase connection");
        root.addView(label("Use the same existing HomeHost Firebase project and the same account on both devices. These are project configuration values, not your account password.", 13, 0xffb4c4d7, false), margins(0, 0, 0, 8));
        apiKeyField = field("Firebase Web API key"); root.addView(apiKeyField);
        projectField = field("Firebase project ID"); root.addView(projectField);
        databaseField = field("Realtime Database URL (https://…)"); root.addView(databaseField);
        appIdField = field("Firebase Android app ID (1:…:android:…)"); root.addView(appIdField);
        Button save = button("Save Firebase settings");
        save.setOnClickListener(v -> saveConfig());
        root.addView(save, margins(0, 4, 0, 10));

        section("2 · Account");
        emailField = field("Email address");
        emailField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        root.addView(emailField);
        passwordField = field("Password");
        passwordField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(passwordField);
        Button signIn = button("Sign in");
        signIn.setOnClickListener(v -> signIn());
        root.addView(signIn);
        Button create = button("Create account");
        create.setOnClickListener(v -> createAccount());
        root.addView(create);
        accountStatus = label("Not signed in.", 13, 0xffffc66d, false);
        root.addView(accountStatus, margins(0, 6, 0, 8));

        section("3 · Device permissions");
        root.addView(label("Screen sharing uses Android's system screen-capture approval; choose the entire-screen option when Android asks. Remote touch requires you to enable the gesture-only Accessibility service below. No camera, microphone, file, overlay or notification-reading access is requested.", 13, 0xffb4c4d7, false));
        Button accessibility = button("Enable remote touch permission");
        accessibility.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accessibility, margins(0, 7, 0, 5));
        inputStatus = label("Remote touch: checking…", 13, 0xffffc66d, false);
        root.addView(inputStatus);
        root.addView(label("On Android 13+, allow notifications so the active screen-sharing service has its persistent notification visible.", 12, 0xff8fa7c0, false), margins(0, 5, 0, 5));

        section("4 · Share this phone");
        shareButton = button("Start screen sharing");
        shareButton.setOnClickListener(v -> beginScreenShare());
        root.addView(shareButton);
        stopButton = button("Stop screen sharing");
        stopButton.setOnClickListener(v -> stopScreenShare());
        root.addView(stopButton);
        shareStatus = label("Not sharing.", 13, 0xffaebed1, false);
        root.addView(shareStatus, margins(0, 6, 0, 3));
        shareCodeView = label("Session code (valid while sharing): —", 22, 0xffffc66d, true);
        root.addView(shareCodeView, margins(0, 4, 0, 8));

        section("5 · Control another phone");
        root.addView(label("Other devices signed into the same Firebase account appear here when they are online and sharing their screen. Choose one and enter the code shown on that phone.", 13, 0xffb4c4d7, false), margins(0, 0, 0, 8));
        deviceList = new LinearLayout(this);
        deviceList.setOrientation(LinearLayout.VERTICAL);
        root.addView(deviceList);

        Button signOut = button("Sign out");
        signOut.setOnClickListener(v -> signOut());
        root.addView(signOut, margins(0, 16, 0, 0));
        root.addView(label("Test build: direct WebRTC + Firebase signalling. TURN relay is not wired in this first test slice; restrictive NATs may prevent connections until relay support is added.", 12, 0xffffc66d, false), margins(0, 16, 0, 0));
        setLoggedOutState();
    }

    private void loadSavedConfig() {
        RemoteLabFirebase.Config c = RemoteLabFirebase.loadConfig(this);
        apiKeyField.setText(c.apiKey);
        projectField.setText(c.projectId);
        databaseField.setText(c.databaseUrl);
        appIdField.setText(c.appId);
    }

    private void saveConfig() {
        try {
            RemoteLabFirebase.Config c = new RemoteLabFirebase.Config(
                    apiKeyField.getText().toString(), projectField.getText().toString(),
                    databaseField.getText().toString(), appIdField.getText().toString());
            RemoteLabFirebase.saveConfig(this, c);
            RemoteLabFirebase.app(this);
            toast("Firebase settings saved.");
        } catch (Exception error) { toast(error.getMessage()); }
    }

    private void signIn() {
        try {
            RemoteLabFirebase.Config c = new RemoteLabFirebase.Config(
                    apiKeyField.getText().toString(), projectField.getText().toString(),
                    databaseField.getText().toString(), appIdField.getText().toString());
            if (c.valid()) RemoteLabFirebase.saveConfig(this, c);
            auth = RemoteLabFirebase.auth(this);
            String email = emailField.getText().toString().trim();
            String password = passwordField.getText().toString();
            if (email.isEmpty() || password.isEmpty()) { toast("Enter your email and password."); return; }
            auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    toast(task.getException() == null ? "Sign-in failed." : task.getException().getMessage());
                    return;
                }
                onAuthenticated(task.getResult().getUser());
            });
        } catch (Exception error) { toast(error.getMessage()); }
    }

    private void createAccount() {
        try {
            RemoteLabFirebase.Config c = new RemoteLabFirebase.Config(
                    apiKeyField.getText().toString(), projectField.getText().toString(),
                    databaseField.getText().toString(), appIdField.getText().toString());
            if (c.valid()) RemoteLabFirebase.saveConfig(this, c);
            auth = RemoteLabFirebase.auth(this);
            String email = emailField.getText().toString().trim();
            String password = passwordField.getText().toString();
            if (email.isEmpty() || password.length() < 6) { toast("Enter an email and a password of at least six characters."); return; }
            auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    toast(task.getException() == null ? "Account creation failed." : task.getException().getMessage());
                    return;
                }
                onAuthenticated(task.getResult().getUser());
            });
        } catch (Exception error) { toast(error.getMessage()); }
    }

    private void onAuthenticated(FirebaseUser user) {
        uid = user.getUid();
        devicesRef = RemoteLabFirebase.database(this).getReference()
                .child("users").child(uid).child("remoteControlLab").child("devices");
        ownDeviceRef = devicesRef.child(deviceId);
        ownDeviceRef.onDisconnect().updateChildren(disconnectedPresence());
        ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));
        accountStatus.setText("Signed in: " + user.getEmail());
        accountStatus.setTextColor(0xff80e0bd);
        passwordField.setText("");
        attachDeviceListener();
        refreshInputStatus();
    }

    private Map<String, Object> disconnectedPresence() {
        Map<String, Object> data = new HashMap<>();
        data.put("online", false);
        data.put("sharing", false);
        data.put("shareCode", null);
        data.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        return data;
    }

    private void attachDeviceListener() {
        if (devicesRef == null || devicesListener != null) return;
        devicesListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                renderDevices(snapshot);
            }
            @Override public void onCancelled(DatabaseError error) {
                toast("Device list unavailable: " + error.getMessage());
            }
        };
        devicesRef.addValueEventListener(devicesListener);
    }

    private void renderDevices(DataSnapshot snapshot) {
        if (deviceList == null) return;
        deviceList.removeAllViews();
        boolean found = false;
        for (DataSnapshot device : snapshot.getChildren()) {
            if (deviceId.equals(device.getKey())) continue;
            Boolean online = device.child("online").getValue(Boolean.class);
            Boolean sharing = device.child("sharing").getValue(Boolean.class);
            if (!Boolean.TRUE.equals(online) || !Boolean.TRUE.equals(sharing)) continue;
            found = true;
            String name = device.child("name").getValue(String.class);
            String targetId = device.getKey();
            int targetWidth = valueOrDefault(device.child("screenWidth").getValue(Long.class), 720);
            int targetHeight = valueOrDefault(device.child("screenHeight").getValue(Long.class), 1280);
            Button connect = button("CONTROL  ·  " + (name == null ? "Android device" : name));
            connect.setOnClickListener(v -> askForCode(targetId, name, targetWidth, targetHeight));
            deviceList.addView(connect, margins(0, 3, 0, 3));
        }
        if (!found) {
            deviceList.addView(label("No other device is currently sharing.", 13, 0xff8fa7c0, false));
        }
    }

    private void askForCode(String targetId, String name, int targetWidth, int targetHeight) {
        EditText code = field("Six-digit code shown on the other phone");
        code.setInputType(InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this)
                .setTitle("Connect to " + (name == null ? "device" : name))
                .setMessage("Enter the code displayed on the device that is sharing its screen.")
                .setView(code)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Connect", (dialog, which) -> {
                    String value = code.getText().toString().trim();
                    if (value.length() != 6) { toast("The code must contain six digits."); return; }
                    Intent intent = new Intent(this, RemoteControlActivity.class);
                    intent.putExtra("uid", uid);
                    intent.putExtra("target_device_id", targetId);
                    intent.putExtra("target_name", name);
                    intent.putExtra("access_code", value);
                    intent.putExtra("screen_width", targetWidth);
                    intent.putExtra("screen_height", targetHeight);
                    startActivity(intent);
                }).show();
    }

    private void beginScreenShare() {
        if (uid == null) { toast("Sign in first on both phones."); return; }
        if (!isAccessibilityServiceEnabled()) {
            new AlertDialog.Builder(this)
                    .setTitle("Remote touch permission required")
                    .setMessage("Enable Remote Control Lab input access in Android Accessibility settings. It can dispatch gestures but does not read screen contents.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            toast("Notifications are disabled. Android will still show the active projection in system task controls.");
        }
        MediaProjectionManager manager = (MediaProjectionManager)
                getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_MEDIA_PROJECTION);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_MEDIA_PROJECTION) {
            if (resultCode != RESULT_OK || data == null) {
                toast("Screen capture was not approved. Nothing is being shared.");
                return;
            }
            String code = String.format(java.util.Locale.US, "%06d",
                    new SecureRandom().nextInt(1_000_000));
            Intent service = new Intent(this, ScreenShareService.class);
            service.putExtra(ScreenShareService.EXTRA_RESULT_CODE, resultCode);
            service.putExtra(ScreenShareService.EXTRA_RESULT_DATA, data);
            service.putExtra(ScreenShareService.EXTRA_UID, uid);
            service.putExtra(ScreenShareService.EXTRA_DEVICE_ID, deviceId);
            service.putExtra(ScreenShareService.EXTRA_ACCESS_CODE, code);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
            shareStatus.setText("Starting screen capture and waiting for a controller…");
            shareCodeView.setText("Session code (valid while sharing): " + code);
        }
    }

    private void stopScreenShare() {
        stopService(new Intent(this, ScreenShareService.class));
        if (ownDeviceRef != null) {
            ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));
        }
        shareStatus.setText("Screen sharing stopped.");
        shareCodeView.setText("Session code (valid while sharing): —");
    }

    private void signOut() {
        stopScreenShare();
        if (devicesRef != null && devicesListener != null) {
            devicesRef.removeEventListener(devicesListener);
            devicesListener = null;
        }
        if (ownDeviceRef != null) ownDeviceRef.updateChildren(disconnectedPresence());
        if (auth != null) auth.signOut();
        uid = null;
        setLoggedOutState();
    }

    private void setLoggedOutState() {
        if (accountStatus != null) {
            accountStatus.setText("Not signed in. Sign in with the same account on both devices.");
            accountStatus.setTextColor(0xffffc66d);
        }
        if (deviceList != null) {
            deviceList.removeAllViews();
            deviceList.addView(label("Sign in to see other devices.", 13, 0xff8fa7c0, false));
        }
    }

    private void refreshInputStatus() {
        if (inputStatus != null) {
            boolean enabled = isAccessibilityServiceEnabled();
            inputStatus.setText("Remote touch: " + (enabled ? "ENABLED" : "NOT ENABLED"));
            inputStatus.setTextColor(enabled ? 0xff80e0bd : 0xffffc66d);
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        String services = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(services)) return false;
        ComponentName expected = new ComponentName(this, RemoteInputAccessibilityService.class);
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(services);
        while (splitter.hasNext()) {
            ComponentName current = ComponentName.unflattenFromString(splitter.next());
            if (expected.equals(current)) return true;
        }
        return false;
    }

    private int valueOrDefault(Long value, int fallback) { return value == null || value <= 0 ? fallback : value.intValue(); }

    private void section(String value) {
        root.addView(label(value, 18, 0xff9ccaff, true), margins(0, 16, 0, 7));
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        return text;
    }

    private EditText field(String hint) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setHint(hint);
        edit.setHintTextColor(0xff8197b0);
        edit.setTextColor(0xfff0f5fb);
        edit.setPadding(dp(12), dp(5), dp(12), dp(5));
        edit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff58718d));
        return edit;
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTextColor(0xff07131d);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff9ccaff));
        return button;
    }

    private LinearLayout.LayoutParams margins(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private void toast(String value) { android.widget.Toast.makeText(this, value, android.widget.Toast.LENGTH_LONG).show(); }
}
