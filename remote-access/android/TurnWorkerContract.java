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
    public static final int MAX_RESPONSE_BYTES = 65_536;
    public static final int MAX_ICE_SERVERS = 16;
    public static final int MAX_URLS_PER_SERVER = 16;
    public static final int MAX_ICE_URL_CHARS = 512;
    public static final int MAX_CREDENTIAL_FIELD_CHARS = 2_048;
    public static final int MAX_SUCCESS_STATUS = 200;
    public static final int PREFLIGHT_STATUS = 204;
}
