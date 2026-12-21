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

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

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
    private LinearLayout connectionPanel;
    private LinearLayout deviceList;
    private TextView accountStatus;
    private TextView inputStatus;
    private TextView connectionStatus;
    private TextView generalStatus;
    private TextView turnStatus;

    private FirebaseAuth auth;
    private DatabaseReference devicesRef;
    private DatabaseReference ownDeviceRef;
    private ValueEventListener devicesListener;
    private ChildEventListener incomingRequestsListener;
    private final Set<String> promptedRequestIds = new HashSet<>();
    private final Map<String, DataSnapshot> pendingRequests = new LinkedHashMap<>();
    private FirebaseAuth.AuthStateListener authStateListener;

    private String uid;
    private final String deviceIdHolder = null;
    private String deviceId;
    private boolean projectionConsentPending;
    private boolean notificationRequestPending;
    private boolean activityVisible;
    private boolean waitingForAccessibilitySetup;
    private DatabaseReference approvalRequestRef;
    private String approvalRequestId;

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
        root.addView(generalStatus, margins(0, 0, 0, 12));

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
        connectionPanel.addView(label("YOUR DEVICES", 18, 0xfff2f6fb, true),
                margins(0, 8, 0, 4));
        connectionPanel.addView(label("Choose a device and press CONTROL. Its owner gets an approval prompt. Once they allow it, the live screen opens here.",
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

        connectionPanel.addView(label("NETWORK FALLBACK", 14, 0xfff2f6fb, true),
                margins(0, 16, 0, 4));
        connectionPanel.addView(label("Direct connection is tried automatically. Configure TURN only if a connection fails on the mobile networks.",
                12, 0xff95a4b5, false), margins(0, 0, 0, 4));
        turnStatus = label("TURN relay: not configured · direct connection will be tried", 12, 0xffffcb74, false);
        connectionPanel.addView(turnStatus, margins(0, 0, 0, 4));
        Button configureTurn = button("Configure optional TURN relay");
        configureTurn.setOnClickListener(v -> configureTurnRelay());
        connectionPanel.addView(configureTurn, margins(0, 0, 0, 12));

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
        detachIncomingRequestsListener();
        uid = newUid;
        devicesRef = RemoteLabFirebase.database(this).getReference()
                .child("users").child(uid).child("remoteControlLab").child("devices");
        ownDeviceRef = devicesRef.child(deviceId);
        ownDeviceRef.onDisconnect().updateChildren(disconnectedPresence());
        ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));

        accountStatus.setText("Signed in · this device is linked");
        accountStatus.setTextColor(0xff82dfb2);
        authPanel.setVisibility(View.GONE);
        connectionPanel.setVisibility(View.VISIBLE);
        attachDeviceListener();
        attachIncomingRequestsListener();
        refreshInputStatus();
        refreshTurnStatus();
        setGeneralStatus("Linked. Select the other device and press CONTROL.", true);
    }

    private void onLoggedOut() {
        uid = null;
        ownDeviceRef = null;
        devicesRef = null;
        detachDeviceListener();
        detachIncomingRequestsListener();
        if (authPanel != null) authPanel.setVisibility(View.VISIBLE);
        if (connectionPanel != null) connectionPanel.setVisibility(View.GONE);
        if (accountStatus != null) {
            accountStatus.setText("Signed out.");
            accountStatus.setTextColor(0xffffcb74);
        }
        if (deviceList != null) deviceList.removeAllViews();
        pendingRequests.clear();
        promptedRequestIds.clear();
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
            if (!Boolean.TRUE.equals(online)) continue;

            found = true;
            String name = device.child("name").getValue(String.class);
            String targetId = device.getKey();
            int width = valueOrDefault(device.child("screenWidth").getValue(Long.class), 720);
            int height = valueOrDefault(device.child("screenHeight").getValue(Long.class), 1600);

            TextView deviceName = label(name == null ? "Android device" : name, 16, 0xfff2f6fb, true);
            deviceList.addView(deviceName, margins(0, 8, 0, 1));
            deviceList.addView(label("Online · waiting for a control request", 12, 0xff82dfb2, false),
                    margins(0, 0, 0, 3));
            Button control = button("CONTROL");
            control.setTextSize(16);
            control.setOnClickListener(v -> requestAccess(targetId, name, width, height));
            deviceList.addView(control, margins(0, 2, 0, 10));
            View divider = new View(this);
            divider.setBackgroundColor(0xff263545);
            deviceList.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        if (!found) {
            deviceList.addView(label("No other device is online. Open Remote Control Lab on the other phone and sign in once with this same test account.",
                    13, 0xffffcb74, false), margins(0, 8, 0, 8));
        }
    }

    private void requestAccess(String targetId, String name, int width, int height) {
        if (devicesRef == null || uid == null) return;
        DatabaseReference session = devicesRef.child(targetId).child("sessions").push();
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
            Intent intent = new Intent(this, RemoteControlActivity.class);
            intent.putExtra("uid", uid);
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

    private void attachIncomingRequestsListener() {
        if (ownDeviceRef == null || incomingRequestsListener != null) return;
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
                pendingRequests.remove(id);
                promptedRequestIds.remove(id);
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
        String state = snapshot.child("state").getValue(String.class);
        String requester = snapshot.child("requesterDeviceId").getValue(String.class);
        if (id == null || !"requested".equalsIgnoreCase(state) ||
                requester == null || requester.equals(deviceId)) return;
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
        if (!activityVisible || isFinishing() || approvalRequestRef != null) return;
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
        new AlertDialog.Builder(this)
                .setTitle("Allow remote access?")
                .setMessage(label + " wants to view and control this phone's screen. Your screen is not shared unless you approve. You can disconnect at any time.")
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
        approvalRequestRef = requestRef;
        approvalRequestId = requestRef.getKey();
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
    }

    private void requestNotificationThenContinueApproval() {
        if (approvalRequestRef == null) return;
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationRequestPending = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        continueApproval();
    }

    private void cancelApprovalRequest() {
        if (approvalRequestRef != null) approvalRequestRef.child("state").setValue("denied");
        if (approvalRequestId != null) pendingRequests.remove(approvalRequestId);
        approvalRequestRef = null;
        approvalRequestId = null;
        waitingForAccessibilitySetup = false;
        showNextPendingRequest();
    }

    private void continueApproval() {
        if (approvalRequestRef == null || ownDeviceRef == null) return;
        ownDeviceRef.child("sharing").get().addOnSuccessListener(snapshot -> {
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
        if (approvalRequestRef == null) return;
        Map<String, Object> update = new HashMap<>();
        update.put("approved", true);
        update.put("state", "approved");
        update.put("decidedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        approvalRequestRef.updateChildren(update);
        pendingRequests.remove(approvalRequestId);
        approvalRequestRef = null;
        approvalRequestId = null;
        setGeneralStatus("Access approved. The other phone is connecting…", true);
        showNextPendingRequest();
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
            builder.setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle("Remote access requested")
                    .setContentText((name == null ? "A linked device" : name)
                            + " wants to view this phone. Open to allow or decline.")
                    .setContentIntent(pending)
                    .setAutoCancel(true)
                    .setPriority(Notification.PRIORITY_HIGH);
            manager.notify(7311, builder.build());
        } catch (Exception error) {
            android.util.Log.w("RemoteLab", "Could not show access notification.", error);
        }
    }

    private void beginScreenShare() {
        // Legacy entry point intentionally disabled: sharing now starts only after an explicit request approval.
        toast("Screen sharing starts automatically after you approve a CONTROL request.");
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

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                      int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS && notificationRequestPending) {
            notificationRequestPending = false;
            // Notification permission improves visibility of the active session but is not needed
            // for the owner's explicit in-app approval or Android's screen-capture consent.
            continueApproval();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_MEDIA_PROJECTION || !projectionConsentPending) return;
        projectionConsentPending = false;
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

    private void stopScreenShare() {
        stopService(new Intent(this, ScreenShareService.class));
        if (ownDeviceRef != null) {
            ownDeviceRef.updateChildren(RemoteLabFirebase.devicePresence(this, true, false, null));
        }
    }

    private void signOut() {
        stopService(new Intent(this, ScreenShareService.class));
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
        detachDeviceListener();
        detachIncomingRequestsListener();
        if (auth != null && authStateListener != null) auth.removeAuthStateListener(authStateListener);
        super.onDestroy();
    }
}
