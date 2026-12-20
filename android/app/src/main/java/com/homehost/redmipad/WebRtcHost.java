package com.homehost.redmipad;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.net.Uri;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.NoteEntry;
import com.homehost.nerdsonly.status.NotesAccessRegistry;
import com.homehost.nerdsonly.status.NotesSnapshot;
import com.homehost.nerdsonly.status.NotesSource;

import org.json.JSONObject;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.Camera1Enumerator;
import org.webrtc.Camera2Enumerator;
import org.webrtc.CameraEnumerator;
import org.webrtc.CameraVideoCapturer;
import org.webrtc.DataChannel;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStreamTrack;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpTransceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Device-side WebRTC host. Firebase carries only authenticated signalling metadata;
 * file bytes travel over the WebRTC DataChannel whenever a direct ICE path is possible.
 */
public final class WebRtcHost {
    private static final String TAG = "HomeHost";
    private static final int CHUNK_SIZE = 32 * 1024;
    private static final long MAX_BUFFERED_BYTES = 1024L * 1024L;
    private static boolean webRtcInitialised;

    private final Context context;
    private final String uid;
    private final String deviceId;
    private final FileTreeAccess files;
    private final DatabaseReference deviceRef;
    private final DatabaseReference deviceStatusRef;
    private final Map<String, PeerSession> peers = new ConcurrentHashMap<>();
    private ChildEventListener sessionsListener;
    private PeerConnectionFactory factory;
    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private final AtomicBoolean callActive = new AtomicBoolean(false);
    private final ScheduledExecutorService maintenance = Executors.newSingleThreadScheduledExecutor();
    private final ScheduledExecutorService statusHeartbeat = Executors.newSingleThreadScheduledExecutor();
    private volatile List<PeerConnection.IceServer> configuredIceServers = CloudflareTurnManager.stunOnlyForRtc();
    private volatile boolean turnEnabled = false;
    private volatile boolean turnPermanentlyBlocked = false;
    private volatile long turnCredentialsExpireAt = 0L;
    private volatile long nextTurnRetryAt = 0L;

    public WebRtcHost(Context context, String uid, String deviceId) {
        this.context = context.getApplicationContext();
        this.uid = uid;
        this.deviceId = deviceId;
        this.files = new FileTreeAccess(this.context);
        FirebaseDatabase db = FirebaseDatabase.getInstance(FirebaseRuntime.getApp(this.context));
        this.deviceRef = db.getReference().child("users").child(uid).child("devices").child(deviceId);
        this.deviceStatusRef = db.getReference().child("users").child(uid)
                .child("deviceStatus").child(deviceId);
    }

    public void start() {
        initialiseWebRtc();
        Map<String, Object> offline = new HashMap<>();
        offline.put("status", "offline");
        offline.put("lastSeen", ServerValue.TIMESTAMP);
        deviceRef.onDisconnect().updateChildren(offline);
        deviceStatusRef.onDisconnect().updateChildren(offline);
        deviceStatusRef.child("activeTransfers").onDisconnect().removeValue();
        deviceStatusRef.child("activeTransferCount").onDisconnect().setValue(0);
        deviceStatusRef.child("activeCall").onDisconnect().setValue(false);
        deviceStatusRef.child("activeSessionCount").onDisconnect().setValue(0);
        deviceStatusRef.child("activeSessions").onDisconnect().removeValue();
        deviceStatusRef.child("activeTransfers").removeValue();
        deviceStatusRef.child("activeSessions").removeValue();
        publishDeviceStatusSafe();
        statusHeartbeat.scheduleWithFixedDelay(
                this::publishDeviceStatusSafe, 30L, 30L, TimeUnit.SECONDS);
        configureTurnAndPublish();
        maintenance.scheduleWithFixedDelay(this::monitorTurnUsage, 1, 1, TimeUnit.MINUTES);

        sessionsListener = new ChildEventListener() {
            @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                acceptSession(snapshot);
            }
            @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onChildRemoved(DataSnapshot snapshot) {
                PeerSession peer = peers.remove(snapshot.getKey());
                if (peer != null) peer.close();
            }
            @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onCancelled(DatabaseError error) {
                android.util.Log.e(TAG, "Session listener cancelled: " + error.getMessage());
            }
        };
        deviceRef.child("sessions").addChildEventListener(sessionsListener);
    }

    public void stop() {
        if (!stopped.compareAndSet(false, true)) return;
        if (sessionsListener != null) deviceRef.child("sessions").removeEventListener(sessionsListener);
        maintenance.shutdownNow();
        statusHeartbeat.shutdownNow();
        for (PeerSession peer : new ArrayList<>(peers.values())) peer.close();
        peers.clear();
        Map<String, Object> offline = new HashMap<>();
        offline.put("status", "offline");
        offline.put("lastSeen", ServerValue.TIMESTAMP);
        offline.put("activeCall", false);
        offline.put("activeSessionCount", 0);
        offline.put("activeTransferCount", 0);
        deviceRef.updateChildren(offline);
        deviceStatusRef.updateChildren(offline);
        deviceStatusRef.child("activeTransfers").removeValue();
        deviceStatusRef.child("activeSessions").removeValue();
        if (factory != null) {
            try { factory.dispose(); } catch (Exception ignored) { }
            factory = null;
        }
    }

    private void publishDeviceStatusSafe() {
        if (stopped.get()) return;
        try {
            publishDeviceStatus();
        } catch (RuntimeException error) {
            android.util.Log.w(TAG, "Could not publish device telemetry.", error);
        }
    }

    /**
     * Publishes only measured device state. The /devices record remains for the
     * existing web portal; the separate /deviceStatus record is the small UI feed.
     */
    private void publishDeviceStatus() {
        if (stopped.get()) return;
        long now = System.currentTimeMillis();
        String model = cleanDeviceName(Build.MODEL);
        String manufacturer = cleanDeviceName(Build.MANUFACTURER);
        String appVersion = appVersionName();
        boolean cameraGranted = context.checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
        boolean microphoneGranted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;

        Map<String, Object> status = new HashMap<>();
        status.put("schemaVersion", 1);
        status.put("name", model);
        status.put("manufacturer", manufacturer);
        status.put("model", model);
        status.put("platform", "Android");
        status.put("osVersion", Build.VERSION.RELEASE == null ? "Unknown" : Build.VERSION.RELEASE);
        status.put("sdkInt", Build.VERSION.SDK_INT);
        status.put("appVersion", appVersion);
        status.put("status", "online");
        status.put("lastSeen", ServerValue.TIMESTAMP);
        status.put("callStandbyEnabled",
                FirebaseRuntime.isCallStandbyEnabled(context) && cameraGranted && microphoneGranted);
        status.put("activeCall", callActive.get());
        status.put("activeSessionCount", peers.size());
        status.put("activeTransferCount", activeTransferCount());
        status.put("activeTransfersUpdatedAt", ServerValue.TIMESTAMP);
        status.put("cameraPermission", cameraGranted);
        status.put("microphonePermission", microphoneGranted);
        status.put("notificationAccess", NotificationHistoryService.hasAccess(context));
        status.put("sharedStorageAccess", FileTreeAccess.hasAccess(context));

        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) {
                status.put("batteryPercent", Math.max(0, Math.min(100,
                        Math.round(level * 100.0f / scale))));
            } else {
                status.put("batteryPercent", null);
            }
            int batteryState = battery.getIntExtra(BatteryManager.EXTRA_STATUS,
                    BatteryManager.BATTERY_STATUS_UNKNOWN);
            status.put("charging", batteryState == BatteryManager.BATTERY_STATUS_CHARGING
                    || batteryState == BatteryManager.BATTERY_STATUS_FULL);
        } else {
            status.put("batteryPercent", null);
            status.put("charging", null);
        }

        try {
            StatFs storage = new StatFs(Environment.getExternalStorageDirectory().getAbsolutePath());
            long total = storage.getTotalBytes();
            long available = storage.getAvailableBytes();
            if (total > 0L && available >= 0L && available <= total) {
                status.put("storageTotalBytes", total);
                status.put("storageAvailableBytes", available);
            } else {
                status.put("storageTotalBytes", null);
                status.put("storageAvailableBytes", null);
            }
        } catch (RuntimeException storageError) {
            status.put("storageTotalBytes", null);
            status.put("storageAvailableBytes", null);
        }

        Map<String, Object> legacy = new HashMap<>();
        legacy.put("name", model);
        legacy.put("manufacturer", manufacturer);
        legacy.put("model", model);
        legacy.put("platform", "Android");
        legacy.put("osVersion", Build.VERSION.RELEASE == null ? "Unknown" : Build.VERSION.RELEASE);
        legacy.put("appVersion", appVersion);
        legacy.put("lastSeen", ServerValue.TIMESTAMP);
        legacy.put("status", "online");
        legacy.put("callStandbyEnabled",
                FirebaseRuntime.isCallStandbyEnabled(context) && cameraGranted && microphoneGranted);

        // Keep active browser-session observations fresh independently of device inventory.
        for (PeerSession peer : peers.values()) {
            Map<String, Object> sessionHeartbeat = new HashMap<>();
            sessionHeartbeat.put("updatedAt", ServerValue.TIMESTAMP);
            peer.statusRef.updateChildren(sessionHeartbeat);
        }
        deviceStatusRef.updateChildren(status);
        deviceRef.updateChildren(legacy);
    }

    private int activeTransferCount() {
        int count = 0;
        for (PeerSession session : peers.values()) {
            if (session.activeTransferRef != null) count++;
        }
        return count;
    }

    private String appVersionName() {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName == null ? "Unknown" : info.versionName;
        } catch (PackageManager.NameNotFoundException error) {
            return "Unknown";
        }
    }

    private static String cleanDeviceName(String value) {
        if (value == null || value.trim().isEmpty()) return "Unknown Android device";
        return value.trim();
    }

    private void publishTurnStatus(CloudflareTurnManager.Result result) {
        if (result == null || stopped.get()) return;
        Map<String, Object> turn = new HashMap<>();
        turn.put("enabled", result.turnEnabled);
        String detail = result.status == null ? "" : result.status;
        long usage = result.monthEgressBytes;
        String lower = detail.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("not configured") || lower.contains("being checked")
                || lower.contains("usage check failed")) {
            usage = -1L;
        }
        turn.put("monthEgressBytes", usage);
        turn.put("capBytes", CloudflareTurnManager.HARD_CAP_BYTES);
        turn.put("detail", detail);
        turn.put("checkedAt", System.currentTimeMillis());
        deviceStatusRef.child("turn").updateChildren(turn);
    }

    private synchronized void initialiseWebRtc() {
        if (!webRtcInitialised) {
            PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions());
            webRtcInitialised = true;
        }
        if (factory == null) factory = PeerConnectionFactory.builder().createPeerConnectionFactory();
    }

    public void enableCalls() {
        deviceRef.child("callStandbyEnabled").setValue(FirebaseRuntime.isCallStandbyEnabled(context));
        publishDeviceStatusSafe();
    }

    public void disableCalls() {
        FirebaseRuntime.setCallStandbyUntil(context, 0L);
        deviceRef.child("callStandbyEnabled").setValue(false);
        publishDeviceStatusSafe();
        for (PeerSession peer : new ArrayList<>(peers.values())) {
            if (peer.callSession) {
                peers.remove(peer.id);
                peer.close();
            }
        }
    }

    private void configureTurnAndPublish() {
        CloudflareTurnManager.Result fallback = CloudflareTurnManager.stunOnly(0L,
                "TURN credentials are being checked; STUN-only direct mode is available in the meantime.");
        configuredIceServers = fallback.rtcIceServers;
        CloudflareTurnManager.publish(deviceRef, fallback);
        publishTurnStatus(fallback);
        maintenance.execute(() -> {
            try {
                CloudflareTurnManager.Result result = CloudflareTurnManager.prepare(context);
                if (!stopped.get()) {
                    updateIceServers(result.rtcIceServers);
                    turnEnabled = result.turnEnabled;
                    turnCredentialsExpireAt = result.expiresAtMillis;
                    nextTurnRetryAt = 0L;
                    CloudflareTurnManager.publish(deviceRef, result);
                    publishTurnStatus(result);
                    if (!result.turnEnabled && result.status.startsWith("TURN disabled:")) {
                        blockTurn(result.status, result.monthEgressBytes);
                    }
                }
            } catch (Exception error) {
                android.util.Log.e(TAG, "TURN setup failed closed; using STUN-only mode.", error);
                if (!stopped.get()) {
                    updateIceServers(CloudflareTurnManager.stunOnlyForRtc());
                    turnEnabled = false;
                    turnCredentialsExpireAt = 0L;
                    nextTurnRetryAt = System.currentTimeMillis() + 5L * 60L * 1000L;
                    CloudflareTurnManager.Result safe = CloudflareTurnManager.stunOnly(0L,
                            "TURN unavailable: Cloudflare credentials or account-usage verification failed. Direct STUN only; retry scheduled.");
                    CloudflareTurnManager.publish(deviceRef, safe);
                    publishTurnStatus(safe);
                }
            }
        });
    }

    private void monitorTurnUsage() {
        if (stopped.get() || turnPermanentlyBlocked) return;
        if (!turnEnabled) {
            if (!CloudflareTurnManager.isConfigured(context) || System.currentTimeMillis() < nextTurnRetryAt) return;
            nextTurnRetryAt = System.currentTimeMillis() + 5L * 60L * 1000L;
            try {
                CloudflareTurnManager.Result result = CloudflareTurnManager.prepare(context);
                updateIceServers(result.rtcIceServers);
                turnEnabled = result.turnEnabled;
                turnCredentialsExpireAt = result.expiresAtMillis;
                CloudflareTurnManager.publish(deviceRef, result);
                publishTurnStatus(result);
                if (!result.turnEnabled && result.status.startsWith("TURN disabled:")) {
                    blockTurn(result.status, result.monthEgressBytes);
                }
                if (result.turnEnabled) nextTurnRetryAt = 0L;
            } catch (Exception retryError) {
                android.util.Log.w(TAG, "TURN retry failed closed; remaining in STUN-only mode.", retryError);
                CloudflareTurnManager.Result safe = CloudflareTurnManager.stunOnly(-1L,
                        "TURN unavailable: usage check failed. Direct STUN only; retry scheduled.");
                CloudflareTurnManager.publish(deviceRef, safe);
                publishTurnStatus(safe);
            }
            return;
        }
        try {
            long usage = CloudflareTurnManager.queryCurrentMonthEgress(context);
            if (usage >= CloudflareTurnManager.HARD_CAP_BYTES) {
                blockTurn("The 250 GB monthly egress safety cap has been reached.", usage);
                return;
            }
            deviceRef.child("turnStatus").child("monthEgressBytes").setValue(usage);
            deviceRef.child("turnStatus").child("checkedAt").setValue(System.currentTimeMillis());
            deviceStatusRef.child("turn").child("monthEgressBytes").setValue(usage);
            deviceStatusRef.child("turn").child("checkedAt").setValue(System.currentTimeMillis());
            if (turnCredentialsExpireAt > 0L && turnCredentialsExpireAt - System.currentTimeMillis() < 30L * 60L * 1000L) {
                CloudflareTurnManager.Result result = CloudflareTurnManager.prepare(context);
                updateIceServers(result.rtcIceServers);
                turnEnabled = result.turnEnabled;
                turnCredentialsExpireAt = result.expiresAtMillis;
                CloudflareTurnManager.publish(deviceRef, result);
                publishTurnStatus(result);
                if (!turnEnabled) blockTurn(result.status, result.monthEgressBytes);
            }
        } catch (Exception error) {
            // Fail closed: no relay credentials remain published if the spend guard cannot be verified.
            android.util.Log.e(TAG, "TURN usage could not be verified; disabling relay.", error);
            blockTurn("TURN disabled because the usage guard could not verify the Cloudflare account.", -1L);
        }
    }

    private void updateIceServers(List<PeerConnection.IceServer> servers) {
        configuredIceServers = new ArrayList<>(servers);
        for (PeerSession session : new ArrayList<>(peers.values())) session.updateIceServers(configuredIceServers);
    }

    private void blockTurn(String reason, long usage) {
        if (turnPermanentlyBlocked) return;
        turnPermanentlyBlocked = true;
        turnEnabled = false;
        updateIceServers(CloudflareTurnManager.stunOnlyForRtc());
        CloudflareTurnManager.Result safe = CloudflareTurnManager.stunOnly(usage, "TURN disabled: " + reason);
        CloudflareTurnManager.publish(deviceRef, safe);
        publishTurnStatus(safe);
        // Close sessions so no existing relayed peer can continue past the safety cap.
        for (PeerSession peer : new ArrayList<>(peers.values())) {
            peers.remove(peer.id);
            peer.close();
        }
        deviceRef.child("relayBlockedReason").setValue(reason);
    }

    private void acceptSession(DataSnapshot snapshot) {
        if (stopped.get()) return;
        String sessionId = snapshot.getKey();
        if (sessionId == null || peers.containsKey(sessionId)) return;
        DataSnapshot offerSnapshot = snapshot.child("offer");
        String sdp = offerSnapshot.child("sdp").getValue(String.class);
        String type = offerSnapshot.child("type").getValue(String.class);
        if (sdp == null || type == null) return;
        boolean callSession = "call".equals(snapshot.child("kind").getValue(String.class));
        DatabaseReference sessionRef = deviceRef.child("sessions").child(sessionId);
        if (callSession) {
            boolean permissions = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
            if (!FirebaseRuntime.isCallStandbyEnabled(context) || !permissions) {
                sessionRef.child("status").setValue("rejected");
                sessionRef.child("error").setValue("Remote camera and call standby is not enabled on the tablet. Enable it in HomeHost while the app is open.");
                return;
            }
            if (!callActive.compareAndSet(false, true)) {
                sessionRef.child("status").setValue("rejected");
                sessionRef.child("error").setValue("Another call is already active.");
                return;
            }
        }
        PeerSession peer = new PeerSession(sessionId, sessionRef, callSession);
        peers.put(sessionId, peer);
        publishActiveSession(snapshot, peer, callSession);
        publishDeviceStatusSafe();
        peer.begin(type, sdp);
    }

    private void publishActiveSession(DataSnapshot browserSession, PeerSession peer, boolean callSession) {
        long now = System.currentTimeMillis();
        DataSnapshot clientInfo = browserSession.child("clientInfo");
        Map<String, Object> session = new HashMap<>();
        session.put("kind", callSession ? "CALL" : "FILE");
        session.put("platform", cleanClientValue(clientInfo.child("platform").getValue(String.class)));
        session.put("model", cleanClientValue(clientInfo.child("model").getValue(String.class)));
        session.put("userAgent", cleanClientValue(clientInfo.child("userAgent").getValue(String.class)));
        session.put("connectionState", "CONNECTING");
        session.put("startedAt", now);
        session.put("updatedAt", ServerValue.TIMESTAMP);
        peer.statusRef.setValue(session);
    }

    private static String cleanClientValue(String value) {
        if (value == null) return "";
        String cleaned = value.trim();
        return cleaned.length() > 256 ? cleaned.substring(0, 256) : cleaned;
    }

    private final class PeerSession {
        final String id;
        final DatabaseReference ref;
        final boolean callSession;
        final AtomicBoolean closed = new AtomicBoolean(false);
        final ExecutorService io = Executors.newSingleThreadExecutor();
        PeerConnection pc;
        DataChannel channel;
        ChildEventListener browserCandidatesListener;
        final Object pendingCandidatesLock = new Object();
        final ArrayList<IceCandidate> pendingBrowserCandidates = new ArrayList<>();
        boolean remoteDescriptionReady = false;
        OutputStream uploadStream;
        File uploadFile;
        long uploadExpected = -1;
        long uploadWritten = 0;
        boolean uploadFailed = false;
        final AtomicBoolean downloadCancelled = new AtomicBoolean(false);
        final Object downloadAckLock = new Object();
        long downloadAckBytes = 0L;
        long uploadAckSent = 0L;
        CameraVideoCapturer cameraCapturer;
        SurfaceTextureHelper surfaceTextureHelper;
        VideoSource localVideoSource;
        VideoTrack localVideoTrack;
        AudioSource localAudioSource;
        AudioTrack localAudioTrack;
        AudioManager audioManager;
        int previousAudioMode = AudioManager.MODE_NORMAL;
        boolean previousSpeakerphone = false;
        final DatabaseReference statusRef;
        volatile DatabaseReference activeTransferRef;
        String transferName = "";
        String transferDirection = "";
        long transferBytes = 0L;
        long transferTotalBytes = 0L;
        long transferStartedAt = 0L;
        long transferLastPublishedBytes = 0L;

        PeerSession(String id, DatabaseReference ref, boolean callSession) {
            this.id = id;
            this.ref = ref;
            this.callSession = callSession;
            this.statusRef = deviceStatusRef.child("activeSessions").child(id);
        }

        void beginTransfer(String direction, String fileName, long totalBytes, long initialBytes) {
            finishTransfer("interrupted");
            transferName = fileName == null ? "File" : fileName;
            transferDirection = direction;
            transferBytes = Math.max(0L, initialBytes);
            transferTotalBytes = Math.max(0L, totalBytes);
            transferStartedAt = System.currentTimeMillis();
            transferLastPublishedBytes = transferBytes;
            activeTransferRef = deviceStatusRef.child("activeTransfers").child(id);
            Map<String, Object> update = transferRecord("ACTIVE");
            activeTransferRef.setValue(update);
            publishDeviceStatusSafe();
        }

        void updateTransferProgress(long bytesTransferred) {
            if (activeTransferRef == null) return;
            long safeBytes = Math.max(0L, Math.min(transferTotalBytes, bytesTransferred));
            if (safeBytes < transferBytes) return;
            transferBytes = safeBytes;
            if (safeBytes < transferTotalBytes
                    && safeBytes - transferLastPublishedBytes < 1024L * 1024L) return;
            transferLastPublishedBytes = safeBytes;
            Map<String, Object> update = new HashMap<>();
            update.put("bytesTransferred", transferBytes);
            update.put("updatedAt", ServerValue.TIMESTAMP);
            activeTransferRef.updateChildren(update);
        }

        void finishTransfer(String finalState) {
            if (activeTransferRef == null) return;
            String normalizedState = finalState == null ? "FAILED"
                    : finalState.trim().toUpperCase(java.util.Locale.ROOT);
            if ("COMPLETED".equals(normalizedState)) transferBytes = transferTotalBytes;
            Map<String, Object> record = transferRecord(normalizedState);
            record.put("updatedAt", ServerValue.TIMESTAMP);
            deviceStatusRef.child("lastTransfer").setValue(record);
            activeTransferRef.removeValue();
            activeTransferRef = null;
            transferName = "";
            transferDirection = "";
            transferBytes = 0L;
            transferTotalBytes = 0L;
            transferStartedAt = 0L;
            transferLastPublishedBytes = 0L;
            publishDeviceStatusSafe();
        }

        Map<String, Object> transferRecord(String state) {
            Map<String, Object> record = new HashMap<>();
            record.put("id", id);
            record.put("deviceId", deviceId);
            record.put("fileName", transferName);
            record.put("direction", transferDirection);
            record.put("state", state);
            record.put("bytesTransferred", transferBytes);
            record.put("totalBytes", transferTotalBytes);
            record.put("startedAt", transferStartedAt);
            record.put("updatedAt", ServerValue.TIMESTAMP);
            return record;
        }

        void begin(String offerType, String offerSdp) {
            ArrayList<PeerConnection.IceServer> iceServers = new ArrayList<>(configuredIceServers);
            if (iceServers.isEmpty()) iceServers.add(PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer());
            PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
            rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;

            pc = factory.createPeerConnection(rtcConfig, new PeerConnection.Observer() {
                @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
                @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                    ref.child("connectionState").setValue(state.toString());
                    Map<String, Object> telemetry = new HashMap<>();
                    telemetry.put("connectionState", state.toString());
                    telemetry.put("updatedAt", ServerValue.TIMESTAMP);
                    statusRef.updateChildren(telemetry);
                }
                @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState state) { }
                @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) { }
                @Override public void onIceConnectionReceivingChange(boolean receiving) { }
                @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
                @Override public void onIceCandidate(IceCandidate candidate) {
                    Map<String, Object> map = new HashMap<>();
                    map.put("sdpMid", candidate.sdpMid);
                    map.put("sdpMLineIndex", candidate.sdpMLineIndex);
                    map.put("candidate", candidate.sdp);
                    ref.child("hostCandidates").push().setValue(map);
                }
                @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
                @Override public void onAddStream(org.webrtc.MediaStream stream) { }
                @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
                @Override public void onDataChannel(DataChannel dataChannel) { attachDataChannel(dataChannel); }
                @Override public void onRenegotiationNeeded() { }
                @Override public void onAddTrack(org.webrtc.RtpReceiver receiver, org.webrtc.MediaStream[] streams) { }
                @Override public void onTrack(RtpTransceiver transceiver) {
                    if (!callSession || transceiver == null || transceiver.getReceiver() == null) return;
                    MediaStreamTrack remoteTrack = transceiver.getReceiver().track();
                    if (remoteTrack instanceof AudioTrack) ((AudioTrack) remoteTrack).setEnabled(true);
                }
            });

            if (pc == null) {
                sendError("Could not create a WebRTC connection.");
                close();
                return;
            }

            browserCandidatesListener = new ChildEventListener() {
                @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                    String candidate = snapshot.child("candidate").getValue(String.class);
                    String mid = snapshot.child("sdpMid").getValue(String.class);
                    Long index = snapshot.child("sdpMLineIndex").getValue(Long.class);
                    if (candidate != null && index != null && pc != null) {
                        IceCandidate iceCandidate = new IceCandidate(mid, index.intValue(), candidate);
                        synchronized (pendingCandidatesLock) {
                            if (remoteDescriptionReady) pc.addIceCandidate(iceCandidate);
                            else pendingBrowserCandidates.add(iceCandidate);
                        }
                    }
                }
                @Override public void onChildChanged(DataSnapshot s, String p) { }
                @Override public void onChildRemoved(DataSnapshot s) { }
                @Override public void onChildMoved(DataSnapshot s, String p) { }
                @Override public void onCancelled(DatabaseError e) { }
            };
            ref.child("browserCandidates").addChildEventListener(browserCandidatesListener);

            SessionDescription.Type sdpType;
            try { sdpType = SessionDescription.Type.fromCanonicalForm(offerType); }
            catch (Exception ex) { sendError("The browser sent an invalid WebRTC offer."); close(); return; }

            pc.setRemoteDescription(new SimpleSdpObserver() {
                @Override public void onSetSuccess() {
                    synchronized (pendingCandidatesLock) {
                        remoteDescriptionReady = true;
                        for (IceCandidate candidate : pendingBrowserCandidates) pc.addIceCandidate(candidate);
                        pendingBrowserCandidates.clear();
                    }
                    try {
                        if (callSession) prepareLocalCallMedia();
                        pc.createAnswer(new SimpleSdpObserver() {
                            @Override public void onCreateSuccess(SessionDescription answer) {
                                pc.setLocalDescription(new SimpleSdpObserver() {
                                    @Override public void onSetSuccess() {
                                        Map<String, Object> answerMap = new HashMap<>();
                                        answerMap.put("type", answer.type.canonicalForm());
                                        answerMap.put("sdp", answer.description);
                                        ref.child("answer").setValue(answerMap);
                                        ref.child("status").setValue(callSession ? "call-active" : "connected");
                                    }
                                    @Override public void onSetFailure(String error) { ref.child("error").setValue("Could not set the local WebRTC description: " + error); close(); }
                                }, answer);
                            }
                            @Override public void onCreateFailure(String error) { ref.child("error").setValue("Could not create a WebRTC answer: " + error); close(); }
                        }, new MediaConstraints());
                    } catch (Exception mediaError) {
                        ref.child("error").setValue(mediaError.getMessage() == null ? "Could not start camera or microphone." : mediaError.getMessage());
                        close();
                    }
                }
                @Override public void onSetFailure(String error) {
                    sendError("Could not accept the browser offer: " + error);
                    close();
                }
            }, new SessionDescription(sdpType, offerSdp));
        }

        void updateIceServers(List<PeerConnection.IceServer> servers) {
            if (pc == null || closed.get()) return;
            try {
                PeerConnection.RTCConfiguration updated = new PeerConnection.RTCConfiguration(new ArrayList<>(servers));
                updated.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
                pc.setConfiguration(updated);
            } catch (Exception error) {
                android.util.Log.w(TAG, "Could not refresh ICE configuration for an active peer.", error);
            }
        }

        void attachDataChannel(DataChannel dataChannel) {
            channel = dataChannel;
            channel.registerObserver(new DataChannel.Observer() {
                @Override public void onBufferedAmountChange(long previousAmount) { }
                @Override public void onStateChange() {
                    if (channel != null && channel.state() == DataChannel.State.OPEN) {
                        ref.child("status").setValue("connected");
                    }
                }
                @Override public void onMessage(DataChannel.Buffer buffer) {
                    byte[] bytes = new byte[buffer.data.remaining()];
                    buffer.data.get(bytes);
                    if (buffer.binary) {
                        byte[] copy = bytes;
                        io.execute(() -> receiveUploadChunk(copy));
                    } else {
                        String message = new String(bytes, StandardCharsets.UTF_8);
                        try {
                            JSONObject control = new JSONObject(message);
                            String type = control.optString("type");
                            if ("cancelTransfer".equals(type)) {
                                downloadCancelled.set(true);
                                synchronized (downloadAckLock) { downloadAckLock.notifyAll(); }
                            } else if ("downloadAck".equals(type)) {
                                long acknowledged = control.optLong("bytes", -1L);
                                synchronized (downloadAckLock) {
                                    if (acknowledged > downloadAckBytes) downloadAckBytes = acknowledged;
                                    downloadAckLock.notifyAll();
                                }
                                return;
                            }
                        } catch (Exception ignored) { }
                        io.execute(() -> handleControl(message));
                    }
                }
            });
        }

        void handleControl(String message) {
            try {
                JSONObject json = new JSONObject(message);
                String type = json.optString("type", "");
                if ("list".equals(type)) {
                    sendJson(files.list(json.optString("path", "")));
                } else if ("download".equals(type)) {
                    sendFile(json.optString("path", ""), Math.max(0L, json.optLong("offset", 0L)));
                } else if ("uploadStart".equals(type)) {
                    beginUpload(json);
                } else if ("uploadEnd".equals(type)) {
                    finishUpload();
                } else if ("cancelTransfer".equals(type)) {
                    cancelUpload();
                } else if ("notesList".equals(type)) {
                    sendNotesList();
                } else if ("notesRead".equals(type)) {
                    readNote(json.optString("id", ""));
                } else if ("notificationHistory".equals(type)) {
                    JSONObject response = new JSONObject();
                    response.put("type", "notificationHistoryResult");
                    boolean available = NotificationHistoryService.hasAccess(context);
                    response.put("available", available);
                    if (available) {
                        NotificationHistoryStore store = new NotificationHistoryStore(context);
                        try { response.put("items", store.latest(json.optInt("limit", 20))); }
                        finally { store.close(); }
                    } else response.put("items", new org.json.JSONArray());
                    sendJson(response);
                } else {
                    sendError("Unknown request.");
                }
            } catch (Exception ex) {
                sendError(ex.getMessage() == null ? "Request failed." : ex.getMessage());
            }
        }

        void sendNotesList() {
            NotesSnapshot snapshot = NotesAccessRegistry.currentSnapshot();
            DeviceStatusSnapshot.Report<java.util.List<NoteEntry>> report = snapshot.getNotes();
            JSONObject response = new JSONObject();
            try {
                response.put("type", "notesListResult");
                response.put("availability", report.getAvailability().name());
                response.put("available", report.hasValue());
                response.put("detail", report.getDetail());
                DeviceStatusSnapshot.Report<Integer> sources = snapshot.getSelectedSourceCount();
                response.put("sourceCount", sources.hasValue() ? sources.getValue() : JSONObject.NULL);
                org.json.JSONArray items = new org.json.JSONArray();
                if (report.hasValue()) {
                    for (NoteEntry note : report.getValue()) {
                        JSONObject item = new JSONObject();
                        item.put("id", note.getId());
                        item.put("title", note.getTitle());
                        item.put("mimeType", note.getMimeType());
                        item.put("sizeBytes", note.getSizeBytes());
                        item.put("modifiedAt", note.getModifiedAtMillis());
                        item.put("source", note.getSourceLabel());
                        items.put(item);
                    }
                }
                response.put("items", items);
                sendJson(response);
            } catch (Exception error) {
                sendNotesError(error.getMessage());
            }
            NotesAccessRegistry.refresh();
        }

        void readNote(String noteId) {
            if (noteId == null || !noteId.matches("[0-9a-f]{24}")) {
                sendNotesError("Invalid note reference.");
                return;
            }
            NotesAccessRegistry.readNote(noteId, Runnable::run, new NotesSource.ReadCallback() {
                @Override public void onRead(NoteEntry note, String text) {
                    try {
                        JSONObject response = new JSONObject();
                        response.put("type", "noteReadResult");
                        response.put("id", note.getId());
                        response.put("title", note.getTitle());
                        response.put("mimeType", note.getMimeType());
                        response.put("modifiedAt", note.getModifiedAtMillis());
                        response.put("source", note.getSourceLabel());
                        response.put("text", text);
                        sendJson(response);
                    } catch (Exception error) {
                        sendNotesError("Could not format the note response.");
                    }
                }

                @Override public void onError(String detail) {
                    sendNotesError(detail);
                }
            });
        }

        void sendNotesError(String detail) {
            try {
                JSONObject response = new JSONObject();
                response.put("type", "notesError");
                response.put("message", detail == null ? "Could not access Notes." : detail);
                sendJson(response);
            } catch (Exception ignored) { }
        }

        void sendFile(String path, long offset) {
            downloadCancelled.set(false);
            try {
                File file = files.resolve(path);
                if (!file.isFile() || !file.canRead()) throw new IllegalArgumentException("This file cannot be read.");
                long size = Math.max(0L, file.length());
                if (offset > size) throw new IllegalArgumentException("Resume position is beyond the end of the file.");
                JSONObject start = new JSONObject();
                start.put("type", "fileStart");
                start.put("name", file.getName() == null ? "download.bin" : file.getName());
                start.put("size", size);
                start.put("offset", offset);
                start.put("mimeType", FileTreeAccess.mimeTypeFor(file.getName()));
                sendJson(start);
                beginTransfer("DOWNLOAD", file.getName(), size, offset);

                long transferred = 0L;
                long lastAcknowledged = 0L;
                synchronized (downloadAckLock) { downloadAckBytes = 0L; }
                try (InputStream input = new FileInputStream(file)) {
                    skipFully(input, offset);
                    byte[] buffer = new byte[CHUNK_SIZE];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (downloadCancelled.get()) throw new IllegalStateException("Transfer cancelled.");
                        if (!sendBinary(buffer, count)) throw new IllegalStateException("Connection closed during file transfer.");
                        transferred += count;
                        updateTransferProgress(offset + transferred);
                        if (transferred - lastAcknowledged >= 1024L * 1024L) {
                            waitForDownloadAck(transferred);
                            lastAcknowledged = transferred;
                        }
                    }
                }
                JSONObject end = new JSONObject();
                end.put("type", "fileEnd");
                end.put("size", size);
                end.put("offset", offset);
                sendJson(end);
                finishTransfer("completed");
            } catch (Exception ex) {
                finishTransfer(downloadCancelled.get() ? "cancelled" : "failed");
                sendError(ex.getMessage() == null ? "File transfer failed." : ex.getMessage());
            }
        }

        void beginUpload(JSONObject json) {
            try {
                if (uploadStream != null) throw new IllegalStateException("Another upload is already in progress.");
                String name = json.optString("name", "upload.bin");
                String path = json.optString("path", "");
                String mime = json.optString("mimeType", "application/octet-stream");
                uploadExpected = json.optLong("size", -1L);
                if (uploadExpected < 0) throw new IllegalArgumentException("Invalid upload size.");
                uploadFile = files.createUpload(path, name, mime);
                uploadStream = new FileOutputStream(uploadFile, false);
                uploadWritten = 0;
                uploadAckSent = 0L;
                uploadFailed = false;
                beginTransfer("UPLOAD", uploadFile.getName(), uploadExpected, 0L);
                JSONObject response = new JSONObject();
                response.put("type", "uploadReady");
                response.put("name", uploadFile.getName());
                sendJson(response);
            } catch (Exception ex) {
                cancelUpload();
                sendError(ex.getMessage() == null ? "Could not start upload." : ex.getMessage());
            }
        }

        void receiveUploadChunk(byte[] bytes) {
            if (uploadStream == null || uploadFailed) return;
            try {
                if (uploadWritten + bytes.length > uploadExpected) throw new IllegalStateException("Upload exceeded the declared file size.");
                uploadStream.write(bytes);
                uploadWritten += bytes.length;
                updateTransferProgress(uploadWritten);
                if (uploadWritten - uploadAckSent >= 1024L * 1024L) {
                    JSONObject acknowledgement = new JSONObject();
                    acknowledgement.put("type", "uploadAck");
                    acknowledgement.put("bytes", uploadWritten);
                    sendJson(acknowledgement);
                    uploadAckSent = uploadWritten;
                }
            } catch (Exception ex) {
                uploadFailed = true;
                cancelUpload();
                sendError(ex.getMessage() == null ? "Upload write failed." : ex.getMessage());
            }
        }

        void finishUpload() {
            if (uploadStream == null || uploadFile == null) { sendError("No upload is active."); return; }
            try {
                uploadStream.flush();
                uploadStream.close();
                uploadStream = null;
                if (uploadWritten != uploadExpected) {
                    uploadFile.delete();
                    uploadFile = null;
                    finishTransfer("failed");
                    sendError("Upload was incomplete. The partial file was removed.");
                    return;
                }
                JSONObject response = new JSONObject();
                response.put("type", "uploadComplete");
                response.put("name", uploadFile.getName());
                response.put("size", uploadWritten);
                sendJson(response);
                finishTransfer("completed");
                uploadFile = null;
                uploadExpected = -1;
                uploadWritten = 0;
            } catch (Exception ex) {
                finishTransfer("failed");
                cancelUpload();
                sendError(ex.getMessage() == null ? "Could not finish upload." : ex.getMessage());
            }
        }

        void cancelUpload() {
            if (activeTransferRef != null) finishTransfer(uploadFailed ? "failed" : "cancelled");
            try { if (uploadStream != null) uploadStream.close(); } catch (Exception ignored) { }
            uploadStream = null;
            if (uploadFile != null && uploadFile.exists()) uploadFile.delete();
            uploadFile = null;
            uploadExpected = -1;
            uploadWritten = 0;
            uploadAckSent = 0L;
            uploadFailed = false;
        }

        void waitForDownloadAck(long targetBytes) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 60000L;
            synchronized (downloadAckLock) {
                while (downloadAckBytes < targetBytes && !downloadCancelled.get() &&
                        channel != null && channel.state() == DataChannel.State.OPEN) {
                    long remaining = deadline - System.currentTimeMillis();
                    if (remaining <= 0L) throw new IllegalStateException("The browser stopped accepting file data. Try the transfer again.");
                    downloadAckLock.wait(Math.min(remaining, 1000L));
                }
            }
            if (downloadCancelled.get()) throw new IllegalStateException("Transfer cancelled.");
            if (channel == null || channel.state() != DataChannel.State.OPEN) throw new IllegalStateException("Connection closed during file transfer.");
        }

        boolean sendBinary(byte[] source, int count) throws InterruptedException {
            while (channel != null && channel.state() == DataChannel.State.OPEN && channel.bufferedAmount() > MAX_BUFFERED_BYTES) {
                Thread.sleep(15);
            }
            if (channel == null || channel.state() != DataChannel.State.OPEN) return false;
            ByteBuffer bytes = ByteBuffer.allocate(count);
            bytes.put(source, 0, count);
            bytes.flip();
            return channel.send(new DataChannel.Buffer(bytes, true));
        }

        void sendJson(JSONObject object) {
            DataChannel dc = channel;
            if (dc == null || dc.state() != DataChannel.State.OPEN) return;
            byte[] bytes = object.toString().getBytes(StandardCharsets.UTF_8);
            dc.send(new DataChannel.Buffer(ByteBuffer.wrap(bytes), false));
        }

        void sendError(String message) {
            String safeMessage = message == null ? "Unexpected error." : message;
            try {
                JSONObject error = new JSONObject();
                error.put("type", "error");
                error.put("message", safeMessage);
                if (callSession) ref.child("error").setValue(safeMessage);
                else sendJson(error);
            } catch (Exception ignored) { }
        }

        void prepareLocalCallMedia() throws Exception {
            if (!FirebaseRuntime.isCallStandbyEnabled(context)) throw new IllegalStateException("Call standby expired. Enable it again on the tablet.");
            if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                throw new SecurityException("Camera and microphone permissions are no longer granted.");
            }

            audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                previousAudioMode = audioManager.getMode();
                previousSpeakerphone = audioManager.isSpeakerphoneOn();
                audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
                audioManager.setSpeakerphoneOn(true);
            }

            localAudioSource = factory.createAudioSource(new MediaConstraints());
            localAudioTrack = factory.createAudioTrack("homehost-tablet-audio", localAudioSource);
            localAudioTrack.setEnabled(true);
            pc.addTrack(localAudioTrack, java.util.Collections.singletonList("homehost-call"));

            CameraEnumerator enumerator = Camera2Enumerator.isSupported(context)
                    ? new Camera2Enumerator(context) : new Camera1Enumerator(false);
            String selectedCamera = null;
            for (String name : enumerator.getDeviceNames()) {
                if (enumerator.isFrontFacing(name)) { selectedCamera = name; break; }
                if (selectedCamera == null) selectedCamera = name;
            }
            if (selectedCamera == null) throw new IllegalStateException("No camera was found on the tablet.");
            org.webrtc.VideoCapturer capturer = enumerator.createCapturer(selectedCamera, null);
            if (!(capturer instanceof CameraVideoCapturer)) throw new IllegalStateException("The selected camera could not be started.");
            cameraCapturer = (CameraVideoCapturer) capturer;
            surfaceTextureHelper = SurfaceTextureHelper.create("HomeHostCameraCapture", null);
            if (surfaceTextureHelper == null) throw new IllegalStateException("Could not initialise the camera capture thread.");
            localVideoSource = factory.createVideoSource(false);
            cameraCapturer.initialize(surfaceTextureHelper, context, localVideoSource.getCapturerObserver());
            cameraCapturer.startCapture(640, 480, 15);
            localVideoTrack = factory.createVideoTrack("homehost-tablet-camera", localVideoSource);
            localVideoTrack.setEnabled(true);
            pc.addTrack(localVideoTrack, java.util.Collections.singletonList("homehost-call"));
        }

        void close() {
            if (!closed.compareAndSet(false, true)) return;
            try {
                if (browserCandidatesListener != null) ref.child("browserCandidates").removeEventListener(browserCandidatesListener);
                finishTransfer("interrupted");
                cancelUpload();
                if (cameraCapturer != null) {
                    try { cameraCapturer.stopCapture(); } catch (Exception ignored) { }
                    try { cameraCapturer.dispose(); } catch (Exception ignored) { }
                    cameraCapturer = null;
                }
                if (localVideoTrack != null) { localVideoTrack.dispose(); localVideoTrack = null; }
                if (localVideoSource != null) { localVideoSource.dispose(); localVideoSource = null; }
                if (surfaceTextureHelper != null) { surfaceTextureHelper.dispose(); surfaceTextureHelper = null; }
                if (localAudioTrack != null) { localAudioTrack.setEnabled(false); localAudioTrack.dispose(); localAudioTrack = null; }
                if (localAudioSource != null) { localAudioSource.dispose(); localAudioSource = null; }
                if (audioManager != null) {
                    audioManager.setSpeakerphoneOn(previousSpeakerphone);
                    audioManager.setMode(previousAudioMode);
                    audioManager = null;
                }
                if (channel != null) { channel.unregisterObserver(); channel.close(); channel.dispose(); channel = null; }
                if (pc != null) { pc.close(); pc.dispose(); pc = null; }
                ref.child("status").setValue("closed");
            } catch (Exception ex) { android.util.Log.w(TAG, "Peer cleanup failed", ex); }
            if (callSession) callActive.set(false);
            statusRef.removeValue();
            peers.remove(id);
            publishDeviceStatusSafe();
            io.shutdownNow();
        }
    }

    private static void skipFully(InputStream input, long bytes) throws Exception {
        long remaining = bytes;
        while (remaining > 0) {
            long skipped = input.skip(remaining);
            if (skipped <= 0) {
                if (input.read() == -1) throw new IllegalStateException("Could not seek to the requested file position.");
                skipped = 1;
            }
            remaining -= skipped;
        }
    }

    private abstract static class SimpleSdpObserver implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onSetSuccess() { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
