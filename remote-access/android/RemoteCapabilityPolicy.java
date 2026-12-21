package com.mochihub.remote;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * UI-independent receiving-side authorization gate.
 *
 * The integration adapter must populate Context from verified Firebase/session state,
 * pinned keys, Android permission checks, foreground-service state and local preferences.
 * Never populate security fields from untrusted controller claims.
 */
public final class RemoteCapabilityPolicy {
    private RemoteCapabilityPolicy() { }

    public enum Capability {
        DEVICE_STATUS_READ, FILES_LIST, FILES_READ, FILES_WRITE, FILES_DELETE,
        NOTIFICATIONS_READ, CAMERA_VIEW, MICROPHONE_STREAM, CALLS_MANAGE,
        MESSAGES_SYNC, NOTES_SYNC, NETWORK_STATUS_READ, STORAGE_STATUS_READ,
        SECURITY_STATUS_READ, DIAGNOSTICS_READ
    }

    public enum Operation {
        READ, LIST, DOWNLOAD, UPLOAD, MKDIR, RENAME, DELETE,
        OPEN, CLOSE, START, END, SYNC, ACK
    }

    public enum Denial {
        NONE, MISSING_ACCOUNT_AUTH, WRONG_ACCOUNT, WRONG_TARGET_DEVICE,
        SESSION_NOT_VERIFIED, CONTROLLER_NOT_AUTHORIZED, SESSION_EXPIRED,
        SESSION_REVOKED, REPLAY_DETECTED, CAPABILITY_NOT_GRANTED,
        OPERATION_NOT_ALLOWED, LOCAL_PERMISSION_MISSING, STORAGE_SCOPE_MISSING,
        MONITORING_NOT_ARMED, FOREGROUND_SERVICE_INACTIVE, HARDWARE_UNAVAILABLE,
        CALL_STANDBY_DISABLED, EXPLICIT_CONFIRMATION_REQUIRED
    }

    public static final class Request {
        public final String accountUid;
        public final String targetDeviceId;
        public final Capability capability;
        public final Operation operation;
        public final long sequence;
        public final long issuedAtMillis;
        public final boolean signatureValid;
        public final boolean nonceFresh;

        public Request(String accountUid, String targetDeviceId, Capability capability,
                       Operation operation, long sequence, long issuedAtMillis,
                       boolean signatureValid, boolean nonceFresh) {
            this.accountUid = clean(accountUid);
            this.targetDeviceId = clean(targetDeviceId);
            this.capability = Objects.requireNonNull(capability, "capability");
            this.operation = Objects.requireNonNull(operation, "operation");
            this.sequence = sequence;
            this.issuedAtMillis = issuedAtMillis;
            this.signatureValid = signatureValid;
            this.nonceFresh = nonceFresh;
        }
    }

    /** Immutable snapshot assembled by the receiving device. */
    public static final class Context {
        public final String ownerUid;
        public final String localDeviceId;
        public final boolean accountAuthenticated;
        public final boolean sessionVerified;
        public final boolean controllerApproved; // pinned Android peer OR verified browser controller session
        public final boolean sessionRevoked;
        public final long sessionExpiresAtMillis;
        public final long lastAcceptedSequence;
        public final boolean storageScopeGranted;
        public final boolean notificationAccessGranted;
        public final boolean cameraPermissionGranted;
        public final boolean microphonePermissionGranted;
        public final boolean monitoringArmed;
        public final boolean cameraForegroundServiceActive;
        public final boolean microphoneForegroundServiceActive;
        public final boolean cameraAvailable;
        public final boolean microphoneAvailable;
        public final boolean callStandbyEnabled;
        public final boolean explicitConfirmationSatisfied;
        public final Set<Capability> grantedCapabilities;

        public Context(String ownerUid, String localDeviceId, boolean accountAuthenticated,
                       boolean sessionVerified, boolean controllerApproved, boolean sessionRevoked,
                       long sessionExpiresAtMillis, long lastAcceptedSequence,
                       boolean storageScopeGranted, boolean notificationAccessGranted,
                       boolean cameraPermissionGranted, boolean microphonePermissionGranted,
                       boolean monitoringArmed, boolean cameraForegroundServiceActive,
                       boolean microphoneForegroundServiceActive, boolean cameraAvailable,
                       boolean microphoneAvailable, boolean callStandbyEnabled,
                       boolean explicitConfirmationSatisfied, Set<Capability> grantedCapabilities) {
            this.ownerUid = clean(ownerUid);
            this.localDeviceId = clean(localDeviceId);
            this.accountAuthenticated = accountAuthenticated;
            this.sessionVerified = sessionVerified;
            this.controllerApproved = controllerApproved;
            this.sessionRevoked = sessionRevoked;
            this.sessionExpiresAtMillis = sessionExpiresAtMillis;
            this.lastAcceptedSequence = lastAcceptedSequence;
            this.storageScopeGranted = storageScopeGranted;
            this.notificationAccessGranted = notificationAccessGranted;
            this.cameraPermissionGranted = cameraPermissionGranted;
            this.microphonePermissionGranted = microphonePermissionGranted;
            this.monitoringArmed = monitoringArmed;
            this.cameraForegroundServiceActive = cameraForegroundServiceActive;
            this.microphoneForegroundServiceActive = microphoneForegroundServiceActive;
            this.cameraAvailable = cameraAvailable;
            this.microphoneAvailable = microphoneAvailable;
            this.callStandbyEnabled = callStandbyEnabled;
            this.explicitConfirmationSatisfied = explicitConfirmationSatisfied;
            this.grantedCapabilities = grantedCapabilities == null || grantedCapabilities.isEmpty()
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(EnumSet.copyOf(grantedCapabilities));
        }
    }

    public static final class Decision {
        public final boolean allowed;
        public final Denial reason;
        public final long nextSequence;

        private Decision(boolean allowed, Denial reason, long nextSequence) {
            this.allowed = allowed;
            this.reason = reason;
            this.nextSequence = nextSequence;
        }

        static Decision allow(long nextSequence) { return new Decision(true, Denial.NONE, nextSequence); }
        static Decision deny(Denial reason) { return new Decision(false, reason, -1L); }
    }

    public static Decision evaluate(Request request, Context context, long nowMillis) {
        if (request == null || context == null) throw new IllegalArgumentException("Request and context are required.");
        if (!context.accountAuthenticated) return Decision.deny(Denial.MISSING_ACCOUNT_AUTH);
        if (request.accountUid.isEmpty() || !request.accountUid.equals(context.ownerUid)) {
            return Decision.deny(Denial.WRONG_ACCOUNT);
        }
        if (request.targetDeviceId.isEmpty() || !request.targetDeviceId.equals(context.localDeviceId)) {
            return Decision.deny(Denial.WRONG_TARGET_DEVICE);
        }
        if (!request.signatureValid || !request.nonceFresh || !context.sessionVerified) {
            return Decision.deny(request.nonceFresh ? Denial.SESSION_NOT_VERIFIED : Denial.REPLAY_DETECTED);
        }
        if (context.sessionRevoked) return Decision.deny(Denial.SESSION_REVOKED);
        if (!context.controllerApproved) return Decision.deny(Denial.CONTROLLER_NOT_AUTHORIZED);
        if (context.sessionExpiresAtMillis <= nowMillis
                || request.issuedAtMillis < nowMillis - 30_000L
                || request.issuedAtMillis > nowMillis + 30_000L) {
            return Decision.deny(Denial.SESSION_EXPIRED);
        }
        if (request.sequence <= context.lastAcceptedSequence || request.sequence < 1L || request.sequence == Long.MAX_VALUE) {
            return Decision.deny(Denial.REPLAY_DETECTED);
        }
        if (!context.grantedCapabilities.contains(request.capability)) {
            return Decision.deny(Denial.CAPABILITY_NOT_GRANTED);
        }
        if (!operationAllowed(request.capability, request.operation)) {
            return Decision.deny(Denial.OPERATION_NOT_ALLOWED);
        }

        Denial local = checkLocalRequirements(request, context);
        return local == Denial.NONE ? Decision.allow(request.sequence + 1L) : Decision.deny(local);
    }

    private static Denial checkLocalRequirements(Request request, Context c) {
        switch (request.capability) {
            case FILES_LIST:
            case FILES_READ:
            case FILES_WRITE:
                return c.storageScopeGranted ? Denial.NONE : Denial.STORAGE_SCOPE_MISSING;
            case FILES_DELETE:
                if (!c.storageScopeGranted) return Denial.STORAGE_SCOPE_MISSING;
                return c.explicitConfirmationSatisfied ? Denial.NONE : Denial.EXPLICIT_CONFIRMATION_REQUIRED;
            case NOTIFICATIONS_READ:
                return c.notificationAccessGranted ? Denial.NONE : Denial.LOCAL_PERMISSION_MISSING;
            case CAMERA_VIEW:
                if (!c.cameraPermissionGranted) return Denial.LOCAL_PERMISSION_MISSING;
                if (!c.monitoringArmed) return Denial.MONITORING_NOT_ARMED;
                if (!c.cameraForegroundServiceActive) return Denial.FOREGROUND_SERVICE_INACTIVE;
                return c.cameraAvailable ? Denial.NONE : Denial.HARDWARE_UNAVAILABLE;
            case MICROPHONE_STREAM:
                if (!c.microphonePermissionGranted) return Denial.LOCAL_PERMISSION_MISSING;
                if (!c.monitoringArmed) return Denial.MONITORING_NOT_ARMED;
                if (!c.microphoneForegroundServiceActive) return Denial.FOREGROUND_SERVICE_INACTIVE;
                return c.microphoneAvailable ? Denial.NONE : Denial.HARDWARE_UNAVAILABLE;
            case CALLS_MANAGE:
                if (!c.callStandbyEnabled) return Denial.CALL_STANDBY_DISABLED;
                if (!c.cameraPermissionGranted || !c.microphonePermissionGranted) return Denial.LOCAL_PERMISSION_MISSING;
                // Calls have their own explicit, time-bounded standby state. They do not
                // require the separate persistent home-monitoring arm switch.
                if (!c.cameraForegroundServiceActive || !c.microphoneForegroundServiceActive) {
                    return Denial.FOREGROUND_SERVICE_INACTIVE;
                }
                return c.cameraAvailable && c.microphoneAvailable ? Denial.NONE : Denial.HARDWARE_UNAVAILABLE;
            default:
                return Denial.NONE;
        }
    }

    private static boolean operationAllowed(Capability capability, Operation operation) {
        switch (capability) {
            case DEVICE_STATUS_READ:
            case NETWORK_STATUS_READ:
            case STORAGE_STATUS_READ:
            case SECURITY_STATUS_READ:
            case DIAGNOSTICS_READ:
            case NOTIFICATIONS_READ:
                return operation == Operation.READ;
            case FILES_LIST:
                return operation == Operation.LIST;
            case FILES_READ:
                return operation == Operation.DOWNLOAD;
            case FILES_WRITE:
                return operation == Operation.UPLOAD || operation == Operation.MKDIR || operation == Operation.RENAME;
            case FILES_DELETE:
                return operation == Operation.DELETE;
            case CAMERA_VIEW:
            case MICROPHONE_STREAM:
                return operation == Operation.OPEN || operation == Operation.CLOSE;
            case CALLS_MANAGE:
                return operation == Operation.START || operation == Operation.END;
            case MESSAGES_SYNC:
            case NOTES_SYNC:
                return operation == Operation.SYNC || operation == Operation.ACK;
            default:
                return false;
        }
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }
}
