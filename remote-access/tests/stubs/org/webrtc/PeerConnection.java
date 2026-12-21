package org.webrtc;

/**
 * Compile-only stand-in for the small WebRTC surface used by WorkerTurnClient.
 * Production code links against org.webrtc:google-webrtc, never this test source.
 */
public final class PeerConnection {
    private PeerConnection() { }

    public static final class IceServer {
        private IceServer() { }

        public static Builder builder(String url) {
            return new Builder();
        }

        public static final class Builder {
            public Builder setUsername(String username) { return this; }
            public Builder setPassword(String password) { return this; }
            public IceServer createIceServer() { return new IceServer(); }
        }
    }
}
