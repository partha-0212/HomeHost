package com.homehost.redmipad;

/**
 * Versioned, read-only contract exposed to the separately installed Nerds Only plugin.
 *
 * Keep these identifiers in sync with workbench/nerds-only/plugin's PluginContract.
 * The core intentionally reports unavailable values until a separately approved
 * capability adapter exists; it never fabricates device, account or notes telemetry.
 */
public final class NerdsOnlyBridgeContract {
    public static final int PROTOCOL_VERSION = 1;

    public static final String PLUGIN_PACKAGE = "com.homehost.nerdsonly.plugin";
    public static final String HOST_PACKAGE = "com.homehost.redmipad";
    public static final String HOST_READ_PERMISSION =
            "com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS";
    public static final String HOST_PROVIDER_AUTHORITY =
            "com.homehost.redmipad.nerdsonly.bridge";

    public static final String CAPABILITIES_PATH = "/v1/capabilities";
    public static final String STATUS_PATH = "/v1/status";
    public static final String NOTES_PATH = "/v1/notes";

    public static final String COLUMN_PROTOCOL_VERSION = "protocol_version";
    public static final String COLUMN_ACCOUNT_STATE = "account_state";
    public static final String COLUMN_STATUS_STATE = "status_state";
    public static final String COLUMN_NOTES_STATE = "notes_state";
    public static final String COLUMN_CAPTURED_AT_MS = "captured_at_ms";
    public static final String COLUMN_PAYLOAD_JSON = "payload_json";

    private NerdsOnlyBridgeContract() { }
}
