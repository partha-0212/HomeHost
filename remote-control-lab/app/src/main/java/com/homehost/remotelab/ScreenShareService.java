package com.homehost.remotelab;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaCodec;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.os.IBinder;
import android.util.DisplayMetrics;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;
import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.ScreenCapturerAndroid;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Screen owner. The user starts this service only after Android's screen-capture consent. */
public final class ScreenShareService extends Service {
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";
    public static final String EXTRA_UID = "uid";
    public static final String EXTRA_DEVICE_ID = "device_id";
    private static final String CHANNEL_ID = "remote_control_lab_screen_share";
    private static final int NOTIFICATION_ID = 7201;
    private static final String TAG = "RemoteLabHost";

    private volatile boolean running;
    private volatile boolean destroyed;
    private String uid, deviceId;
    private DatabaseReference deviceRef, sessionsRef, connectedRef;
    private ChildEventListener sessionsListener;
    private ValueEventListener connectedListener;
    private PeerConnectionFactory factory;
    private EglBase eglBase;
    private ScreenCapturerAndroid capturer;
    private SurfaceTextureHelper textureHelper;
    private VideoSource videoSource;
    private VideoTrack screenTrack;
    private int screenWidth, screenHeight, inputWidth, inputHeight;
    private final Map<String, HostPeer> peers = new ConcurrentHashMap<>();
    private volatile List<PeerConnection.IceServer> activeIceServers;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("STOP".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        try {
            uid = intent.getStringExtra(EXTRA_UID);
            deviceId = intent.getStringExtra(EXTRA_DEVICE_ID);
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent permissionData = Build.VERSION.SDK_INT >= 33
                    ? intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class)
                    : intent.getParcelableExtra(EXTRA_RESULT_DATA);
            if (uid == null || deviceId == null || permissionData == null) {
                throw new IllegalStateException("Screen-capture approval or device identity is missing.");
            }
            startForegroundNow();
            TurnConfig.load(this, (servers, relayStatus) -> {
                if (destroyed) return;
                try {
                    activeIceServers = servers;
                    startCapture(resultCode, permissionData);
                    registerPresence();
                    listenForControllers();
                    running = true;
                    attachPresenceConnectionListener();
                    publishServicePresence();
                    if (deviceRef != null) deviceRef.child("networkStatus").setValue(relayStatus);
                    android.util.Log.i(TAG, relayStatus);
                } catch (Exception error) {
                    android.util.Log.e(TAG, "Could not initialise screen sharing.", error);
                    stopSelf();
                }
            });
            return START_NOT_STICKY;
        } catch (Exception error) {
            android.util.Log.e(TAG, "Could not start screen sharing.", error);
            stopSelf();
            return START_NOT_STICKY;
        }
    }

    private void startForegroundNow() {
        Intent stop = new Intent(this, ScreenShareService.class).setAction("STOP");
        PendingIntent stopPending = PendingIntent.getService(this, 7202, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("Remote Control Lab is sharing")
                .setContentText("Your screen is available to an authenticated controller.")
                .setOngoing(true)
                .addAction(android.R.drawable.ic_media_pause, "Stop sharing", stopPending)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void startCapture(int resultCode, Intent permissionData) throws Exception {
        initialiseRtc();
        DisplayMetrics metrics = new DisplayMetrics();
        android.view.WindowManager windowManager = getSystemService(android.view.WindowManager.class);
        if (windowManager != null) {
            windowManager.getDefaultDisplay().getRealMetrics(metrics);
        } else {
            metrics.setTo(getResources().getDisplayMetrics());
        }
        int w = Math.max(1, metrics.widthPixels);
        int h = Math.max(1, metrics.heightPixels);
        inputWidth = w;
        inputHeight = h;
        // Galaxy M06 is 720 x 1600. Cap the long edge at 1280 to keep H.264
        // encode cost and mobile-data use down while preserving full-screen aspect.
        float scale = Math.min(1f, 1280f / Math.max(w, h));
        screenWidth = even((int) (w * scale));
        screenHeight = even((int) (h * scale));

        MediaProjection.Callback callback = new MediaProjection.Callback() {
            @Override public void onStop() {
                android.util.Log.i(TAG, "Android stopped the MediaProjection.");
                stopSelf();
            }
        };
        capturer = new ScreenCapturerAndroid(permissionData, callback);
        videoSource = factory.createVideoSource(true);
        textureHelper = SurfaceTextureHelper.create("RemoteLab-ScreenCapture", eglBase.getEglBaseContext());
        capturer.initialize(textureHelper, getApplicationContext(), videoSource.getCapturerObserver());
        capturer.startCapture(screenWidth, screenHeight, 18);
        screenTrack = factory.createVideoTrack("remote-screen", videoSource);
        screenTrack.setEnabled(true);
    }

    private int even(int value) { return Math.max(2, value & ~1); }

    private void initialiseRtc() {
        RemoteLabRtcRuntime.initialize(getApplicationContext());
        eglBase = EglBase.create();
        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();
        factory = PeerConnectionFactory.builder()
                .setOptions(options)
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(eglBase.getEglBaseContext(), true, true))
                .createPeerConnectionFactory();
    }

    private List<PeerConnection.IceServer> iceServers() {
        return activeIceServers == null ? TurnConfig.stunOnlyServers() : activeIceServers;
    }

    private void registerPresence() {
        DatabaseReference base = RemoteLabFirebase.deviceRef(this, uid, deviceId).getParent();
        deviceRef = RemoteLabFirebase.deviceRef(this, uid, deviceId);
        sessionsRef = deviceRef.child("sessions");
        Map<String, Object> data = RemoteLabFirebase.devicePresence(this, true);
        data.put("sharing", true);
        data.put("screenWidth", screenWidth);
        data.put("screenHeight", screenHeight);
        data.put("sharingStartedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        deviceRef.updateChildren(data);
        deviceRef.onDisconnect().updateChildren(disconnectedPresence());
    }

    private void attachPresenceConnectionListener() {
        if (connectedListener != null) return;
        connectedRef = RemoteLabFirebase.database(this).getReference(".info/connected");
        connectedListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                if (Boolean.TRUE.equals(snapshot.getValue(Boolean.class))) {
                    publishServicePresence();
                }
            }

            @Override public void onCancelled(DatabaseError error) {
                android.util.Log.w(TAG, "Presence connection listener cancelled: " + error.getMessage());
            }
        };
        connectedRef.addValueEventListener(connectedListener);
    }

    private void publishServicePresence() {
        DatabaseReference currentDevice = deviceRef;
        if (currentDevice == null || uid == null || deviceId == null) return;
        currentDevice.onDisconnect().updateChildren(disconnectedPresence());
        Map<String, Object> presence = new HashMap<>();
        presence.put("online", true);
        presence.put("sharing", running);
        presence.put("screenWidth", screenWidth);
        presence.put("screenHeight", screenHeight);
        presence.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        currentDevice.updateChildren(presence);
    }

    private void detachPresenceConnectionListener() {
        if (connectedRef != null && connectedListener != null) {
            connectedRef.removeEventListener(connectedListener);
        }
        connectedRef = null;
        connectedListener = null;
    }

    private Map<String, Object> disconnectedPresence() {
        Map<String, Object> values = new HashMap<>();
        values.put("online", false);
        values.put("hostAvailable", false);
        values.put("sharing", false);
        return values;
    }

    private void listenForControllers() {
        sessionsListener = new ChildEventListener() {
            @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                acceptController(snapshot);
            }
            @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) {
                acceptController(snapshot);
            }
            @Override public void onChildRemoved(DataSnapshot snapshot) {
                HostPeer peer = peers.remove(snapshot.getKey());
                if (peer != null) peer.close();
            }
            @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onCancelled(DatabaseError error) {
                android.util.Log.e(TAG, "Signalling listener cancelled: " + error.getMessage());
            }
        };
        sessionsRef.addChildEventListener(sessionsListener);
    }

    private void acceptController(DataSnapshot session) {
        if (!running && deviceRef == null) return;
        // The data-only feasibility probe owns its own lightweight PeerConnection. Never
        // attach its offer to the capture service's screen/video peer.
        if (RemoteLabProbeProtocol.isDataOnlyMode(
                session.child("mode").getValue(String.class))) return;
        String sessionId = session.getKey();
        if (sessionId == null || peers.containsKey(sessionId)) return;
        String sessionState = session.child("state").getValue(String.class);
        if ("closed".equalsIgnoreCase(sessionState) ||
                "denied".equalsIgnoreCase(sessionState) ||
                "expired".equalsIgnoreCase(sessionState) ||
                "busy".equalsIgnoreCase(sessionState)) return;

        Boolean approved = session.child("approved").getValue(Boolean.class);
        String requesterDeviceId = session.child("requesterDeviceId").getValue(String.class);
        String offerSdp = session.child("offer").child("sdp").getValue(String.class);
        // Do not reject or mark a request busy until the owner has approved it.
        // The controller creates the request before the target receives the prompt.
        if (!Boolean.TRUE.equals(approved) || requesterDeviceId == null) return;
        if (peers.size() >= 1) {
            session.getRef().child("state").setValue("busy");
            return;
        }
        // The offer is written only after owner approval; wait for the next child change.
        if (offerSdp == null) return;
        HostPeer hostPeer = new HostPeer(sessionId, session.getRef());
        peers.put(sessionId, hostPeer);
        hostPeer.start(offerSdp);
    }

    private final class HostPeer {
        final String sessionId;
        final DatabaseReference sessionRef;
        final DatabaseReference localCandidatesRef;
        final List<IceCandidate> pendingCandidates = new ArrayList<>();
        PeerConnection peer;
        DataChannel inputChannel;
        ChildEventListener remoteCandidatesListener;
        boolean remoteDescriptionSet;
        boolean closed;

        HostPeer(String id, DatabaseReference ref) {
            sessionId = id;
            sessionRef = ref;
            localCandidatesRef = ref.child("hostCandidates");
        }

        void start(String offerSdp) {
            PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers());
            config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
            config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
            peer = factory.createPeerConnection(config, new PeerConnection.Observer() {
                @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
                @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                    sessionRef.child("state").setValue(state.toString());
                    if (state == PeerConnection.IceConnectionState.FAILED ||
                            state == PeerConnection.IceConnectionState.CLOSED) {
                        close();
                    }
                }
                @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState state) { }
                @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) {
                    sessionRef.child("peerState").setValue(state.toString());
                }
                @Override public void onIceConnectionReceivingChange(boolean receiving) { }
                @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
                @Override public void onIceCandidate(IceCandidate candidate) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("sdpMid", candidate.sdpMid);
                    item.put("sdpMLineIndex", candidate.sdpMLineIndex);
                    item.put("candidate", candidate.sdp);
                    localCandidatesRef.push().setValue(item);
                }
                @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
                @Override public void onAddStream(org.webrtc.MediaStream stream) { }
                @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
                @Override public void onDataChannel(DataChannel channel) {
                    inputChannel = channel;
                    inputChannel.registerObserver(new DataChannel.Observer() {
                        @Override public void onBufferedAmountChange(long amount) { }
                        @Override public void onStateChange() { }
                        @Override public void onMessage(DataChannel.Buffer buffer) {
                            if (buffer.binary || buffer.data.remaining() > 4096) return;
                            byte[] bytes = new byte[buffer.data.remaining()];
                            buffer.data.get(bytes);
                            handleRemoteInput(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                        }
                    });
                }
                @Override public void onRenegotiationNeeded() { }
                @Override public void onAddTrack(RtpReceiver receiver, org.webrtc.MediaStream[] streams) { }
                @Override public void onTrack(org.webrtc.RtpTransceiver transceiver) { }
            });
            if (peer == null) {
                sessionRef.child("state").setValue("error_peer_creation");
                close();
                return;
            }
            peer.addTrack(screenTrack, Collections.singletonList("screen-stream"));
            observeRemoteCandidates();
            SessionDescription offer = new SessionDescription(SessionDescription.Type.OFFER, offerSdp);
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionSet = true;
                    for (IceCandidate candidate : new ArrayList<>(pendingCandidates)) peer.addIceCandidate(candidate);
                    pendingCandidates.clear();
                    peer.createAnswer(new SdpObserverAdapter() {
                        @Override public void onCreateSuccess(SessionDescription answer) {
                            peer.setLocalDescription(new SdpObserverAdapter() {
                                @Override public void onSetSuccess() {
                                    Map<String, Object> value = new HashMap<>();
                                    value.put("type", "answer");
                                    value.put("sdp", answer.description);
                                    sessionRef.child("answer").setValue(value);
                                    sessionRef.child("state").setValue("answer_sent");
                                }
                                @Override public void onSetFailure(String error) {
                                    sessionRef.child("state").setValue("answer_set_failed");
                                    close();
                                }
                            }, answer);
                        }
                        @Override public void onCreateFailure(String error) {
                            sessionRef.child("state").setValue("answer_failed");
                            close();
                        }
                    }, new MediaConstraints());
                }
                @Override public void onSetFailure(String error) {
                    sessionRef.child("state").setValue("offer_rejected:" + error);
                    close();
                }
            }, offer);
        }

        void observeRemoteCandidates() {
            remoteCandidatesListener = new ChildEventListener() {
                @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                    String mid = snapshot.child("sdpMid").getValue(String.class);
                    String sdp = snapshot.child("candidate").getValue(String.class);
                    Long line = snapshot.child("sdpMLineIndex").getValue(Long.class);
                    if (mid == null || sdp == null || line == null) return;
                    IceCandidate candidate = new IceCandidate(mid, line.intValue(), sdp);
                    if (remoteDescriptionSet) peer.addIceCandidate(candidate);
                    else pendingCandidates.add(candidate);
                }
                @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) { }
                @Override public void onChildRemoved(DataSnapshot snapshot) { }
                @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
                @Override public void onCancelled(DatabaseError error) { }
            };
            sessionRef.child("controllerCandidates").addChildEventListener(remoteCandidatesListener);
        }

        void handleRemoteInput(String message) {
            try {
                org.json.JSONObject json = new org.json.JSONObject(message);
                String op = json.optString("op", "");
                float x1 = (float) json.optDouble("x1", .5);
                float y1 = (float) json.optDouble("y1", .5);
                float x2 = (float) json.optDouble("x2", x1);
                float y2 = (float) json.optDouble("y2", y1);
                boolean accepted = false;
                if ("tap".equals(op)) {
                    accepted = RemoteInputAccessibilityService.tap(x1, y1, inputWidth, inputHeight);
                } else if ("longPress".equals(op)) {
                    accepted = RemoteInputAccessibilityService.longPress(x1, y1, inputWidth, inputHeight);
                } else if ("swipe".equals(op)) {
                    accepted = RemoteInputAccessibilityService.swipe(x1, y1, x2, y2, inputWidth, inputHeight);
                } else if ("key".equals(op) && "back".equals(json.optString("key"))) {
                    accepted = RemoteInputAccessibilityService.pressBack();
                } else {
                    return;
                }
                sendInputResult(op, accepted);
            } catch (Exception error) {
                android.util.Log.w(TAG, "Invalid remote input command.", error);
            }
        }

        void sendInputResult(String operation, boolean accepted) {
            try {
                org.json.JSONObject result = new org.json.JSONObject();
                result.put("input", operation);
                result.put("accepted", accepted);
                byte[] bytes = result.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (inputChannel != null && inputChannel.state() == DataChannel.State.OPEN) {
                    inputChannel.send(new DataChannel.Buffer(java.nio.ByteBuffer.wrap(bytes), false));
                }
            } catch (Exception ignored) { }
        }

        void close() {
            if (closed) return;
            closed = true;
            if (remoteCandidatesListener != null) {
                sessionRef.child("controllerCandidates").removeEventListener(remoteCandidatesListener);
            }
            if (inputChannel != null) {
                try { inputChannel.unregisterObserver(); inputChannel.dispose(); } catch (Exception ignored) { }
                inputChannel = null;
            }
            if (peer != null) {
                try { peer.close(); peer.dispose(); } catch (Exception ignored) { }
                peer = null;
            }
            sessionRef.child("state").setValue("closed");
            // Closed state is checked by acceptController(), so late ICE child updates cannot
            // revive this session. Removing it from the active map permits a fresh reconnect.
            peers.remove(sessionId, this);

            // A projection must not keep running after the last controller leaves. Ending
            // the foreground service releases MediaProjection and encoder resources; a later
            // session will go through the owner's fresh Android screen-capture consent flow.
            if (!destroyed && peers.isEmpty()) {
                android.util.Log.i(TAG, "Last controller disconnected; stopping screen capture.");
                if (deviceRef != null) {
                    deviceRef.child("sharing").setValue(false);
                    deviceRef.child("updatedAt").setValue(
                            com.google.firebase.database.ServerValue.TIMESTAMP);
                }
                stopSelf();
            }
        }
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onSetSuccess() { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }


    @Override public void onDestroy() {
        destroyed = true;
        running = false;
        detachPresenceConnectionListener();
        if (sessionsRef != null && sessionsListener != null) sessionsRef.removeEventListener(sessionsListener);
        for (HostPeer peer : new ArrayList<>(peers.values())) peer.close();
        peers.clear();

        if (capturer != null) {
            try { capturer.stopCapture(); } catch (Exception ignored) { }
            try { capturer.dispose(); } catch (Exception ignored) { }
            capturer = null;
        }
        if (screenTrack != null) { screenTrack.dispose(); screenTrack = null; }
        if (videoSource != null) { videoSource.dispose(); videoSource = null; }
        if (textureHelper != null) { textureHelper.dispose(); textureHelper = null; }
        if (factory != null) { factory.dispose(); factory = null; }
        if (eglBase != null) { eglBase.release(); eglBase = null; }
        if (deviceRef != null) {
            Map<String, Object> state = new HashMap<>();
            state.put("sharing", false);
            state.put("updatedAt", com.google.firebase.database.ServerValue.TIMESTAMP);
            deviceRef.updateChildren(state);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Remote screen sharing", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Visible while this device is sharing its screen.");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
