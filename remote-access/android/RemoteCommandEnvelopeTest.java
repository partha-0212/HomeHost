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
        testDuplicateOperationIdRejected();
        testSessionIdentityCannotChange();
        testDifferentSessionHasIndependentSequence();
        testOversizedPayloadRejected();
        testUnsafeIntegerFieldsRejected();
        testUtf8StringByteLimit();
        testNonCanonicalWhitespaceRejected();
        testMalformedUtf16Rejected();
        testSessionCapacityFailsClosed();
        testPerSessionCommandLimitFailsClosed();
        System.out.println("RemoteCommandEnvelopeTest: 18/18 scenarios passed");
    }

    private static void testValidEnvelopeAndPayload() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = create(payload, 1, randomNonce(), SESSION);
        byte[] signature = envelope.sign(pair.getPrivate());
        check(envelope.verifySignature(pair.getPublic(), signature), "signature verifies");
        check(envelope.verify(pair.getPublic(), payload, NOW, 0L).valid, "valid command accepted");
    }

    private static void testPayloadTamperingRejected() throws Exception {
        KeyPair pair = p256();
        byte[] payload = "{\"path\":\"Pictures\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        RemoteCommandEnvelope envelope = create(payload, 1, randomNonce(), SESSION);
        byte[] changed = payload.clone();
        changed[changed.length - 2] ^= 1;
        check(!envelope.verify(pair.getPublic(), changed, NOW, 0L).valid, "payload tampering detected");
    }

    private static void testSignatureTamperingRejected() throws Exception {
        KeyPair pair = p256();
        byte[] payload = new byte[] { 1, 2, 3 };
        RemoteCommandEnvelope envelope = create(payload, 1, randomNonce(), SESSION);
        byte[] signature = envelope.sign(pair.getPrivate());
        signature[0] ^= 1;
        check(!envelope.verifySignature(pair.getPublic(), signature), "signature tampering detected");
    }

    private static void testExpiredEnvelopeRejected() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = create(new byte[0], 1, randomNonce(), SESSION);
        check(!envelope.verify(pair.getPublic(), new byte[0], NOW + 120_000L, 0L).valid,
                "expired command rejected");
    }

    private static void testSequenceReplayRejected() throws Exception {
        KeyPair pair = p256();
        RemoteCommandEnvelope envelope = create(new byte[0], 2, randomNonce(), SESSION);
        check(!envelope.verify(pair.getPublic(), new byte[0], NOW, 2L).valid, "rolled-back sequence rejected");
    }

    private static void testDuplicateNonceRejected() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        byte[] nonce = randomNonce();
        RemoteCommandEnvelope one = create(new byte[0], 1, nonce, SESSION);
        RemoteCommandEnvelope two = create(new byte[0], 2, nonce, SESSION);
        check(guard.accept(one), "first nonce accepted");
        check(!guard.accept(two), "repeated nonce rejected even with higher sequence");
    }

    private static void testDuplicateOperationIdRejected() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandEnvelope one = createWithOperationId(OPERATION_ID, 1, randomNonce(), SESSION);
        RemoteCommandEnvelope two = createWithOperationId(OPERATION_ID, 2, randomNonce(), SESSION);
        check(guard.accept(one), "first operation ID accepted");
        check(!guard.accept(two), "operation ID cannot be replayed with a new nonce and sequence");
        check(guard.lastSequence(SESSION) == 1L, "duplicate operation ID does not advance sequence");
    }

    private static void testSessionIdentityCannotChange() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        RemoteCommandEnvelope first = create(new byte[0], 1, randomNonce(), SESSION);
        RemoteCommandEnvelope changedController = RemoteCommandEnvelope.create(
                "owner-uid", "another-controller-0001", TARGET, SESSION, "operation_00000000002",
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                2, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        check(guard.accept(first), "initial session identity accepted");
        check(!guard.accept(changedController), "same session ID cannot change controller identity");
        check(guard.lastSequence(SESSION) == 1L, "identity mismatch does not advance sequence");
    }

    private static void testDifferentSessionHasIndependentSequence() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        byte[] nonceA = randomNonce();
        byte[] nonceB = randomNonce();
        RemoteCommandEnvelope one = create(new byte[0], 1, nonceA, SESSION);
        RemoteCommandEnvelope two = create(new byte[0], 1, nonceB, "session_000000000002");
        check(guard.accept(one), "first session accepted");
        check(guard.accept(two), "separate session sequence accepted");
        guard.closeSession(SESSION);
        check(guard.lastSequence(SESSION) == 0L, "closed session replay window cleared");
    }

    private static void testOversizedPayloadRejected() throws Exception {
        boolean rejected = false;
        try {
            create(new byte[RemoteCommandEnvelope.MAX_PAYLOAD_BYTES + 1], 1, randomNonce(), SESSION);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "oversized payload rejected");
    }

    private static void testUnsafeIntegerFieldsRejected() throws Exception {
        long unsafe = RemoteCommandEnvelope.MAX_SAFE_INTEGER + 1L;
        boolean sequenceRejected = false;
        try {
            create(new byte[0], unsafe, randomNonce(), SESSION);
        } catch (IllegalArgumentException expected) { sequenceRejected = true; }
        check(sequenceRejected, "sequence above JavaScript's safe integer range rejected");

        boolean issuedAtRejected = false;
        try {
            RemoteCommandEnvelope.create("owner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, unsafe, unsafe + 1L, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { issuedAtRejected = true; }
        check(issuedAtRejected, "issued-at above safe integer range rejected");

        boolean expiryRejected = false;
        try {
            RemoteCommandEnvelope.create("owner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, NOW, unsafe, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { expiryRejected = true; }
        check(expiryRejected, "expiry above safe integer range rejected");
    }

    private static void testUtf8StringByteLimit() throws Exception {
        RemoteCommandEnvelope envelope = RemoteCommandEnvelope.create(
                "€".repeat(86), CONTROLLER, TARGET, SESSION, OPERATION_ID,
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        boolean rejected = false;
        try {
            envelope.encodeForSignature();
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "UTF-8 string exceeding the shared byte limit rejected");
    }

    private static void testNonCanonicalWhitespaceRejected() throws Exception {
        boolean leadingRejected = false;
        try {
            RemoteCommandEnvelope.create(" owner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { leadingRejected = true; }
        check(leadingRejected, "leading whitespace is rejected rather than silently normalized");

        boolean trailingRejected = false;
        try {
            RemoteCommandEnvelope.create("owner-uid ", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { trailingRejected = true; }
        check(trailingRejected, "trailing whitespace is rejected rather than silently normalized");

        boolean nonBreakingSpaceRejected = false;
        try {
            RemoteCommandEnvelope.create("\u00A0owner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { nonBreakingSpaceRejected = true; }
        check(nonBreakingSpaceRejected, "Unicode non-breaking edge space rejected");

        boolean bomRejected = false;
        try {
            RemoteCommandEnvelope.create("\uFEFFowner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                    RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                    1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        } catch (IllegalArgumentException expected) { bomRejected = true; }
        check(bomRejected, "Unicode BOM edge whitespace rejected");

        RemoteCommandEnvelope controlSeparator = RemoteCommandEnvelope.create(
                String.valueOf((char) 0x001C) + "owner-uid", CONTROLLER, TARGET, SESSION, OPERATION_ID,
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        check(controlSeparator.encodeForSignature().length > 0,
                "non-ECMAScript control separator is not silently treated as trim whitespace");
    }

    private static void testMalformedUtf16Rejected() throws Exception {
        RemoteCommandEnvelope envelope = RemoteCommandEnvelope.create(
                String.valueOf((char) 0xD800), CONTROLLER, TARGET, SESSION, OPERATION_ID,
                RemoteCapabilityPolicy.Capability.FILES_LIST, RemoteCapabilityPolicy.Operation.LIST,
                1L, NOW, NOW + 30_000L, randomNonce(), new byte[0]);
        boolean rejected = false;
        try {
            envelope.encodeForSignature();
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "unpaired UTF-16 surrogate rejected before UTF-8 encoding");
    }

    private static void testSessionCapacityFailsClosed() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        for (int i = 1; i <= 32; i++) {
            String id = String.format(java.util.Locale.ROOT, "session_%012d", i);
            RemoteCommandEnvelope envelope = create(new byte[0], 1, randomNonce(), id);
            check(guard.accept(envelope), "session " + i + " admitted under cap");
        }
        RemoteCommandEnvelope overflow = create(new byte[0], 1, randomNonce(), "session_000000000033");
        check(!guard.accept(overflow), "33rd active session refused instead of evicting replay history");
        check(guard.lastSequence("session_000000000001") == 1L, "oldest live session replay window retained");
    }

    private static void testPerSessionCommandLimitFailsClosed() throws Exception {
        RemoteCommandReplayGuard guard = new RemoteCommandReplayGuard();
        for (int i = 1; i <= 4096; i++) {
            RemoteCommandEnvelope envelope = create(new byte[0], i, randomNonce(), SESSION);
            check(guard.accept(envelope), "command " + i + " accepted under per-session cap");
        }
        RemoteCommandEnvelope overflow = create(new byte[0], 4097, randomNonce(), SESSION);
        check(!guard.accept(overflow), "commands beyond per-session cap refused");
        check(guard.lastSequence(SESSION) == 4096L, "last accepted sequence preserved");
    }

    private static RemoteCommandEnvelope create(byte[] payload, long sequence,
                                                 byte[] nonce, String sessionId) throws Exception {
        return RemoteCommandEnvelope.create("owner-uid", CONTROLLER, TARGET, sessionId,
                operationIdFor(sequence), RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.LIST, sequence, NOW, NOW + 30_000L,
                nonce, payload);
    }

    private static RemoteCommandEnvelope createWithOperationId(String operationId, long sequence,
            byte[] nonce, String sessionId) throws Exception {
        return RemoteCommandEnvelope.create("owner-uid", CONTROLLER, TARGET, sessionId,
                operationId, RemoteCapabilityPolicy.Capability.FILES_LIST,
                RemoteCapabilityPolicy.Operation.LIST, sequence, NOW, NOW + 30_000L,
                nonce, new byte[0]);
    }

    private static String operationIdFor(long sequence) {
        return String.format(java.util.Locale.ROOT, "operation_%011d", sequence);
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
