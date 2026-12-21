package com.homehost.remotelab;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/**
 * One-installation home screen for both roles:
 * - Start screen sharing to make this phone controllable.
 * - Select a sharing device to control it.
 */
public final class MainActivity extends Activity {
    private static final int REQUEST_MEDIA_PROJECTION = 7101;
    private static final int REQUEST_NOTIFICATIONS = 7102;

    private EditText emailField;
    private EditText passwordField;
    private LinearLayout root;
    private LinearLayout authPanel;
    private LinearLayout remotePanel;
    private LinearLayout deviceList;
    private TextView accountStatus;
    private TextView inputStatus;
    private TextView shareStatus;
    private TextView shareCodeView;
    private TextView generalStatus;
    private TextView turnStatus;

    private FirebaseAuth auth;
    private DatabaseReference devicesRef;
    private DatabaseReference ownDeviceRef;
    private ValueEventListener devicesListener;
    private FirebaseAuth.AuthStateListener authStateListener;

    private String uid;
    private final String deviceIdHolder = null;
    private String deviceId;
    private boolean projectionConsentPending;
    private boolean notificationRequestPending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        deviceId = RemoteLabFirebase.deviceId(this);
        getWindow().setStatusBarColor(0xff101820);
        getWindow().setNavigationBarColor(0xff101820);
        buildUi();

        try {
            auth = RemoteLabFirebase.auth(this);
            authStateListener = firebaseAuth -> {
                FirebaseUser user = firebaseAuth.getCurrentUser();
                if (user != null) onAuthenticated(user);
                else onLoggedOut();
            };
            auth.addAuthStateListener(authStateListener);
        } catch (Exception error) {
            setGeneralStatus("Firebase setup failed: " + error.getMessage(), false);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshInputStatus();
        refreshTurnStatus();
        if (auth != null && auth.getCurrentUser() != null && uid == null) {
            onAuthenticated(auth.getCurrentUser());
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(24));
        root.setBackgroundColor(0xff0b1119);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("REMOTE CONTROL LAB", 23, 0xfff2f6fb, true));
        root.addView(label("One APK on both phones. Share a screen or control the other phone.",
                13, 0xffb2bdc9, false), margins(0, 4, 0, 14));

        generalStatus = label("Connecting to HomeHost test service…", 13, 0xffffcb74, false);
        root.addView(generalStatus, margins(0, 0, 0, 8));

        authPanel = new LinearLayout(this);
        authPanel.setOrientation(LinearLayout.VERTICAL);
        root.addView(authPanel);

        authPanel.addView(label("Create a temporary test login on Vipanchi's phone first. Then sign into that same test login on your phone. Do not reuse your personal HomeHost password.",
                13, 0xffd0d9e3, false), margins(0, 2, 0, 8));
        emailField = field("Test account email");
        emailField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        authPanel.addView(emailField);
        passwordField = field("Temporary test password (8+ characters)");
        passwordField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        authPanel.addView(passwordField);

        Button create = button("Create temporary test account");
        create.setOnClickListener(v -> createTestAccount());
        authPanel.addView(create, margins(0, 4, 0, 4));
        Button signIn = button("Sign in");
        signIn.setOnClickListener(v -> signIn());
        authPanel.addView(signIn);

        accountStatus = label("Not signed in.", 13, 0xffffcb74, false);
        authPanel.addView(accountStatus, margins(0, 8, 0, 0));

        remotePanel = new LinearLayout(this);
        remotePanel.setOrientation(LinearLayout.VERTICAL);
        root.addView(remotePanel);
        remotePanel.setVisibility(View.GONE);

        remotePanel.addView(label("THIS PHONE'S PERMISSIONS", 15, 0xfff2f6fb, true),
                margins(0, 10, 0, 4));
        remotePanel.addView(label("To control this phone remotely, enable the gesture-only Accessibility service. To share its screen, approve Android's full-screen capture prompt. No camera, microphone, files, overlay or notification-reading access is used.",
                13, 0xffb2bdc9, false), margins(0, 0, 0, 7));

        Button accessibility = button("Enable / check remote touch access");
        accessibility.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        remotePanel.addView(accessibility);
        inputStatus = label("Remote touch: checking…", 13, 0xffffcb74, false);
        remotePanel.addView(inputStatus, margins(0, 4, 0, 10));

        remotePanel.addView(label("SHARE THIS PHONE", 15, 0xfff2f6fb, true),
                margins(0, 2, 0, 4));
        shareStatus = label("Not sharing.", 13, 0xffb2bdc9, false);
        remotePanel.addView(shareStatus);
        shareCodeView = label("Share code: —", 22, 0xffffcb74, true);
        remotePanel.addView(shareCodeView, margins(0, 5, 0, 5));

        Button startShare = button("Start full-screen sharing");
        startShare.setOnClickListener(v -> beginScreenShare());
        remotePanel.addView(startShare);
        Button stopShare = button("Stop sharing");
        stopShare.setOnClickListener(v -> stopScreenShare());
        remotePanel.addView(stopShare, margins(0, 4, 0, 8));

        remotePanel.addView(label("CONTROL THE OTHER PHONE", 15, 0xfff2f6fb, true),
                margins(0, 10, 0, 4));
        remotePanel.addView(label("The other phone appears here when its owner has started sharing. Select it and enter the code shown on that phone.",
                13, 0xffb2bdc9, false), margins(0, 0, 0, 6));
        deviceList = new LinearLayout(this);
        deviceList.setOrientation(LinearLayout.VERTICAL);
        remotePanel.addView(deviceList);

        remotePanel.addView(label("CROSS-CITY NETWORK RELAY", 15, 0xfff2f6fb, true),
                margins(0, 14, 0, 4));
        remotePanel.addView(label("For different cities or mobile networks, configure a Metered TURN credentials URL on BOTH phones. The app fetches short-lived relay credentials over HTTPS; the key is stored only on this phone.", 13, 0xffb2bdc9, false),
                margins(0, 0, 0, 6));
        turnStatus = label("TURN relay: not configured", 12, 0xffffcb74, false);
        remotePanel.addView(turnStatus, margins(0, 0, 0, 4));
        Button configureTurn = button("Configure TURN relay");
        configureTurn.setOnClickListener(v -> configureTurnRelay());
        remotePanel.addView(configureTurn, margins(0, 0, 0, 8));

        Button signOut = button("Sign out of test account");
        signOut.setOnClickListener(v -> signOut());
        remotePanel.addView(signOut, margins(0, 14, 0, 0));

        root.addView(label("Network note: direct WebRTC is attempted first; the configured TURN relay is available as a fallback when carrier NAT or firewall rules block a direct path.", 
                11, 0xff95a4b5, false), margins(0, 18, 0, 0));

        onLoggedOut();
    }

    private void configureTurnRelay() {
        EditText endpoint = field("https://yourappname.metered.live/api/v1/turn/credentials?apiKey=...");
        endpoint.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setText(TurnConfig.getCredentialsUrl(this));
        new AlertDialog.Builder(this)
                .setTitle("Configure cross-city TURN")
                .setMessage("In Metered Dashboard, create or open a TURN credential and copy its credential API endpoint. Use the TURN Credential API Key only — never paste your account Secret Key. Enter the same URL on both phones.")
                .setView(endpoint)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Clear", (dialog, which) -> {
                    TurnConfig.saveCredentialsUrl(this, "");
                    refreshTurnStatus();
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    String value = endpoint.getText().toString().trim();
                    if (!value.isEmpty() && (!value.startsWith("https://")
                            || !value.contains("/api/v1/turn/credentials")
                            || !value.contains("apiKey="))) {
                        toast("Paste the full HTTPS Metered TURN credentials URL.");
                        return;
                    }
                    TurnConfig.saveCredentialsUrl(this, value);
                    refreshTurnStatus();
                    toast(value.isEmpty() ? "TURN relay cleared." : "TURN relay URL saved on this phone.");
                }).show();
    }

    private void refreshTurnStatus() {
        if (turnStatus == null) return;
        boolean configured = TurnConfig.isConfigured(this);
        turnStatus.setText(configured
                ? "TURN relay: configured · credentials fetched when connecting"
                : "TURN relay: not configured · direct P2P only");
        turnStatus.setTextColor(configured ? 0xff82dfb2 : 0xffffcb74);
    }

    private void createTestAccount() {
        if (auth == null) return;
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        if (email.isEmpty() || !email.contains("@")) {
            toast("Enter a valid email address.");
            return;
        }
        if (password.length() < 8) {
            toast("Use a temporary password of at least eight characters.");
            return;
        }
        setGeneralStatus("Creating the temporary test account…", false);
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                setGeneralStatus(errorMessage(task.getException(), "Account creation failed."), false);
                return;
            }
            passwordField.setText("");
            onAuthenticated(task.getResult().getUser());
            toast("Test account created. Sign into this same account on the other phone.");
        });
    }

    private void signIn() {
        if (auth == null) return;
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        if (email.isEmpty() || password.isEmpty()) {
            toast("Enter the test account email and password.");
            return;
        }
        setGeneralStatus("Signing in…", false);
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                setGeneralStatus(errorMessage(task.getException(), "Sign-in failed."), false);
                return;
            }
            passwordField.setText("");
            onAuthenticated(task.getResult().getUser());
        });
    }

    private String errorMessage(Exception error, String fallback) {
        return error == null || error.getMessage() == null ? fallback : error.getMessage();
    }

    private void onAuthenticated(FirebaseUser user) {
        if (user == null) return;
        String newUid = user.getUid();
        if (newUid.equals(uid) && ownDeviceRef != null) return;

        detachDeviceListener();
        uid = newUid;
        devicesRef = RemoteLabFirebase.database(this).getReference()
                .child("users").child(uid).child("remoteControlLab").child("devices");
        ownDeviceRef = devicesRef.child(deviceId);
        ownDeviceRef.onDisconnect().updateChildren(disconnectedPresence());
        ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));

        accountStatus.setText("Signed in: " + safe(user.getEmail()));
        accountStatus.setTextColor(0xff82dfb2);
        authPanel.setVisibility(View.GONE);
        remotePanel.setVisibility(View.VISIBLE);
        attachDeviceListener();
        refreshInputStatus();
        setGeneralStatus("Ready. Choose Share This Phone or Control The Other Phone.", true);
    }

    private void onLoggedOut() {
        uid = null;
        ownDeviceRef = null;
        devicesRef = null;
        detachDeviceListener();
        if (authPanel != null) authPanel.setVisibility(View.VISIBLE);
        if (remotePanel != null) remotePanel.setVisibility(View.GONE);
        if (accountStatus != null) {
            accountStatus.setText("Signed out.");
            accountStatus.setTextColor(0xffffcb74);
        }
        if (deviceList != null) deviceList.removeAllViews();
    }

    private void attachDeviceListener() {
        if (devicesRef == null || devicesListener != null) return;
        devicesListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                renderDevices(snapshot);
            }
            @Override public void onCancelled(DatabaseError error) {
                setGeneralStatus("Device list error: " + error.getMessage(), false);
            }
        };
        devicesRef.addValueEventListener(devicesListener);
    }

    private void detachDeviceListener() {
        if (devicesRef != null && devicesListener != null) {
            devicesRef.removeEventListener(devicesListener);
        }
        devicesListener = null;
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
            int width = valueOrDefault(device.child("screenWidth").getValue(Long.class), 720);
            int height = valueOrDefault(device.child("screenHeight").getValue(Long.class), 1600);
            Button connect = button("CONTROL  ·  " + (name == null ? "Android device" : name));
            connect.setOnClickListener(v -> askForCode(targetId, name, width, height));
            deviceList.addView(connect, margins(0, 3, 0, 3));
        }
        if (!found) {
            deviceList.addView(label("No other phone is sharing right now.", 13, 0xff95a4b5, false));
        }
    }

    private void askForCode(String targetId, String name, int width, int height) {
        EditText code = field("Six-digit share code");
        code.setInputType(InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this)
                .setTitle("Connect to " + (name == null ? "phone" : name))
                .setMessage("Ask the owner to read the share code shown in their Remote Control Lab app.")
                .setView(code)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Connect", (dialog, which) -> {
                    String value = code.getText().toString().trim();
                    if (value.length() != 6) {
                        toast("The code must contain six digits.");
                        return;
                    }
                    Intent intent = new Intent(this, RemoteControlActivity.class);
                    intent.putExtra("uid", uid);
                    intent.putExtra("target_device_id", targetId);
                    intent.putExtra("target_name", name);
                    intent.putExtra("access_code", value);
                    intent.putExtra("screen_width", width);
                    intent.putExtra("screen_height", height);
                    startActivity(intent);
                }).show();
    }

    private void beginScreenShare() {
        if (uid == null) {
            toast("Sign in to the shared test account first.");
            return;
        }
        if (!isAccessibilityServiceEnabled()) {
            new AlertDialog.Builder(this)
                    .setTitle("Enable remote touch")
                    .setMessage("Android Accessibility is needed so the other phone can send taps, swipes and Back. The service does not read screen content or keystrokes.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open Settings", (d, w) ->
                            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationRequestPending = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        launchFullDisplayConsent();
    }

    private void launchFullDisplayConsent() {
        try {
            MediaProjectionManager manager = (MediaProjectionManager)
                    getSystemService(MEDIA_PROJECTION_SERVICE);
            Intent consent;
            if (Build.VERSION.SDK_INT >= 34) {
                consent = manager.createScreenCaptureIntent(
                        MediaProjectionConfig.createConfigForDefaultDisplay());
            } else {
                consent = manager.createScreenCaptureIntent();
            }
            startActivityForResult(consent, REQUEST_MEDIA_PROJECTION);
        } catch (Exception error) {
            setGeneralStatus("Could not request screen capture: " + error.getMessage(), false);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                      int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS && notificationRequestPending) {
            notificationRequestPending = false;
            if (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                toast("Notifications are disabled. Android still shows active screen sharing in its system controls.");
            }
            launchFullDisplayConsent();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_MEDIA_PROJECTION) return;
        if (resultCode != RESULT_OK || data == null) {
            setGeneralStatus("Screen sharing was not approved. Nothing is being shared.", false);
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

        shareStatus.setText("Sharing starting. Keep the notification visible.");
        shareCodeView.setText("Share code: " + code);
        setGeneralStatus("Screen sharing has been approved. The other phone can now connect.", true);
    }

    private void stopScreenShare() {
        stopService(new Intent(this, ScreenShareService.class));
        if (ownDeviceRef != null) {
            ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));
        }
        if (shareStatus != null) shareStatus.setText("Not sharing.");
        if (shareCodeView != null) shareCodeView.setText("Share code: —");
    }

    private void signOut() {
        stopScreenShare();
        if (ownDeviceRef != null) ownDeviceRef.updateChildren(disconnectedPresence());
        if (auth != null) auth.signOut();
        onLoggedOut();
    }

    private Map<String, Object> disconnectedPresence() {
        Map<String, Object> data = new HashMap<>();
        data.put("online", false);
        data.put("sharing", false);
        data.put("shareCode", null);
        data.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        return data;
    }

    private void refreshInputStatus() {
        if (inputStatus == null) return;
        boolean enabled = isAccessibilityServiceEnabled();
        inputStatus.setText("Remote touch: " + (enabled ? "ENABLED" : "NOT ENABLED"));
        inputStatus.setTextColor(enabled ? 0xff82dfb2 : 0xffffcb74);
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

    private int valueOrDefault(Long value, int fallback) {
        return value == null || value <= 0 ? fallback : value.intValue();
    }

    private String safe(String value) { return value == null ? "" : value; }

    private void setGeneralStatus(String value, boolean good) {
        if (generalStatus == null) return;
        generalStatus.setText(value);
        generalStatus.setTextColor(good ? 0xff82dfb2 : 0xffffcb74);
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

    private void toast(String value) {
        android.widget.Toast.makeText(this, value, android.widget.Toast.LENGTH_LONG).show();
    }

    @Override protected void onDestroy() {
        detachDeviceListener();
        if (auth != null && authStateListener != null) auth.removeAuthStateListener(authStateListener);
        super.onDestroy();
    }
}
