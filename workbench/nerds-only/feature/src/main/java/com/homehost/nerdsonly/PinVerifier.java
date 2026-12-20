package com.homehost.nerdsonly;

import java.security.MessageDigest;
import java.security.spec.KeySpec;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Local verifier for the developer/beta access gate.
 *
 * The expected verifier is injected by the host build; no PIN is stored in
 * the repository or in plaintext. This is a convenience gate, not a security
 * boundary: a determined person with the APK can extract the verifier and
 * brute-force a six-digit code. Sensitive operations must still enforce their
 * own authentication and Android permission checks.
 */
public final class PinVerifier {
    public static final int PIN_LENGTH = 6;
    public static final int PBKDF2_ITERATIONS = 210_000;
    private static final int KEY_LENGTH_BITS = 256;

    private final byte[] salt;
    private final byte[] expectedHash;

    public PinVerifier(String saltHex, String hashHex) {
        this.salt = decodeHexOrEmpty(saltHex);
        this.expectedHash = decodeHexOrEmpty(hashHex);
    }

    public boolean isConfigured() {
        return salt.length >= 16 && expectedHash.length == KEY_LENGTH_BITS / 8;
    }

    public boolean verify(CharSequence candidate) {
        if (!isConfigured() || candidate == null || candidate.length() != PIN_LENGTH) {
            return false;
        }

        char[] pin = new char[PIN_LENGTH];
        for (int i = 0; i < PIN_LENGTH; i++) {
            char c = candidate.charAt(i);
            if (c < '0' || c > '9') {
                java.util.Arrays.fill(pin, '\\0');
                return false;
            }
            pin[i] = c;
        }

        PBEKeySpec spec = new PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] actual = factory.generateSecret(spec).getEncoded();
            try {
                return MessageDigest.isEqual(expectedHash, actual);
            } finally {
                java.util.Arrays.fill(actual, (byte) 0);
            }
        } catch (Exception ignored) {
            return false;
        } finally {
            spec.clearPassword();
            java.util.Arrays.fill(pin, '\\0');
        }
    }

    private static byte[] decodeHexOrEmpty(String value) {
        if (value == null || value.isEmpty() || (value.length() % 2) != 0) {
            return new byte[0];
        }
        byte[] decoded = new byte[value.length() / 2];
        try {
            for (int i = 0; i < decoded.length; i++) {
                int high = Character.digit(value.charAt(i * 2), 16);
                int low = Character.digit(value.charAt(i * 2 + 1), 16);
                if (high < 0 || low < 0) return new byte[0];
                decoded[i] = (byte) ((high << 4) | low);
            }
            return decoded;
        } catch (RuntimeException ignored) {
            return new byte[0];
        }
    }
}
