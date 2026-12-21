package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.util.Arrays;

public final class PairingTranscriptTest {
    private static final long NOW = 1_800_000_000_000L;

    public static void main(String[] args) throws Exception {
        testSignatureCodecRoundTrip();
        testJavaSignatureInteroperableWithP1363();
        testTamperedTranscriptRejected();
        testDeterministicEncoding();
        testInvitationNonceIs256Bits();
        testInvitationExpires();
        testDeviceCannotPairWithItself();
        testPairingLifetimeBounded();
        testFingerprintFormatChecked();
        System.out.println("PairingTranscriptTest: 9/9 checks passed");
    }

    private static void testSignatureCodecRoundTrip() {
        byte[] raw = new byte[64];
        new SecureRandom().nextBytes(raw);
        raw[0] |= (byte) 0x80;
        raw[32] |= (byte) 0x80;
        byte[] decoded = P256SignatureCodec.derToP1363(P256SignatureCodec.p1363ToDer(raw));
        check(Arrays.equals(raw, decoded), "P1363/DER round trip");
    }

    private static void testJavaSignatureInteroperableWithP1363() throws Exception {
        KeyPair pair = generateKeyPair();
        byte[] message = transcript().encode();
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(message);
        byte[] wire = P256SignatureCodec.derToP1363(signer.sign());
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(pair.getPublic());
        verifier.update(message);
        check(verifier.verify(P256SignatureCodec.p1363ToDer(wire)), "Java DER signature converts to interoperable P1363");
    }

    private static void testTamperedTranscriptRejected() throws Exception {
        KeyPair pair = generateKeyPair();
        byte[] message = transcript().encode();
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(message);
        byte[] wire = P256SignatureCodec.derToP1363(signer.sign());
        message[message.length - 1] ^= 1;
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(pair.getPublic());
        verifier.update(message);
        check(!verifier.verify(P256SignatureCodec.p1363ToDer(wire)), "transcript tampering detected");
    }

    private static void testDeterministicEncoding() {
        byte[] one = transcript().encode();
        byte[] two = transcript().encode();
        check(Arrays.equals(one, two), "transcript encoding deterministic");
    }

    private static void testInvitationNonceIs256Bits() {
        PairingTranscript.Invitation invitation = PairingTranscript.createInvitation(NOW, new SecureRandom());
        check(invitation.nonce.length == 32, "nonce is 256 bits");
        check(!invitation.nonceBase64Url().contains("="), "nonce is base64url without padding");
    }

    private static void testInvitationExpires() {
        PairingTranscript.Invitation invitation = PairingTranscript.createInvitation(NOW, new SecureRandom());
        check(invitation.isValidAt(NOW + 179_999L), "invitation valid before expiry");
        check(!invitation.isValidAt(NOW + 180_000L), "invitation expires at deadline");
    }

    private static void testDeviceCannotPairWithItself() {
        boolean rejected = false;
        try {
            new PairingTranscript("owner", "device_A_000000001", "device_A_000000001",
                    fp('a'), fp('b'), new byte[32], NOW, NOW + 60_000L);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "self-pair rejected");
    }

    private static void testPairingLifetimeBounded() {
        boolean rejected = false;
        try {
            new PairingTranscript("owner", "device_A_000000001", "device_B_000000002",
                    fp('a'), fp('b'), new byte[32], NOW, NOW + 181_000L);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "pairing invitation over max lifetime rejected");
    }

    private static void testFingerprintFormatChecked() {
        boolean rejected = false;
        try {
            new PairingTranscript("owner", "device_A_000000001", "device_B_000000002",
                    "not-a-fingerprint", fp('b'), new byte[32], NOW, NOW + 60_000L);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "bad fingerprint rejected");
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        return generator.generateKeyPair();
    }

    private static PairingTranscript transcript() {
        return new PairingTranscript("owner-uid", "device_A_000000001", "device_B_000000002",
                fp('a'), fp('b'), new byte[32], NOW, NOW + 60_000L);
    }

    private static String fp(char c) {
        char[] value = new char[64];
        Arrays.fill(value, c);
        return new String(value);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
