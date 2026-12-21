package com.mochihub.remote;

import java.net.HttpURLConnection;
import java.net.ProtocolException;

/** Configures the single, bodyless POST contract used by the TURN credential Worker. */
public final class TurnWorkerHttpRequest {
    private TurnWorkerHttpRequest() { }

    public static void configure(HttpURLConnection connection, String firebaseIdToken)
            throws ProtocolException {
        if (connection == null) throw new IllegalArgumentException("HTTP connection is required.");
        if (firebaseIdToken == null || firebaseIdToken.trim().isEmpty()) {
            throw new SecurityException("A current Firebase ID token is required.");
        }
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(8_000);
        connection.setReadTimeout(12_000);
        connection.setDoOutput(false);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", "Bearer " + firebaseIdToken);
        // Intentionally no Content-Type, Content-Length or request body.
    }
}
