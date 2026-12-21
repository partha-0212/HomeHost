package com.mochihub.remote;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Properties;

/** Cross-platform P-256 protocol vector. Its private key is test-only public fixture data. */
public final class P256InteroperabilityTest {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected fixture path and output directory.");
        Properties fixture = new Properties();
        try (java.io.InputStream input = Files.newInputStream(Path.of(args[0]))) {
            fixture.load(input);
        }

        KeyFactory factory = KeyFactory.getInstance("EC");
        PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(
                Base64.getDecoder().decode(fixture.getProperty("privateKeyPkcs8Base64"))));
        PublicKey publicKey = factory.generatePublic(new X509EncodedKeySpec(
                Base64.getDecoder().decode(fixture.getProperty("publicKeySpkiBase64"))));
        check(P256KeyValidator.isP256(publicKey), "fixture public key is secp256r1/P-256");

        byte[] payload = Base64.getDecoder().decode(fixture.getProperty("payloadBase64"));
        byte[] nonce = fromHex(fixture.getProperty("nonceHex"));
        RemoteCommandEnvelope envelope = RemoteCommandEnvelope.create(
                fixture.getProperty("ownerUid"),
                fixture.getProperty("controllerId"),
                fixture.getProperty("targetDeviceId"),
                fixture.getProperty("sessionId"),
                fixture.getProperty("operationId"),
                RemoteCapabilityPolicy.Capability.valueOf(fixture.getProperty("capability")),
                RemoteCapabilityPolicy.Operation.valueOf(fixture.getProperty("operation")),
                Long.parseLong(fixture.getProperty("sequence")),
                Long.parseLong(fixture.getProperty("issuedAtMillis")),
                Long.parseLong(fixture.getProperty("expiresAtMillis")),
                nonce,
                payload);
        byte[] transcript = envelope.encodeForSignature();
        check(toHex(transcript).equals(fixture.getProperty("transcriptHex")),
                "Java transcript bytes match the pinned browser fixture");

        Path output = Path.of(args[1]);
        Files.createDirectories(output);
        byte[] browserSignature = Files.readAllBytes(output.resolve("browser-signature.p1363"));
        check(browserSignature.length == 64, "browser signature is raw 64-byte P1363");
        check(PairingCrypto.verify(publicKey, transcript, browserSignature),
                "Java verifies browser WebCrypto P1363 signature");

        byte[] javaSignature = PairingCrypto.sign(privateKey, transcript);
        check(javaSignature.length == 64, "Java emits raw 64-byte P1363");
        check(PairingCrypto.verify(publicKey, transcript, javaSignature),
                "Java verifies its P1363 signature");
        Files.write(output.resolve("java-signature.p1363"), javaSignature);

        byte[] changedTranscript = transcript.clone();
        changedTranscript[changedTranscript.length - 1] ^= 1;
        check(!PairingCrypto.verify(publicKey, changedTranscript, browserSignature),
                "Java rejects a signature against a changed transcript");
        byte[] changedSignature = browserSignature.clone();
        changedSignature[0] ^= 1;
        check(!PairingCrypto.verify(publicKey, transcript, changedSignature),
                "Java rejects a tampered browser signature");

        System.out.println("P256InteroperabilityTest: browser->Java and Java->browser vector prepared; 7 checks passed");
    }

    private static byte[] fromHex(String value) {
        if (value == null || (value.length() & 1) != 0) throw new IllegalArgumentException("Invalid hex fixture.");
        byte[] bytes = new byte[value.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) throw new IllegalArgumentException("Invalid hex fixture.");
            bytes[i] = (byte) ((high << 4) | low);
        }
        return bytes;
    }

    private static String toHex(byte[] value) {
        StringBuilder result = new StringBuilder(value.length * 2);
        for (byte item : value) result.append(String.format(java.util.Locale.ROOT, "%02x", item & 0xff));
        return result.toString();
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
