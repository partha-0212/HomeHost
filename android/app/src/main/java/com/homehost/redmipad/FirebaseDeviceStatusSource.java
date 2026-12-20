package com.homehost.redmipad;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.DeviceStatusSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * Authenticated, read-only Firebase adapter for the shared device-status contract.
 *
 * It deliberately subscribes only to /users/{uid}/deviceStatus. WebRTC offers,
 * ICE candidates and other signalling payloads remain outside this telemetry feed.
 */
public final class FirebaseDeviceStatusSource implements DeviceStatusSource {
    private static final long STALE_AFTER_MILLIS = 90_000L;
    private static final String SOURCE = "Firebase Realtime Database deviceStatus";

    private final String localDeviceId;
    private final DatabaseReference root;
    private final CopyOnWriteArrayList<Registration> registrations = new CopyOnWriteArrayList<>();
    private final Object lock = new Object();
    private volatile DeviceStatusSnapshot current;
    private volatile boolean closed;
    private boolean attached;

    private final ValueEventListener listener = new ValueEventListener() {
        @Override public void onDataChange(DataSnapshot snapshot) {
            if (closed) return;
            current = parse(snapshot);
            dispatch(current);
        }

        @Override public void onCancelled(DatabaseError error) {
            if (closed) return;
            current = DeviceStatusSnapshot.error(localDeviceId,
                    "Device status could not be read: " + error.getMessage());
            dispatch(current);
        }
    };

    public FirebaseDeviceStatusSource(android.content.Context context) {
        android.content.Context appContext = context.getApplicationContext();
        this.localDeviceId = FirebaseRuntime.deviceId(appContext);
        DatabaseReference resolvedRoot = null;
        DeviceStatusSnapshot initial;
        try {
            com.google.firebase.FirebaseApp app = FirebaseRuntime.getApp(appContext);
            FirebaseAuth auth = FirebaseAuth.getInstance(app);
            if (auth.getCurrentUser() == null) {
                initial = DeviceStatusSnapshot.notAuthorized(localDeviceId,
                        "Sign in to the HomeHost account that owns these devices.");
            } else {
                resolvedRoot = FirebaseDatabase.getInstance(app).getReference()
                        .child("users").child(auth.getCurrentUser().getUid())
                        .child("deviceStatus");
                initial = DeviceStatusSnapshot.unavailable(localDeviceId,
                        "Waiting for the authenticated device-status feed.");
            }
        } catch (Exception error) {
            initial = DeviceStatusSnapshot.error(localDeviceId,
                    error.getMessage() == null ? "HomeHost status source could not initialise." : error.getMessage());
        }
        root = resolvedRoot;
        current = initial;
    }

    @Override public DeviceStatusSnapshot currentSnapshot() {
        return current;
    }

    @Override public Subscription observe(Executor callbackExecutor, Observer observer) {
        if (callbackExecutor == null || observer == null) {
            throw new IllegalArgumentException("An executor and observer are required.");
        }
        if (closed) throw new IllegalStateException("The device-status source is closed.");
        Registration registration = new Registration(callbackExecutor, observer);
        registrations.add(registration);
        callbackExecutor.execute(() -> {
            if (!registration.disposed && !closed) observer.onSnapshot(current);
        });
        attachIfNeeded();
        return registration;
    }

    private void attachIfNeeded() {
        if (root == null || closed) return;
        synchronized (lock) {
            if (!attached && !registrations.isEmpty()) {
                root.addValueEventListener(listener);
                attached = true;
            }
        }
    }

    private void detachIfUnused() {
        if (root == null) return;
        synchronized (lock) {
            if (attached && registrations.isEmpty()) {
                root.removeEventListener(listener);
                attached = false;
            }
        }
    }

    private void dispatch(DeviceStatusSnapshot snapshot) {
        for (Registration registration : registrations) {
            if (!registration.disposed) {
                registration.executor.execute(() -> {
                    if (!registration.disposed && !closed) registration.observer.onSnapshot(snapshot);
                });
            }
        }
    }

    @Override public void close() {
        closed = true;
        synchronized (lock) {
            if (attached && root != null) root.removeEventListener(listener);
            attached = false;
        }
        for (Registration registration : registrations) registration.disposed = true;
        registrations.clear();
    }

    private DeviceStatusSnapshot parse(DataSnapshot rootSnapshot) {
        long now = System.currentTimeMillis();
        if (!rootSnapshot.exists()) {
            return new DeviceStatusSnapshot(localDeviceId, now,
                    DeviceStatusSnapshot.Report.unknown(
                            "No device has published a live status record yet.", SOURCE));
        }

        List<DeviceStatusSnapshot.Device> devices = new ArrayList<>();
        boolean invalidRecord = false;
        for (DataSnapshot child : rootSnapshot.getChildren()) {
            DeviceStatusSnapshot.Device device = parseDevice(child, now);
            if (device != null) devices.add(device);
            else invalidRecord = true;
        }

        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report = invalidRecord
                ? DeviceStatusSnapshot.Report.stale(
                        Collections.unmodifiableList(devices), now, SOURCE,
                        "One or more device status records could not be parsed.")
                : DeviceStatusSnapshot.Report.current(
                        Collections.unmodifiableList(devices), now, SOURCE);
        return new DeviceStatusSnapshot(localDeviceId, now, report);
    }

    private DeviceStatusSnapshot.Device parseDevice(DataSnapshot node, long now) {
        String id = node.getKey();
        if (id == null || id.trim().isEmpty()) return null;
        long lastSeen = number(node.child("lastSeen"), -1L);
        String rawStatus = string(node.child("status"), "").toLowerCase();
        DeviceStatusSnapshot.Report<Long> lastSeenReport;
        if (lastSeen <= 0L) {
            lastSeenReport = DeviceStatusSnapshot.Report.unknown(
                    "No heartbeat timestamp has been reported.", SOURCE);
        } else if (now - lastSeen > STALE_AFTER_MILLIS) {
            lastSeenReport = DeviceStatusSnapshot.Report.stale(lastSeen, lastSeen, SOURCE,
                    "The last heartbeat is older than 90 seconds.");
        } else {
            lastSeenReport = DeviceStatusSnapshot.Report.current(lastSeen, lastSeen, SOURCE);
        }

        DeviceStatusSnapshot.Report<DeviceStatusSnapshot.ConnectionState> connection;
        if ("offline".equals(rawStatus) && lastSeen > 0L) {
            connection = DeviceStatusSnapshot.Report.current(
                    DeviceStatusSnapshot.ConnectionState.OFFLINE, lastSeen, SOURCE);
        } else if (("connecting".equals(rawStatus) || "starting".equals(rawStatus)) && lastSeen > 0L) {
            if (now - lastSeen <= STALE_AFTER_MILLIS) {
                connection = DeviceStatusSnapshot.Report.current(
                        DeviceStatusSnapshot.ConnectionState.CONNECTING, lastSeen, SOURCE);
            } else {
                connection = DeviceStatusSnapshot.Report.stale(
                        DeviceStatusSnapshot.ConnectionState.CONNECTING, lastSeen, SOURCE,
                        "The last connecting report is older than 90 seconds.");
            }
        } else if ("online".equals(rawStatus) && lastSeen > 0L) {
            if (now - lastSeen <= STALE_AFTER_MILLIS) {
                connection = DeviceStatusSnapshot.Report.current(
                        DeviceStatusSnapshot.ConnectionState.ONLINE, lastSeen, SOURCE);
            } else {
                connection = DeviceStatusSnapshot.Report.stale(
                        DeviceStatusSnapshot.ConnectionState.ONLINE, lastSeen, SOURCE,
                        "Heartbeat is older than 90 seconds; reachability is unconfirmed.");
            }
        } else {
            connection = DeviceStatusSnapshot.Report.unknown(
                    "The device has not published a recognised connection state.", SOURCE);
        }

        DeviceStatusSnapshot.Report<Integer> battery = intReport(node, "batteryPercent", 0, 100, now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> charging = boolReport(node, "charging", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> callStandby = boolReport(node, "callStandbyEnabled", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> activeCall = boolReport(node, "activeCall", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> cameraPermission = boolReport(node, "cameraPermission", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> microphonePermission = boolReport(node, "microphonePermission", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> notificationAccess = boolReport(node, "notificationAccess", now, lastSeen);
        DeviceStatusSnapshot.Report<Boolean> storageAccess = boolReport(node, "sharedStorageAccess", now, lastSeen);

        Long total = nullableNumber(node.child("storageTotalBytes"));
        Long available = nullableNumber(node.child("storageAvailableBytes"));
        DeviceStatusSnapshot.Report<DeviceStatusSnapshot.Storage> storage;
        if (total != null && available != null && total > 0L && available >= 0L && available <= total) {
            storage = valueWithFreshness(
                    new DeviceStatusSnapshot.Storage(total, available), observedAt(node, now), lastSeen, now);
        } else {
            storage = DeviceStatusSnapshot.Report.unknown(
                    "Shared-storage capacity has not been reported.", SOURCE);
        }

        DeviceStatusSnapshot.Report<Integer> sessionCount = intReport(
                node, "activeSessionCount", 0, Integer.MAX_VALUE, now, lastSeen);
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.ActiveSession>> sessions;
        Long sessionCountValue = nullableNumber(node.child("activeSessionCount"));
        if (sessionCountValue != null && sessionCountValue >= 0L) {
            List<DeviceStatusSnapshot.ActiveSession> items = new ArrayList<>();
            for (DataSnapshot sessionNode : node.child("activeSessions").getChildren()) {
                DeviceStatusSnapshot.ActiveSession item = parseSession(sessionNode, now);
                if (item != null) items.add(item);
            }
            if (items.size() == sessionCountValue.intValue()) {
                List<DeviceStatusSnapshot.ActiveSession> immutable = Collections.unmodifiableList(items);
                DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.ActiveSession>> freshness =
                        valueWithFreshness(immutable, observedAt(node, now), lastSeen, now);
                boolean sessionStale = false;
                for (DeviceStatusSnapshot.ActiveSession item : items) {
                    if (now - item.getUpdatedAtMillis() > STALE_AFTER_MILLIS) {
                        sessionStale = true;
                        break;
                    }
                }
                sessions = freshness.hasValue() && freshness.isCurrent() && sessionStale
                        ? DeviceStatusSnapshot.Report.stale(immutable, observedAt(node, now), SOURCE,
                                "One or more active browser sessions have not refreshed for 90 seconds.")
                        : freshness;
            } else {
                sessions = DeviceStatusSnapshot.Report.stale(Collections.unmodifiableList(items),
                        observedAt(node, now), SOURCE,
                        "The published active-session count and session details do not match.");
            }
        } else {
            sessions = DeviceStatusSnapshot.Report.unknown(
                    "Active session details have not been reported.", SOURCE);
        }

        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> transfers;
        Long transferCount = nullableNumber(node.child("activeTransferCount"));
        if (transferCount != null && transferCount >= 0L) {
            List<DeviceStatusSnapshot.Transfer> items = new ArrayList<>();
            DataSnapshot active = node.child("activeTransfers");
            for (DataSnapshot transferNode : active.getChildren()) {
                DeviceStatusSnapshot.Transfer transfer = parseTransfer(
                        transferNode, id, DeviceStatusSnapshot.TransferState.ACTIVE, now);
                if (transfer != null) items.add(transfer);
            }
            if (items.size() == transferCount.intValue()) {
                List<DeviceStatusSnapshot.Transfer> immutable = Collections.unmodifiableList(items);
                DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> freshness =
                        valueWithFreshness(immutable, observedAt(node, now), lastSeen, now);
                boolean transferStalled = false;
                for (DeviceStatusSnapshot.Transfer item : items) {
                    if (item.getState() == DeviceStatusSnapshot.TransferState.ACTIVE
                            && now - item.getUpdatedAtMillis() > STALE_AFTER_MILLIS) {
                        transferStalled = true;
                        break;
                    }
                }
                transfers = freshness.hasValue() && freshness.isCurrent() && transferStalled
                        ? DeviceStatusSnapshot.Report.stale(immutable, observedAt(node, now), SOURCE,
                                "Active transfer progress has not updated for 90 seconds.")
                        : freshness;
            } else {
                transfers = DeviceStatusSnapshot.Report.stale(Collections.unmodifiableList(items),
                        observedAt(node, now), SOURCE,
                        "The published active-transfer count and transfer details do not match.");
            }
        } else {
            transfers = DeviceStatusSnapshot.Report.unknown(
                    "No transfer telemetry has been published yet.", SOURCE);
        }

        DeviceStatusSnapshot.Report<DeviceStatusSnapshot.Transfer> lastTransfer;
        DataSnapshot last = node.child("lastTransfer");
        DeviceStatusSnapshot.Transfer lastValue = last.exists()
                ? parseTransfer(last, id, null, now) : null;
        lastTransfer = lastValue == null
                ? DeviceStatusSnapshot.Report.unknown("No completed transfer has been reported.", SOURCE)
                : DeviceStatusSnapshot.Report.current(lastValue, lastValue.getUpdatedAtMillis(), SOURCE);

        DeviceStatusSnapshot.Report<DeviceStatusSnapshot.TurnStatus> turn = parseTurn(node.child("turn"), now);

        return new DeviceStatusSnapshot.Device(
                id,
                string(node.child("name"), ""),
                string(node.child("manufacturer"), ""),
                string(node.child("model"), ""),
                string(node.child("platform"), ""),
                string(node.child("osVersion"), ""),
                string(node.child("appVersion"), ""),
                connection, lastSeenReport, battery, charging, storage,
                callStandby, activeCall, sessionCount, sessions, transfers, lastTransfer,
                cameraPermission, microphonePermission, notificationAccess, storageAccess, turn);
    }

    private DeviceStatusSnapshot.Report<DeviceStatusSnapshot.TurnStatus> parseTurn(
            DataSnapshot node, long now) {
        if (!node.exists()) return DeviceStatusSnapshot.Report.unknown(
                "Relay usage has not been reported.", SOURCE);
        Boolean enabledValue = node.child("enabled").getValue(Boolean.class);
        Long usageValue = nullableNumber(node.child("monthEgressBytes"));
        Long capValue = nullableNumber(node.child("capBytes"));
        long checked = number(node.child("checkedAt"), -1L);
        if (enabledValue == null || usageValue == null || capValue == null || capValue <= 0L || checked <= 0L) {
            return DeviceStatusSnapshot.Report.unknown(
                    "Relay usage has not been verified yet.", SOURCE);
        }
        boolean enabled = enabledValue;
        long usage = usageValue;
        long cap = capValue;
        DeviceStatusSnapshot.TurnStatus turn = new DeviceStatusSnapshot.TurnStatus(
                enabled, usage, cap, string(node.child("detail"), ""), checked);
        if (now - checked > STALE_AFTER_MILLIS * 5L) {
            return DeviceStatusSnapshot.Report.stale(turn, checked, SOURCE,
                    "Relay budget report is older than 7.5 minutes.");
        }
        return DeviceStatusSnapshot.Report.current(turn, checked, SOURCE);
    }

    private DeviceStatusSnapshot.ActiveSession parseSession(DataSnapshot node, long now) {
        String id = node.getKey();
        if (id == null || id.trim().isEmpty()) return null;
        long started = number(node.child("startedAt"), -1L);
        long updated = number(node.child("updatedAt"), -1L);
        if (started <= 0L || updated <= 0L) return null;
        try {
            return new DeviceStatusSnapshot.ActiveSession(
                    id,
                    string(node.child("kind"), "unknown"),
                    string(node.child("platform"), ""),
                    string(node.child("model"), ""),
                    string(node.child("userAgent"), ""),
                    string(node.child("connectionState"), ""),
                    started, updated);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private DeviceStatusSnapshot.Transfer parseTransfer(
            DataSnapshot node, String deviceId,
            DeviceStatusSnapshot.TransferState forcedState, long now) {
        String id = node.getKey();
        if (id == null) id = string(node.child("id"), "");
        String directionText = string(node.child("direction"), "").toUpperCase();
        String stateText = string(node.child("state"), "").toUpperCase();
        DeviceStatusSnapshot.TransferDirection direction;
        DeviceStatusSnapshot.TransferState state;
        try {
            direction = DeviceStatusSnapshot.TransferDirection.valueOf(directionText);
            state = forcedState != null ? forcedState : DeviceStatusSnapshot.TransferState.valueOf(stateText);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        long total = number(node.child("totalBytes"), -1L);
        long done = number(node.child("bytesTransferred"), -1L);
        long started = number(node.child("startedAt"), -1L);
        long updated = number(node.child("updatedAt"), -1L);
        if (total < 0L || done < 0L || (total > 0L && done > total)
                || started <= 0L || updated <= 0L) return null;
        try {
            return new DeviceStatusSnapshot.Transfer(id, deviceId,
                    string(node.child("fileName"), ""), direction, state,
                    done, total, started, updated);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private DeviceStatusSnapshot.Report<Boolean> boolReport(
            DataSnapshot node, String field, long now, long lastSeen) {
        Object value = node.child(field).getValue();
        if (!(value instanceof Boolean)) {
            return DeviceStatusSnapshot.Report.unknown(field + " has not been reported.", SOURCE);
        }
        return valueWithFreshness((Boolean) value, observedAt(node, now), lastSeen, now);
    }

    private DeviceStatusSnapshot.Report<Integer> intReport(
            DataSnapshot node, String field, int min, int max, long now, long lastSeen) {
        Long value = nullableNumber(node.child(field));
        if (value == null || value < min || value > max) {
            return DeviceStatusSnapshot.Report.unknown(field + " has not been reported.", SOURCE);
        }
        return valueWithFreshness(value.intValue(), observedAt(node, now), lastSeen, now);
    }

    private <T> DeviceStatusSnapshot.Report<T> valueWithFreshness(
            T value, long observedAt, long lastSeen, long now) {
        if (lastSeen <= 0L) {
            return DeviceStatusSnapshot.Report.unknown(
                    "No device heartbeat timestamp; freshness cannot be established.", SOURCE);
        }
        long timestamp = observedAt > 0L ? observedAt : lastSeen;
        if (now - lastSeen > STALE_AFTER_MILLIS) {
            return DeviceStatusSnapshot.Report.stale(value, timestamp, SOURCE,
                    "Device heartbeat is older than 90 seconds.");
        }
        return DeviceStatusSnapshot.Report.current(value, timestamp, SOURCE);
    }

    private static long observedAt(DataSnapshot node, long fallback) {
        long value = number(node.child("lastSeen"), -1L);
        return value > 0L ? value : Math.max(1L, fallback);
    }

    private static String string(DataSnapshot node, String fallback) {
        String value = node.getValue(String.class);
        return value == null ? fallback : value;
    }

    private static boolean bool(DataSnapshot node, boolean fallback) {
        Boolean value = node.getValue(Boolean.class);
        return value == null ? fallback : value;
    }

    private static Long nullableNumber(DataSnapshot node) {
        Object value = node.getValue();
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private static long number(DataSnapshot node, long fallback) {
        Long value = nullableNumber(node);
        return value == null ? fallback : value;
    }

    private final class Registration implements Subscription {
        final Executor executor;
        final Observer observer;
        volatile boolean disposed;

        Registration(Executor executor, Observer observer) {
            this.executor = executor;
            this.observer = observer;
        }

        @Override public void close() {
            if (disposed) return;
            disposed = true;
            registrations.remove(this);
            detachIfUnused();
        }
    }
}
