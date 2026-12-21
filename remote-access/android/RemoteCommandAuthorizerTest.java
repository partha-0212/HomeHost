package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.EnumSet;

public final class RemoteCommandAuthorizerTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String UID = "owner-uid";
    private static final String DEVICE = "device_A_000000001";
    private static final String CONTROLLER = "browser-controller-0001";
    private static final String SESSION = "session_000000000001";

    public static void main(String[] args) throws Exception {
        testValidSignedCommandAccepted();
        testWrongControllerDenied();
        testWrongTargetDenied();
        testPolicyDenialDoesNotConsumeSequence();
        testReplayDeniedAfterFirstAcceptance();
        testPayloadTamperingDenied();
        System.out.println("RemoteCommandAuthorizerTest: 6/6 checks passed");
    }

    private static void testValidSignedCommandAccepted() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = envelope(pair, payload, 1, nonce());
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        byte[] signature = envelope.sign(pair.getPrivate());
        RemoteCommandAuthorizer.Result result = authorize(envelope, signature, payload, pair.getPublic(), guard, CONTROLLER);
        check(result.allowed, "valid signed file listing should be accepted");
        check(guard.lastSequence(SESSION) == 1L, "sequence recorded after acceptance");
    }

    private static void testWrongControllerDenied() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[0];
        RemoteCommandEnvelope envelope = envelope(pair, payload, 1, nonce());
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(
                envelope, envelope.sign(pair.getPrivate()), payload, pair.getPublic(), guard, "other-controller-0001");
        check(!result.allowed && "wrong_controller_session".equals(result.denialCode), "wrong controller denied");
        check(guard.lastSequence(SESSION) == 0L, "denial did not consume sequence");
    }

    private static void testWrongTargetDenied() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = RemoteCommandEnvelope.create(UID, CONTROLLER, "device_B_000000002",
                SESSION, "operation_00000000001", RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.LIST, 1, NOW, NOW + 30_000, nonce(), new byte[0]);
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(
                envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(), guard, CONTROLLER);
        check(!result.allowed && "wrong_target_device".equals(result.denialCode), "wrong target denied");
    }

    private static void testPolicyDenialDoesNotConsumeSequence() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = RemoteCommandEnvelope.create(UID, CONTROLLER, DEVICE,
                SESSION, "operation_00000000001", RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.DELETE, 1, NOW, NOW + 30_000, nonce(), new byte[0]);
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(
                envelope, envelope.sign(pair.getPrivate()), new byte[0], pair.getPublic(), guard, CONTROLLER);
        check(!result.allowed, "operation mismatch denied");
        check(guard.lastSequence(SESSION) == 0L, "policy denial did not consume sequence");
    }

    private static void testReplayDeniedAfterFirstAcceptance() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[0];
        RemoteCommandEnvelope envelope = envelope(pair, payload, 1, nonce());
        byte[] signature = envelope.sign(pair.getPrivate());
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        check(authorize(envelope, signature, payload, pair.getPublic(), guard, CONTROLLER).allowed,
                "first signed command accepted");
        RemoteCommandAuthorizer.Result replay = authorize(envelope, signature, payload, pair.getPublic(), guard, CONTROLLER);
        check(!replay.allowed, "identical replay rejected");
    }

    private static void testPayloadTamperingDenied() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[] { 1, 2, 3 };
        RemoteCommandEnvelope envelope = envelope(pair, payload, 1, nonce());
        byte[] signature = envelope.sign(pair.getPrivate());
        byte[] tampered = payload.clone();
        tampered[0] ^= 1;
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandAuthorizer.Result result = authorize(envelope, signature, tampered, pair.getPublic(), guard, CONTROLLER);
        check(!result.allowed && "payload_digest_mismatch".equals(result.denialCode), "tampered payload denied");
        check(guard.lastSequence(SESSION) == 0L, "tampered payload did not consume sequence");
    }

    private static RemoteCommandAuthorizer.Result authorize(RemoteCommandEnvelope envelope, byte[] signature,
            byte[] payload, java.security.PublicKey key, RemoteCommandReplayGuard guard, String expectedController) throws Exception {
        return RemoteCommandAuthorizer.authorize(envelope, signature, payload, key, context(),
                expectedController, SESSION, guard, NOW);
    }

    private static RemoteCommandEnvelope envelope(KeyPair pair, byte[] payload, long sequence, byte[] nonce) throws Exception {
        return RemoteCommandEnvelope.create(UID, CONTROLLER, DEVICE, SESSION,
                "operation_00000000001", RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.LIST, sequence, NOW, NOW + 30_000, nonce, payload);
    }

    private static RemoteCapabilityPolicy.Context context() {
        return new RemoteCapabilityPolicy.Context(UID, DEVICE, true, true, true, false,
                NOW + 120_000, 0L, true, true, true, true,
                true, true, true, true, true, true, true,
                EnumSet.allOf(RemoteCapabilityPolicy.Capability.class));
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

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
