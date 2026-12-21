package com.mochihub.remote;

import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.URI;
import java.net.URL;

/** Configures the single, bodyless POST contract used by the TURN credential Worker. */
public final class TurnWorkerHttpRequest {
    private TurnWorkerHttpRequest() { }

    public static URL validateEndpoint(String workerUrl) throws Exception {
        if (workerUrl == null || workerUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("TURN Worker URL is required.");
        }
        URI endpoint = new URI(workerUrl);
        if (!"https".equalsIgnoreCase(endpoint.getScheme()) || endpoint.getHost() == null
                || endpoint.getRawUserInfo() != null || endpoint.getRawQuery() != null
                || endpoint.getRawFragment() != null
                || !TurnWorkerContract.PATH.equals(endpoint.getRawPath())) {
            throw new IllegalArgumentException("TURN Worker URL must be the exact HTTPS credential endpoint.");
        }
        return endpoint.toURL();
    }

    public static void configure(HttpURLConnection connection, String firebaseIdToken)
            throws ProtocolException {
        if (connection == null) throw new IllegalArgumentException("HTTP connection is required.");
        if (firebaseIdToken == null || firebaseIdToken.trim().isEmpty()) {
            throw new SecurityException("A current Firebase ID token is required.");
        }
        connection.setRequestMethod(TurnWorkerContract.METHOD);
        connection.setConnectTimeout(8_000);
        connection.setReadTimeout(12_000);
        connection.setDoOutput(false);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", "Bearer " + firebaseIdToken);
        // Intentionally no Content-Type, Content-Length or request body.
    }
}
