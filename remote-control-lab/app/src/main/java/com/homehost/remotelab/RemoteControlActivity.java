package com.homehost.remotelab;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoTrack;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Full-display mirror controller: the screen itself receives touch, with only Back/Disconnect below. */
public final class RemoteControlActivity extends Activity {
    private String uid, targetDeviceId, sessionId;
    private DatabaseReference sessionRef;
    private PeerConnectionFactory factory;
    private EglBase eglBase;
    private PeerConnection peer;
    private DataChannel inputChannel;
    private SurfaceViewRenderer videoView;
    private TextView status;
    private TextView connectingOverlay;
    private String targetName;
    private VideoTrack remoteVideoTrack;
    private float downX, downY;
    private long downTime;
    private int sourceWidth = 720, sourceHeight = 1600;
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();
    private boolean remoteDescriptionSet;
    private boolean connectionStarted;
    private ChildEventListener hostCandidatesListener;
    private ValueEventListener answerListener;
    private ValueEventListener stateListener;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = getIntent().getStringExtra("uid");
        targetDeviceId = getIntent().getStringExtra("target_device_id");
        targetName = getIntent().getStringExtra("target_name");
        sessionId = getIntent().getStringExtra("session_id");
        sourceWidth = getIntent().getIntExtra("screen_width", 720);
        sourceHeight = getIntent().getIntExtra("screen_height", 1600);
        if (uid == null || targetDeviceId == null || sessionId == null) {
            finish();
            return;
        }
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        buildUi();
        enterImmersiveMode();
        connect();
    }

    private void enterImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enterImmersiveMode();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        FrameLayout videoFrame = new FrameLayout(this);
        videoFrame.setBackgroundColor(Color.BLACK);
        videoView = new SurfaceViewRenderer(this);
        videoFrame.addView(videoView, new FrameLayout.LayoutParams(-1, -1));

        connectingOverlay = new TextView(this);
        String displayName = targetName == null || targetName.trim().isEmpty()
                ? "the other phone" : targetName;
        connectingOverlay.setText("CONNECTING TO " + displayName.toUpperCase(java.util.Locale.US)
                + "\n\nThe live screen will appear here.\n\nOnce it says LIVE, touch the picture to control that phone.");
        connectingOverlay.setTextColor(0xffe8eef5);
        connectingOverlay.setTextSize(16);
        connectingOverlay.setGravity(Gravity.CENTER);
        connectingOverlay.setPadding(dp(28), dp(24), dp(28), dp(24));
        connectingOverlay.setBackgroundColor(0xdd080d13);
        FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(-1, -1);
        videoFrame.addView(connectingOverlay, overlayParams);
        root.addView(videoFrame, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setBackgroundColor(0xff111820);
        dock.setPadding(dp(8), dp(5), dp(8), dp(5));

        LinearLayout statusGroup = new LinearLayout(this);
        statusGroup.setOrientation(LinearLayout.VERTICAL);
        status = new TextView(this);
        status.setText("Starting secure connection…");
        status.setTextSize(12);
        status.setTypeface(null, android.graphics.Typeface.BOLD);
        status.setTextColor(0xffffcb74);
        status.setMaxLines(2);
        statusGroup.addView(status);
        TextView gestureHint = new TextView(this);
        gestureHint.setText("LIVE SCREEN: tap · swipe · press and hold");
        gestureHint.setTextSize(10);
        gestureHint.setTextColor(0xffaab9c8);
        statusGroup.addView(gestureHint);
        dock.addView(statusGroup, new LinearLayout.LayoutParams(0, -2, 1f));

        Button back = button("BACK");
        back.setOnClickListener(v -> sendKey("back"));
        dock.addView(back, new LinearLayout.LayoutParams(dp(70), dp(46)));

        Button disconnect = button("DISCONNECT");
        disconnect.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams disconnectParams = new LinearLayout.LayoutParams(dp(105), dp(46));
        disconnectParams.leftMargin = dp(5);
        dock.addView(disconnect, disconnectParams);

        root.addView(dock, new LinearLayout.LayoutParams(-1, dp(62)));
        setContentView(root);
        videoView.setOnTouchListener((view, event) -> handleVideoTouch(event));
    }

    private void connect() {
        try {
            sessionRef = RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                    .child("sessions").child(sessionId);
            sessionRef.onDisconnect().removeValue();
            listenForHostSignals();
            attachHostListeners();
            stateListener = new ValueEventListener() {
                @Override public void onDataChange(DataSnapshot snapshot) {
                    String value = snapshot.getValue(String.class);
                    if (value == null) return;
                    if ("approved".equalsIgnoreCase(value)) {
                        beginApprovedConnection();
                    } else if ("denied".equalsIgnoreCase(value) ||
                            "expired".equalsIgnoreCase(value)) {
                        setStatus("Access was not approved on the other phone.", false);
                    } else if ("host_unavailable".equalsIgnoreCase(value)) {
                        setStatus("The other phone is no longer available. Ask its owner to enable Host Mode.", false);
                    } else if ("busy".equalsIgnoreCase(value)) {
                        setStatus("The other phone is already controlling another session.", false);
                    } else if ("closed".equalsIgnoreCase(value)) {
                        setStatus("The other phone ended the session.", false);
                    } else if (value.toLowerCase(java.util.Locale.US).contains("failed") ||
                            value.toLowerCase(java.util.Locale.US).contains("error")) {
                        setStatus("Connection: " + value, false);
                    }
                }
                @Override public void onCancelled(DatabaseError error) {
                    setStatus("Session status unavailable: " + error.getMessage(), false);
                }
            };
            sessionRef.child("state").addValueEventListener(stateListener);
            setStatus("Request sent · waiting for the other person to approve…", false);
        } catch (Exception error) {
            setStatus("Could not send access request: " + error.getMessage(), false);
        }
    }

    private void beginApprovedConnection() {
        if (connectionStarted || isFinishing() || sessionRef == null) return;
        connectionStarted = true;
        setStatus("Access approved · preparing secure connection…", false);
        TurnConfig.load(this, (iceServers, relayStatus) -> {
            if (isFinishing() || isDestroyed()) return;
            setStatus(relayStatus + " · connecting…", false);
            startPeerConnection(iceServers);
        });
    }

    private void startPeerConnection(List<PeerConnection.IceServer> iceServers) {
        try {
            initialiseRtc();
            videoView.init(eglBase.getEglBaseContext(), null);
            videoView.setEnableHardwareScaler(true);
            videoView.setScalingType(org.webrtc.RendererCommon.ScalingType.SCALE_ASPECT_FIT);

            PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers);
            config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
            config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
            peer = factory.createPeerConnection(config, observer());
            if (peer == null) throw new IllegalStateException("Could not create WebRTC connection.");

            peer.addTransceiver(org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    new org.webrtc.RtpTransceiver.RtpTransceiverInit(
                            org.webrtc.RtpTransceiver.RtpTransceiverDirection.RECV_ONLY));
            DataChannel.Init init = new DataChannel.Init();
            init.ordered = true;
            inputChannel = peer.createDataChannel("remote-input-v1", init);
            inputChannel.registerObserver(new DataChannel.Observer() {
                @Override public void onBufferedAmountChange(long amount) { }
                @Override public void onStateChange() {
                    if (inputChannel != null && inputChannel.state() == DataChannel.State.OPEN) {
                        runOnUiThread(() -> setStatus("Connected · touch the screen to control the phone.", true));
                    }
                }
                @Override public void onMessage(DataChannel.Buffer buffer) {
                    if (buffer.binary) return;
                    byte[] bytes = new byte[buffer.data.remaining()];
                    buffer.data.get(bytes);
                    String message = new String(bytes, StandardCharsets.UTF_8);
                    runOnUiThread(() -> setStatus(message, true));
                }
            });

            peer.createOffer(new SdpObserverAdapter() {
                @Override public void onCreateSuccess(SessionDescription offer) {
                    peer.setLocalDescription(new SdpObserverAdapter() {
                        @Override public void onSetSuccess() { publishOffer(offer); }
                        @Override public void onSetFailure(String error) {
                            setStatus("Could not prepare connection: " + error, false);
                        }
                    }, offer);
                }
                @Override public void onCreateFailure(String error) {
                    setStatus("Could not create connection offer: " + error, false);
                }
            }, new MediaConstraints());
        } catch (Exception error) {
            setStatus("Connection setup failed: " + error.getMessage(), false);
        }
    }

    private void initialiseRtc() {
        RemoteLabRtcRuntime.initialize(getApplicationContext());
        eglBase = EglBase.create();
        factory = PeerConnectionFactory.builder()
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(eglBase.getEglBaseContext()))
                .createPeerConnectionFactory();
    }

    private PeerConnection.Observer observer() {
        return new PeerConnection.Observer() {
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                String detail = state == PeerConnection.IceConnectionState.FAILED
                        ? "ICE FAILED · check TURN setup on both phones, API quota and network access"
                        : "ICE: " + state;
                boolean connected = state == PeerConnection.IceConnectionState.CONNECTED ||
                        state == PeerConnection.IceConnectionState.COMPLETED;
                runOnUiThread(() -> setStatus(detail, connected));
            }
            @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState state) { }
            @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) {
                runOnUiThread(() -> setStatus("Connection: " + state,
                        state == PeerConnection.PeerConnectionState.CONNECTED));
            }
            @Override public void onIceConnectionReceivingChange(boolean receiving) { }
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
            @Override public void onIceCandidate(IceCandidate candidate) {
                DatabaseReference item = sessionRef.child("controllerCandidates").push();
                Map<String, Object> data = new HashMap<>();
                data.put("sdpMid", candidate.sdpMid);
                data.put("sdpMLineIndex", candidate.sdpMLineIndex);
                data.put("candidate", candidate.sdp);
                item.setValue(data);
            }
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
            @Override public void onAddStream(org.webrtc.MediaStream stream) { }
            @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
            @Override public void onDataChannel(DataChannel channel) { }
            @Override public void onRenegotiationNeeded() { }
            @Override public void onAddTrack(org.webrtc.RtpReceiver receiver, org.webrtc.MediaStream[] streams) { }
            @Override public void onTrack(org.webrtc.RtpTransceiver transceiver) {
                if (transceiver == null || transceiver.getReceiver() == null ||
                        !(transceiver.getReceiver().track() instanceof VideoTrack)) return;
                VideoTrack track = (VideoTrack) transceiver.getReceiver().track();
                runOnUiThread(() -> {
                    if (remoteVideoTrack != null) remoteVideoTrack.removeSink(videoView);
                    remoteVideoTrack = track;
                    remoteVideoTrack.addSink(videoView);
                    if (connectingOverlay != null) connectingOverlay.setVisibility(View.GONE);
                    setStatus("LIVE · touch the screen to control.", true);
                });
            }
        };
    }

    private void publishOffer(SessionDescription offer) {
        Map<String, Object> value = new HashMap<>();
        value.put("controllerDeviceId", RemoteLabFirebase.deviceId(this));
        value.put("offer", descriptionMap(offer));
        value.put("state", "offer_created");
        value.put("createdAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        sessionRef.updateChildren(value)
                .addOnSuccessListener(unused -> setStatus("Waiting for the target phone…", false))
                .addOnFailureListener(error -> setStatus("Firebase signalling failed: " + error.getMessage(), false));
    }

    private Map<String, Object> descriptionMap(SessionDescription description) {
        Map<String, Object> result = new HashMap<>();
        result.put("type", description.type.canonicalForm());
        result.put("sdp", description.description);
        return result;
    }

    private void listenForHostSignals() {
        hostCandidatesListener = new ChildEventListener() {
            @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                String mid = snapshot.child("sdpMid").getValue(String.class);
                String sdp = snapshot.child("candidate").getValue(String.class);
                Long line = snapshot.child("sdpMLineIndex").getValue(Long.class);
                if (mid == null || sdp == null || line == null || peer == null) {
                    if (mid == null || sdp == null || line == null) return;
                }
                IceCandidate candidate = new IceCandidate(mid, line.intValue(), sdp);
                if (peer != null && remoteDescriptionSet) peer.addIceCandidate(candidate);
                else pendingCandidates.add(candidate);
            }
            @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onChildRemoved(DataSnapshot snapshot) { }
            @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onCancelled(DatabaseError error) {
                setStatus("ICE signalling failed: " + error.getMessage(), false);
            }
        };
    }

    private void attachHostListeners() {
        sessionRef.child("hostCandidates").addChildEventListener(hostCandidatesListener);
        answerListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                String sdp = snapshot.child("sdp").getValue(String.class);
                if (sdp == null || remoteDescriptionSet || peer == null) return;
                SessionDescription answer = new SessionDescription(SessionDescription.Type.ANSWER, sdp);
                peer.setRemoteDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        remoteDescriptionSet = true;
                        for (IceCandidate candidate : new ArrayList<>(pendingCandidates)) {
                            peer.addIceCandidate(candidate);
                        }
                        pendingCandidates.clear();
                        setStatus("Answer received · establishing stream…", false);
                    }
                    @Override public void onSetFailure(String error) {
                        setStatus("Could not accept answer: " + error, false);
                    }
                }, answer);
            }
            @Override public void onCancelled(DatabaseError error) {
                setStatus("Signalling failed: " + error.getMessage(), false);
            }
        };
        sessionRef.child("answer").addValueEventListener(answerListener);
    }

    private void sendKey(String key) {
        sendMessage(new JSONObjectSafe().putValue("op", "key").putValue("key", key).toString());
    }

    private void sendGesture(String op, float x1, float y1, float x2, float y2) {
        JSONObjectSafe json = new JSONObjectSafe().putValue("op", op)
                .putValue("x1", x1).putValue("y1", y1)
                .putValue("x2", x2).putValue("y2", y2);
        sendMessage(json.toString());
    }

    private void sendMessage(String value) {
        if (inputChannel == null || inputChannel.state() != DataChannel.State.OPEN) {
            setStatus("Input channel is not connected yet.", false);
            return;
        }
        boolean sent = inputChannel.send(new DataChannel.Buffer(
                ByteBuffer.wrap(value.getBytes(StandardCharsets.UTF_8)), false));
        if (!sent) setStatus("Input could not be queued.", false);
    }

    private boolean handleVideoTouch(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            downTime = event.getEventTime();
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float[] start = mapToSource(downX, downY);
            float[] end = mapToSource(event.getX(), event.getY());
            float moved = (float) Math.hypot(event.getX() - downX, event.getY() - downY);
            long held = event.getEventTime() - downTime;
            if (moved > dp(14)) {
                sendGesture("swipe", start[0], start[1], end[0], end[1]);
            } else if (held >= 550L) {
                sendGesture("longPress", end[0], end[1], end[0], end[1]);
            } else {
                sendGesture("tap", end[0], end[1], end[0], end[1]);
            }
            return true;
        }
        // Keep consuming MOVE/CANCEL events after accepting ACTION_DOWN so gestures remain intact.
        return true;
    }

    private float[] mapToSource(float x, float y) {
        float vw = Math.max(1f, videoView.getWidth());
        float vh = Math.max(1f, videoView.getHeight());
        float sourceAspect = sourceWidth / (float) Math.max(1, sourceHeight);
        float viewAspect = vw / vh;
        float left = 0f, top = 0f, contentWidth = vw, contentHeight = vh;
        if (viewAspect > sourceAspect) {
            contentWidth = vh * sourceAspect;
            left = (vw - contentWidth) / 2f;
        } else {
            contentHeight = vw / sourceAspect;
            top = (vh - contentHeight) / 2f;
        }
        float nx = (x - left) / contentWidth;
        float ny = (y - top) / contentHeight;
        return new float[]{Math.max(0f, Math.min(1f, nx)), Math.max(0f, Math.min(1f, ny))};
    }

    private void setStatus(String text, boolean connected) {
        if (status == null) return;
        status.setText(text);
        status.setTextColor(connected ? 0xff82dfb2 : 0xffffcb74);
        if (connectingOverlay != null && remoteVideoTrack == null) {
            connectingOverlay.setText(text + "\n\nThe live screen will appear here.\nTouch it after the video appears.");
        }
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setTextColor(0xff06121e);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffdce8f5));
        return button;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        if (sessionRef != null) {
            if (hostCandidatesListener != null) sessionRef.child("hostCandidates").removeEventListener(hostCandidatesListener);
            if (answerListener != null) sessionRef.child("answer").removeEventListener(answerListener);
            if (stateListener != null) sessionRef.child("state").removeEventListener(stateListener);
            sessionRef.removeValue();
        }
        if (remoteVideoTrack != null && videoView != null) remoteVideoTrack.removeSink(videoView);
        if (inputChannel != null) {
            try { inputChannel.unregisterObserver(); inputChannel.dispose(); } catch (Exception ignored) { }
            inputChannel = null;
        }
        if (peer != null) {
            try { peer.close(); peer.dispose(); } catch (Exception ignored) { }
            peer = null;
        }
        if (videoView != null) {
            try { videoView.release(); } catch (Exception ignored) { }
        }
        if (factory != null) { factory.dispose(); factory = null; }
        if (eglBase != null) { eglBase.release(); eglBase = null; }
        super.onDestroy();
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onSetSuccess() { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }

    private static final class JSONObjectSafe {
        private final org.json.JSONObject value = new org.json.JSONObject();
        JSONObjectSafe putValue(String key, Object data) {
            try { value.put(key, data); } catch (Exception ignored) { }
            return this;
        }
        @Override public String toString() { return value.toString(); }
    }
}
