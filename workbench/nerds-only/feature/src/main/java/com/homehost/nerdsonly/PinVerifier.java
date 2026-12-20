package com.homehost.nerdsonly;

import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2 helper for the locally created Nerds Only passcode. */
public final class PinVerifier {
    public static final int PIN_LENGTH = 6;
    public static final int PBKDF2_ITERATIONS = 210_000;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_LENGTH_BYTES = 16;

    private final byte[] salt;
    private final byte[] expectedHash;

    public PinVerifier(String saltHex, String hashHex) {
        this.salt = decodeHexOrEmpty(saltHex);
        this.expectedHash = decodeHexOrEmpty(hashHex);
    }

    public boolean isConfigured() {
        return salt.length == SALT_LENGTH_BYTES && expectedHash.length == KEY_LENGTH_BITS / 8;
    }

    /** Creates a salted verifier and consumes/clears the supplied character array. */
    public static Credential createCredential(char[] candidate) {
        if (candidate == null) return null;

        char[] pin = java.util.Arrays.copyOf(candidate, candidate.length);
        java.util.Arrays.fill(candidate, (char) 0);
        if (!isSixAsciiDigits(pin)) {
            java.util.Arrays.fill(pin, (char) 0);
            return null;
        }

        byte[] salt = new byte[SALT_LENGTH_BYTES];
        byte[] hash = null;
        PBEKeySpec spec = null;
        try {
            new SecureRandom().nextBytes(salt);
            spec = new PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            hash = factory.generateSecret(spec).getEncoded();
            return new Credential(toHex(salt), toHex(hash));
        } catch (Exception ignored) {
            return null;
        } finally {
            if (spec != null) spec.clearPassword();
            java.util.Arrays.fill(pin, (char) 0);
            java.util.Arrays.fill(salt, (byte) 0);
            if (hash != null) java.util.Arrays.fill(hash, (byte) 0);
        }
    }

    public boolean verify(CharSequence candidate) {
        if (!isConfigured() || candidate == null || candidate.length() != PIN_LENGTH) {
            return false;
        }

        char[] pin = new char[PIN_LENGTH];
        for (int i = 0; i < PIN_LENGTH; i++) {
            char c = candidate.charAt(i);
            if (c < '0' || c > '9') {
                java.util.Arrays.fill(pin, (char) 0);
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
            java.util.Arrays.fill(pin, (char) 0);
        }
    }

    private static boolean isSixAsciiDigits(char[] value) {
        if (value.length != PIN_LENGTH) return false;
        for (char c : value) {
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static String toHex(byte[] value) {
        StringBuilder result = new StringBuilder(value.length * 2);
        for (byte b : value) result.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        return result.toString();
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
                if (high < 0 || low < 0) {
                    java.util.Arrays.fill(decoded, (byte) 0);
                    return new byte[0];
                }
                decoded[i] = (byte) ((high << 4) | low);
            }
            return decoded;
        } catch (RuntimeException ignored) {
            java.util.Arrays.fill(decoded, (byte) 0);
            return new byte[0];
        }
    }

    public static final class Credential {
        private final String saltHex;
        private final String hashHex;

        private Credential(String saltHex, String hashHex) {
            this.saltHex = saltHex;
            this.hashHex = hashHex;
        }

        public String saltHex() { return saltHex; }
        public String hashHex() { return hashHex; }
    }
}
