package com.homehost.remotelab;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;
import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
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
import java.util.Collections;

/** Full-screen remote video with a separate, non-overlapping control dock beneath it. */
public final class RemoteControlActivity extends Activity {
    private static boolean factoryInitialised;
    private static final String TAG = "RemoteLabController";

    private String uid, targetDeviceId, targetName, accessCode;
    private DatabaseReference sessionRef;
    private PeerConnectionFactory factory;
    private EglBase eglBase;
    private PeerConnection peer;
    private DataChannel inputChannel;
    private SurfaceViewRenderer videoView;
    private TextView status;
    private float downX, downY;
    private int sourceWidth = 720, sourceHeight = 1280;
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();
    private boolean remoteDescriptionSet;
    private ChildEventListener hostCandidatesListener;
    private ValueEventListener answerListener;
    private boolean closing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = getIntent().getStringExtra("uid");
        targetDeviceId = getIntent().getStringExtra("target_device_id");
        targetName = getIntent().getStringExtra("target_name");
        accessCode = getIntent().getStringExtra("access_code");
        sourceWidth = getIntent().getIntExtra("screen_width", 720);
        sourceHeight = getIntent().getIntExtra("screen_height", 1280);
        if (uid == null || targetDeviceId == null || accessCode == null) {
            finish();
            return;
        }
        getWindow().setStatusBarColor(0xff07111d);
        getWindow().setNavigationBarColor(0xff07111d);
        buildUi();
        connect();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(8), dp(8), dp(8), dp(8));
        root.setBackgroundColor(0xff081321);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = text("REMOTE CONTROL", 17, 0xff9ccaff, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        Button disconnect = button("Disconnect");
        disconnect.setOnClickListener(v -> finish());
        heading.addView(disconnect, new LinearLayout.LayoutParams(dp(116), dp(44)));
        root.addView(heading);

        status = text("Preparing WebRTC…", 12, 0xffffc66d, false);
        root.addView(status, margins(0, 4, 0, 5));

        FrameLayout videoFrame = new FrameLayout(this);
        videoFrame.setBackgroundColor(Color.BLACK);
        videoView = new SurfaceViewRenderer(this);
        videoFrame.addView(videoView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(videoFrame, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView panelTitle = text("CONTROL DOCK  ·  separate from video", 12, 0xff9ccaff, true);
        root.addView(panelTitle, margins(0, 7, 0, 4));
        addControlRow(root, "TAP CENTER", () -> sendGesture("tap", .5f, .5f, .5f, .5f),
                "BACK", () -> sendKey("back"));
        addControlRow(root, "SWIPE LEFT", () -> sendGesture("swipe", .78f, .5f, .22f, .5f),
                "SWIPE RIGHT", () -> sendGesture("swipe", .22f, .5f, .78f, .5f));
        addControlRow(root, "SWIPE UP", () -> sendGesture("swipe", .5f, .78f, .5f, .22f),
                "SWIPE DOWN", () -> sendGesture("swipe", .5f, .22f, .5f, .78f));
        TextView instruction = text("Touch or drag directly on the video to send the matching gesture.", 11,
                0xff8fa7c0, false);
        root.addView(instruction, margins(0, 5, 0, 2));
        setContentView(root);

        videoView.setOnTouchListener((view, event) -> handleVideoTouch(event));
    }

    private void addControlRow(LinearLayout parent, String left, Runnable leftAction,
                               String right, Runnable rightAction) {
        LinearLayout row = new LinearLayout(this);
        Button a = button(left);
        Button b = button(right);
        a.setOnClickListener(v -> leftAction.run());
        b.setOnClickListener(v -> rightAction.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1f);
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        row.addView(a, p);
        row.addView(b, p);
        parent.addView(row);
    }

    private void connect() {
        try {
            sessionRef = RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                    .child("sessions").push();
            sessionRef.onDisconnect().removeValue();
            listenForHostSignals();
            attachHostListeners();
            initialiseRtc();
            videoView.init(eglBase.getEglBaseContext(), null);
            videoView.setEnableHardwareScaler(true);
            videoView.setScalingType(org.webrtc.RendererCommon.ScalingType.SCALE_ASPECT_FIT);
            PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers());
            config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
            config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
            peer = factory.createPeerConnection(config, observer());
            if (peer == null) throw new IllegalStateException("WebRTC could not create a peer connection.");
            peer.addTransceiver(org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    new org.webrtc.RtpTransceiver.RtpTransceiverInit(
                            org.webrtc.RtpTransceiver.RtpTransceiverDirection.RECV_ONLY));
            DataChannel.Init init = new DataChannel.Init();
            init.ordered = true;
            inputChannel = peer.createDataChannel("remote-input-v1", init);
            inputChannel.registerObserver(new DataChannel.Observer() {
                @Override public void onBufferedAmountChange(long amount) { }
                @Override public void onStateChange() {
                    runOnUiThread(() -> {
                        if (inputChannel != null && inputChannel.state() == DataChannel.State.OPEN) {
                            setStatus("Connected • live screen + remote touch ready", true);
                        }
                    });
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
        if (!factoryInitialised) {
            synchronized (RemoteControlActivity.class) {
                if (!factoryInitialised) {
                    PeerConnectionFactory.initialize(
                            PeerConnectionFactory.InitializationOptions.builder(getApplicationContext()).createInitializationOptions());
                    factoryInitialised = true;
                }
            }
        }
        eglBase = EglBase.create();
        factory = PeerConnectionFactory.builder()
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(eglBase.getEglBaseContext()))
                .createPeerConnectionFactory();
    }

    private List<PeerConnection.IceServer> iceServers() {
        return Arrays.asList(
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
    }

    private PeerConnection.Observer observer() {
        return new PeerConnection.Observer() {
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                runOnUiThread(() -> setStatus("ICE: " + state, state == PeerConnection.IceConnectionState.CONNECTED ||
                        state == PeerConnection.IceConnectionState.COMPLETED));
            }
            @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState state) { }
            @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) {
                runOnUiThread(() -> setStatus("Peer: " + state, state == PeerConnection.PeerConnectionState.CONNECTED));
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
            @Override public void onAddTrack(RtpReceiver receiver, org.webrtc.MediaStream[] streams) {
                if (receiver.track() instanceof VideoTrack) {
                    VideoTrack track = (VideoTrack) receiver.track();
                    runOnUiThread(() -> track.addSink(videoView));
                }
            }
            @Override public void onTrack(org.webrtc.RtpTransceiver transceiver) {
                if (transceiver != null && transceiver.getReceiver() != null &&
                    transceiver.getReceiver().track() instanceof VideoTrack) {
                    VideoTrack track = (VideoTrack) transceiver.getReceiver().track();
                    runOnUiThread(() -> track.addSink(videoView));
                }
            }
        };
    }

    private void publishOffer(SessionDescription offer) {
        Map<String, Object> value = new HashMap<>();
        value.put("controllerDeviceId", RemoteLabFirebase.deviceId(this));
        value.put("accessCode", accessCode);
        value.put("offer", descriptionMap(offer));
        value.put("state", "offer_created");
        value.put("createdAt", com.google.firebase.database.ServerValue.TIMESTAMP);
        sessionRef.updateChildren(value).addOnSuccessListener(unused ->
                setStatus("Offer sent. Waiting for the phone to accept…", false))
                .addOnFailureListener(error -> setStatus("Signalling failed: " + error.getMessage(), false));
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
    }

    private void attachHostListeners() {
        if (hostCandidatesListener != null) {
            sessionRef.child("hostCandidates").addChildEventListener(hostCandidatesListener);
        }
        answerListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                String sdp = snapshot.child("sdp").getValue(String.class);
                if (sdp == null || remoteDescriptionSet) return;
                SessionDescription answer = new SessionDescription(SessionDescription.Type.ANSWER, sdp);
                peer.setRemoteDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        remoteDescriptionSet = true;
                        for (IceCandidate candidate : new ArrayList<>(pendingCandidates)) {
                            peer.addIceCandidate(candidate);
                        }
                        pendingCandidates.clear();
                        setStatus("Remote answer received. Establishing media…", false);
                    }
                    @Override public void onSetFailure(String error) {
                        setStatus("Could not accept remote answer: " + error, false);
                    }
                }, answer);
            }
            @Override public void onCancelled(DatabaseError error) {
                setStatus("Signalling error: " + error.getMessage(), false);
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
            setStatus("Remote input channel is not connected yet.", false);
            return;
        }
        ByteBuffer bytes = ByteBuffer.wrap(value.getBytes(StandardCharsets.UTF_8));
        boolean sent = inputChannel.send(new DataChannel.Buffer(bytes, false));
        if (!sent) setStatus("Input could not be queued.", false);
    }

    private boolean handleVideoTouch(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float[] start = mapToSource(downX, downY);
            float[] end = mapToSource(event.getX(), event.getY());
            if (Math.hypot(event.getX() - downX, event.getY() - downY) > dp(14)) {
                sendGesture("swipe", start[0], start[1], end[0], end[1]);
            } else {
                sendGesture("tap", end[0], end[1], end[0], end[1]);
            }
            return true;
        }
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
        status.setTextColor(connected ? 0xff80e0bd : 0xffffc66d);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        return text;
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(11);
        button.setTextColor(0xff06121e);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff9ccaff));
        return button;
    }

    private LinearLayout.LayoutParams margins(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        closing = true;
        if (sessionRef != null) {
            if (hostCandidatesListener != null) sessionRef.child("hostCandidates").removeEventListener(hostCandidatesListener);
            if (answerListener != null) sessionRef.child("answer").removeEventListener(answerListener);
            sessionRef.removeValue();
        }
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

    /** Tiny JSON builder keeps command payload construction explicit and bounded. */
    private static final class JSONObjectSafe {
        private final org.json.JSONObject value = new org.json.JSONObject();
        JSONObjectSafe putValue(String key, Object data) {
            try { value.put(key, data); } catch (Exception ignored) { }
            return this;
        }
        @Override public String toString() { return value.toString(); }
    }
}
