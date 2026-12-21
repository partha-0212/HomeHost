package com.homehost.nerdsonly.plugin;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.DeviceStatusSource;
import com.homehost.nerdsonly.status.NoteEntry;
import com.homehost.nerdsonly.status.NotesSnapshot;
import com.homehost.nerdsonly.status.NotesSource;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Read-only adapters for the host app's signature-protected ContentProvider.
 *
 * The plugin never reads Firebase directly and never invents data when the host
 * provider is missing, unsigned, signed out or returns an incomplete payload.
 * Snapshot queries run off the main thread and refresh on provider notifications.
 */
public final class ProviderSnapshotSources {
    private static final String SOURCE = "HomeHost protocol v1 provider";

    private ProviderSnapshotSources() { }

    public static DeviceStatusSource createDeviceStatus(Context context) {
        return new DeviceStatusAdapter(context.getApplicationContext());
    }

    public static NotesSource createNotes(Context context) {
        return new NotesAdapter(context.getApplicationContext());
    }

    private interface JsonValueParser<T> {
        T parse(Object value) throws JSONException;
    }

    private static final class DeviceStatusAdapter implements DeviceStatusSource {
        private final ContentResolver resolver;
        private final ExecutorService io;
        private final Handler observerHandler = new Handler(Looper.getMainLooper());
        private final CopyOnWriteArrayList<DeviceRegistration> registrations =
                new CopyOnWriteArrayList<>();
        private final ContentObserver contentObserver;
        private volatile DeviceStatusSnapshot snapshot = DeviceStatusSnapshot.unavailable(
                "", "Waiting for the HomeHost read-only provider.");
        private volatile boolean closed;

        DeviceStatusAdapter(Context context) {
            resolver = context.getContentResolver();
            io = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "nerds-only-device-status");
                thread.setDaemon(true);
                return thread;
            });
            contentObserver = new ContentObserver(observerHandler) {
                @Override public void onChange(boolean selfChange) { refresh(); }
                @Override public void onChange(boolean selfChange, Uri uri) { refresh(); }
            };
            try {
                resolver.registerContentObserver(PluginContract.STATUS_URI, true, contentObserver);
            } catch (RuntimeException ignored) {
                // The provider may not be installed yet. A normal query will expose that state.
            }
        }

        @Override public DeviceStatusSnapshot currentSnapshot() {
            return snapshot;
        }

        @Override public Subscription observe(Executor callbackExecutor, Observer observer) {
            Objects.requireNonNull(callbackExecutor, "callbackExecutor");
            Objects.requireNonNull(observer, "observer");
            DeviceRegistration registration = new DeviceRegistration(callbackExecutor, observer);
            if (closed) {
                callbackExecutor.execute(() -> observer.onSnapshot(
                        DeviceStatusSnapshot.unavailable("", "The plugin data source is closed.")));
                return registration;
            }
            registrations.add(registration);
            callbackExecutor.execute(() -> {
                if (!registration.disposed) observer.onSnapshot(snapshot);
            });
            refresh();
            return registration;
        }

        private void refresh() {
            if (closed) return;
            try {
                io.execute(() -> {
                    DeviceStatusSnapshot next;
                    try {
                        next = readSnapshot();
                    } catch (SecurityException denied) {
                        next = DeviceStatusSnapshot.notAuthorized("",
                                "HomeHost denied access to its read-only status provider.");
                    } catch (ProtocolException mismatch) {
                        next = DeviceStatusSnapshot.error("", mismatch.getMessage());
                    } catch (JSONException | IllegalArgumentException malformed) {
                        next = DeviceStatusSnapshot.error("",
                                "HomeHost returned an invalid status payload.");
                    } catch (RuntimeException unavailable) {
                        next = DeviceStatusSnapshot.unavailable("",
                                "The HomeHost status provider is not available.");
                    }
                    publish(next);
                });
            } catch (RuntimeException rejected) {
                // The executor is shutting down; close() owns the final lifecycle.
            }
        }

        private DeviceStatusSnapshot readSnapshot() throws JSONException {
            try (Cursor cursor = resolver.query(PluginContract.STATUS_URI,
                    new String[]{PluginContract.COLUMN_PROTOCOL_VERSION,
                            PluginContract.COLUMN_PAYLOAD_JSON},
                    null, null, null)) {
                if (cursor == null || !cursor.moveToFirst()) {
                    return DeviceStatusSnapshot.unavailable("",
                            "HomeHost has not published a device-status snapshot.");
                }
                requireProtocol(cursor);
                int payloadColumn = cursor.getColumnIndex(PluginContract.COLUMN_PAYLOAD_JSON);
                if (payloadColumn < 0) throw new ProtocolException("Missing status payload column.");
                String payload = cursor.getString(payloadColumn);
                if (payload == null || payload.trim().isEmpty()) {
                    return DeviceStatusSnapshot.unavailable("",
                            "HomeHost has no current device-status payload.");
                }
                return parseDeviceSnapshot(new JSONObject(payload));
            }
        }

        private void publish(DeviceStatusSnapshot next) {
            snapshot = next;
            for (DeviceRegistration registration : registrations) {
                registration.deliver(next);
            }
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            try { resolver.unregisterContentObserver(contentObserver); }
            catch (RuntimeException ignored) { }
            for (DeviceRegistration registration : registrations) registration.close();
            io.shutdownNow();
        }

        private final class DeviceRegistration implements Subscription {
            final Executor executor;
            final Observer observer;
            volatile boolean disposed;

            DeviceRegistration(Executor executor, Observer observer) {
                this.executor = executor;
                this.observer = observer;
            }

            void deliver(DeviceStatusSnapshot value) {
                if (disposed) return;
                try { executor.execute(() -> {
                    if (!disposed) observer.onSnapshot(value);
                }); } catch (RuntimeException ignored) { }
            }

            @Override public void close() {
                disposed = true;
                registrations.remove(this);
            }
        }
    }

    private static final class NotesAdapter implements NotesSource {
        private final ContentResolver resolver;
        private final ExecutorService io;
        private final Handler observerHandler = new Handler(Looper.getMainLooper());
        private final CopyOnWriteArrayList<NotesRegistration> registrations =
                new CopyOnWriteArrayList<>();
        private final ContentObserver contentObserver;
        private volatile NotesSnapshot snapshot = NotesSnapshot.unavailable(
                "Waiting for the HomeHost read-only Notes provider.");
        private volatile boolean closed;

        NotesAdapter(Context context) {
            resolver = context.getContentResolver();
            io = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "nerds-only-notes");
                thread.setDaemon(true);
                return thread;
            });
            contentObserver = new ContentObserver(observerHandler) {
                @Override public void onChange(boolean selfChange) { refresh(); }
                @Override public void onChange(boolean selfChange, Uri uri) { refresh(); }
            };
            try {
                resolver.registerContentObserver(PluginContract.NOTES_URI, true, contentObserver);
            } catch (RuntimeException ignored) {
                // Provider install/signature permission is checked on query.
            }
        }

        @Override public NotesSnapshot currentSnapshot() {
            return snapshot;
        }

        @Override public Subscription observe(Executor callbackExecutor, Observer observer) {
            Objects.requireNonNull(callbackExecutor, "callbackExecutor");
            Objects.requireNonNull(observer, "observer");
            NotesRegistration registration = new NotesRegistration(callbackExecutor, observer);
            if (closed) {
                callbackExecutor.execute(() -> observer.onSnapshot(
                        NotesSnapshot.unavailable("The plugin Notes source is closed.")));
                return registration;
            }
            registrations.add(registration);
            callbackExecutor.execute(() -> {
                if (!registration.disposed) observer.onSnapshot(snapshot);
            });
            refresh();
            return registration;
        }

        @Override public void addFolderGrant(String uri, int grantFlags) {
            throw new UnsupportedOperationException(
                    "Notes folder grants must be created in HomeHost by the local device owner.");
        }

        @Override public void refresh() {
            if (closed) return;
            try {
                io.execute(() -> {
                    NotesSnapshot next;
                    try {
                        next = readSnapshot();
                    } catch (SecurityException denied) {
                        long now = Math.max(1L, System.currentTimeMillis());
                        String detail = "HomeHost denied access to its read-only Notes provider.";
                        next = new NotesSnapshot(now,
                                DeviceStatusSnapshot.Report.notAuthorized(detail, SOURCE),
                                DeviceStatusSnapshot.Report.notAuthorized(detail, SOURCE));
                    } catch (ProtocolException | JSONException | IllegalArgumentException malformed) {
                        next = NotesSnapshot.unknown(
                                "HomeHost returned an incompatible or invalid Notes payload.");
                    } catch (RuntimeException unavailable) {
                        next = NotesSnapshot.unavailable(
                                "The HomeHost Notes provider is not available.");
                    }
                    publish(next);
                });
            } catch (RuntimeException rejected) {
                // The executor is shutting down; close() owns the final lifecycle.
            }
        }

        private NotesSnapshot readSnapshot() throws JSONException {
            try (Cursor cursor = resolver.query(PluginContract.NOTES_URI,
                    new String[]{PluginContract.COLUMN_PROTOCOL_VERSION,
                            PluginContract.COLUMN_PAYLOAD_JSON},
                    null, null, null)) {
                if (cursor == null || !cursor.moveToFirst()) {
                    return NotesSnapshot.unavailable(
                            "HomeHost has not published a Notes snapshot.");
                }
                requireProtocol(cursor);
                int payloadColumn = cursor.getColumnIndex(PluginContract.COLUMN_PAYLOAD_JSON);
                if (payloadColumn < 0) throw new ProtocolException("Missing Notes payload column.");
                String payload = cursor.getString(payloadColumn);
                if (payload == null || payload.trim().isEmpty()) {
                    return NotesSnapshot.unavailable(
                            "HomeHost has no current Notes payload.");
                }
                return parseNotesSnapshot(new JSONObject(payload));
            }
        }

        @Override public void readNote(String noteId, Executor callbackExecutor,
                                       ReadCallback callback) {
            Objects.requireNonNull(callbackExecutor, "callbackExecutor");
            Objects.requireNonNull(callback, "callback");
            NoteEntry listed = findNote(noteId);
            if (listed == null) {
                callbackExecutor.execute(() -> callback.onError(
                        "That note is not present in the current host-approved Notes index."));
                return;
            }
            if (closed) {
                callbackExecutor.execute(() -> callback.onError(
                        "The HomeHost Notes provider is not available."));
                return;
            }
            try {
                io.execute(() -> {
                    NoteEntry note;
                    String text;
                    try {
                        Uri uri = Uri.parse(PluginContract.NOTES_URI.toString()
                                + "/" + Uri.encode(noteId));
                        try (Cursor cursor = resolver.query(uri,
                                new String[]{PluginContract.COLUMN_PROTOCOL_VERSION,
                                        PluginContract.COLUMN_NOTE_JSON,
                                        PluginContract.COLUMN_NOTE_TEXT},
                                null, null, null)) {
                            if (cursor == null || !cursor.moveToFirst()) {
                                throw new IllegalStateException("HomeHost could not read that note.");
                            }
                            requireProtocol(cursor);
                            int noteColumn = cursor.getColumnIndex(PluginContract.COLUMN_NOTE_JSON);
                            int textColumn = cursor.getColumnIndex(PluginContract.COLUMN_NOTE_TEXT);
                            if (noteColumn < 0 || textColumn < 0) {
                                throw new ProtocolException("Missing read-only note detail columns.");
                            }
                            String noteJson = cursor.getString(noteColumn);
                            text = cursor.getString(textColumn);
                            if (noteJson == null || text == null) {
                                throw new IllegalStateException("HomeHost returned incomplete note content.");
                            }
                            note = parseNote(new JSONObject(noteJson));
                            if (!listed.getId().equals(note.getId())) {
                                throw new SecurityException("The host returned a different note identifier.");
                            }
                        }
                    } catch (SecurityException denied) {
                        callbackExecutor.execute(() -> callback.onError(
                                "HomeHost did not authorise reading this note."));
                        return;
                    } catch (JSONException | RuntimeException error) {
                        callbackExecutor.execute(() -> callback.onError(
                                "HomeHost could not read this note. Check its folder grant and try again."));
                        return;
                    }
                    NoteEntry result = note;
                    String body = text;
                    callbackExecutor.execute(() -> callback.onRead(result, body));
                });
            } catch (RuntimeException rejected) {
                callbackExecutor.execute(() -> callback.onError(
                        "The plugin Notes reader is not available."));
            }
        }

        private NoteEntry findNote(String noteId) {
            if (noteId == null || !snapshot.getNotes().hasValue()) return null;
            for (NoteEntry note : snapshot.getNotes().getValue()) {
                if (noteId.equals(note.getId())) return note;
            }
            return null;
        }

        private void publish(NotesSnapshot next) {
            snapshot = next;
            for (NotesRegistration registration : registrations) {
                registration.deliver(next);
            }
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            try { resolver.unregisterContentObserver(contentObserver); }
            catch (RuntimeException ignored) { }
            for (NotesRegistration registration : registrations) registration.close();
            io.shutdownNow();
        }

        private final class NotesRegistration implements Subscription {
            final Executor executor;
            final Observer observer;
            volatile boolean disposed;

            NotesRegistration(Executor executor, Observer observer) {
                this.executor = executor;
                this.observer = observer;
            }

            void deliver(NotesSnapshot value) {
                if (disposed) return;
                try { executor.execute(() -> {
                    if (!disposed) observer.onSnapshot(value);
                }); } catch (RuntimeException ignored) { }
            }

            @Override public void close() {
                disposed = true;
                registrations.remove(this);
            }
        }
    }

    private static void requireProtocol(Cursor cursor) {
        int column = cursor.getColumnIndex(PluginContract.COLUMN_PROTOCOL_VERSION);
        if (column < 0 || cursor.getInt(column) != PluginContract.PROTOCOL_VERSION) {
            throw new ProtocolException("The HomeHost provider protocol version does not match.");
        }
    }

    private static DeviceStatusSnapshot parseDeviceSnapshot(JSONObject json) throws JSONException {
        String localDeviceId = optionalString(json, "local_device_id");
        long capturedAt = requiredLong(json, "captured_at_ms");
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> devices =
                parseReport(json.getJSONObject("devices"), value -> {
                    JSONArray array = asArray(value);
                    List<DeviceStatusSnapshot.Device> result = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        result.add(parseDevice(array.getJSONObject(i)));
                    }
                    return result;
                });
        return new DeviceStatusSnapshot(localDeviceId, capturedAt, devices);
    }

    private static DeviceStatusSnapshot.Device parseDevice(JSONObject json) throws JSONException {
        return new DeviceStatusSnapshot.Device(
                optionalString(json, "id"),
                optionalString(json, "name"),
                optionalString(json, "manufacturer"),
                optionalString(json, "model"),
                optionalString(json, "platform"),
                optionalString(json, "os_version"),
                optionalString(json, "app_version"),
                parseReport(json.getJSONObject("connection"), v ->
                        DeviceStatusSnapshot.ConnectionState.valueOf(asString(v))),
                parseReport(json.getJSONObject("last_seen_ms"), ProviderSnapshotSources::asLong),
                parseReport(json.getJSONObject("battery_percent"), ProviderSnapshotSources::asInt),
                parseReport(json.getJSONObject("charging"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("storage"), ProviderSnapshotSources::parseStorage),
                parseReport(json.getJSONObject("call_standby_enabled"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("active_call"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("active_session_count"), ProviderSnapshotSources::asInt),
                parseReport(json.getJSONObject("active_sessions"), value -> {
                    JSONArray array = asArray(value);
                    List<DeviceStatusSnapshot.ActiveSession> result = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        result.add(parseActiveSession(array.getJSONObject(i)));
                    }
                    return result;
                }),
                parseReport(json.getJSONObject("active_transfers"), value -> {
                    JSONArray array = asArray(value);
                    List<DeviceStatusSnapshot.Transfer> result = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        result.add(parseTransfer(array.getJSONObject(i)));
                    }
                    return result;
                }),
                parseReport(json.getJSONObject("last_transfer"), value -> parseTransfer(asObject(value))),
                parseReport(json.getJSONObject("camera_permission"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("microphone_permission"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("notification_access"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("shared_storage_access"), ProviderSnapshotSources::asBoolean),
                parseReport(json.getJSONObject("turn_status"), ProviderSnapshotSources::parseTurnStatus)
        );
    }

    private static NotesSnapshot parseNotesSnapshot(JSONObject json) throws JSONException {
        long capturedAt = requiredLong(json, "captured_at_ms");
        DeviceStatusSnapshot.Report<List<NoteEntry>> notes =
                parseReport(json.getJSONObject("notes"), value -> {
                    JSONArray array = asArray(value);
                    List<NoteEntry> result = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        result.add(parseNote(array.getJSONObject(i)));
                    }
                    return result;
                });
        DeviceStatusSnapshot.Report<Integer> sourceCount =
                parseReport(json.getJSONObject("selected_source_count"),
                        ProviderSnapshotSources::asInt);
        return new NotesSnapshot(capturedAt, notes, sourceCount);
    }

    private static NoteEntry parseNote(JSONObject json) throws JSONException {
        return new NoteEntry(
                requiredString(json, "id"),
                requiredString(json, "title"),
                optionalString(json, "mime_type"),
                json.has("size_bytes") ? requiredLong(json, "size_bytes") : -1L,
                json.has("modified_at_ms") ? requiredLong(json, "modified_at_ms") : 0L,
                optionalString(json, "source_label"));
    }

    private static DeviceStatusSnapshot.Transfer parseTransfer(JSONObject json) throws JSONException {
        return new DeviceStatusSnapshot.Transfer(
                optionalString(json, "id"),
                optionalString(json, "device_id"),
                optionalString(json, "file_name"),
                DeviceStatusSnapshot.TransferDirection.valueOf(requiredString(json, "direction")),
                DeviceStatusSnapshot.TransferState.valueOf(requiredString(json, "state")),
                requiredLong(json, "bytes_transferred"),
                requiredLong(json, "total_bytes"),
                requiredLong(json, "started_at_ms"),
                requiredLong(json, "updated_at_ms"));
    }

    private static DeviceStatusSnapshot.ActiveSession parseActiveSession(JSONObject json)
            throws JSONException {
        return new DeviceStatusSnapshot.ActiveSession(
                optionalString(json, "id"),
                optionalString(json, "kind"),
                optionalString(json, "platform"),
                optionalString(json, "model"),
                optionalString(json, "user_agent"),
                optionalString(json, "connection_state"),
                requiredLong(json, "started_at_ms"),
                requiredLong(json, "updated_at_ms"));
    }

    private static DeviceStatusSnapshot.Storage parseStorage(Object value) throws JSONException {
        JSONObject json = asObject(value);
        return new DeviceStatusSnapshot.Storage(
                requiredLong(json, "total_bytes"),
                requiredLong(json, "available_bytes"));
    }

    private static DeviceStatusSnapshot.TurnStatus parseTurnStatus(Object value) throws JSONException {
        JSONObject json = asObject(value);
        return new DeviceStatusSnapshot.TurnStatus(
                requiredBoolean(json, "enabled"),
                requiredLong(json, "month_egress_bytes"),
                requiredLong(json, "cap_bytes"),
                optionalString(json, "detail"),
                requiredLong(json, "checked_at_ms"));
    }

    private static <T> DeviceStatusSnapshot.Report<T> parseReport(
            JSONObject json, JsonValueParser<T> parser) throws JSONException {
        DeviceStatusSnapshot.Availability availability =
                DeviceStatusSnapshot.Availability.valueOf(requiredString(json, "availability"));
        String source = optionalString(json, "source");
        String detail = optionalString(json, "detail");
        switch (availability) {
            case CURRENT:
            case STALE: {
                Object rawValue = json.get("value");
                if (rawValue == JSONObject.NULL) throw new JSONException("A valued report has null value.");
                T value = parser.parse(rawValue);
                long observedAt = requiredLong(json, "observed_at_ms");
                return availability == DeviceStatusSnapshot.Availability.CURRENT
                        ? DeviceStatusSnapshot.Report.current(value, observedAt, source)
                        : DeviceStatusSnapshot.Report.stale(value, observedAt, source, detail);
            }
            case UNAVAILABLE:
                return DeviceStatusSnapshot.Report.unavailable(detail, source);
            case NOT_AUTHORIZED:
                return DeviceStatusSnapshot.Report.notAuthorized(detail, source);
            case UNKNOWN:
                return DeviceStatusSnapshot.Report.unknown(detail, source);
            case ERROR:
                return DeviceStatusSnapshot.Report.error(detail, source);
            default:
                throw new JSONException("Unsupported report availability.");
        }
    }

    private static JSONArray asArray(Object value) throws JSONException {
        if (!(value instanceof JSONArray)) throw new JSONException("Expected JSON array.");
        return (JSONArray) value;
    }

    private static JSONObject asObject(Object value) throws JSONException {
        if (!(value instanceof JSONObject)) throw new JSONException("Expected JSON object.");
        return (JSONObject) value;
    }

    private static String asString(Object value) throws JSONException {
        if (!(value instanceof String)) throw new JSONException("Expected string.");
        return (String) value;
    }

    private static String requiredString(JSONObject json, String key) throws JSONException {
        Object value = json.get(key);
        if (!(value instanceof String)) throw new JSONException("Invalid string field: " + key);
        return (String) value;
    }

    private static String optionalString(JSONObject json, String key) {
        Object value = json.opt(key);
        return value instanceof String ? (String) value : "";
    }

    private static long requiredLong(JSONObject json, String key) throws JSONException {
        Object value = json.get(key);
        if (!(value instanceof Number)) throw new JSONException("Invalid numeric field: " + key);
        return ((Number) value).longValue();
    }

    private static long asLong(Object value) throws JSONException {
        if (!(value instanceof Number)) throw new JSONException("Expected number.");
        return ((Number) value).longValue();
    }

    private static int asInt(Object value) throws JSONException {
        if (!(value instanceof Number)) throw new JSONException("Expected integer.");
        double number = ((Number) value).doubleValue();
        int cast = ((Number) value).intValue();
        if (number != cast) throw new JSONException("Expected whole-number integer.");
        return cast;
    }

    private static Boolean asBoolean(Object value) throws JSONException {
        if (!(value instanceof Boolean)) throw new JSONException("Expected boolean.");
        return (Boolean) value;
    }

    private static boolean requiredBoolean(JSONObject json, String key) throws JSONException {
        Object value = json.get(key);
        if (!(value instanceof Boolean)) throw new JSONException("Invalid boolean field: " + key);
        return (Boolean) value;
    }

    private static final class ProtocolException extends RuntimeException {
        ProtocolException(String message) { super(message); }
    }
}
