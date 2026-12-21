package com.homehost.remotelab;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Loads short-lived Metered TURN credentials without embedding provider secrets in the APK. */
public final class TurnConfig {
    private static final String PREFS = "remote_lab_network";
    private static final String KEY_CREDENTIALS_URL = "metered_turn_credentials_url";
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 8000;

    public interface Callback {
        void onLoaded(List<PeerConnection.IceServer> servers, String message);
    }

    private TurnConfig() { }

    public static String getCredentialsUrl(Context context) {
        return preferences(context).getString(KEY_CREDENTIALS_URL, "");
    }

    public static void saveCredentialsUrl(Context context, String value) {
        preferences(context).edit().putString(KEY_CREDENTIALS_URL, value == null ? "" : value.trim()).apply();
    }

    public static boolean isConfigured(Context context) {
        String value = getCredentialsUrl(context);
        return value.startsWith("https://") && value.contains("/api/v1/turn/credentials")
                && value.contains("apiKey=");
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<PeerConnection.IceServer> stunOnlyServers() {
        return Arrays.asList(
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());
    }

    /** Fetches the provider's expiring credentials off the UI thread and returns to the main thread. */
    public static void load(Context context, Callback callback) {
        final String endpoint = getCredentialsUrl(context);
        new Thread(() -> {
            List<PeerConnection.IceServer> servers = new ArrayList<>(stunOnlyServers());
            String message;
            if (endpoint == null || endpoint.trim().isEmpty()) {
                message = "TURN not configured · trying direct P2P only";
            } else if (!endpoint.startsWith("https://")
                    || !endpoint.contains("/api/v1/turn/credentials")
                    || !endpoint.contains("apiKey=")) {
                message = "TURN URL invalid · trying direct P2P only";
            } else {
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) new URL(endpoint).openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                    connection.setReadTimeout(READ_TIMEOUT_MS);
                    connection.setRequestProperty("Accept", "application/json");
                    int status = connection.getResponseCode();
                    InputStream stream = status >= 200 && status < 300
                            ? connection.getInputStream() : connection.getErrorStream();
                    if (stream == null) throw new IllegalStateException("TURN provider returned HTTP " + status);
                    StringBuilder body = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) body.append(line);
                    }
                    if (status < 200 || status >= 300) {
                        throw new IllegalStateException("TURN provider HTTP " + status);
                    }
                    int added = appendTurnServers(new JSONArray(body.toString()), servers);
                    if (added == 0) {
                        throw new IllegalStateException("No usable TURN entries in provider response");
                    }
                    message = "TURN relay ready · cross-network fallback enabled";
                } catch (Exception error) {
                    message = "TURN unavailable (" + safeMessage(error) + ") · direct P2P fallback";
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }
            List<PeerConnection.IceServer> result = servers;
            String statusMessage = message;
            new Handler(Looper.getMainLooper()).post(() -> callback.onLoaded(result, statusMessage));
        }, "RemoteLab-TURN-config").start();
    }

    private static int appendTurnServers(JSONArray entries, List<PeerConnection.IceServer> output) {
        int count = 0;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject item = entries.optJSONObject(i);
            if (item == null) continue;
            String username = item.optString("username", "");
            String credential = item.optString("credential", item.optString("password", ""));
            Object urls = item.has("urls") ? item.opt("urls") : item.opt("url");
            if (urls instanceof String) {
                count += addTurnUrl((String) urls, username, credential, output);
            } else if (urls instanceof JSONArray) {
                JSONArray urlArray = (JSONArray) urls;
                for (int j = 0; j < urlArray.length(); j++) {
                    count += addTurnUrl(urlArray.optString(j, ""), username, credential, output);
                }
            }
        }
        return count;
    }

    private static int addTurnUrl(String value, String username, String credential,
                                  List<PeerConnection.IceServer> output) {
        String url = value == null ? "" : value.trim();
        if (!(url.startsWith("turn:") || url.startsWith("turns:"))
                || username.isEmpty() || credential.isEmpty()) return 0;
        try {
            output.add(PeerConnection.IceServer.builder(url)
                    .setUsername(username)
                    .setPassword(credential)
                    .createIceServer());
            return 1;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return error.getClass().getSimpleName();
        return message.length() > 90 ? message.substring(0, 90) : message;
    }
}
