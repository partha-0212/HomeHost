package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.EnumSet;

public final class RemoteCommandAuthorizerTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String UID = "owner-uid";
    private static final String OTHER_UID = "other-owner-uid";
    private static final String DEVICE = "device_A_000000001";
    private static final String OTHER_DEVICE = "device_B_000000002";
    private static final String CONTROLLER = "browser-controller-0001";
    private static final String OTHER_CONTROLLER = "browser-controller-0002";
    private static final String SESSION = "session_000000000001";
    private static final String OTHER_SESSION = "session_000000000002";

    public static void main(String[] args) throws Exception {
        testValidSignedCommandAccepted();
        testMissingAccountAuthenticationDenied();
        testWrongAccountDenied();
        testWrongTargetDenied();
        testWrongControllerDenied();
        testWrongSessionDenied();
        testUnverifiedSessionDenied();
        testRevokedSessionDenied();
        testExpiredSessionDenied();
        testCommandCannotOutliveSession();
        testExpiredCommandDenied();
        testNotYetValidCommandDenied();
        testInvalidSignatureDenied();
        testWrongCurveDenied();
        testMalformedP1363DeniedWithoutThrowing();
        testPayloadTamperingDenied();
        testOversizedPayloadDenied();
        testCapabilityNotGrantedDenied();
        testMissingCameraPermissionDenied();
        testInactiveCameraServiceDenied();
        testUnavailableCameraDenied();
        testOperationNotAllowedDenied();
        testReplayDeniedAfterFirstAcceptance();
        testDuplicateNonceDenied();
        testDuplicateOperationIdDenied();
        testCameraCloseAllowedWhenReadinessIsLost();
        testEveryDenialLeavesReplaySequenceUnchanged();
        testMissingAuthorizationContextDenied();
        System.out.println("RemoteCommandAuthorizerTest: 28/28 checks passed");
    }

    private static void testValidSignedCommandAccepted() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), payload);
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(envelope, envelope.sign(pair.getPrivate()),
                payload, pair.getPublic(), context(), CONTROLLER, SESSION, guard, NOW);
        check(result.allowed, "valid signed command accepted");
        check("ok".equals(result.denialCode), "successful result has stable code");
        check(guard.lastSequence(SESSION) == 1L, "sequence committed after authorization");
    }

    private static void testMissingAccountAuthenticationDenied() throws Exception {
        assertDenied(command(), "missing_account_auth",
                context(false, true, true, false, NOW + 120_000L, true, true,
                        true, true, true, true, true, true, allCapabilities()));
    }

    private static void testWrongAccountDenied() throws Exception {
        assertDenied(command(OTHER_UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), new byte[0]), "wrong_account", context());
    }

    private static void testWrongTargetDenied() throws Exception {
        assertDenied(command(UID, CONTROLLER, OTHER_DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), new byte[0]), "wrong_target_device", context());
    }

    private static void testWrongControllerDenied() throws Exception {
        assertDenied(command(), "wrong_controller_session", context(), OTHER_CONTROLLER, SESSION);
    }

    private static void testWrongSessionDenied() throws Exception {
        assertDenied(command(), "wrong_session", context(), CONTROLLER, OTHER_SESSION);
    }

    private static void testUnverifiedSessionDenied() throws Exception {
        assertDenied(command(), "session_not_verified",
                context(true, false, true, false, NOW + 120_000L, true, true,
                        true, true, true, true, true, true, allCapabilities()));
    }

    private static void testRevokedSessionDenied() throws Exception {
        assertDenied(command(), "session_revoked",
                context(true, true, true, true, NOW + 120_000L, true, true,
                        true, true, true, true, true, true, allCapabilities()));
    }

    private static void testExpiredSessionDenied() throws Exception {
        assertDenied(command(), "session_expired",
                context(true, true, true, false, NOW - 1L, true, true,
                        true, true, true, true, true, true, allCapabilities()));
    }

    private static void testCommandCannotOutliveSession() throws Exception {
        assertDenied(command(), "command_outlives_session",
                context(true, true, true, false, NOW + 10_000L, true, true,
                        true, true, true, true, true, true, allCapabilities()));
    }

    private static void testExpiredCommandDenied() throws Exception {
        RemoteCommandEnvelope envelope = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW - 60_000L, NOW - 30_000L, nonce(), new byte[0]);
        assertDenied(envelope, "command_expired_or_not_yet_valid", context(), CONTROLLER, SESSION, NOW);
    }

    private static void testNotYetValidCommandDenied() throws Exception {
        RemoteCommandEnvelope envelope = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW + 60_000L, NOW + 90_000L, nonce(), new byte[0]);
        assertDenied(envelope, "command_expired_or_not_yet_valid", context(), CONTROLLER, SESSION, NOW);
    }

    private static void testInvalidSignatureDenied() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = command();
        byte[] signature = envelope.sign(pair.getPrivate());
        signature[5] ^= 1;
        assertDenied(envelope, signature, new byte[0], pair.getPublic(), "invalid_signature", context());
    }

    private static void testWrongCurveDenied() throws Exception {
        KeyPair p256 = p256();
        KeyPair p384 = p384();
        RemoteCommandEnvelope envelope = command();
        assertDenied(envelope, envelope.sign(p256.getPrivate()), new byte[0],
                p384.getPublic(), "invalid_signature", context());
    }

    private static void testMalformedP1363DeniedWithoutThrowing() throws Exception {
        assertDenied(command(), new byte[64], new byte[0], p256().getPublic(),
                "invalid_signature", context());
    }

    private static void testPayloadTamperingDenied() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[] { 1, 2, 3 };
        RemoteCommandEnvelope envelope = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), payload);
        byte[] tampered = payload.clone();
        tampered[0] ^= 1;
        assertDenied(envelope, envelope.sign(pair.getPrivate()), tampered, pair.getPublic(),
                "payload_digest_mismatch", context());
    }

    private static void testOversizedPayloadDenied() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = command();
        byte[] oversized = new byte[RemoteCommandEnvelope.MAX_PAYLOAD_BYTES + 1];
        assertDenied(envelope, envelope.sign(pair.getPrivate()), oversized, pair.getPublic(),
                "payload_size_invalid", context());
    }

    private static void testCapabilityNotGrantedDenied() throws Exception {
        assertDenied(command(), "capability_not_granted",
                context(true, true, true, false, NOW + 120_000L, true, true,
                        true, true, true, true, true, true,
                        EnumSet.noneOf(RemoteCapabilityPolicy.Capability.class)));
    }

    private static void testMissingCameraPermissionDenied() throws Exception {
        RemoteCommandEnvelope envelope = sensorCommand(RemoteCapabilityPolicy.Operation.OPEN, 1, nonce());
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                "local_permission_missing",
                context(true, true, true, false, NOW + 120_000L, true, true,
                        false, true, true, true, true, true, allCapabilities()));
    }

    private static void testInactiveCameraServiceDenied() throws Exception {
        RemoteCommandEnvelope envelope = sensorCommand(RemoteCapabilityPolicy.Operation.OPEN, 1, nonce());
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                "foreground_service_inactive",
                context(true, true, true, false, NOW + 120_000L, true, true,
                        true, true, false, true, true, true, allCapabilities()));
    }

    private static void testUnavailableCameraDenied() throws Exception {
        RemoteCommandEnvelope envelope = sensorCommand(RemoteCapabilityPolicy.Operation.OPEN, 1, nonce());
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                "hardware_unavailable",
                context(true, true, true, false, NOW + 120_000L, true, true,
                        true, true, true, true, false, true, allCapabilities()));
    }

    private static void testOperationNotAllowedDenied() throws Exception {
        RemoteCommandEnvelope envelope = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.DELETE,
                1, NOW, NOW + 30_000L, nonce(), new byte[0]);
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                "operation_not_allowed", context());
    }

    private static void testReplayDeniedAfterFirstAcceptance() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = command();
        byte[] signature = envelope.sign(pair.getPrivate());
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        check(authorize(envelope, signature, new byte[0], pair.getPublic(), context(),
                CONTROLLER, SESSION, guard, NOW).allowed, "first command accepted");
        RemoteCommandAuthorizer.Result replay = authorize(envelope, signature, new byte[0],
                pair.getPublic(), context(), CONTROLLER, SESSION, guard, NOW);
        denied(replay, "sequence_replay");
        check(guard.lastSequence(SESSION) == 1L, "replay does not alter accepted sequence");
    }

    private static void testDuplicateNonceDenied() throws Exception {
        KeyPair pair = p256();
        byte[] sharedNonce = nonce();
        RemoteCommandEnvelope first = command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, sharedNonce, new byte[0]);
        RemoteCommandEnvelope second = command(UID, CONTROLLER, DEVICE, SESSION, operationId(2),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                2, NOW, NOW + 30_000L, sharedNonce, new byte[0]);
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        check(authorize(first, first.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                context(), CONTROLLER, SESSION, guard, NOW).allowed, "first nonce accepted");
        RemoteCommandAuthorizer.Result duplicate = authorize(second, second.sign(pair.getPrivate()),
                new byte[0], pair.getPublic(), context(), CONTROLLER, SESSION, guard, NOW);
        denied(duplicate, "replay_or_duplicate_operation");
        check(guard.lastSequence(SESSION) == 1L, "duplicate nonce does not advance sequence");
    }

    private static void testDuplicateOperationIdDenied() throws Exception {
        KeyPair pair = p256();
        String duplicateId = operationId(77);
        RemoteCommandEnvelope first = command(UID, CONTROLLER, DEVICE, SESSION, duplicateId,
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), new byte[0]);
        RemoteCommandEnvelope second = command(UID, CONTROLLER, DEVICE, SESSION, duplicateId,
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                2, NOW, NOW + 30_000L, nonce(), new byte[0]);
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        check(authorize(first, first.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                context(), CONTROLLER, SESSION, guard, NOW).allowed, "first operation ID accepted");
        RemoteCommandAuthorizer.Result duplicate = authorize(second, second.sign(pair.getPrivate()),
                new byte[0], pair.getPublic(), context(), CONTROLLER, SESSION, guard, NOW);
        denied(duplicate, "replay_or_duplicate_operation");
        check(guard.lastSequence(SESSION) == 1L, "duplicate operation ID does not advance sequence");
    }

    private static void testCameraCloseAllowedWhenReadinessIsLost() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = sensorCommand(RemoteCapabilityPolicy.Operation.CLOSE, 1, nonce());
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCapabilityPolicy.Context readinessLost = context(true, true, true, false,
                NOW + 120_000L, true, true, false, false, false, false,
                false, false, allCapabilities());
        RemoteCommandAuthorizer.Result result = authorize(envelope, envelope.sign(pair.getPrivate()),
                new byte[0], pair.getPublic(), readinessLost, CONTROLLER, SESSION, guard, NOW);
        check(result.allowed, "signed sensor stop remains admissible after readiness is lost");
    }

    private static void testEveryDenialLeavesReplaySequenceUnchanged() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = command();
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(envelope, envelope.sign(pair.getPrivate()),
                new byte[0], pair.getPublic(),
                context(true, true, true, false, NOW + 120_000L, false, true,
                        true, true, true, true, true, true, allCapabilities()),
                CONTROLLER, SESSION, guard, NOW);
        denied(result, "storage_scope_missing");
        check(guard.lastSequence(SESSION) == 0L, "local policy denial does not consume the sequence");
    }

    private static void testMissingAuthorizationContextDenied() {
        RemoteCommandAuthorizer.Result result = RemoteCommandAuthorizer.authorize(
                null, null, null, null, null, null, null, null, NOW);
        denied(result, "authorization_context_missing");
    }

    private static void assertDenied(RemoteCommandEnvelope envelope, String code,
                                     RemoteCapabilityPolicy.Context localContext) throws Exception {
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                code, localContext);
    }

    private static void assertDenied(RemoteCommandEnvelope envelope, String code,
                                     RemoteCapabilityPolicy.Context localContext,
                                     String expectedController, String expectedSession) throws Exception {
        KeyPair pair = p256();
        assertDenied(envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(),
                code, localContext, expectedController, expectedSession, NOW);
    }

    private static void assertDenied(RemoteCommandEnvelope envelope, byte[] signature, byte[] payload,
                                     PublicKey publicKey, String code,
                                     RemoteCapabilityPolicy.Context localContext) {
        assertDenied(envelope, signature, payload, publicKey, code, localContext,
                CONTROLLER, SESSION, NOW);
    }

    private static void assertDenied(RemoteCommandEnvelope envelope, byte[] signature, byte[] payload,
                                     PublicKey publicKey, String code,
                                     RemoteCapabilityPolicy.Context localContext,
                                     String expectedController, String expectedSession, long now) {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(envelope, signature, payload, publicKey,
                localContext, expectedController, expectedSession, guard, now);
        denied(result, code);
        check(guard.lastSequence(envelope.sessionId) == 0L, code + " must not consume sequence");
    }

    private static RemoteCommandAuthorizer.Result authorize(RemoteCommandEnvelope envelope, byte[] signature,
            byte[] payload, PublicKey key, RemoteCapabilityPolicy.Context localContext,
            String expectedController, String expectedSession, RemoteCommandReplayGuard guard, long now) {
        return RemoteCommandAuthorizer.authorize(envelope, signature, payload, key, localContext,
                expectedController, expectedSession, guard, now);
    }

    private static RemoteCommandEnvelope command() throws Exception {
        return command(UID, CONTROLLER, DEVICE, SESSION, operationId(1),
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1, NOW, NOW + 30_000L, nonce(), new byte[0]);
    }

    private static RemoteCommandEnvelope sensorCommand(RemoteCapabilityPolicy.Operation operation,
            long sequence, byte[] nonce) throws Exception {
        return command(UID, CONTROLLER, DEVICE, SESSION, operationId(sequence),
                RemoteCapabilityPolicy.Capability.CAMERA_VIEW, operation, sequence,
                NOW, NOW + 30_000L, nonce, new byte[0]);
    }

    private static RemoteCommandEnvelope command(String uid, String controller, String target,
            String session, String operationId, RemoteCapabilityPolicy.Capability capability,
            RemoteCapabilityPolicy.Operation operation, long sequence, long issuedAt, long expiresAt,
            byte[] nonce, byte[] payload) throws Exception {
        return RemoteCommandEnvelope.create(uid, controller, target, session, operationId,
                capability, operation, sequence, issuedAt, expiresAt, nonce, payload);
    }

    private static RemoteCapabilityPolicy.Context context() {
        return context(true, true, true, false, NOW + 120_000L, true, true,
                true, true, true, true, true, true, allCapabilities());
    }

    private static RemoteCapabilityPolicy.Context context(
            boolean authenticated, boolean sessionVerified, boolean controllerApproved,
            boolean revoked, long sessionExpires, boolean storageScope, boolean notificationAccess,
            boolean cameraPermission, boolean microphonePermission,
            boolean cameraService, boolean microphoneService,
            boolean cameraAvailable, boolean microphoneAvailable,
            java.util.Set<RemoteCapabilityPolicy.Capability> grants) {
        return new RemoteCapabilityPolicy.Context(UID, DEVICE, authenticated,
                sessionVerified, controllerApproved, revoked, sessionExpires, 0L,
                storageScope, notificationAccess, cameraPermission, microphonePermission,
                cameraService, microphoneService, cameraAvailable, microphoneAvailable,
                true, grants);
    }

    private static java.util.Set<RemoteCapabilityPolicy.Capability> allCapabilities() {
        return EnumSet.allOf(RemoteCapabilityPolicy.Capability.class);
    }

    private static String operationId(long sequence) {
        return String.format(java.util.Locale.ROOT, "operation_%011d", sequence);
    }

    private static byte[] nonce() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    private static KeyPair p256() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static KeyPair p384() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp384r1"));
        return generator.generateKeyPair();
    }

    private static void denied(RemoteCommandAuthorizer.Result result, String expectedCode) {
        check(!result.allowed, expectedCode + " denied");
        check(expectedCode.equals(result.denialCode),
                "stable denial code: expected " + expectedCode + ", got " + result.denialCode);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
