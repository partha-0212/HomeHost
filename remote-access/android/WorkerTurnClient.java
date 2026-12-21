package com.mochihub.remote;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thin Android adapter for the Cloudflare Worker. The permanent TURN key and Analytics
 * token never enter this client. Returned ICE credentials are short-lived and memory-only.
 */
public final class WorkerTurnClient {
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private static final String DIRECT_STUN = "stun:stun.cloudflare.com:3478";

    private WorkerTurnClient() { }

    public static final class Result {
        public final List<PeerConnection.IceServer> iceServers;
        public final long expiresAtMillis;
        public final long monthEgressBytes;
        public final boolean relayAvailable;
        public final String status;

        private Result(List<PeerConnection.IceServer> servers, long expiresAt,
                       long egress, boolean relay, String status) {
            this.iceServers = Collections.unmodifiableList(new ArrayList<>(servers));
            this.expiresAtMillis = expiresAt;
            this.monthEgressBytes = egress;
            this.relayAvailable = relay;
            this.status = status;
        }
    }

    /** Return STUN-only config on Worker failure so direct P2P is still attempted. */
    public static Result fetchOrDirectOnly(String workerUrl, String firebaseIdToken) {
        try {
            return fetch(workerUrl, firebaseIdToken);
        } catch (Exception error) {
            List<PeerConnection.IceServer> direct = Collections.singletonList(
                    PeerConnection.IceServer.builder(DIRECT_STUN).createIceServer());
            return new Result(direct, 0L, -1L, false,
                    "Relay unavailable; direct STUN/P2P will still be attempted.");
        }
    }

    public static Result fetch(String workerUrl, String firebaseIdToken) throws Exception {
        if (workerUrl == null || !workerUrl.startsWith("https://")) {
            throw new IllegalArgumentException("TURN Worker URL must use HTTPS.");
        }
        if (firebaseIdToken == null || firebaseIdToken.trim().isEmpty()) {
            throw new SecurityException("A current Firebase ID token is required.");
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(workerUrl).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(8_000);
        connection.setReadTimeout(12_000);
        connection.setDoOutput(true);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", "Bearer " + firebaseIdToken);
        connection.setRequestProperty("Content-Type", "application/json");
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(body.length);

        String responseText;
        int status;
        try {
            try (OutputStream output = connection.getOutputStream()) { output.write(body); }
            status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new IllegalStateException("TURN Worker returned HTTP " + status + ".");
            try (InputStream input = stream; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[4096];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    if (buffer.size() + count > MAX_RESPONSE_BYTES) {
                        throw new IllegalStateException("TURN Worker response exceeded the size limit.");
                    }
                    buffer.write(chunk, 0, count);
                }
                responseText = buffer.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            connection.disconnect();
        }

        if (status < 200 || status >= 300) {
            JSONObject error = new JSONObject(responseText);
            throw new IllegalStateException(error.optString("error", "TURN credentials unavailable."));
        }

        JSONObject json = new JSONObject(responseText);
        JSONArray rawServers = json.optJSONArray("iceServers");
        if (rawServers == null || rawServers.length() == 0) {
            throw new IllegalStateException("TURN Worker returned no ICE servers.");
        }

        ArrayList<PeerConnection.IceServer> servers = new ArrayList<>();
        boolean authenticatedTurn = false;
        for (int i = 0; i < rawServers.length(); i++) {
            JSONObject raw = rawServers.getJSONObject(i);
            JSONArray rawUrls = raw.optJSONArray("urls");
            ArrayList<String> urls = new ArrayList<>();
            if (rawUrls != null) {
                for (int j = 0; j < rawUrls.length(); j++) {
                    String value = rawUrls.optString(j, "");
                    if (validIceUrl(value)) urls.add(value);
                }
            } else {
                String value = raw.optString("urls", "");
                if (validIceUrl(value)) urls.add(value);
            }
            if (urls.isEmpty()) continue;

            String username = raw.optString("username", "");
            String credential = raw.optString("credential", "");
            for (String value : urls) {
                if ((value.startsWith("turn:") || value.startsWith("turns:"))
                        && !username.isEmpty() && !credential.isEmpty()) authenticatedTurn = true;
                PeerConnection.IceServer.Builder builder = PeerConnection.IceServer.builder(value);
                if (!username.isEmpty()) builder.setUsername(username);
                if (!credential.isEmpty()) builder.setPassword(credential);
                servers.add(builder.createIceServer());
            }
        }
        if (!authenticatedTurn) throw new IllegalStateException("Worker response has no authenticated TURN server.");

        long expiresAt = json.optLong("expiresAt", 0L);
        if (expiresAt <= System.currentTimeMillis()) throw new IllegalStateException("TURN credentials are already expired.");
        JSONObject relay = json.optJSONObject("relay");
        long egress = relay == null ? -1L : relay.optLong("monthEgressBytes", -1L);
        return new Result(servers, expiresAt, egress, true, "Cloudflare TURN credentials ready.");
    }

    private static boolean validIceUrl(String value) {
        return value != null && (value.startsWith("stun:")
                || value.startsWith("stuns:")
                || value.startsWith("turn:")
                || value.startsWith("turns:"));
    }
}
