package com.homehost.redmipad;

import android.content.Context;

import com.google.firebase.database.DatabaseReference;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cloudflare TURN credentials and account-wide egress guard. The permanent key never leaves this tablet. */
public final class CloudflareTurnManager {
    public static final long HARD_CAP_BYTES = 250_000_000_000L; // 250 decimal GB; below the published 1,000 GB free allowance.
    private static final int CREDENTIAL_TTL_SECONDS = 7200;
    private static final String STUN_URL = "stun:stun.cloudflare.com:3478";
    private CloudflareTurnManager() { }

    public static final class Result {
        public final boolean turnEnabled;
        public final long monthEgressBytes;
        public final long expiresAtMillis;
        public final List<Map<String, Object>> firebaseIceServers;
        public final List<PeerConnection.IceServer> rtcIceServers;
        public final String status;

        Result(boolean enabled, long usage, long expires, List<Map<String, Object>> firebase,
               List<PeerConnection.IceServer> rtc, String status) {
            this.turnEnabled = enabled;
            this.monthEgressBytes = usage;
            this.expiresAtMillis = expires;
            this.firebaseIceServers = firebase;
            this.rtcIceServers = rtc;
            this.status = status;
        }
    }

    public static boolean isConfigured(Context context) {
        return !SecretStore.get(context, "cf_account_id").isEmpty()
                && !SecretStore.get(context, "cf_turn_key_id").isEmpty()
                && !SecretStore.get(context, "cf_turn_key_secret").isEmpty()
                && !SecretStore.get(context, "cf_analytics_token").isEmpty();
    }

    public static Result prepare(Context context) throws Exception {
        if (!isConfigured(context)) return stunOnly(0L, "TURN not configured; direct STUN connections only.");
        long usage = queryCurrentMonthEgress(context);
        if (usage >= HARD_CAP_BYTES) return stunOnly(usage, "TURN disabled: the 250 GB monthly safety cap has been reached.");

        String keyId = SecretStore.get(context, "cf_turn_key_id");
        String keySecret = SecretStore.get(context, "cf_turn_key_secret");
        JSONObject request = new JSONObject();
        request.put("ttl", CREDENTIAL_TTL_SECONDS);
        request.put("customIdentifier", "homehost-redmipad");
        JSONObject response = postJson(
                "https://rtc.live.cloudflare.com/v1/turn/keys/" + encodePathSegment(keyId) + "/credentials/generate-ice-servers",
                "Bearer " + keySecret, request);
        JSONArray raw = response.optJSONArray("iceServers");
        if (raw == null || raw.length() == 0) throw new IllegalStateException("Cloudflare returned no ICE servers.");

        ArrayList<Map<String, Object>> firebaseServers = new ArrayList<>();
        ArrayList<PeerConnection.IceServer> rtcServers = new ArrayList<>();
        boolean hasAuthenticatedTurnServer = false;
        for (int i = 0; i < raw.length(); i++) {
            JSONObject server = raw.getJSONObject(i);
            JSONArray urlsJson = server.optJSONArray("urls");
            if (urlsJson == null) {
                String single = server.optString("urls", "");
                if (single.isEmpty()) continue;
                urlsJson = new JSONArray().put(single);
            }
            ArrayList<String> urls = new ArrayList<>();
            for (int j = 0; j < urlsJson.length(); j++) {
                String url = urlsJson.optString(j, "");
                if (!url.isEmpty()) urls.add(url);
            }
            if (urls.isEmpty()) continue;

            String username = server.optString("username", "");
            String credential = server.optString("credential", "");
            for (String url : urls) {
                if ((url.startsWith("turn:") || url.startsWith("turns:"))
                        && !username.isEmpty() && !credential.isEmpty()) {
                    hasAuthenticatedTurnServer = true;
                }
            }
            Map<String, Object> item = new HashMap<>();
            item.put("urls", urls);
            if (!username.isEmpty()) item.put("username", username);
            if (!credential.isEmpty()) item.put("credential", credential);
            firebaseServers.add(item);

            for (String url : urls) {
                PeerConnection.IceServer.Builder builder = PeerConnection.IceServer.builder(url);
                if (!username.isEmpty()) builder.setUsername(username);
                if (!credential.isEmpty()) builder.setPassword(credential);
                rtcServers.add(builder.createIceServer());
            }
        }
        if (rtcServers.isEmpty() || !hasAuthenticatedTurnServer) {
            throw new IllegalStateException("Cloudflare did not return a TURN server with temporary username and password credentials.");
        }
        long expires = System.currentTimeMillis() + CREDENTIAL_TTL_SECONDS * 1000L;
        return new Result(true, usage, expires, firebaseServers, rtcServers,
                "TURN ready; monthly account egress is monitored and capped at 250 GB.");
    }

    public static long queryCurrentMonthEgress(Context context) throws Exception {
        String accountId = SecretStore.get(context, "cf_account_id");
        String analyticsToken = SecretStore.get(context, "cf_analytics_token");
        if (accountId.isEmpty() || analyticsToken.isEmpty()) throw new IllegalStateException("Cloudflare Account ID and read-only Account Analytics token are required for the TURN safety guard.");
        if (!accountId.matches("[A-Za-z0-9]{20,40}")) throw new IllegalArgumentException("Cloudflare Account ID format is invalid.");

        Instant now = Instant.now();
        Instant monthStart = YearMonth.from(now.atZone(ZoneOffset.UTC)).atDay(1)
                .atStartOfDay(ZoneOffset.UTC).toInstant();
        String start = DateTimeFormatter.ISO_INSTANT.format(monthStart);
        String end = DateTimeFormatter.ISO_INSTANT.format(now);
        String query = "query { viewer { accounts(filter: { accountTag: \"" + accountId + "\" }) { "
                + "callsTurnUsageAdaptiveGroups(filter: { date_geq: \"" + start + "\", date_leq: \"" + end
                + "\" }, limit: 10000, orderBy: [sum_egressBytes_DESC]) { dimensions { keyId } sum { egressBytes } } } } }";
        JSONObject request = new JSONObject();
        request.put("query", query);
        JSONObject response = postJson("https://api.cloudflare.com/client/v4/graphql", "Bearer " + analyticsToken, request);
        JSONArray errors = response.optJSONArray("errors");
        if (errors != null && errors.length() > 0) {
            throw new IllegalStateException("Cloudflare Analytics query failed: " + errors.toString());
        }
        JSONObject data = response.optJSONObject("data");
        if (data == null) throw new IllegalStateException("Cloudflare Analytics returned no data.");
        JSONObject viewer = data.optJSONObject("viewer");
        JSONArray accounts = viewer == null ? null : viewer.optJSONArray("accounts");
        if (accounts == null || accounts.length() == 0) throw new IllegalStateException("Cloudflare Analytics did not return the configured account.");
        JSONObject account = accounts.getJSONObject(0);
        JSONArray groups = account.optJSONArray("callsTurnUsageAdaptiveGroups");
        if (groups == null) throw new IllegalStateException("Cloudflare Analytics did not return the TURN usage field. Refusing to assume zero usage.");
        if (groups.length() >= 10000) throw new IllegalStateException("Cloudflare returned the maximum analytics group count. Refusing to assume the usage total is complete.");
        long total = 0L;
        for (int i = 0; i < groups.length(); i++) {
            JSONObject sum = groups.getJSONObject(i).optJSONObject("sum");
            if (sum == null) throw new IllegalStateException("Cloudflare returned a TURN usage group without a sum. Refusing to assume zero usage.");
            Object value = sum.opt("egressBytes");
            if (value instanceof Number) total = Math.addExact(total, ((Number) value).longValue());
            else if (value != null && !JSONObject.NULL.equals(value)) total = Math.addExact(total, Long.parseLong(value.toString()));
            else throw new IllegalStateException("Cloudflare returned a TURN usage group without egressBytes. Refusing to assume zero usage.");
        }
        return total;
    }

    public static void publish(DatabaseReference deviceRef, Result result) {
        Map<String, Object> status = new HashMap<>();
        status.put("configured", isStatusConfigured(result));
        status.put("enabled", result.turnEnabled);
        status.put("status", result.status);
        status.put("monthEgressBytes", result.monthEgressBytes);
        status.put("capBytes", HARD_CAP_BYTES);
        status.put("expiresAt", result.expiresAtMillis);
        status.put("checkedAt", System.currentTimeMillis());
        Map<String, Object> updates = new HashMap<>();
        updates.put("iceServers", result.firebaseIceServers);
        updates.put("turnStatus", status);
        // Publish credentials and their status as one atomic update, so clients never pair
        // a new status with an older ICE server list.
        deviceRef.updateChildren(updates);
    }

    private static boolean isStatusConfigured(Result result) {
        return result.turnEnabled || result.status.startsWith("TURN disabled:");
    }

    public static List<PeerConnection.IceServer> stunOnlyForRtc() {
        return stunOnly(0L, "STUN-only").rtcIceServers;
    }

    public static Result stunOnly(long usage, String status) {
        Map<String, Object> map = new HashMap<>();
        map.put("urls", Collections.singletonList(STUN_URL));
        List<Map<String, Object>> firebase = Collections.singletonList(map);
        List<PeerConnection.IceServer> rtc = Collections.singletonList(PeerConnection.IceServer.builder(STUN_URL).createIceServer());
        return new Result(false, usage, 0L, firebase, rtc, status);
    }

    private static JSONObject postJson(String address, String authorization, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setDoOutput(true);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", authorization);
        connection.setRequestProperty("Content-Type", "application/json");
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        String response;
        try (InputStream input = stream; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Cloudflare returned HTTP " + code + " with no response body.");
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) != -1) buffer.write(chunk, 0, count);
            response = buffer.toString(StandardCharsets.UTF_8.name());
        } finally { connection.disconnect(); }
        JSONObject json = new JSONObject(response);
        if (code < 200 || code >= 300) {
            String message = json.optString("errors", "");
            throw new IllegalStateException("Cloudflare API HTTP " + code + ". " + message);
        }
        if (json.has("success") && !json.optBoolean("success", true)) throw new IllegalStateException("Cloudflare API rejected the request: " + json.optJSONArray("errors"));
        return json;
    }

    private static String encodePathSegment(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]{10,80}")) throw new IllegalArgumentException("Cloudflare TURN key ID format is invalid.");
        return value;
    }
}
