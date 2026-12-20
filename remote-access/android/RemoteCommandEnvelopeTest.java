package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Arrays;

public final class RemoteCommandEnvelopeTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String CONTROLLER = "browser-controller-0001";
    private static final String TARGET = "device_A_000000001";
    private static final String SESSION = "session_000000000001";
    private static final String OPERATION_ID = "operation_00000000001";

    public static void main(String[] args) throws Exception {
        testValidEnvelopeAndPayload();
        testPayloadTamperingRejected();
        testSignatureTamperingRejected();
        testExpiredEnvelopeRejected();
        testSequenceReplayRejected();
        testDuplicateNonceRejected();
        testDifferentSessionHasIndependentSequence();
        testOversizedPayloadRejected();
        testSessionCapacityFailsClosed();
        testPerSessionCommandLimitFailsClosed();
        System.out.println("RemoteCommandEnvelopeTest: 10/10 checks passed");
    }

    private static void testValidEnvelopeAndPayload() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = create(pair, payload, 1, randomNonce(), SESSION);
        byte[] signature = envelope.sign(pair.getPrivate());
        check(envelope.verifySignature(pair.getPublic(), signature), "signature verifies");
        check(envelope.verify(pair.getPublic(), payload, NOW, 0L).valid, "valid command accepted");
    }

    private static void testPayloadTamperingRejected() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = create(pair, payload, 1, randomNonce(), SESSION);
        byte[] changed = payload.clone();
        changed[changed.length - 2] ^= 1;
        check(!envelope.verify(pair.getPublic(), changed, NOW, 0L).valid, "payload tampering detected");
    }

    private static void testSignatureTamperingRejected() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[] { 1, 2, 3 };
        RemoteCommandEnvelope envelope = create(pair, payload, 1, randomNonce(), SESSION);
        byte[] signature = envelope.sign(pair.getPrivate());
        signature[0] ^= 1;
        check(!envelope.verifySignature(pair.getPublic(), signature), "signature tampering detected");
    }

    private static void testExpiredEnvelopeRejected() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = create(pair, new byte[0], 1, randomNonce(), SESSION);
        check(!envelope.verify(pair.getPublic(), new byte[0], NOW + 120_000L, 0L).valid,
                "expired command rejected");
    }

    private static void testSequenceReplayRejected() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = create(pair, new byte[0], 2, randomNonce(), SESSION);
        check(!envelope.verify(pair.getPublic(), new byte[0], NOW, 2L).valid, "rolled-back sequence rejected");
    }

    private static void testDuplicateNonceRejected() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        byte[] nonce = randomNonce();
        RemoteCommandEnvelope one = create(p256(), new byte[0], 1, nonce, SESSION);
        RemoteCommandEnvelope two = create(p256(), new byte[0], 2, nonce, SESSION);
        check(guard.accept(one), "first nonce accepted");
        check(!guard.accept(two), "repeated nonce rejected even with higher sequence");
    }

    private static void testDifferentSessionHasIndependentSequence() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        byte[] nonceA = randomNonce();
        byte[] nonceB = randomNonce();
        RemoteCommandEnvelope one = create(p256(), new byte[0], 1, nonceA, SESSION);
        RemoteCommandEnvelope two = create(p256(), new byte[0], 1, nonceB, "session_000000000002");
        check(guard.accept(one), "first session accepted");
        check(guard.accept(two), "separate session sequence accepted");
        guard.closeSession(SESSION);
        check(guard.lastSequence(SESSION) == 0L, "closed session replay window cleared");
    }

    private static void testOversizedPayloadRejected() throws Exception {
        boolean rejected = false;
        try {
            create(p256(), new byte[RemoteCommandEnvelope.MAX_PAYLOAD_BYTES + 1], 1, randomNonce(), SESSION);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "oversized payload rejected");
    }

    private static void testSessionCapacityFailsClosed() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        for (int i = 1; i <= 32; i++) {
            String id = String.format(java.util.Locale.ROOT, "session_%012d", i);
            RemoteCommandEnvelope envelope = create(p256(), new byte[0], 1, randomNonce(), id);
            check(guard.accept(envelope), "session " + i + " admitted under cap");
        }
        RemoteCommandEnvelope overflow = create(p256(), new byte[0], 1, randomNonce(), "session_000000000033");
        check(!guard.accept(overflow), "33rd active session refused instead of evicting replay history");
        check(guard.lastSequence("session_000000000001") == 1L, "oldest live session replay window retained");
    }

    private static void testPerSessionCommandLimitFailsClosed() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        for (int i = 1; i <= 4096; i++) {
            RemoteCommandEnvelope envelope = create(p256(), new byte[0], i, randomNonce(), SESSION);
            check(guard.accept(envelope), "command " + i + " accepted under per-session cap");
        }
        RemoteCommandEnvelope overflow = create(p256(), new byte[0], 4097, randomNonce(), SESSION);
        check(!guard.accept(overflow), "commands beyond per-session cap refused");
        check(guard.lastSequence(SESSION) == 4096L, "last accepted sequence preserved");
    }

    private static RemoteCommandEnvelope create(KeyPair pair, byte[] payload, long sequence,
                                                 byte[] nonce, String sessionId) throws Exception {
        return RemoteCommandEnvelope.create("owner-uid", CONTROLLER, TARGET, sessionId,
                OPERATION_ID, RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.LIST, sequence, NOW, NOW + 30_000L,
                nonce, payload);
    }

    private static byte[] randomNonce() {
        byte[] value = new byte[32];
        new SecureRandom().nextBytes(value);
        return value;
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
