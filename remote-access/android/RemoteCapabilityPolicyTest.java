package com.mochihub.remote;

import java.util.EnumSet;

public final class RemoteCapabilityPolicyTest {
    private static final long NOW = 1_800_000_000_000L;

    public static void main(String[] args) {
        testSameAccountFileReadAllowed();
        testWrongTargetDenied();
        testUnauthorizedControllerDenied();
        testReplayDenied();
        testOldRequestDenied();
        testCameraRequiresPermission();
        testCameraRequiresEligibleService();
        testCameraRequiresAvailableHardware();
        testCameraAllowedWhenReadyWithoutArmingMode();
        testCameraCloseAllowedWhenReadinessIsGone();
        testMicrophoneRequiresPermissionAndService();
        testMicrophoneCloseAllowedWhenReadinessIsGone();
        testCallsAllowedWithoutStandbyMode();
        testCallsRequireBothSensorServices();
        testCallEndAllowedWhenReadinessIsGone();
        testDeleteNeedsConfirmation();
        testMissingStorageScopeDenied();
        testUnknownOperationDenied();
        System.out.println("RemoteCapabilityPolicyTest: 18/18 checks passed");
    }

    private static void testSameAccountFileReadAllowed() {
        check(evaluate(RemoteCapabilityPolicy.Capability.FILES_READ,
                RemoteCapabilityPolicy.Operation.DOWNLOAD, readyContext(), 1).allowed,
                "same-account signed-session file read");
    }

    private static void testWrongTargetDenied() {
        RemoteCapabilityPolicy.Request request = new RemoteCapabilityPolicy.Request(
                "owner-uid", "device-B", RemoteCapabilityPolicy.Capability.FILES_READ,
                RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW, true, true);
        equal(RemoteCapabilityPolicy.Denial.WRONG_TARGET_DEVICE,
                RemoteCapabilityPolicy.evaluate(request, readyContext(), NOW).reason, "wrong target");
    }

    private static void testUnauthorizedControllerDenied() {
        RemoteCapabilityPolicy.Context context = context(true, true, true, true, true, true,
                true, true, true, true, false, 0);
        equal(RemoteCapabilityPolicy.Denial.CONTROLLER_NOT_AUTHORIZED,
                evaluate(RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, context, 1).reason,
                "controller without verified session authority");
    }

    private static void testReplayDenied() {
        equal(RemoteCapabilityPolicy.Denial.REPLAY_DETECTED,
                evaluate(RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, readyContext(), 3, 3).reason,
                "replayed sequence");
    }

    private static void testOldRequestDenied() {
        RemoteCapabilityPolicy.Request request = request(RemoteCapabilityPolicy.Capability.FILES_READ,
                RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW - 60_000L);
        equal(RemoteCapabilityPolicy.Denial.SESSION_EXPIRED,
                RemoteCapabilityPolicy.evaluate(request, readyContext(), NOW).reason, "stale request");
    }

    private static void testCameraRequiresPermission() {
        RemoteCapabilityPolicy.Context context = context(false, true, true, true, true, true,
                true, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.LOCAL_PERMISSION_MISSING,
                evaluate(RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                        RemoteCapabilityPolicy.Operation.OPEN, context, 1).reason,
                "camera requires OS permission");
    }

    private static void testCameraRequiresEligibleService() {
        RemoteCapabilityPolicy.Context context = context(true, true, false, true, true, true,
                true, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.FOREGROUND_SERVICE_INACTIVE,
                evaluate(RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                        RemoteCapabilityPolicy.Operation.OPEN, context, 1).reason,
                "camera requires eligible foreground service");
    }

    private static void testCameraRequiresAvailableHardware() {
        RemoteCapabilityPolicy.Context context = context(true, true, true, true, false, true,
                true, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.HARDWARE_UNAVAILABLE,
                evaluate(RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                        RemoteCapabilityPolicy.Operation.OPEN, context, 1).reason,
                "camera requires available hardware");
    }

    private static void testCameraAllowedWhenReadyWithoutArmingMode() {
        check(evaluate(RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                RemoteCapabilityPolicy.Operation.OPEN, readyContext(), 1).allowed,
                "an authenticated remote camera action succeeds when permission, service and hardware are ready");
    }

    private static void testCameraCloseAllowedWhenReadinessIsGone() {
        RemoteCapabilityPolicy.Context context = context(false, true, false, true, false, true,
                true, true, true, true, true, 0);
        check(evaluate(RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                RemoteCapabilityPolicy.Operation.CLOSE, context, 1).allowed,
                "camera stop is not blocked by revoked permission, stopped service or unavailable hardware");
    }

    private static void testMicrophoneRequiresPermissionAndService() {
        RemoteCapabilityPolicy.Context context = context(true, false, true, false, true, true,
                true, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.LOCAL_PERMISSION_MISSING,
                evaluate(RemoteCapabilityPolicy.Capability.MICROPHONE_STREAM,
                        RemoteCapabilityPolicy.Operation.OPEN, context, 1).reason,
                "microphone permission is checked before service readiness");
    }

    private static void testMicrophoneCloseAllowedWhenReadinessIsGone() {
        RemoteCapabilityPolicy.Context context = context(true, false, true, false, true, false,
                true, true, true, true, true, 0);
        check(evaluate(RemoteCapabilityPolicy.Capability.MICROPHONE_STREAM,
                RemoteCapabilityPolicy.Operation.CLOSE, context, 1).allowed,
                "microphone stop is not blocked by revoked permission or inactive readiness");
    }

    private static void testCallsAllowedWithoutStandbyMode() {
        check(evaluate(RemoteCapabilityPolicy.Capability.CALLS_MANAGE,
                RemoteCapabilityPolicy.Operation.START, readyContext(), 1).allowed,
                "calls need no separate standby switch");
    }

    private static void testCallsRequireBothSensorServices() {
        RemoteCapabilityPolicy.Context context = context(true, true, true, false, true, true,
                true, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.FOREGROUND_SERVICE_INACTIVE,
                evaluate(RemoteCapabilityPolicy.Capability.CALLS_MANAGE,
                        RemoteCapabilityPolicy.Operation.START, context, 1).reason,
                "calls require both sensor-capable service states");
    }

    private static void testCallEndAllowedWhenReadinessIsGone() {
        RemoteCapabilityPolicy.Context context = context(false, false, false, false, false, false,
                true, true, true, true, true, 0);
        check(evaluate(RemoteCapabilityPolicy.Capability.CALLS_MANAGE,
                RemoteCapabilityPolicy.Operation.END, context, 1).allowed,
                "call termination remains available after sensor readiness is lost");
    }

    private static void testDeleteNeedsConfirmation() {
        RemoteCapabilityPolicy.Context context = context(true, true, true, true, true, true,
                true, false, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.EXPLICIT_CONFIRMATION_REQUIRED,
                evaluate(RemoteCapabilityPolicy.Capability.FILES_DELETE,
                        RemoteCapabilityPolicy.Operation.DELETE, context, 1).reason, "delete confirmation");
    }

    private static void testMissingStorageScopeDenied() {
        RemoteCapabilityPolicy.Context context = context(true, true, true, true, true, true,
                false, true, true, true, true, 0);
        equal(RemoteCapabilityPolicy.Denial.STORAGE_SCOPE_MISSING,
                evaluate(RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, context, 1).reason, "storage scope");
    }

    private static void testUnknownOperationDenied() {
        equal(RemoteCapabilityPolicy.Denial.OPERATION_NOT_ALLOWED,
                evaluate(RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DELETE, readyContext(), 1).reason,
                "operation allow-list");
    }

    private static RemoteCapabilityPolicy.Context readyContext() {
        return context(true, true, true, true, true, true,
                true, true, true, true, true, 0);
    }

    private static RemoteCapabilityPolicy.Context context(
            boolean cameraPermission, boolean microphonePermission,
            boolean cameraService, boolean microphoneService,
            boolean cameraAvailable, boolean microphoneAvailable,
            boolean storageScope, boolean confirmation, boolean notificationAccess,
            boolean sessionVerified, boolean controllerAuthorized, long lastSequence) {
        return new RemoteCapabilityPolicy.Context("owner-uid", "device-A", true,
                sessionVerified, controllerAuthorized, false, NOW + 60_000L, lastSequence,
                storageScope, notificationAccess, cameraPermission, microphonePermission,
                cameraService, microphoneService, cameraAvailable, microphoneAvailable,
                confirmation, EnumSet.allOf(RemoteCapabilityPolicy.Capability.class));
    }

    private static RemoteCapabilityPolicy.Request request(RemoteCapabilityPolicy.Capability capability,
            RemoteCapabilityPolicy.Operation operation, long sequence, long issuedAt) {
        return new RemoteCapabilityPolicy.Request("owner-uid", "device-A", capability,
                operation, sequence, issuedAt, true, true);
    }

    private static RemoteCapabilityPolicy.Decision evaluate(RemoteCapabilityPolicy.Capability capability,
            RemoteCapabilityPolicy.Operation operation, RemoteCapabilityPolicy.Context context, long sequence) {
        return evaluate(capability, operation, context, sequence, 0);
    }

    private static RemoteCapabilityPolicy.Decision evaluate(RemoteCapabilityPolicy.Capability capability,
            RemoteCapabilityPolicy.Operation operation, RemoteCapabilityPolicy.Context context,
            long sequence, long lastSequence) {
        RemoteCapabilityPolicy.Request request = request(capability, operation, sequence, NOW);
        // Context already carries the replay baseline used by the policy.
        return RemoteCapabilityPolicy.evaluate(request, withLastSequence(context, lastSequence), NOW);
    }

    private static RemoteCapabilityPolicy.Context withLastSequence(RemoteCapabilityPolicy.Context c, long lastSequence) {
        return new RemoteCapabilityPolicy.Context(c.ownerUid, c.localDeviceId, c.accountAuthenticated,
                c.sessionVerified, c.controllerApproved, c.sessionRevoked, c.sessionExpiresAtMillis,
                lastSequence, c.storageScopeGranted, c.notificationAccessGranted,
                c.cameraPermissionGranted, c.microphonePermissionGranted,
                c.cameraForegroundServiceActive, c.microphoneForegroundServiceActive,
                c.cameraAvailable, c.microphoneAvailable, c.explicitConfirmationSatisfied,
                c.grantedCapabilities);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void equal(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) throw new AssertionError(message + ": expected " + expected + " but got " + actual);
    }
}
