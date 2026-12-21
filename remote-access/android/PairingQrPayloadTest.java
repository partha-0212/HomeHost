package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Arrays;

public final class PairingQrPayloadTest {
    private static final long NOW = 1_800_000_000_000L;

    public static void main(String[] args) throws Exception {
        testValidQrRoundTrip();
        testExpiredQrRejected();
        testWrongPrefixRejected();
        testTamperingRejected();
        testResponderTranscriptBindsBothKeys();
        testNonP256KeyRejected();
        testShortNonceRejected();
        System.out.println("PairingQrPayloadTest: 7/7 checks passed");
    }

    private static void testValidQrRoundTrip() throws Exception {
        PairingQrPayload original = makePayload();
        PairingQrPayload decoded = PairingQrPayload.parse(original.toQrText(), NOW + 1000L);
        check(original.ownerUid.equals(decoded.ownerUid), "owner UID round trip");
        check(original.initiatorDeviceId.equals(decoded.initiatorDeviceId), "device ID round trip");
        check(original.publicKeyFingerprint.equals(decoded.publicKeyFingerprint), "key fingerprint round trip");
        check(Arrays.equals(original.nonce, decoded.nonce), "nonce round trip");
    }

    private static void testExpiredQrRejected() throws Exception {
        boolean rejected = false;
        try { PairingQrPayload.parse(makePayload().toQrText(), NOW + 180_000L); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "expired QR rejected");
    }

    private static void testWrongPrefixRejected() throws Exception {
        boolean rejected = false;
        try { PairingQrPayload.parse("other:" + makePayload().toQrText(), NOW); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "wrong QR prefix rejected");
    }

    private static void testTamperingRejected() throws Exception {
        String qr = makePayload().toQrText();
        char replacement = qr.charAt(qr.length() - 1) == 'A' ? 'B' : 'A';
        int changedIndex = "mochi-pair:v1:".length() + 12;
        String corrupted = qr.substring(0, changedIndex) + replacement + qr.substring(changedIndex + 1);
        boolean rejected = false;
        try { PairingQrPayload.parse(corrupted, NOW); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "tampered QR rejected");
    }

    private static void testResponderTranscriptBindsBothKeys() throws Exception {
        PairingQrPayload invite = makePayload();
        KeyPair responder = generateKeyPair();
        PairingTranscript transcript = invite.transcriptFor("device_B_000000002", responder.getPublic().getEncoded());
        check(transcript.initiatorKeyFingerprint.equals(invite.publicKeyFingerprint), "initiator key fingerprint bound");
        check(!transcript.responderKeyFingerprint.equals(invite.publicKeyFingerprint), "responder key fingerprint bound");
    }

    private static void testNonP256KeyRejected() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp384r1"));
        KeyPair pair = generator.generateKeyPair();
        boolean rejected = false;
        try {
            PairingQrPayload.create("owner-uid", "device_A_000000001",
                    pair.getPublic().getEncoded(), new byte[32], NOW, NOW + 60_000L);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "non-P-256 public key rejected");
    }

    private static void testShortNonceRejected() throws Exception {
        KeyPair pair = generateKeyPair();
        boolean rejected = false;
        try {
            PairingQrPayload.create("owner-uid", "device_A_000000001",
                    pair.getPublic().getEncoded(), new byte[16], NOW, NOW + 60_000L);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "short nonce rejected");
    }

    private static PairingQrPayload makePayload() throws Exception {
        KeyPair pair = generateKeyPair();
        byte[] nonce = new byte[32];
        new SecureRandom().nextBytes(nonce);
        return PairingQrPayload.create("owner-uid", "device_A_000000001",
                pair.getPublic().getEncoded(), nonce, NOW, NOW + 60_000L);
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        return generator.generateKeyPair();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
