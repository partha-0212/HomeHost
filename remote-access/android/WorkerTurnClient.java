package com.mochihub.remote;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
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
        URL endpoint = TurnWorkerHttpRequest.validateEndpoint(workerUrl);
        if (firebaseIdToken == null || firebaseIdToken.trim().isEmpty()) {
            throw new SecurityException("A current Firebase ID token is required.");
        }

        HttpURLConnection connection = (HttpURLConnection) endpoint.openConnection();
        TurnWorkerHttpRequest.configure(connection, firebaseIdToken);

        String responseText;
        int status;
        try {
            // Bodyless POST: the Worker rejects even an ignored "{}" payload.
            status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new IllegalStateException("TURN Worker returned HTTP " + status + ".");
            try (InputStream input = stream; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[4096];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    if (buffer.size() + count > TurnWorkerContract.MAX_RESPONSE_BYTES) {
                        throw new IllegalStateException("TURN Worker response exceeded the size limit.");
                    }
                    buffer.write(chunk, 0, count);
                }
                responseText = buffer.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            connection.disconnect();
        }

        if (status != TurnWorkerContract.SUCCESS_STATUS) {
            JSONObject error = new JSONObject(responseText);
            String code = error.optString("error", "");
            if (TurnWorkerContract.expectedErrorStatus(code) != status) {
                throw new IllegalStateException("TURN Worker returned an unknown or mismatched error status.");
            }
            throw new IllegalStateException(code);
        }

        JSONObject json = new JSONObject(responseText);
        long nowMillis = System.currentTimeMillis();
        if (safeInteger(json, "ttlSeconds") != TurnWorkerContract.TTL_SECONDS) {
            throw new IllegalStateException("TURN Worker returned an unsupported credential lifetime.");
        }
        long expiresAt = safeInteger(json, "expiresAt");
        if (expiresAt <= nowMillis || expiresAt > nowMillis
                + TurnWorkerContract.TTL_SECONDS * 1000L
                + TurnWorkerContract.EXPIRY_CLOCK_SKEW_MS) {
            throw new IllegalStateException("TURN Worker returned missing, expired or overlong credentials.");
        }
        JSONObject relay = json.optJSONObject("relay");
        if (relay == null
                || !TurnWorkerContract.PROVIDER.equals(relay.optString("provider", ""))
                || safeInteger(relay, "issuanceStopBytes") != TurnWorkerContract.ISSUANCE_STOP_BYTES) {
            throw new IllegalStateException("TURN Worker returned invalid relay budget metadata.");
        }
        long egressBytes = safeInteger(relay, "monthEgressBytes");
        if (egressBytes >= TurnWorkerContract.ISSUANCE_STOP_BYTES) {
            throw new IllegalStateException("TURN Worker returned invalid relay budget metadata.");
        }

        JSONArray rawServers = json.optJSONArray("iceServers");
        if (rawServers == null || rawServers.length() == 0 || rawServers.length() > TurnWorkerContract.MAX_ICE_SERVERS) {
            throw new IllegalStateException("TURN Worker returned an invalid ICE server list.");
        }

        ArrayList<PeerConnection.IceServer> servers = new ArrayList<>();
        boolean authenticatedTurn = false;
        for (int i = 0; i < rawServers.length(); i++) {
            JSONObject raw = rawServers.getJSONObject(i);
            JSONArray rawUrls = raw.optJSONArray("urls");
            ArrayList<String> urls = new ArrayList<>();
            if (rawUrls != null) {
                if (rawUrls.length() == 0 || rawUrls.length() > TurnWorkerContract.MAX_URLS_PER_SERVER) {
                    throw new IllegalStateException("TURN Worker returned an invalid ICE URL list.");
                }
                for (int j = 0; j < rawUrls.length(); j++) {
                    Object rawUrl = rawUrls.opt(j);
                    if (!(rawUrl instanceof String) || !validIceUrl((String) rawUrl)
                            || ((String) rawUrl).length() > TurnWorkerContract.MAX_ICE_URL_CHARS) {
                        throw new IllegalStateException("TURN Worker returned an invalid ICE URL.");
                    }
                    urls.add((String) rawUrl);
                }
            } else {
                Object rawUrl = raw.opt("urls");
                if (!(rawUrl instanceof String) || !validIceUrl((String) rawUrl)
                        || ((String) rawUrl).length() > TurnWorkerContract.MAX_ICE_URL_CHARS) {
                    throw new IllegalStateException("TURN Worker returned an invalid ICE URL.");
                }
                urls.add((String) rawUrl);
            }

            Object rawUsername = raw.opt("username");
            Object rawCredential = raw.opt("credential");
            if ((rawUsername != null && !(rawUsername instanceof String))
                    || (rawCredential != null && !(rawCredential instanceof String))) {
                throw new IllegalStateException("TURN Worker returned malformed ICE credentials.");
            }
            String username = rawUsername == null ? "" : (String) rawUsername;
            String credential = rawCredential == null ? "" : (String) rawCredential;
            if (username.length() > TurnWorkerContract.MAX_CREDENTIAL_FIELD_CHARS || credential.length() > TurnWorkerContract.MAX_CREDENTIAL_FIELD_CHARS) {
                throw new IllegalStateException("TURN Worker returned oversized ICE credentials.");
            }
            for (String value : urls) {
                if ((value.regionMatches(true, 0, "turn:", 0, 5)
                        || value.regionMatches(true, 0, "turns:", 0, 6))
                        && !username.isEmpty() && !credential.isEmpty()) authenticatedTurn = true;
                PeerConnection.IceServer.Builder builder = PeerConnection.IceServer.builder(value);
                if (!username.isEmpty()) builder.setUsername(username);
                if (!credential.isEmpty()) builder.setPassword(credential);
                servers.add(builder.createIceServer());
            }
        }
        if (!authenticatedTurn) throw new IllegalStateException("Worker response has no authenticated TURN server.");

        return new Result(servers, expiresAt, egressBytes, true, "Cloudflare TURN credentials ready.");
    }

    private static long safeInteger(JSONObject object, String field) {
        Object raw = object.opt(field);
        if (!(raw instanceof Number)) {
            throw new IllegalStateException("TURN Worker returned a non-numeric " + field + ".");
        }
        double value = ((Number) raw).doubleValue();
        if (!Double.isFinite(value) || value < 0.0d
                || value > RemoteCommandEnvelope.MAX_SAFE_INTEGER || value != Math.rint(value)) {
            throw new IllegalStateException("TURN Worker returned an unsafe integer " + field + ".");
        }
        long integer = ((Number) raw).longValue();
        if ((double) integer != value) {
            throw new IllegalStateException("TURN Worker returned an inexact integer " + field + ".");
        }
        return integer;
    }

    private static boolean validIceUrl(String value) {
        return value != null && (value.regionMatches(true, 0, "stun:", 0, 5)
                || value.regionMatches(true, 0, "stuns:", 0, 6)
                || value.regionMatches(true, 0, "turn:", 0, 5)
                || value.regionMatches(true, 0, "turns:", 0, 6));
    }
}
