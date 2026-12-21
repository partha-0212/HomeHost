package com.mochihub.remote;

/** Shared native constants for the Cloudflare Worker protocol-v1 response boundary. */
public final class TurnWorkerContract {
    private TurnWorkerContract() { }

    public static final String METHOD = "POST";
    public static final String PATH = "/turn-credentials";
    public static final String PROVIDER = "cloudflare-realtime-turn";
    public static final int REQUEST_BODY_BYTES = 0;
    public static final int TTL_SECONDS = 600;
    public static final long EXPIRY_CLOCK_SKEW_MS = 60_000L;
    public static final long ISSUANCE_STOP_BYTES = 200_000_000_000L;
    public static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;
    public static final int MAX_RESPONSE_BYTES = 65_536;
    public static final int MAX_ICE_SERVERS = 16;
    public static final int MAX_URLS_PER_SERVER = 16;
    public static final int MAX_ICE_URL_CHARS = 512;
    public static final int MAX_CREDENTIAL_FIELD_CHARS = 2_048;
    public static final int SUCCESS_STATUS = 200;
    public static final int PREFLIGHT_STATUS = 204;

    public static int expectedErrorStatus(String code) {
        if (code == null) return -1;
        switch (code) {
            case "not_found": return 404;
            case "unauthorized": return 401;
            case "origin_denied":
            case "owner_account_required": return 403;
            case "method_not_allowed": return 405;
            case "invalid_content_length":
            case "request_body_not_allowed": return 400;
            case "request_too_large": return 413;
            case "relay_budget_reached": return 429;
            case "relay_unavailable": return 503;
            default: return -1;
        }
    }
}
