package com.mochihub.remote;

import java.util.EnumSet;

public final class RemoteCapabilityPolicyTest {
    private static final long NOW = 1_800_000_000_000L;

    public static void main(String[] args) {
        testPairedFileReadAllowed();
        testWrongTargetDenied();
        testUnpairedControllerDenied();
        testReplayDenied();
        testOldRequestDenied();
        testCameraRequiresLocalArming();
        testCameraAllowedWhenArmed();
        testCallsUseTheirOwnStandbyWithoutMonitoringArm();
        testCallStandbyMustBeEnabled();
        testDeleteNeedsConfirmation();
        testMissingStorageScopeDenied();
        testUnknownOperationDenied();
        System.out.println("RemoteCapabilityPolicyTest: 12/12 checks passed");
    }

    private static void testPairedFileReadAllowed() {
        check(RemoteCapabilityPolicy.evaluate(req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW), context(), NOW).allowed, "paired file read");
    }

    private static void testWrongTargetDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-B", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW), context(), NOW);
        equal(RemoteCapabilityPolicy.Denial.WRONG_TARGET_DEVICE, d.reason, "wrong target");
    }

    private static void testUnpairedControllerDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW),
                context(false, true, true, true, true, true, true, true, true, 0), NOW);
        equal(RemoteCapabilityPolicy.Denial.CONTROLLER_NOT_AUTHORIZED, d.reason, "unauthorized controller");
    }

    private static void testReplayDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, 3, NOW),
                context(true, true, true, true, true, true, true, true, true, 3), NOW);
        equal(RemoteCapabilityPolicy.Denial.REPLAY_DETECTED, d.reason, "replayed sequence");
    }

    private static void testOldRequestDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW - 60_000L), context(), NOW);
        equal(RemoteCapabilityPolicy.Denial.SESSION_EXPIRED, d.reason, "stale request");
    }

    private static void testCameraRequiresLocalArming() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                        RemoteCapabilityPolicy.Operation.OPEN, 1, NOW),
                context(true, false, true, true, true, true, true, true, true, 0), NOW);
        equal(RemoteCapabilityPolicy.Denial.MONITORING_NOT_ARMED, d.reason, "camera local arm");
    }

    private static void testCameraAllowedWhenArmed() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.CAMERA_VIEW,
                        RemoteCapabilityPolicy.Operation.OPEN, 1, NOW), context(), NOW);
        check(d.allowed, "camera allowed while armed");
    }

    private static void testCallsUseTheirOwnStandbyWithoutMonitoringArm() {
        RemoteCapabilityPolicy.Context noMonitoringArm = context(
                true, false, true, true, true, true, true, true, true, 0);
        RemoteCapabilityPolicy.Decision decision = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.CALLS_MANAGE,
                        RemoteCapabilityPolicy.Operation.START, 1, NOW), noMonitoringArm, NOW);
        check(decision.allowed, "calls should use separate call standby, not home-monitoring arm");
    }

    private static void testCallStandbyMustBeEnabled() {
        RemoteCapabilityPolicy.Context noCallStandby = new RemoteCapabilityPolicy.Context(
                "owner-uid", "device-A", true, true, true, false, NOW + 60_000L, 0L,
                true, true, true, true, true, true, true, true, true,
                false, true, EnumSet.allOf(RemoteCapabilityPolicy.Capability.class));
        RemoteCapabilityPolicy.Decision decision = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.CALLS_MANAGE,
                        RemoteCapabilityPolicy.Operation.START, 1, NOW), noCallStandby, NOW);
        equal(RemoteCapabilityPolicy.Denial.CALL_STANDBY_DISABLED, decision.reason,
                "calls require their own local standby");
    }

    private static void testDeleteNeedsConfirmation() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_DELETE,
                        RemoteCapabilityPolicy.Operation.DELETE, 1, NOW),
                context(true, true, true, true, true, true, true, true, false, 0), NOW);
        equal(RemoteCapabilityPolicy.Denial.EXPLICIT_CONFIRMATION_REQUIRED, d.reason, "delete confirmation");
    }

    private static void testMissingStorageScopeDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DOWNLOAD, 1, NOW),
                context(true, true, false, true, true, true, true, true, true, 0), NOW);
        equal(RemoteCapabilityPolicy.Denial.STORAGE_SCOPE_MISSING, d.reason, "storage scope");
    }

    private static void testUnknownOperationDenied() {
        RemoteCapabilityPolicy.Decision d = RemoteCapabilityPolicy.evaluate(
                req("device-A", RemoteCapabilityPolicy.Capability.FILES_READ,
                        RemoteCapabilityPolicy.Operation.DELETE, 1, NOW), context(), NOW);
        equal(RemoteCapabilityPolicy.Denial.OPERATION_NOT_ALLOWED, d.reason, "operation allow-list");
    }

    private static RemoteCapabilityPolicy.Request req(String target, RemoteCapabilityPolicy.Capability cap,
                                                       RemoteCapabilityPolicy.Operation op, long sequence, long time) {
        return new RemoteCapabilityPolicy.Request("owner-uid", target, cap, op, sequence,
                time, true, true);
    }

    private static RemoteCapabilityPolicy.Context context() {
        return context(true, true, true, true, true, true, true, true, true, 0);
    }

    private static RemoteCapabilityPolicy.Context context(boolean paired, boolean armed,
            boolean storage, boolean cameraPermission, boolean microphonePermission,
            boolean cameraService, boolean microphoneService, boolean hardware,
            boolean confirmation, long lastSequence) {
        return new RemoteCapabilityPolicy.Context("owner-uid", "device-A", true, true,
                paired, false, NOW + 60_000L, lastSequence, storage, true,
                cameraPermission, microphonePermission, armed, cameraService,
                microphoneService, hardware, hardware, true, confirmation,
                EnumSet.allOf(RemoteCapabilityPolicy.Capability.class));
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void equal(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) throw new AssertionError(message + ": expected " + expected + " but got " + actual);
    }
}
