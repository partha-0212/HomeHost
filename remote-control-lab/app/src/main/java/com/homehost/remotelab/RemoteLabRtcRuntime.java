package com.homehost.remotelab;

import android.content.Context;

import org.webrtc.PeerConnectionFactory;

/** One process-wide WebRTC native runtime shared by the host service and controller Activity. */
public final class RemoteLabRtcRuntime {
    private static boolean initialized;

    private RemoteLabRtcRuntime() { }

    public static synchronized void initialize(Context context) {
        if (initialized) return;
        PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(
                        context.getApplicationContext()).createInitializationOptions());
        initialized = true;
    }
}
