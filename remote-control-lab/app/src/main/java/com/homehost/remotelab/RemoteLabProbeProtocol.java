package com.homehost.remotelab;

/** Shared wire-level contract for the isolated, data-only WebRTC feasibility probe. */
public final class RemoteLabProbeProtocol {
    public static final String MODE = "data_probe_v1";
    public static final String CHANNEL = "remote-lab-probe-v1";
    public static final String ROLE_HOST = "host";
    public static final String ROLE_CONTROLLER = "controller";

    public static final long APPROVAL_TIMEOUT_MS = 180_000L;
    public static final long CONNECTION_TIMEOUT_MS = 35_000L;
    public static final long PING_INTERVAL_MS = 2_000L;

    private RemoteLabProbeProtocol() { }

    public static boolean isDataOnlyMode(String mode) {
        return MODE.equalsIgnoreCase(mode == null ? "" : mode.trim());
    }

    public static boolean isTerminalState(String state) {
        if (state == null) return false;
        switch (state.trim().toLowerCase(java.util.Locale.US)) {
            case "denied":
            case "expired":
            case "host_unavailable":
            case "busy":
            case "timeout":
            case "failed":
            case "closed":
            case "cancelled":
                return true;
            default:
                return false;
        }
    }

    public static String ping(long id) { return "PING:" + id; }
    public static String pong(long id) { return "PONG:" + id; }

    public static Long readPingId(String message, String prefix) {
        if (message == null || prefix == null || !message.startsWith(prefix)) return null;
        try {
            return Long.parseLong(message.substring(prefix.length()));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
