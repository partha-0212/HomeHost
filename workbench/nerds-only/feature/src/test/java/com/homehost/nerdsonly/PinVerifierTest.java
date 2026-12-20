package com.homehost.nerdsonly;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Public test vector only; this is not a configured access PIN for any build. */
public class PinVerifierTest {
    private static final String TEST_SALT = "00112233445566778899aabbccddeeff";
    private static final String TEST_HASH =
            "350b9b484ec82eecf4413c3c70414645611617eecff56b27ded83c9bf206ce2f";

    @Test
    public void acceptsCorrectSixDigitCode() {
        PinVerifier verifier = new PinVerifier(TEST_SALT, TEST_HASH);
        assertTrue(verifier.isConfigured());
        assertTrue(verifier.verify("739164"));
    }

    @Test
    public void rejectsIncorrectSixDigitCode() {
        PinVerifier verifier = new PinVerifier(TEST_SALT, TEST_HASH);
        assertFalse(verifier.verify("739165"));
    }

    @Test
    public void rejectsWrongLengthAndNonNumericInput() {
        PinVerifier verifier = new PinVerifier(TEST_SALT, TEST_HASH);
        assertFalse(verifier.verify("73916"));
        assertFalse(verifier.verify("73916x"));
        assertFalse(verifier.verify(null));
    }

    @Test
    public void missingOrMalformedBuildCredentialsFailClosed() {
        PinVerifier missing = new PinVerifier("", "");
        PinVerifier malformed = new PinVerifier("xyz", "1234");
        assertFalse(missing.isConfigured());
        assertFalse(missing.verify("739164"));
        assertFalse(malformed.isConfigured());
        assertFalse(malformed.verify("739164"));
    }
}
