package com.homehost.remotelab;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import org.webrtc.DataChannel;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Isolated data-only WebRTC probe. It deliberately does not request MediaProjection,
 * create a video track, enable accessibility, or start the screen-sharing service.
 * Start it from either phone to prove the offer/answer, ICE and bidirectional data path.
 */
public final class RemoteLabDataProbeActivity extends Activity {
    public static final String EXTRA_UID = "probe_uid";
    public static final String EXTRA_TARGET_DEVICE_ID = "probe_target_device_id";
    public static final String EXTRA_SESSION_ID = "probe_session_id";
    public static final String EXTRA_ROLE = "probe_role";
    public static final String EXTRA_TARGET_NAME = "probe_target_name";
    public static final String EXTRA_FORCE_RELAY = "probe_force_relay";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();
    private final Map<Long, Long> outstandingPings = new ConcurrentHashMap<>();

    private String uid;
    private String targetDeviceId;
    private String sessionId;
    private String role;
    private String targetName;
    private boolean forceRelay;

    private DatabaseReference sessionRef;
    private DatabaseReference candidateOutRef;
    private DatabaseReference activeLeaseRef;
    private PeerConnectionFactory factory;
    private PeerConnection peer;
    private DataChannel channel;
    private ChildEventListener remoteCandidatesListener;
    private ValueEventListener offerListener;
    private ValueEventListener answerListener;
    private ValueEventListener stateListener;
    private TextView status;
    private TextView detail;
    private boolean hostLeaseClaimed;
    private boolean peerStarted;
    private boolean remoteDescriptionSet;
    private boolean channelOpen;
    private boolean connected;
    private boolean closing;
    private boolean timedOut;
    private boolean preserveSessionState;
    private boolean gotRemoteTerminalState;
    private boolean userRequestedDisconnect;
    private ValueEventListener hostAvailabilityListener;
    private boolean pingLoopStarted;

    private final Runnable timeoutRunnable = () -> {
        if (closing || connected) return;
        timedOut = true;
        preserveSessionState = true;
        setSessionState("timeout");
        setStatus("CONNECTION TIMED OUT", false);
        detail.setText("The host slot, ICE path or data channel did not become ready within "
                + (RemoteLabProbeProtocol.CONNECTION_TIMEOUT_MS / 1000) + " seconds. "
                + "Check both network paths and the TURN configuration, then start a fresh test.");
        closePeer();
    };

    private final Runnable pingRunnable = new Runnable() {
        @Override public void run() {
            if (closing || !channelOpen || channel == null) return;
            long now = SystemClock.elapsedRealtime();
            outstandingPings.put(now, now);
            // Keep the diagnostic map bounded even if a peer stops replying.
            while (outstandingPings.size() > 8) {
                Long oldest = null;
                for (Long key : outstandingPings.keySet()) {
                    if (oldest == null || key < oldest) oldest = key;
                }
                if (oldest == null) break;
                outstandingPings.remove(oldest);
            }
            sendData(RemoteLabProbeProtocol.ping(now));
            handler.postDelayed(this, RemoteLabProbeProtocol.PING_INTERVAL_MS);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = getIntent().getStringExtra(EXTRA_UID);
        targetDeviceId = getIntent().getStringExtra(EXTRA_TARGET_DEVICE_ID);
        sessionId = getIntent().getStringExtra(EXTRA_SESSION_ID);
        role = getIntent().getStringExtra(EXTRA_ROLE);
        targetName = getIntent().getStringExtra(EXTRA_TARGET_NAME);
        forceRelay = getIntent().getBooleanExtra(EXTRA_FORCE_RELAY, false);
        boolean host = RemoteLabProbeProtocol.ROLE_HOST.equals(role);

        if (uid == null || targetDeviceId == null || sessionId == null ||
                (!host && !RemoteLabProbeProtocol.ROLE_CONTROLLER.equals(role))) {
            finish();
            return;
        }

        buildUi(host);
        sessionRef = RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                .child("sessions").child(sessionId);
        candidateOutRef = sessionRef.child(
                host ? "hostCandidates" : "controllerCandidates");
        sessionRef.onDisconnect().removeValue();
        attachStateListener();
        attachRemoteCandidateListener();

        if (host) {
            setStatus("CLAIMING HOST SESSION", false);
            claimHostLease();
        } else {
            setStatus("WAITING FOR HOST APPROVAL", false);
            detail.setText("This test exchanges small ping/pong packets only. It does not capture "
                    + "the host screen or send remote input.");
            handler.postDelayed(() -> {
                if (!closing && !peerStarted && !connected) {
                    preserveSessionState = true;
                    setSessionState("expired");
                    setStatus("REQUEST EXPIRED", false);
                    detail.setText("The host did not approve within three minutes. Start a new test when ready.");
                    closePeer();
                }
            }, RemoteLabProbeProtocol.APPROVAL_TIMEOUT_MS);
        }
    }

    private void buildUi(boolean host) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(30), dp(22), dp(24));
        root.setBackgroundColor(0xff0b1119);
        scroll.addView(root);
        setContentView(scroll);

        TextView heading = new TextView(this);
        heading.setText(host ? "HOST · DATA LINK TEST" : "CONTROLLER · DATA LINK TEST");
        heading.setTextColor(0xfff2f6fb);
        heading.setTextSize(21);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(heading);

        TextView target = new TextView(this);
        target.setText((host ? "Peer: " : "Target: ")
                + (targetName == null || targetName.trim().isEmpty() ? "linked Android device" : targetName)
                + (forceRelay ? "\nICE policy: TURN relay only" : "\nICE policy: direct first, relay fallback"));
        target.setTextColor(0xffb2bdc9);
        target.setTextSize(13);
        target.setGravity(Gravity.CENTER);
        target.setPadding(0, dp(8), 0, dp(18));
        root.addView(target);

        status = new TextView(this);
        status.setText("Preparing…");
        status.setTextColor(0xffffcb74);
        status.setTextSize(16);
        status.setTypeface(null, android.graphics.Typeface.BOLD);
        status.setGravity(Gravity.CENTER);
        root.addView(status);

        detail = new TextView(this);
        detail.setText("No screen capture or accessibility permission is used in this test.");
        detail.setTextColor(0xffb2bdc9);
        detail.setTextSize(13);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(0, dp(12), 0, dp(22));
        root.addView(detail);

        Button disconnect = new Button(this);
        disconnect.setText("Disconnect");
        disconnect.setAllCaps(false);
        disconnect.setOnClickListener(v -> {
            userRequestedDisconnect = true;
            finish();
        });
        root.addView(disconnect);
    }

    private void attachStateListener() {
        stateListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    if (!closing && peerStarted) {
                        gotRemoteTerminalState = true;
                        preserveSessionState = true;
                        setStatus("SESSION ENDED", false);
                        detail.setText("The other device removed this test session.");
                        closePeer();
                    }
                    return;
                }
                String state = snapshot.getValue(String.class);
                if (state == null) return;
                if (RemoteLabProbeProtocol.ROLE_CONTROLLER.equals(role)
                        && "approved".equalsIgnoreCase(state)) {
                    handler.removeCallbacksAndMessages(null);
                    beginPeerConnection();
                    return;
                }
                if (RemoteLabProbeProtocol.isTerminalState(state)) {
                    gotRemoteTerminalState = true;
                    preserveSessionState = true;
                    setStatus("SESSION " + state.toUpperCase(java.util.Locale.US), false);
                    detail.setText("The session is no longer active. Disconnect and start a fresh test.");
                    handler.removeCallbacksAndMessages(null);
                    closePeer();
                    return;
                }
                if ("connected".equalsIgnoreCase(state) && !connected) {
                    connected = true;
                    handler.removeCallbacks(timeoutRunnable);
                    setStatus("DATA LINK CONNECTED", true);
                    detail.setText("Bidirectional data-channel traffic is active. RTT appears below after the first ping.");
                }
            }

            @Override public void onCancelled(DatabaseError error) {
                setStatus("SIGNALLING ERROR", false);
                detail.setText(error.getMessage());
                failSession("signalling_listener_failed");
            }
        };
        sessionRef.child("state").addValueEventListener(stateListener);
    }

    private void claimHostLease() {
        activeLeaseRef = RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                .child("activeDataProbeSession");
        // Bound Firebase's transaction/lease acquisition too, not only ICE after it.
        startConnectTimeout();
        activeLeaseRef.runTransaction(new Transaction.Handler() {
            @Override public Transaction.Result doTransaction(MutableData currentData) {
                Object current = currentData.getValue();
                if (current != null && !sessionId.equals(String.valueOf(current))) {
                    return Transaction.abort();
                }
                currentData.setValue(sessionId);
                return Transaction.success(currentData);
            }

            @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot currentData) {
                if (closing || timedOut) {
                    // A Firebase transaction can finish after the UI deadline. Never
                    // resurrect a timed-out session; release a late successful lease.
                    if (committed) {
                        hostLeaseClaimed = true;
                        releaseHostLease();
                    }
                    return;
                }
                if (error != null || !committed) {
                    handler.removeCallbacks(timeoutRunnable);
                    preserveSessionState = true;
                    if (error != null) {
                        setSessionState("failed");
                        setStatus("HOST SLOT UNAVAILABLE", false);
                        detail.setText("The host slot could not be claimed: " + safeMessage(error.toException()));
                    } else {
                        setSessionState("busy");
                        setStatus("HOST IS BUSY", false);
                        detail.setText("Another data-only probe already owns the host session slot. "
                                + "Disconnect and retry after it ends.");
                    }
                    return;
                }
                hostLeaseClaimed = true;
                activeLeaseRef.onDisconnect().removeValue();
                attachHostAvailabilityListener();
                setStatus("WAITING FOR CONTROLLER OFFER", false);
                detail.setText("The owner approved this data-only test. No MediaProjection or touch-access service is running.");
                attachOfferListener();
                startConnectTimeout();
            }
        });
    }

    private void attachHostAvailabilityListener() {
        DatabaseReference availabilityRef = RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                .child("hostAvailable");
        hostAvailabilityListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                if (!Boolean.TRUE.equals(snapshot.getValue(Boolean.class)) && !closing) {
                    preserveSessionState = true;
                    setSessionState("host_unavailable");
                    setStatus("HOST MODE DISABLED", false);
                    detail.setText("Host Mode was turned off. The data-only peer is closing.");
                    closePeer();
                }
            }
            @Override public void onCancelled(DatabaseError error) {
                failSession("host_availability_listener_failed");
            }
        };
        availabilityRef.addValueEventListener(hostAvailabilityListener);
    }

    private void attachOfferListener() {
        offerListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                String type = snapshot.child("type").getValue(String.class);
                String sdp = snapshot.child("sdp").getValue(String.class);
                if (sdp == null || peerStarted || closing) return;
                if (type != null && !"offer".equalsIgnoreCase(type)) {
                    failSession("invalid_offer_type");
                    return;
                }
                beginPeerConnection(sdp);
            }
            @Override public void onCancelled(DatabaseError error) {
                failSession("offer_listener_failed");
            }
        };
        sessionRef.child("offer").addValueEventListener(offerListener);
    }

    private void attachRemoteCandidateListener() {
        String remotePath = RemoteLabProbeProtocol.ROLE_HOST.equals(role)
                ? "controllerCandidates" : "hostCandidates";
        remoteCandidatesListener = new ChildEventListener() {
            @Override public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                String mid = snapshot.child("sdpMid").getValue(String.class);
                String sdp = snapshot.child("candidate").getValue(String.class);
                Long line = snapshot.child("sdpMLineIndex").getValue(Long.class);
                if (mid == null || sdp == null || line == null) return;
                IceCandidate candidate = new IceCandidate(mid, line.intValue(), sdp);
                if (peer != null && remoteDescriptionSet) {
                    peer.addIceCandidate(candidate);
                } else {
                    pendingCandidates.add(candidate);
                }
            }
            @Override public void onChildChanged(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onChildRemoved(DataSnapshot snapshot) { }
            @Override public void onChildMoved(DataSnapshot snapshot, String previousChildName) { }
            @Override public void onCancelled(DatabaseError error) {
                failSession("candidate_listener_failed");
            }
        };
        sessionRef.child(remotePath).addChildEventListener(remoteCandidatesListener);
    }

    private void beginPeerConnection() {
        beginPeerConnection(null);
    }

    private void beginPeerConnection(String remoteOfferSdp) {
        if (peerStarted || closing || sessionRef == null) return;
        peerStarted = true;
        handler.removeCallbacksAndMessages(null);
        setStatus("NEGOTIATING WEBRTC", false);
        detail.setText("Gathering ICE candidates and opening the data-only channel…");
        startConnectTimeout();
        TurnConfig.Callback callback = (iceServers, turnStatus) -> {
            if (closing || isFinishing() || isDestroyed()) return;
            try {
                RemoteLabRtcRuntime.initialize(getApplicationContext());
                factory = PeerConnectionFactory.builder().createPeerConnectionFactory();
                if (factory == null) throw new IllegalStateException("PeerConnectionFactory unavailable.");

                PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers);
                config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
                config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
                config.iceTransportsType = forceRelay
                        ? PeerConnection.IceTransportsType.RELAY
                        : PeerConnection.IceTransportsType.ALL;
                peer = factory.createPeerConnection(config, createPeerObserver());
                if (peer == null) throw new IllegalStateException("Could not create peer connection.");

                if (RemoteLabProbeProtocol.ROLE_CONTROLLER.equals(role)) {
                    attachAnswerListener();
                    DataChannel.Init init = new DataChannel.Init();
                    init.ordered = true;
                    channel = peer.createDataChannel(RemoteLabProbeProtocol.CHANNEL, init);
                    observeChannel(channel, false);
                    createAndPublishOffer();
                } else if (remoteOfferSdp != null) {
                    applyRemoteOffer(remoteOfferSdp);
                }
                detail.setText(turnStatus + (forceRelay
                        ? "\nTURN relay-only policy is enforced for this test."
                        : "\nDirect P2P test uses STUN only; TURN servers are excluded."));
            } catch (Exception failure) {
                failSession("peer_setup_failed");
                detail.setText("WebRTC setup failed: " + safeMessage(failure));
            }
        };
        if (forceRelay) {
            TurnConfig.load(this, callback);
        } else {
            callback.onLoaded(TurnConfig.stunOnlyServers(), "Direct P2P test · STUN only");
        }
    }

    private PeerConnection.Observer createPeerObserver() {
        return new PeerConnection.Observer() {
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                runOnUiThread(() -> {
                    if (closing) return;
                    setStatus("ICE " + state.toString().toUpperCase(java.util.Locale.US),
                            state == PeerConnection.IceConnectionState.CONNECTED ||
                                    state == PeerConnection.IceConnectionState.COMPLETED);
                    if (state == PeerConnection.IceConnectionState.FAILED) {
                        failSession("ice_failed");
                    } else if (state == PeerConnection.IceConnectionState.DISCONNECTED) {
                        // Allow a short network-recovery window before treating disconnection as failure.
                        handler.postDelayed(() -> {
                            if (!closing && peer != null &&
                                    peer.iceConnectionState() == PeerConnection.IceConnectionState.DISCONNECTED) {
                                failSession("ice_disconnected_timeout");
                            }
                        }, 10_000L);
                    }
                });
            }
            @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState state) { }
            @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) {
                runOnUiThread(() -> {
                    if (closing) return;
                    if (state == PeerConnection.PeerConnectionState.CONNECTED) {
                        setStatus("WEBRTC PEER CONNECTED · WAITING FOR DATA CHANNEL", true);
                        detail.setText("The ICE peer is connected. The data channel must still open before this probe passes.");
                    } else if (state == PeerConnection.PeerConnectionState.FAILED) {
                        failSession("peer_failed");
                    } else if (state == PeerConnection.PeerConnectionState.CLOSED) {
                        if (!closing && !gotRemoteTerminalState) setStatus("PEER CLOSED", false);
                    }
                });
            }
            @Override public void onIceConnectionReceivingChange(boolean receiving) { }
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
            @Override public void onIceCandidate(IceCandidate candidate) {
                Map<String, Object> item = new HashMap<>();
                item.put("sdpMid", candidate.sdpMid);
                item.put("sdpMLineIndex", candidate.sdpMLineIndex);
                item.put("candidate", candidate.sdp);
                candidateOutRef.push().setValue(item);
            }
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
            @Override public void onAddStream(org.webrtc.MediaStream stream) { }
            @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
            @Override public void onDataChannel(DataChannel incoming) {
                if (RemoteLabProbeProtocol.ROLE_HOST.equals(role)) {
                    channel = incoming;
                    observeChannel(incoming, true);
                } else {
                    incoming.close();
                    incoming.dispose();
                }
            }
            @Override public void onRenegotiationNeeded() { }
            @Override public void onAddTrack(org.webrtc.RtpReceiver receiver, org.webrtc.MediaStream[] streams) { }
            @Override public void onTrack(org.webrtc.RtpTransceiver transceiver) { }
        };
    }

    private void createAndPublishOffer() {
        peer.createOffer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription offer) {
                if (closing || peer == null) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        if (closing || sessionRef == null) return;
                        Map<String, Object> value = descriptionMap(offer);
                        value.put("controllerDeviceId", RemoteLabFirebase.deviceId(RemoteLabDataProbeActivity.this));
                        sessionRef.child("offer").setValue(value)
                                .addOnSuccessListener(unused -> setStatus("OFFER SENT · WAITING FOR ANSWER", false))
                                .addOnFailureListener(error -> failSession("offer_publish_failed"));
                        sessionRef.child("state").setValue("offer_created");
                    }
                    @Override public void onSetFailure(String error) {
                        failSession("local_offer_failed");
                    }
                }, offer);
            }
            @Override public void onCreateFailure(String error) {
                failSession("offer_create_failed");
            }
        }, new MediaConstraints());
    }

    private void applyRemoteOffer(String sdp) {
        SessionDescription offer = new SessionDescription(SessionDescription.Type.OFFER, sdp);
        peer.setRemoteDescription(new SdpObserverAdapter() {
            @Override public void onSetSuccess() {
                remoteDescriptionSet = true;
                flushPendingCandidates();
                peer.createAnswer(new SdpObserverAdapter() {
                    @Override public void onCreateSuccess(SessionDescription answer) {
                        peer.setLocalDescription(new SdpObserverAdapter() {
                            @Override public void onSetSuccess() {
                                Map<String, Object> value = descriptionMap(answer);
                                sessionRef.child("answer").setValue(value)
                                        .addOnSuccessListener(unused -> setStatus("ANSWER SENT · WAITING FOR DATA CHANNEL", false))
                                        .addOnFailureListener(error -> failSession("answer_publish_failed"));
                                sessionRef.child("state").setValue("answer_sent");
                            }
                            @Override public void onSetFailure(String error) {
                                failSession("local_answer_failed");
                            }
                        }, answer);
                    }
                    @Override public void onCreateFailure(String error) {
                        failSession("answer_create_failed");
                    }
                }, new MediaConstraints());
            }
            @Override public void onSetFailure(String error) {
                failSession("remote_offer_rejected");
                detail.setText("The remote offer was rejected by WebRTC.");
            }
        }, offer);
    }

    private void attachAnswerListener() {
        answerListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                if (peer == null || remoteDescriptionSet) return;
                String sdp = snapshot.child("sdp").getValue(String.class);
                if (sdp == null) return;
                SessionDescription answer = new SessionDescription(SessionDescription.Type.ANSWER, sdp);
                peer.setRemoteDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        remoteDescriptionSet = true;
                        flushPendingCandidates();
                        setStatus("ANSWER ACCEPTED · CHECKING ICE", false);
                    }
                    @Override public void onSetFailure(String error) {
                        failSession("answer_rejected");
                    }
                }, answer);
            }
            @Override public void onCancelled(DatabaseError error) {
                failSession("answer_listener_failed");
            }
        };
        sessionRef.child("answer").addValueEventListener(answerListener);
    }

    private void flushPendingCandidates() {
        if (peer == null || !remoteDescriptionSet) return;
        for (IceCandidate candidate : new ArrayList<>(pendingCandidates)) {
            peer.addIceCandidate(candidate);
        }
        pendingCandidates.clear();
    }

    private void observeChannel(DataChannel target, boolean echoPings) {
        if (target == null) {
            failSession("data_channel_missing");
            return;
        }
        target.registerObserver(new DataChannel.Observer() {
            @Override public void onBufferedAmountChange(long amount) { }
            @Override public void onStateChange() {
                if (target.state() == DataChannel.State.OPEN) {
                    channelOpen = true;
                    runOnUiThread(() -> {
                        if (closing) return;
                        handler.removeCallbacks(timeoutRunnable);
                        connected = true;
                        handler.removeCallbacks(timeoutRunnable);
                        setSessionState("connected");
                        setStatus("DATA CHANNEL OPEN", true);
                        if (echoPings) {
                            detail.setText("Host echo is active. The controller's ping packets should receive matching pong replies.");
                        } else {
                            detail.setText("Sending a small ping every two seconds; the host echoes it over this data channel.");
                            startPingLoop();
                        }
                    });
                } else if (target.state() == DataChannel.State.CLOSED) {
                    channelOpen = false;
                    runOnUiThread(() -> {
                        if (!closing) setStatus("DATA CHANNEL CLOSED", false);
                    });
                }
            }
            @Override public void onMessage(DataChannel.Buffer buffer) {
                if (buffer.binary || buffer.data.remaining() > 512) return;
                byte[] bytes = new byte[buffer.data.remaining()];
                buffer.data.get(bytes);
                String message = new String(bytes, StandardCharsets.UTF_8);
                if (echoPings && message.startsWith("PING:")) {
                    Long id = RemoteLabProbeProtocol.readPingId(message, "PING:");
                    if (id != null) sendData(RemoteLabProbeProtocol.pong(id));
                } else if (!echoPings && message.startsWith("PONG:")) {
                    Long id = RemoteLabProbeProtocol.readPingId(message, "PONG:");
                    Long sentAt = id == null ? null : outstandingPings.remove(id);
                    if (sentAt != null) {
                        long rtt = Math.max(0L, SystemClock.elapsedRealtime() - sentAt);
                        runOnUiThread(() -> {
                            if (!closing) {
                                setStatus("DATA LINK OPEN · RTT " + rtt + " ms", true);
                                detail.setText("Bidirectional ping/pong packets are succeeding. This measures data-channel round trip, not screen input-to-display latency.");
                            }
                        });
                    }
                }
            }
        });
    }

    private void startPingLoop() {
        if (pingLoopStarted) return;
        pingLoopStarted = true;
        handler.removeCallbacks(pingRunnable);
        handler.post(pingRunnable);
    }

    private void sendData(String value) {
        DataChannel current = channel;
        if (current == null || current.state() != DataChannel.State.OPEN) return;
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        current.send(new DataChannel.Buffer(ByteBuffer.wrap(bytes), false));
    }

    private void startConnectTimeout() {
        handler.removeCallbacks(timeoutRunnable);
        handler.postDelayed(timeoutRunnable, RemoteLabProbeProtocol.CONNECTION_TIMEOUT_MS);
    }

    private void failSession(String state) {
        if (closing || preserveSessionState) return;
        preserveSessionState = true;
        setSessionState("failed");
        if (status != null) setStatus("CONNECTION FAILED", false);
        if (detail != null) detail.setText("Failure stage: " + state + ". Disconnect and start a fresh probe; session state will not be reused.");
        handler.removeCallbacks(timeoutRunnable);
        handler.removeCallbacks(pingRunnable);
        closePeer();
    }

    private void setSessionState(String value) {
        if (sessionRef != null) sessionRef.child("state").setValue(value);
    }

    private Map<String, Object> descriptionMap(SessionDescription description) {
        Map<String, Object> result = new HashMap<>();
        result.put("type", description.type.canonicalForm());
        result.put("sdp", description.description);
        return result;
    }

    private void closePeer() {
        handler.removeCallbacks(timeoutRunnable);
        handler.removeCallbacks(pingRunnable);
        if (channel != null) {
            try { channel.unregisterObserver(); channel.close(); channel.dispose(); } catch (Exception ignored) { }
            channel = null;
        }
        if (peer != null) {
            try { peer.close(); peer.dispose(); } catch (Exception ignored) { }
            peer = null;
        }
        channelOpen = false;
        outstandingPings.clear();
        pendingCandidates.clear();
        // A failed/timed-out probe must not keep the one-host-session lease until
        // the user manually dismisses the Activity. This makes immediate retry safe.
        releaseHostLease();
    }

    private void releaseHostLease() {
        if (!hostLeaseClaimed || activeLeaseRef == null) return;
        activeLeaseRef.runTransaction(new Transaction.Handler() {
            @Override public Transaction.Result doTransaction(MutableData currentData) {
                Object current = currentData.getValue();
                if (sessionId.equals(String.valueOf(current))) currentData.setValue(null);
                return Transaction.success(currentData);
            }
            @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot currentData) { }
        });
        hostLeaseClaimed = false;
    }

    private void setStatus(String value, boolean good) {
        if (status == null) return;
        status.setText(value);
        status.setTextColor(good ? 0xff82dfb2 : 0xffffcb74);
    }

    private String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null ? error.getClass().getSimpleName() : message;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onBackPressed() {
        userRequestedDisconnect = true;
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        closing = true;
        handler.removeCallbacksAndMessages(null);
        if (sessionRef != null) {
            if (remoteCandidatesListener != null) {
                String path = RemoteLabProbeProtocol.ROLE_HOST.equals(role)
                        ? "controllerCandidates" : "hostCandidates";
                sessionRef.child(path).removeEventListener(remoteCandidatesListener);
            }
            if (offerListener != null) sessionRef.child("offer").removeEventListener(offerListener);
            if (answerListener != null) sessionRef.child("answer").removeEventListener(answerListener);
            if (stateListener != null) sessionRef.child("state").removeEventListener(stateListener);
            if (hostAvailabilityListener != null) {
                RemoteLabFirebase.deviceRef(this, uid, targetDeviceId)
                        .child("hostAvailable").removeEventListener(hostAvailabilityListener);
            }
        }
        closePeer();
        if (factory != null) {
            try { factory.dispose(); } catch (Exception ignored) { }
            factory = null;
        }
        if (RemoteLabProbeProtocol.ROLE_HOST.equals(role)) releaseHostLease();
        if (sessionRef != null && (!preserveSessionState || userRequestedDisconnect)) {
            sessionRef.child("state").setValue("closed").addOnCompleteListener(task ->
                    sessionRef.removeValue());
        }
        super.onDestroy();
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onSetSuccess() { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
