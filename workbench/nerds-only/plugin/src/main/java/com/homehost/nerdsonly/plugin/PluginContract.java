package com.homehost.nerdsonly.plugin;

import android.net.Uri;

/**
 * Stable public contract between the separately installed Nerds Only plugin and HomeHost.
 * The host-side ContentProvider is deliberately implemented by the game-app workstream.
 */
public final class PluginContract {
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

    public static final Uri CAPABILITIES_URI =
            Uri.parse("content://" + HOST_PROVIDER_AUTHORITY + CAPABILITIES_PATH);
    public static final Uri STATUS_URI =
            Uri.parse("content://" + HOST_PROVIDER_AUTHORITY + STATUS_PATH);
    public static final Uri NOTES_URI =
            Uri.parse("content://" + HOST_PROVIDER_AUTHORITY + NOTES_PATH);

    public static final String COLUMN_PROTOCOL_VERSION = "protocol_version";
    public static final String COLUMN_ACCOUNT_STATE = "account_state";
    public static final String COLUMN_STATUS_STATE = "status_state";
    public static final String COLUMN_NOTES_STATE = "notes_state";
    public static final String COLUMN_CAPTURED_AT_MS = "captured_at_ms";
    public static final String COLUMN_PAYLOAD_JSON = "payload_json";
    public static final String COLUMN_NOTE_JSON = "note_json";
    public static final String COLUMN_NOTE_TEXT = "text";

    private PluginContract() { }
}
