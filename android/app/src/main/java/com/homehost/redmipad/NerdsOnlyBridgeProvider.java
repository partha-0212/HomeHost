package com.homehost.redmipad;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * Signature-protected read-only bridge for the optional Nerds Only plugin.
 *
 * This games-only build does not run device services or expose account/notes data.
 * The provider therefore advertises the protocol while returning truthful
 * UNAVAILABLE/NOT_EXPOSED states. It is not a command endpoint.
 */
public final class NerdsOnlyBridgeProvider extends ContentProvider {
    private static final String[] COLUMNS = {
            NerdsOnlyBridgeContract.COLUMN_PROTOCOL_VERSION,
            NerdsOnlyBridgeContract.COLUMN_ACCOUNT_STATE,
            NerdsOnlyBridgeContract.COLUMN_STATUS_STATE,
            NerdsOnlyBridgeContract.COLUMN_NOTES_STATE,
            NerdsOnlyBridgeContract.COLUMN_CAPTURED_AT_MS,
            NerdsOnlyBridgeContract.COLUMN_PAYLOAD_JSON
    };

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        String path = uri == null ? "" : uri.getPath();
        final long capturedAtMs = System.currentTimeMillis();
        final String payload;
        if (NerdsOnlyBridgeContract.CAPABILITIES_PATH.equals(path)) {
            payload = "{\"host_role\":\"games_only\",\"account_state\":\"UNKNOWN\","
                    + "\"status_state\":\"UNAVAILABLE\",\"notes_state\":\"UNAVAILABLE\"}";
        } else if (NerdsOnlyBridgeContract.STATUS_PATH.equals(path)) {
            payload = "{\"local_device_id\":\"\",\"captured_at_ms\":" + capturedAtMs
                    + ",\"devices\":{\"availability\":\"UNAVAILABLE\","
                    + "\"detail\":\"The games app does not host device services.\","
                    + "\"source\":\"HomeHost games-only provider\"}}";
        } else if (NerdsOnlyBridgeContract.NOTES_PATH.equals(path)) {
            payload = "{\"captured_at_ms\":" + capturedAtMs
                    + ",\"notes\":{\"availability\":\"UNAVAILABLE\","
                    + "\"detail\":\"Notes are not provided by the games app.\","
                    + "\"source\":\"HomeHost games-only provider\"},"
                    + "\"selected_source_count\":{\"availability\":\"UNAVAILABLE\","
                    + "\"detail\":\"Notes are not provided by the games app.\","
                    + "\"source\":\"HomeHost games-only provider\"}}";
        } else {
            throw new IllegalArgumentException("Unknown Nerds Only bridge endpoint: " + path);
        }

        String[] requested = projection == null ? COLUMNS : projection;
        MatrixCursor cursor = new MatrixCursor(requested, 1);
        Object[] values = new Object[requested.length];
        for (int i = 0; i < requested.length; i++) {
            switch (requested[i]) {
                case NerdsOnlyBridgeContract.COLUMN_PROTOCOL_VERSION:
                    values[i] = NerdsOnlyBridgeContract.PROTOCOL_VERSION;
                    break;
                case NerdsOnlyBridgeContract.COLUMN_ACCOUNT_STATE:
                    values[i] = "UNKNOWN";
                    break;
                case NerdsOnlyBridgeContract.COLUMN_STATUS_STATE:
                    values[i] = "UNAVAILABLE";
                    break;
                case NerdsOnlyBridgeContract.COLUMN_NOTES_STATE:
                    values[i] = "UNAVAILABLE";
                    break;
                case NerdsOnlyBridgeContract.COLUMN_CAPTURED_AT_MS:
                    values[i] = capturedAtMs;
                    break;
                case NerdsOnlyBridgeContract.COLUMN_PAYLOAD_JSON:
                    values[i] = payload;
                    break;
                default:
                    throw new IllegalArgumentException("Unknown Nerds Only bridge column: " + requested[i]);
            }
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        if (uri == null) return null;
        String path = uri.getPath();
        if (NerdsOnlyBridgeContract.CAPABILITIES_PATH.equals(path)
                || NerdsOnlyBridgeContract.STATUS_PATH.equals(path)
                || NerdsOnlyBridgeContract.NOTES_PATH.equals(path)) {
            return "vnd.android.cursor.item/vnd.com.homehost.nerdsonly.bridge";
        }
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("The Nerds Only bridge is read-only.");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("The Nerds Only bridge is read-only.");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("The Nerds Only bridge is read-only.");
    }
}
