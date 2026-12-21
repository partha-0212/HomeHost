package com.homehost.remotelab;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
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
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Persistent device hub. Each device signs in once; controllers send access
 * requests and the target owner explicitly approves every remote session.
 */
public final class MainActivity extends Activity {
    private static final int REQUEST_MEDIA_PROJECTION = 7101;
    private static final int REQUEST_NOTIFICATIONS = 7102;

    private EditText emailField;
    private EditText passwordField;
    private LinearLayout root;
    private LinearLayout authPanel;
    private LinearLayout remotePanel;
    private LinearLayout connectionPanel;
    private LinearLayout deviceList;
    private TextView accountStatus;
    private TextView inputStatus;
    private TextView connectionStatus;
    private TextView generalStatus;
    private TextView turnStatus;
    private TextView hostModeStatus;
    private Button hostModeButton;

    private FirebaseAuth auth;
    private DatabaseReference devicesRef;
    private DatabaseReference ownDeviceRef;
    private DatabaseReference connectedRef;
    private ValueEventListener connectedListener;
    private ValueEventListener devicesListener;
    private ChildEventListener incomingRequestsListener;
    private final Set<String> promptedRequestIds = new HashSet<>();
    private final Set<String> removedRequestIds = new HashSet<>();
    private final Map<String, DataSnapshot> pendingRequests = new LinkedHashMap<>();
    private FirebaseAuth.AuthStateListener authStateListener;

    private String uid;
    private String deviceId;
    private boolean projectionConsentPending;
    private boolean activityVisible;
    private boolean waitingForAccessibilitySetup;
    private boolean hostModeEnabled;
    private boolean hostModeTransition;
    private long hostModeChangeGeneration;
    private DatabaseReference approvalRequestRef;
    private String approvalRequestId;
    private String approvalRequestMode;
    private String approvalRequesterDeviceId;
    private String approvalRequesterName;
    private boolean approvalForceRelay;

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
        activityVisible = true;
        refreshInputStatus();
        refreshTurnStatus();
        refreshHostModeUi();
        if (auth != null && auth.getCurrentUser() != null && uid == null) {
            onAuthenticated(auth.getCurrentUser());
        }
        if (waitingForAccessibilitySetup) {
            if (isAccessibilityServiceEnabled()) {
                waitingForAccessibilitySetup = false;
                requestNotificationThenContinueApproval();
            } else {
                setGeneralStatus("Enable Remote Control Lab in Accessibility settings to approve the pending request.", false);
            }
        } else {
            showNextPendingRequest();
        }
    }

    @Override protected void onPause() {
        activityVisible = false;
        super.onPause();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        root.setBackgroundColor(0xff0b1119);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("REMOTE CONTROL", 25, 0xfff2f6fb, true));
        root.addView(label("Your devices stay linked. Request access when you need it; the other person approves each session.",
                13, 0xffb2bdc9, false), margins(0, 4, 0, 14));

        generalStatus = label("Connecting to HomeHost…", 13, 0xffffcb74, false);
        root.addView(generalStatus, margins(0, 0, 0, 8));

        Button encoderReport = button("Export encoder capability report");
        encoderReport.setOnClickListener(v -> {
            encoderReport.setEnabled(false);
            setGeneralStatus("Reading this device's local media codec capabilities…", false);
            Thread worker = new Thread(() -> {
                try {
                    String report = EncoderDiagnostics.collect(getApplicationContext());
                    runOnUiThread(() -> {
                        encoderReport.setEnabled(true);
                        setGeneralStatus("Encoder report ready. Share it so both device reports can be compared.", true);
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("text/plain");
                        share.putExtra(Intent.EXTRA_SUBJECT,
                                "Remote Control Lab encoder report — " + Build.MODEL);
                        share.putExtra(Intent.EXTRA_TEXT, report);
                        try {
                            startActivity(Intent.createChooser(share, "Share encoder report"));
                        } catch (Exception error) {
                            setGeneralStatus("Could not open the share sheet: " + error.getMessage(), false);
                        }
                    });
                } catch (Throwable error) {
                    runOnUiThread(() -> {
                        encoderReport.setEnabled(true);
                        setGeneralStatus("Encoder inventory failed: " + error.getClass().getSimpleName()
                                + " — " + (error.getMessage() == null ? "no detail" : error.getMessage()), false);
                    });
                }
            }, "RemoteLab-Encoder-Diagnostics");
            worker.start();
        });
        root.addView(encoderReport, margins(0, 0, 0, 3));
        root.addView(label("Local hardware/codec inventory only. No screen capture, network access or account sign-in is needed.",
                11, 0xff8193a5, false), margins(0, 0, 0, 12));

        authPanel = new LinearLayout(this);
        authPanel.setOrientation(LinearLayout.VERTICAL);
        root.addView(authPanel);
        authPanel.addView(label("Sign in once on both phones using the same test account. HomeHost remembers the sign-in, so you do not need to pair or enter a code again.",
                14, 0xffd0d9e3, false), margins(0, 2, 0, 12));
        emailField = field("Account email");
        emailField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        authPanel.addView(emailField);
        passwordField = field("Password");
        passwordField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        authPanel.addView(passwordField, margins(0, 0, 0, 8));
        Button create = button("Create test account");
        create.setOnClickListener(v -> createTestAccount());
        authPanel.addView(create);
        Button signIn = button("Sign in");
        signIn.setOnClickListener(v -> signIn());
        authPanel.addView(signIn, margins(0, 6, 0, 4));
        accountStatus = label("Not signed in.", 13, 0xffffcb74, false);
        authPanel.addView(accountStatus, margins(0, 8, 0, 0));

        connectionPanel = new LinearLayout(this);
        connectionPanel.setOrientation(LinearLayout.VERTICAL);
        root.addView(connectionPanel);
        connectionPanel.setVisibility(View.GONE);
        connectionPanel.addView(label("HOST MODE", 18, 0xfff2f6fb, true),
                margins(0, 8, 0, 4));
        hostModeStatus = label("Host Mode is off. This phone is not available for remote access.",
                13, 0xffffcb74, false);
        connectionPanel.addView(hostModeStatus, margins(0, 0, 0, 8));
        hostModeButton = button("Enable Host Mode");
        hostModeButton.setOnClickListener(v -> setHostModeEnabled(!hostModeEnabled));
        connectionPanel.addView(hostModeButton, margins(0, 0, 0, 4));
        connectionPanel.addView(label("Host Mode only makes this phone available for an access request. It does not start screen capture. Each session still requires your in-app approval and Android's screen-capture consent.",
                11, 0xff8193a5, false), margins(0, 0, 0, 14));

        connectionPanel.addView(label("CONTROLLER MODE · YOUR DEVICES", 18, 0xfff2f6fb, true),
                margins(0, 4, 0, 4));
        connectionPanel.addView(label("Only devices with Host Mode enabled can be controlled. Offline and online-but-unavailable devices remain visible with their real status.",
                13, 0xffb2bdc9, false), margins(0, 0, 0, 10));

        inputStatus = label("Remote touch permission: checking…", 13, 0xffffcb74, false);
        connectionPanel.addView(inputStatus, margins(0, 2, 0, 4));
        Button enableTouch = button("Enable remote touch on this phone");
        enableTouch.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        connectionPanel.addView(enableTouch, margins(0, 0, 0, 10));

        deviceList = new LinearLayout(this);
        deviceList.setOrientation(LinearLayout.VERTICAL);
        connectionPanel.addView(deviceList);

        Button refresh = button("Refresh devices");
        refresh.setOnClickListener(v -> {
            if (devicesRef != null) devicesRef.get()
                    .addOnSuccessListener(this::renderDevices)
                    .addOnFailureListener(error -> setGeneralStatus("Could not refresh: " + error.getMessage(), false));
        });
        connectionPanel.addView(refresh, margins(0, 10, 0, 10));

        connectionStatus = label("No active remote session.", 12, 0xff95a4b5, false);
        connectionPanel.addView(connectionStatus, margins(0, 0, 0, 8));

        connectionPanel.addView(label("Automatic connection is attempted first. Leave network settings alone unless a connection fails.",
                11, 0xff8193a5, false), margins(0, 8, 0, 4));
        Button advanced = button("Advanced network settings");
        advanced.setTextSize(12);
        advanced.setOnClickListener(v -> configureTurnRelay());
        connectionPanel.addView(advanced, margins(0, 2, 0, 8));

        Button signOut = button("Sign out");
        signOut.setOnClickListener(v -> signOut());
        connectionPanel.addView(signOut, margins(0, 12, 0, 0));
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

    private void ensureRequestNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Request once during initial setup so a backgrounded, still-running app can
            // notify the device owner when another linked device asks for access.
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void refreshTurnStatus() {
        if (turnStatus == null) return;
        boolean configured = TurnConfig.isConfigured(this);
        turnStatus.setText(configured
                ? "TURN relay: configured · credentials fetched when connecting"
                : "TURN relay: not configured · direct P2P only");
        turnStatus.setTextColor(configured ? 0xff82dfb2 : 0xffffcb74);
    }

    private void refreshHostModeUi() {
        if (hostModeStatus == null || hostModeButton == null) return;
        if (hostModeTransition) {
            hostModeStatus.setText(hostModeEnabled
                    ? "Turning Host Mode off…"
                    : "Turning Host Mode on…");
            hostModeStatus.setTextColor(0xffffcb74);
            hostModeButton.setText("Please wait…");
            hostModeButton.setEnabled(false);
            return;
        }
        hostModeButton.setEnabled(ownDeviceRef != null);
        hostModeButton.setText(hostModeEnabled ? "Disable Host Mode" : "Enable Host Mode");
        hostModeStatus.setText(hostModeEnabled
                ? "HOST AVAILABLE · signed-in devices on this account can request access."
                : "HOST UNAVAILABLE · this phone will not receive access requests.");
        hostModeStatus.setTextColor(hostModeEnabled ? 0xff82dfb2 : 0xffffcb74);
    }

    private void setHostModeEnabled(boolean enabled) {
        if (ownDeviceRef == null || hostModeTransition || enabled == hostModeEnabled) return;
        hostModeTransition = true;
        final long generation = ++hostModeChangeGeneration;
        final DatabaseReference targetDeviceRef = ownDeviceRef;
        refreshHostModeUi();

        Map<String, Object> update = new HashMap<>();
        update.put("hostAvailable", enabled);
        update.put("hostAvailabilityChangedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        update.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        if (!enabled) update.put("sharing", false);

        targetDeviceRef.updateChildren(update)
                .addOnSuccessListener(unused -> {
                    if (generation != hostModeChangeGeneration ||
                            targetDeviceRef != ownDeviceRef || uid == null) return;
                    hostModeEnabled = enabled;
                    hostModeTransition = false;
                    RemoteLabFirebase.setHostModeEnabled(this, enabled);
                    if (enabled) {
                        attachIncomingRequestsListener();
                    } else {
                        detachIncomingRequestsListener();
                        cancelPendingHostRequests();
                        stopService(new Intent(this, ScreenShareService.class));
                        NotificationManager manager =
                                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                        if (manager != null) manager.cancel(7311);
                    }
                    refreshHostModeUi();
                    setGeneralStatus(enabled
                            ? "Host Mode enabled. This phone is available, but capture starts only after you approve a request."
                            : "Host Mode disabled. This phone is no longer available for remote access.", true);
                })
                .addOnFailureListener(error -> {
                    if (generation != hostModeChangeGeneration || targetDeviceRef != ownDeviceRef) return;
                    hostModeTransition = false;
                    if (hostModeEnabled) attachIncomingRequestsListener();
                    refreshHostModeUi();
                    setGeneralStatus("Could not change Host Mode: " + error.getMessage(), false);
                });
    }

    private void cancelPendingHostRequests() {
        for (DataSnapshot request : pendingRequests.values()) {
            String state = request.child("state").getValue(String.class);
            if ("requested".equalsIgnoreCase(state)) {
                request.getRef().child("state").setValue("host_unavailable");
            }
        }
        pendingRequests.clear();
        promptedRequestIds.clear();
        if (approvalRequestRef != null) {
            approvalRequestRef.child("state").setValue("host_unavailable");
        }
        approvalRequestRef = null;
        approvalRequestId = null;
        approvalRequestMode = null;
        approvalRequesterDeviceId = null;
        approvalRequesterName = null;
        approvalForceRelay = false;
        waitingForAccessibilitySetup = false;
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

        ++hostModeChangeGeneration;
        detachDeviceListener();
        detachIncomingRequestsListener();
        uid = newUid;
        hostModeEnabled = RemoteLabFirebase.isHostModeEnabled(this);
        hostModeTransition = false;
        devicesRef = RemoteLabFirebase.database(this).getReference()
                .child("users").child(uid).child("remoteControlLab").child("devices");
        ownDeviceRef = devicesRef.child(deviceId);
        attachPresenceConnectionListener();

        accountStatus.setText("Signed in · this device is linked");
        accountStatus.setTextColor(0xff82dfb2);
        authPanel.setVisibility(View.GONE);
        connectionPanel.setVisibility(View.VISIBLE);
        attachDeviceListener();
        if (hostModeEnabled) attachIncomingRequestsListener();
        else detachIncomingRequestsListener();
        ensureRequestNotificationsPermission();
        refreshInputStatus();
        refreshTurnStatus();
        refreshHostModeUi();
        setGeneralStatus(hostModeEnabled
                ? "Linked as Host and Controller. Host capture still requires your approval."
                : "Linked as Controller. Enable Host Mode separately when this phone should receive access requests.", true);
    }

    private void onLoggedOut() {
        ++hostModeChangeGeneration;
        detachDeviceListener();
        detachIncomingRequestsListener();
        detachPresenceConnectionListener();
        if (ownDeviceRef != null) ownDeviceRef.updateChildren(disconnectedPresence());
        stopService(new Intent(this, ScreenShareService.class));
        RemoteLabFirebase.setHostModeEnabled(this, false);
        hostModeEnabled = false;
        hostModeTransition = false;
        cancelPendingHostRequests();
        uid = null;
        ownDeviceRef = null;
        devicesRef = null;
        if (authPanel != null) authPanel.setVisibility(View.VISIBLE);
        if (connectionPanel != null) connectionPanel.setVisibility(View.GONE);
        if (accountStatus != null) {
            accountStatus.setText("Signed out.");
            accountStatus.setTextColor(0xffffcb74);
        }
        if (deviceList != null) deviceList.removeAllViews();
        removedRequestIds.clear();
        refreshHostModeUi();
    }

    private void attachPresenceConnectionListener() {
        if (connectedListener != null) return;
        connectedRef = RemoteLabFirebase.database(this).getReference(".info/connected");
        connectedListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                Boolean connected = snapshot.getValue(Boolean.class);
                if (Boolean.TRUE.equals(connected)) publishDevicePresence();
            }

            @Override public void onCancelled(DatabaseError error) {
                setGeneralStatus("Firebase connection state unavailable: " + error.getMessage(), false);
            }
        };
        connectedRef.addValueEventListener(connectedListener);
    }

    private void publishDevicePresence() {
        DatabaseReference currentDevice = ownDeviceRef;
        if (currentDevice == null || uid == null) return;
        currentDevice.onDisconnect().updateChildren(disconnectedPresence());
        Map<String, Object> presence = RemoteLabFirebase.devicePresence(this, true);
        presence.put("hostAvailable", hostModeEnabled && !hostModeTransition);
        presence.put("hostAvailabilityChangedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        currentDevice.updateChildren(presence);
    }

    private void detachPresenceConnectionListener() {
        if (connectedRef != null && connectedListener != null) {
            connectedRef.removeEventListener(connectedListener);
        }
        connectedRef = null;
        connectedListener = null;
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
        boolean foundOtherDevice = false;
        for (DataSnapshot device : snapshot.getChildren()) {
            String targetId = device.getKey();
            if (targetId == null || deviceId.equals(targetId)) continue;

            foundOtherDevice = true;
            Boolean online = device.child("online").getValue(Boolean.class);
            Boolean hostAvailable = device.child("hostAvailable").getValue(Boolean.class);
            RemoteLabDeviceAvailability.State availability =
                    RemoteLabDeviceAvailability.from(online, hostAvailable);

            String name = device.child("name").getValue(String.class);
            if (name == null || name.trim().isEmpty()) {
                name = device.child("model").getValue(String.class);
            }
            if (name == null || name.trim().isEmpty()) name = "Android device";

            TextView deviceName = label(name, 16, 0xfff2f6fb, true);
            deviceList.addView(deviceName, margins(0, 8, 0, 1));

            String statusText;
            int statusColor;
            if (availability == RemoteLabDeviceAvailability.State.AVAILABLE) {
                statusText = "AVAILABLE · HOST MODE ON";
                statusColor = 0xff82dfb2;
            } else if (availability == RemoteLabDeviceAvailability.State.ONLINE_HOST_DISABLED) {
                statusText = "ONLINE · HOST MODE OFF";
                statusColor = 0xffffcb74;
            } else {
                statusText = "OFFLINE";
                statusColor = 0xff95a4b5;
            }
            deviceList.addView(label(statusText, 12, statusColor, false),
                    margins(0, 0, 0, 3));

            if (availability == RemoteLabDeviceAvailability.State.AVAILABLE) {
                final String targetName = name;
                Button control = button("CONTROL · FULL SCREEN");
                control.setTextSize(15);
                control.setOnClickListener(v -> requestAccess(targetId, targetName));
                deviceList.addView(control, margins(0, 2, 0, 3));

                Button directProbe = button("TEST DIRECT P2P · DATA ONLY");
                directProbe.setTextSize(12);
                directProbe.setOnClickListener(v -> requestDataProbe(targetId, targetName, false));
                deviceList.addView(directProbe, margins(0, 0, 0, 3));

                Button relayProbe = button("TEST TURN RELAY · DATA ONLY");
                relayProbe.setTextSize(12);
                relayProbe.setEnabled(TurnConfig.isConfigured(this));
                relayProbe.setOnClickListener(v -> requestDataProbe(targetId, targetName, true));
                deviceList.addView(relayProbe, margins(0, 0, 0, 4));
                if (!TurnConfig.isConfigured(this)) {
                    deviceList.addView(label("Configure a Metered TURN credential URL on both phones to run the relay-only test.",
                            10, 0xff8193a5, false), margins(0, 0, 0, 8));
                }
            } else {
                deviceList.addView(label(
                        availability == RemoteLabDeviceAvailability.State.OFFLINE
                                ? "Open Remote Control Lab on this phone to bring it online."
                                : "The owner must enable Host Mode before it can be controlled.",
                        11, 0xff8193a5, false), margins(0, 0, 0, 10));
            }

            View divider = new View(this);
            divider.setBackgroundColor(0xff263545);
            deviceList.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        if (!foundOtherDevice) {
            deviceList.addView(label("No other device is registered yet. Sign in on the second phone using this same account.",
                    13, 0xffffcb74, false), margins(0, 8, 0, 8));
        }
    }

    private void requestAccess(String targetId, String name) {
        DatabaseReference requestingDevices = devicesRef;
        String requestingUid = uid;
        if (requestingDevices == null || requestingUid == null) return;

        DatabaseReference targetRef = requestingDevices.child(targetId);
        targetRef.get().addOnSuccessListener(snapshot -> {
            if (requestingDevices != devicesRef || !requestingUid.equals(uid)) return;
            Boolean online = snapshot.child("online").getValue(Boolean.class);
            Boolean hostAvailable = snapshot.child("hostAvailable").getValue(Boolean.class);
            RemoteLabDeviceAvailability.State availability =
                    RemoteLabDeviceAvailability.from(online, hostAvailable);
            if (availability != RemoteLabDeviceAvailability.State.AVAILABLE) {
                toast(availability == RemoteLabDeviceAvailability.State.OFFLINE
                        ? "That device is offline."
                        : "That device is online but Host Mode is disabled.");
                requestingDevices.get().addOnSuccessListener(this::renderDevices);
                return;
            }

            int width = valueOrDefault(snapshot.child("screenWidth").getValue(Long.class), 720);
            int height = valueOrDefault(snapshot.child("screenHeight").getValue(Long.class), 1600);
            createAccessRequest(requestingDevices, requestingUid, targetId, name, width, height);
        }).addOnFailureListener(error ->
                setGeneralStatus("Could not check device availability: " + error.getMessage(), false));
    }

    private void createAccessRequest(DatabaseReference requestingDevices, String requestingUid,
                                     String targetId, String name, int width, int height) {
        if (requestingDevices != devicesRef || !requestingUid.equals(uid)) return;
        DatabaseReference session = requestingDevices.child(targetId).child("sessions").push();
        String sessionId = session.getKey();
        if (sessionId == null) {
            toast("Could not create the access request.");
            return;
        }
        Map<String, Object> request = new HashMap<>();
        request.put("state", "requested");
        request.put("approved", false);
        request.put("requesterDeviceId", deviceId);
        request.put("requesterName", Build.MANUFACTURER + " " + Build.MODEL);
        request.put("createdAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        session.onDisconnect().removeValue();
        session.setValue(request).addOnSuccessListener(unused -> {
            if (requestingDevices != devicesRef || !requestingUid.equals(uid)) {
                session.removeValue();
                return;
            }
            Intent intent = new Intent(this, RemoteControlActivity.class);
            intent.putExtra("uid", requestingUid);
            intent.putExtra("target_device_id", targetId);
            intent.putExtra("target_name", name);
            intent.putExtra("session_id", sessionId);
            intent.putExtra("screen_width", width);
            intent.putExtra("screen_height", height);
            connectionStatus.setText("Access requested from " + (name == null ? "the other phone" : name)
                    + " · waiting for approval…");
            startActivity(intent);
        }).addOnFailureListener(error ->
                setGeneralStatus("Could not send access request: " + error.getMessage(), false));
    }

    private void requestDataProbe(String targetId, String name, boolean forceRelay) {
        if (forceRelay && !TurnConfig.isConfigured(this)) {
            toast("Configure TURN credentials on this phone first.");
            return;
        }
        DatabaseReference requestingDevices = devicesRef;
        String requestingUid = uid;
        if (requestingDevices == null || requestingUid == null) return;

        DatabaseReference targetRef = requestingDevices.child(targetId);
        targetRef.get().addOnSuccessListener(snapshot -> {
            if (requestingDevices != devicesRef || !requestingUid.equals(uid)) return;
            Boolean online = snapshot.child("online").getValue(Boolean.class);
            Boolean hostAvailable = snapshot.child("hostAvailable").getValue(Boolean.class);
            RemoteLabDeviceAvailability.State availability =
                    RemoteLabDeviceAvailability.from(online, hostAvailable);
            if (availability != RemoteLabDeviceAvailability.State.AVAILABLE) {
                toast(availability == RemoteLabDeviceAvailability.State.OFFLINE
                        ? "That device is offline."
                        : "That device is online but Host Mode is disabled.");
                requestingDevices.get().addOnSuccessListener(this::renderDevices);
                return;
            }

            DatabaseReference session = targetRef.child("sessions").push();
            String sessionId = session.getKey();
            if (sessionId == null) {
                toast("Could not create the data-only test request.");
                return;
            }
            Map<String, Object> request = new HashMap<>();
            request.put("mode", RemoteLabProbeProtocol.MODE);
            request.put("forceRelay", forceRelay);
            request.put("state", "requested");
            request.put("approved", false);
            request.put("requesterDeviceId", deviceId);
            request.put("requesterName", Build.MANUFACTURER + " " + Build.MODEL);
            request.put("createdAt", com.google.firebase.database.ServerValue.TIMESTAMP);
            session.onDisconnect().removeValue();
            session.setValue(request).addOnSuccessListener(unused -> {
                if (requestingDevices != devicesRef || !requestingUid.equals(uid)) {
                    session.removeValue();
                    return;
                }
                Intent intent = new Intent(this, RemoteLabDataProbeActivity.class);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_UID, requestingUid);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_TARGET_DEVICE_ID, targetId);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_SESSION_ID, sessionId);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_ROLE,
                        RemoteLabProbeProtocol.ROLE_CONTROLLER);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_TARGET_NAME, name);
                intent.putExtra(RemoteLabDataProbeActivity.EXTRA_FORCE_RELAY, forceRelay);
                connectionStatus.setText("Data-only test requested from " + name
                        + (forceRelay ? " · TURN relay only" : " · direct P2P only")
                        + " · waiting for approval…");
                startActivity(intent);
            }).addOnFailureListener(error ->
                    setGeneralStatus("Could not send data-only test request: " + error.getMessage(), false));
        }).addOnFailureListener(error ->
                setGeneralStatus("Could not check device availability: " + error.getMessage(), false));
    }

    private void attachIncomingRequestsListener() {
        if (!hostModeEnabled || hostModeTransition ||
                ownDeviceRef == null || incomingRequestsListener != null) return;
        DatabaseReference requests = ownDeviceRef.child("sessions");
        incomingRequestsListener = new ChildEventListener() {
            @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                collectIncomingRequest(snapshot);
            }
            @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) {
                collectIncomingRequest(snapshot);
            }
            @Override public void onChildRemoved(DataSnapshot snapshot) {
                String id = snapshot.getKey();
                if (id != null) removedRequestIds.add(id);
                pendingRequests.remove(id);
                promptedRequestIds.remove(id);
                if (id != null && id.equals(approvalRequestId)) {
                    approvalRequestRef = null;
                    approvalRequestId = null;
                    waitingForAccessibilitySetup = false;
                    setGeneralStatus("The requesting device disconnected. No capture session was started.", false);
                }
            }
            @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onCancelled(DatabaseError error) {
                setGeneralStatus("Incoming access requests unavailable: " + error.getMessage(), false);
            }
        };
        requests.addChildEventListener(incomingRequestsListener);
    }

    private void detachIncomingRequestsListener() {
        if (ownDeviceRef != null && incomingRequestsListener != null) {
            ownDeviceRef.child("sessions").removeEventListener(incomingRequestsListener);
        }
        incomingRequestsListener = null;
    }

    private void collectIncomingRequest(DataSnapshot snapshot) {
        String id = snapshot.getKey();
        if (id != null) removedRequestIds.remove(id);
        String state = snapshot.child("state").getValue(String.class);
        String requester = snapshot.child("requesterDeviceId").getValue(String.class);
        if (id == null || !"requested".equalsIgnoreCase(state) ||
                requester == null || requester.equals(deviceId)) return;
        if (!hostModeEnabled || hostModeTransition) {
            snapshot.getRef().child("state").setValue("host_unavailable");
            return;
        }
        Long created = snapshot.child("createdAt").getValue(Long.class);
        if (created != null && System.currentTimeMillis() - created > 180000L) {
            snapshot.getRef().child("state").setValue("expired");
            return;
        }
        pendingRequests.put(id, snapshot);
        if (!activityVisible) {
            postIncomingRequestNotification(snapshot);
            return;
        }
        showNextPendingRequest();
    }

    private void showNextPendingRequest() {
        if (!hostModeEnabled || hostModeTransition || !activityVisible ||
                isFinishing() || approvalRequestRef != null) return;
        for (Map.Entry<String, DataSnapshot> entry : pendingRequests.entrySet()) {
            if (promptedRequestIds.contains(entry.getKey())) continue;
            DataSnapshot request = entry.getValue();
            String state = request.child("state").getValue(String.class);
            if (!"requested".equalsIgnoreCase(state)) continue;
            promptedRequestIds.add(entry.getKey());
            showIncomingRequestDialog(request);
            return;
        }
    }

    private void showIncomingRequestDialog(DataSnapshot request) {
        String requesterName = request.child("requesterName").getValue(String.class);
        String label = requesterName == null ? "Another linked device" : requesterName;
        boolean dataOnly = RemoteLabProbeProtocol.isDataOnlyMode(
                request.child("mode").getValue(String.class));
        new AlertDialog.Builder(this)
                .setTitle(dataOnly ? "Allow data-only connection test?" : "Allow remote access?")
                .setMessage(dataOnly
                        ? label + " wants to open a temporary WebRTC data-channel test. It sends ping/pong packets only; no screen capture or remote input is involved."
                        : label + " wants to view and control this phone's screen. Your screen is not shared unless you approve. You can disconnect at any time.")
                .setCancelable(false)
                .setNegativeButton("Decline", (dialog, which) -> {
                    request.getRef().child("state").setValue("denied");
                    request.getRef().child("decidedAt").setValue(
                            com.google.firebase.database.ServerValue.TIMESTAMP);
                    pendingRequests.remove(request.getKey());
                    showNextPendingRequest();
                })
                .setPositiveButton("Allow", (dialog, which) -> prepareApproval(request.getRef()))
                .show();
    }

    private void prepareApproval(DatabaseReference requestRef) {
        if (!hostModeEnabled || hostModeTransition || ownDeviceRef == null) {
            requestRef.child("state").setValue("host_unavailable");
            return;
        }
        requestRef.get().addOnSuccessListener(snapshot -> {
            String requestId = requestRef.getKey();
            String state = snapshot.child("state").getValue(String.class);
            if (!hostModeEnabled || hostModeTransition || ownDeviceRef == null ||
                    requestId == null || removedRequestIds.contains(requestId) ||
                    !snapshot.exists() || !"requested".equalsIgnoreCase(state)) {
                setGeneralStatus("The requesting device is no longer waiting. No capture session was started.", false);
                return;
            }
            approvalRequestRef = requestRef;
            approvalRequestId = requestRef.getKey();
            approvalRequestMode = snapshot.child("mode").getValue(String.class);
            approvalRequesterDeviceId = snapshot.child("requesterDeviceId").getValue(String.class);
            approvalRequesterName = snapshot.child("requesterName").getValue(String.class);
            approvalForceRelay = Boolean.TRUE.equals(snapshot.child("forceRelay").getValue(Boolean.class));
            if (RemoteLabProbeProtocol.isDataOnlyMode(approvalRequestMode)) {
                requestNotificationThenContinueApproval();
                return;
            }
            if (!isAccessibilityServiceEnabled()) {
                waitingForAccessibilitySetup = true;
                new AlertDialog.Builder(this)
                        .setTitle("One-time setup required")
                        .setMessage("Enable Remote Control Lab under Android Accessibility so the controller can send taps, swipes and Back. This service does not read screen text or keystrokes. After you enable it and return, this access request will continue automatically.")
                        .setPositiveButton("Open Accessibility settings", (d, w) ->
                                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                        .setNegativeButton("Cancel request", (d, w) -> cancelApprovalRequest())
                        .setCancelable(false)
                        .show();
                return;
            }
            requestNotificationThenContinueApproval();
        }).addOnFailureListener(error ->
                setGeneralStatus("Could not verify the access request: " + error.getMessage(), false));
    }

    private void requestNotificationThenContinueApproval() {
        // Notifications are requested once during sign-in. They are helpful for background
        // prompts, but declining them must not block an owner's in-app approval.
        continueApproval();
    }

    private void cancelApprovalRequest() {
        if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("denied");
        if (approvalRequestId != null) pendingRequests.remove(approvalRequestId);
        approvalRequestRef = null;
        approvalRequestId = null;
        approvalRequestMode = null;
        approvalRequesterDeviceId = null;
        approvalRequesterName = null;
        approvalForceRelay = false;
        waitingForAccessibilitySetup = false;
        showNextPendingRequest();
    }

    private void continueApproval() {
        if (RemoteLabProbeProtocol.isDataOnlyMode(approvalRequestMode)) {
            markRequestApproved();
            return;
        }
        if (!hostModeEnabled || hostModeTransition || approvalRequestRef == null || ownDeviceRef == null) {
            if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("host_unavailable");
            approvalRequestRef = null;
            approvalRequestId = null;
            return;
        }
        ownDeviceRef.child("sharing").get().addOnSuccessListener(snapshot -> {
            if (!hostModeEnabled || hostModeTransition || approvalRequestRef == null) return;
            boolean alreadyCapturing = Boolean.TRUE.equals(snapshot.getValue(Boolean.class));
            if (alreadyCapturing) {
                markRequestApproved();
            } else {
                launchFullDisplayConsent();
            }
        }).addOnFailureListener(error ->
                setGeneralStatus("Could not check screen-sharing state: " + error.getMessage(), false));
    }

    private void markRequestApproved() {
        if (!hostModeEnabled || hostModeTransition || approvalRequestRef == null) {
            if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("host_unavailable");
            approvalRequestRef = null;
            approvalRequestId = null;
            approvalRequestMode = null;
            approvalRequesterDeviceId = null;
            approvalRequesterName = null;
            approvalForceRelay = false;
            return;
        }
        final DatabaseReference approvedRequest = approvalRequestRef;
        final String approvedId = approvalRequestId;
        final String mode = approvalRequestMode;
        final String requesterId = approvalRequesterDeviceId;
        final String requesterName = approvalRequesterName;
        final boolean forceRelay = approvalForceRelay;
        Map<String, Object> update = new HashMap<>();
        update.put("approved", true);
        update.put("state", "approved");
        update.put("decidedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        pendingRequests.remove(approvedId);
        approvalRequestRef = null;
        approvalRequestId = null;
        approvalRequestMode = null;
        approvalRequesterDeviceId = null;
        approvalRequesterName = null;
        approvalForceRelay = false;
        approvedRequest.updateChildren(update)
                .addOnSuccessListener(unused -> {
                    if (!hostModeEnabled || hostModeTransition || uid == null) {
                        approvedRequest.child("state").setValue("host_unavailable");
                        return;
                    }
                    if (RemoteLabProbeProtocol.isDataOnlyMode(mode)) {
                        if (requesterId == null) {
                            approvedRequest.child("state").setValue("failed");
                            setGeneralStatus("The data-only request did not include a requester identity.", false);
                            return;
                        }
                        Intent intent = new Intent(this, RemoteLabDataProbeActivity.class);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_UID, uid);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_TARGET_DEVICE_ID, deviceId);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_SESSION_ID, approvedId);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_ROLE,
                                RemoteLabProbeProtocol.ROLE_HOST);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_TARGET_NAME,
                                requesterName == null ? "linked controller" : requesterName);
                        intent.putExtra(RemoteLabDataProbeActivity.EXTRA_FORCE_RELAY, forceRelay);
                        setGeneralStatus("Data-only test approved. Opening the temporary host link…", true);
                        startActivity(intent);
                    } else {
                        setGeneralStatus("Access approved. The other phone is connecting…", true);
                    }
                    showNextPendingRequest();
                })
                .addOnFailureListener(error -> {
                    approvedRequest.child("state").setValue("failed");
                    setGeneralStatus("Could not approve the request: " + error.getMessage(), false);
                    showNextPendingRequest();
                });
    }

    private void postIncomingRequestNotification(DataSnapshot request) {
        try {
            String channelId = "remote_access_requests";
            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(channelId,
                        "Remote access requests", NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Alerts when a linked device requests screen access.");
                manager.createNotificationChannel(channel);
            }
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pending = PendingIntent.getActivity(this, 7311, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String name = request.child("requesterName").getValue(String.class);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, channelId) : new Notification.Builder(this);
            boolean dataOnly = RemoteLabProbeProtocol.isDataOnlyMode(
                    request.child("mode").getValue(String.class));
            builder.setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle(dataOnly ? "Data-only connection test" : "Remote access requested")
                    .setContentText(dataOnly
                            ? (name == null ? "A linked device" : name)
                                    + " wants to run a ping/pong connection test."
                            : (name == null ? "A linked device" : name)
                                    + " wants to view this phone. Open to allow or decline.")
                    .setContentIntent(pending)
                    .setAutoCancel(true)
                    .setPriority(Notification.PRIORITY_HIGH);
            manager.notify(7311, builder.build());
        } catch (Exception error) {
            android.util.Log.w("RemoteLab", "Could not show access notification.", error);
        }
    }

    private void launchFullDisplayConsent() {
        if (approvalRequestRef == null) return;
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
            projectionConsentPending = true;
            startActivityForResult(consent, REQUEST_MEDIA_PROJECTION);
        } catch (Exception error) {
            setGeneralStatus("Could not request screen capture: " + error.getMessage(), false);
            approvalRequestRef = null;
            approvalRequestId = null;
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_MEDIA_PROJECTION || !projectionConsentPending) return;
        projectionConsentPending = false;
        if (!hostModeEnabled || hostModeTransition || uid == null || approvalRequestRef == null) {
            if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("host_unavailable");
            approvalRequestRef = null;
            approvalRequestId = null;
            setGeneralStatus("Host Mode is off. No screen-sharing service was started.", false);
            return;
        }
        if (resultCode != RESULT_OK || data == null) {
            if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("denied");
            approvalRequestRef = null;
            approvalRequestId = null;
            setGeneralStatus("Screen sharing was not approved. No access was granted.", false);
            return;
        }

        Intent service = new Intent(this, ScreenShareService.class);
        service.putExtra(ScreenShareService.EXTRA_RESULT_CODE, resultCode);
        service.putExtra(ScreenShareService.EXTRA_RESULT_DATA, data);
        service.putExtra(ScreenShareService.EXTRA_UID, uid);
        service.putExtra(ScreenShareService.EXTRA_DEVICE_ID, deviceId);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
        markRequestApproved();
    }

    private void signOut() {
        ++hostModeChangeGeneration;
        RemoteLabFirebase.setHostModeEnabled(this, false);
        hostModeEnabled = false;
        hostModeTransition = false;
        detachIncomingRequestsListener();
        cancelPendingHostRequests();
        stopService(new Intent(this, ScreenShareService.class));
        refreshHostModeUi();

        DatabaseReference currentDeviceRef = ownDeviceRef;
        if (currentDeviceRef != null) {
            currentDeviceRef.updateChildren(disconnectedPresence())
                    .addOnCompleteListener(task -> {
                        if (auth != null) auth.signOut();
                        else onLoggedOut();
                    });
        } else if (auth != null) {
            auth.signOut();
        } else {
            onLoggedOut();
        }
    }

    private Map<String, Object> disconnectedPresence() {
        Map<String, Object> data = new HashMap<>();
        data.put("online", false);
        data.put("hostAvailable", false);
        data.put("sharing", false);
        data.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        return data;
    }

    private void refreshInputStatus() {
        if (inputStatus == null) return;
        boolean enabled = isAccessibilityServiceEnabled();
        inputStatus.setText("Remote touch setup: " + (enabled ? "READY" : "ENABLE ONCE ON THIS PHONE"));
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
        if (isFinishing() && !isChangingConfigurations() && ownDeviceRef != null) {
            ++hostModeChangeGeneration;
            RemoteLabFirebase.setHostModeEnabled(this, false);
            hostModeEnabled = false;
            hostModeTransition = false;
            cancelPendingHostRequests();
            stopService(new Intent(this, ScreenShareService.class));
            ownDeviceRef.updateChildren(disconnectedPresence());
        }
        detachDeviceListener();
        detachIncomingRequestsListener();
        detachPresenceConnectionListener();
        if (auth != null && authStateListener != null) auth.removeAuthStateListener(authStateListener);
        super.onDestroy();
    }
}
