package com.homehost.nerdsonly.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Immutable, read-only snapshot of device and service telemetry.
 *
 * Missing values are represented explicitly. A missing battery report is not 0%;
 * an unavailable transfer feed is not an empty queue; and an old online heartbeat
 * is not proof that a device is still reachable.
 */
public final class DeviceStatusSnapshot {
    public enum Availability {
        CURRENT, STALE, UNAVAILABLE, NOT_AUTHORIZED, UNKNOWN, ERROR
    }

    public enum ConnectionState {
        ONLINE, OFFLINE, CONNECTING, UNKNOWN
    }

    public enum TransferDirection {
        UPLOAD, DOWNLOAD
    }

    public enum TransferState {
        ACTIVE, COMPLETED, FAILED, CANCELLED, INTERRUPTED
    }

    public static final class Report<T> {
        private final Availability availability;
        private final T value;
        private final long observedAtMillis;
        private final String source;
        private final String detail;

        private Report(Availability availability, T value, long observedAtMillis,
                       String source, String detail) {
            this.availability = Objects.requireNonNull(availability, "availability");
            boolean carriesValue = availability == Availability.CURRENT
                    || availability == Availability.STALE;
            if (carriesValue != (value != null)) {
                throw new IllegalArgumentException("Only current or stale reports may carry a value.");
            }
            if (carriesValue && observedAtMillis <= 0L) {
                throw new IllegalArgumentException("A valued report requires an observation timestamp.");
            }
            if (carriesValue && clean(source).isEmpty()) {
                throw new IllegalArgumentException("A valued report requires its source.");
            }
            this.value = value;
            this.observedAtMillis = Math.max(0L, observedAtMillis);
            this.source = clean(source);
            this.detail = clean(detail);
        }

        public static <T> Report<T> current(T value, long observedAtMillis, String source) {
            return new Report<>(Availability.CURRENT, Objects.requireNonNull(value, "value"),
                    observedAtMillis, source, "");
        }

        public static <T> Report<T> stale(T value, long observedAtMillis,
                                          String source, String detail) {
            return new Report<>(Availability.STALE, Objects.requireNonNull(value, "value"),
                    observedAtMillis, source, detail);
        }

        public static <T> Report<T> unavailable(String detail, String source) {
            return new Report<>(Availability.UNAVAILABLE, null, 0L, source, detail);
        }

        public static <T> Report<T> notAuthorized(String detail, String source) {
            return new Report<>(Availability.NOT_AUTHORIZED, null, 0L, source, detail);
        }

        public static <T> Report<T> unknown(String detail, String source) {
            return new Report<>(Availability.UNKNOWN, null, 0L, source, detail);
        }

        public static <T> Report<T> error(String detail, String source) {
            return new Report<>(Availability.ERROR, null, 0L, source, detail);
        }

        public Availability getAvailability() { return availability; }
        public T getValue() { return value; }
        public long getObservedAtMillis() { return observedAtMillis; }
        public String getSource() { return source; }
        public String getDetail() { return detail; }
        public boolean hasValue() {
            return availability == Availability.CURRENT || availability == Availability.STALE;
        }
        public boolean isCurrent() { return availability == Availability.CURRENT; }
        public boolean isStale() { return availability == Availability.STALE; }
    }

    public static final class Storage {
        private final long totalBytes;
        private final long availableBytes;

        public Storage(long totalBytes, long availableBytes) {
            if (totalBytes <= 0L || availableBytes < 0L || availableBytes > totalBytes) {
                throw new IllegalArgumentException("Storage capacity values are invalid.");
            }
            this.totalBytes = totalBytes;
            this.availableBytes = availableBytes;
        }

        public long getTotalBytes() { return totalBytes; }
        public long getAvailableBytes() { return availableBytes; }
        public long getUsedBytes() { return totalBytes - availableBytes; }
        public OptionalInt getUsedPercent() {
            return OptionalInt.of((int) Math.round(getUsedBytes() * 100.0d / totalBytes));
        }
    }

    public static final class Transfer {
        private final String id;
        private final String deviceId;
        private final String fileName;
        private final TransferDirection direction;
        private final TransferState state;
        private final long bytesTransferred;
        private final long totalBytes;
        private final long startedAtMillis;
        private final long updatedAtMillis;

        public Transfer(String id, String deviceId, String fileName,
                        TransferDirection direction, TransferState state,
                        long bytesTransferred, long totalBytes,
                        long startedAtMillis, long updatedAtMillis) {
            if (bytesTransferred < 0L || totalBytes < 0L
                    || (totalBytes > 0L && bytesTransferred > totalBytes)
                    || startedAtMillis <= 0L || updatedAtMillis <= 0L) {
                throw new IllegalArgumentException("Transfer telemetry is invalid.");
            }
            this.id = clean(id);
            this.deviceId = clean(deviceId);
            this.fileName = clean(fileName);
            this.direction = Objects.requireNonNull(direction, "direction");
            this.state = Objects.requireNonNull(state, "state");
            this.bytesTransferred = bytesTransferred;
            this.totalBytes = totalBytes;
            this.startedAtMillis = startedAtMillis;
            this.updatedAtMillis = updatedAtMillis;
        }

        public String getId() { return id; }
        public String getDeviceId() { return deviceId; }
        public String getFileName() { return fileName; }
        public TransferDirection getDirection() { return direction; }
        public TransferState getState() { return state; }
        public long getBytesTransferred() { return bytesTransferred; }
        public long getTotalBytes() { return totalBytes; }
        public long getStartedAtMillis() { return startedAtMillis; }
        public long getUpdatedAtMillis() { return updatedAtMillis; }
        public OptionalInt getProgressPercent() {
            if (totalBytes <= 0L) return OptionalInt.empty();
            return OptionalInt.of((int) Math.min(100L,
                    Math.round(bytesTransferred * 100.0d / totalBytes)));
        }
    }

    public static final class ActiveSession {
        private final String id;
        private final String kind;
        private final String platform;
        private final String model;
        private final String userAgent;
        private final String connectionState;
        private final long startedAtMillis;
        private final long updatedAtMillis;

        public ActiveSession(String id, String kind, String platform, String model,
                             String userAgent, String connectionState,
                             long startedAtMillis, long updatedAtMillis) {
            if (startedAtMillis <= 0L || updatedAtMillis <= 0L) {
                throw new IllegalArgumentException("Session timestamps are invalid.");
            }
            this.id = clean(id);
            this.kind = clean(kind);
            this.platform = clean(platform);
            this.model = clean(model);
            this.userAgent = clean(userAgent);
            this.connectionState = clean(connectionState);
            this.startedAtMillis = startedAtMillis;
            this.updatedAtMillis = updatedAtMillis;
        }

        public String getId() { return id; }
        public String getKind() { return kind; }
        public String getPlatform() { return platform; }
        public String getModel() { return model; }
        public String getUserAgent() { return userAgent; }
        public String getConnectionState() { return connectionState; }
        public long getStartedAtMillis() { return startedAtMillis; }
        public long getUpdatedAtMillis() { return updatedAtMillis; }
        public String getClientLabel() {
            if (!model.isEmpty()) return model;
            if (!platform.isEmpty()) return platform + " browser";
            return "Unidentified browser";
        }
    }

    public static final class Device {
        private final String id;
        private final String name;
        private final String manufacturer;
        private final String model;
        private final String platform;
        private final String osVersion;
        private final String appVersion;
        private final Report<ConnectionState> connection;
        private final Report<Long> lastSeenMillis;
        private final Report<Integer> batteryPercent;
        private final Report<Boolean> charging;
        private final Report<Storage> storage;
        private final Report<Boolean> callStandbyEnabled;
        private final Report<Boolean> activeCall;
        private final Report<Integer> activeSessionCount;
        private final Report<List<ActiveSession>> activeSessions;
        private final Report<List<Transfer>> activeTransfers;
        private final Report<Transfer> lastTransfer;
        private final Report<Boolean> cameraPermission;
        private final Report<Boolean> microphonePermission;
        private final Report<Boolean> notificationAccess;
        private final Report<Boolean> sharedStorageAccess;
        private final Report<TurnStatus> turnStatus;

        public Device(String id, String name, String manufacturer, String model,
                      String platform, String osVersion, String appVersion,
                      Report<ConnectionState> connection, Report<Long> lastSeenMillis,
                      Report<Integer> batteryPercent, Report<Boolean> charging,
                      Report<Storage> storage, Report<Boolean> callStandbyEnabled,
                      Report<Boolean> activeCall, Report<Integer> activeSessionCount,
                      Report<List<ActiveSession>> activeSessions,
                      Report<List<Transfer>> activeTransfers, Report<Transfer> lastTransfer,
                      Report<Boolean> cameraPermission, Report<Boolean> microphonePermission,
                      Report<Boolean> notificationAccess, Report<Boolean> sharedStorageAccess,
                      Report<TurnStatus> turnStatus) {
            this.id = clean(id);
            this.name = clean(name);
            this.manufacturer = clean(manufacturer);
            this.model = clean(model);
            this.platform = clean(platform);
            this.osVersion = clean(osVersion);
            this.appVersion = clean(appVersion);
            this.connection = require(connection, "connection");
            this.lastSeenMillis = require(lastSeenMillis, "lastSeenMillis");
            this.batteryPercent = require(batteryPercent, "batteryPercent");
            this.charging = require(charging, "charging");
            this.storage = require(storage, "storage");
            this.callStandbyEnabled = require(callStandbyEnabled, "callStandbyEnabled");
            this.activeCall = require(activeCall, "activeCall");
            this.activeSessionCount = require(activeSessionCount, "activeSessionCount");
            this.activeSessions = immutableSessionReport(activeSessions);
            this.activeTransfers = immutableTransferReport(activeTransfers);
            this.lastTransfer = require(lastTransfer, "lastTransfer");
            this.cameraPermission = require(cameraPermission, "cameraPermission");
            this.microphonePermission = require(microphonePermission, "microphonePermission");
            this.notificationAccess = require(notificationAccess, "notificationAccess");
            this.sharedStorageAccess = require(sharedStorageAccess, "sharedStorageAccess");
            this.turnStatus = require(turnStatus, "turnStatus");
        }

        private static Report<List<ActiveSession>> immutableSessionReport(
                Report<List<ActiveSession>> report) {
            require(report, "activeSessions");
            if (!report.hasValue()) return report;
            List<ActiveSession> copy = Collections.unmodifiableList(new ArrayList<>(report.getValue()));
            return report.isStale()
                    ? Report.stale(copy, report.getObservedAtMillis(), report.getSource(), report.getDetail())
                    : Report.current(copy, report.getObservedAtMillis(), report.getSource());
        }

        private static Report<List<Transfer>> immutableTransferReport(Report<List<Transfer>> report) {
            require(report, "activeTransfers");
            if (!report.hasValue()) return report;
            List<Transfer> copy = Collections.unmodifiableList(new ArrayList<>(report.getValue()));
            return report.isStale()
                    ? Report.stale(copy, report.getObservedAtMillis(), report.getSource(), report.getDetail())
                    : Report.current(copy, report.getObservedAtMillis(), report.getSource());
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getManufacturer() { return manufacturer; }
        public String getModel() { return model; }
        public String getPlatform() { return platform; }
        public String getOsVersion() { return osVersion; }
        public String getAppVersion() { return appVersion; }
        public Report<ConnectionState> getConnection() { return connection; }
        public Report<Long> getLastSeenMillis() { return lastSeenMillis; }
        public Report<Integer> getBatteryPercent() { return batteryPercent; }
        public Report<Boolean> getCharging() { return charging; }
        public Report<Storage> getStorage() { return storage; }
        public Report<Boolean> getCallStandbyEnabled() { return callStandbyEnabled; }
        public Report<Boolean> getActiveCall() { return activeCall; }
        public Report<Integer> getActiveSessionCount() { return activeSessionCount; }
        public Report<List<ActiveSession>> getActiveSessions() { return activeSessions; }
        public Report<List<Transfer>> getActiveTransfers() { return activeTransfers; }
        public Report<Transfer> getLastTransfer() { return lastTransfer; }
        public Report<Boolean> getCameraPermission() { return cameraPermission; }
        public Report<Boolean> getMicrophonePermission() { return microphonePermission; }
        public Report<Boolean> getNotificationAccess() { return notificationAccess; }
        public Report<Boolean> getSharedStorageAccess() { return sharedStorageAccess; }
        public Report<TurnStatus> getTurnStatus() { return turnStatus; }
    }

    public static final class TurnStatus {
        private final boolean enabled;
        private final long monthEgressBytes;
        private final long capBytes;
        private final String detail;
        private final long checkedAtMillis;

        public TurnStatus(boolean enabled, long monthEgressBytes, long capBytes,
                          String detail, long checkedAtMillis) {
            if (monthEgressBytes < -1L || capBytes <= 0L || checkedAtMillis <= 0L) {
                throw new IllegalArgumentException("TURN telemetry is invalid.");
            }
            this.enabled = enabled;
            this.monthEgressBytes = monthEgressBytes;
            this.capBytes = capBytes;
            this.detail = clean(detail);
            this.checkedAtMillis = checkedAtMillis;
        }

        public boolean isEnabled() { return enabled; }
        public long getMonthEgressBytes() { return monthEgressBytes; }
        public long getCapBytes() { return capBytes; }
        public String getDetail() { return detail; }
        public long getCheckedAtMillis() { return checkedAtMillis; }
    }

    private final String localDeviceId;
    private final long capturedAtMillis;
    private final Report<List<Device>> devices;

    public DeviceStatusSnapshot(String localDeviceId, long capturedAtMillis,
                                Report<List<Device>> devices) {
        if (capturedAtMillis <= 0L) throw new IllegalArgumentException("Snapshot timestamp is required.");
        this.localDeviceId = clean(localDeviceId);
        this.capturedAtMillis = capturedAtMillis;
        Objects.requireNonNull(devices, "devices");
        if (devices.hasValue()) {
            List<Device> copy = Collections.unmodifiableList(new ArrayList<>(devices.getValue()));
            this.devices = devices.isStale()
                    ? Report.stale(copy, devices.getObservedAtMillis(),
                            devices.getSource(), devices.getDetail())
                    : Report.current(copy, devices.getObservedAtMillis(), devices.getSource());
        } else {
            this.devices = devices;
        }
    }

    public static DeviceStatusSnapshot unavailable(String localDeviceId, String detail) {
        return new DeviceStatusSnapshot(localDeviceId, Math.max(1L, System.currentTimeMillis()),
                Report.unavailable(detail, "HomeHost device-status provider"));
    }

    public static DeviceStatusSnapshot notAuthorized(String localDeviceId, String detail) {
        return new DeviceStatusSnapshot(localDeviceId, Math.max(1L, System.currentTimeMillis()),
                Report.notAuthorized(detail, "HomeHost Firebase account"));
    }

    public static DeviceStatusSnapshot error(String localDeviceId, String detail) {
        return new DeviceStatusSnapshot(localDeviceId, Math.max(1L, System.currentTimeMillis()),
                Report.error(detail, "HomeHost device-status provider"));
    }

    public String getLocalDeviceId() { return localDeviceId; }
    public long getCapturedAtMillis() { return capturedAtMillis; }
    public Report<List<Device>> getDevices() { return devices; }

    private static <T> T require(T value, String field) {
        return Objects.requireNonNull(value, field);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
