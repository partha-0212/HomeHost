package com.homehost.nerdsonly;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Tests local passcode hashing and verification. */
public class PinVerifierTest {
    @Test
    public void newlyCreatedCredentialAcceptsChosenSixDigits() {
        PinVerifier.Credential credential =
                PinVerifier.createCredential("739164".toCharArray());
        assertNotNull(credential);
        PinVerifier verifier = new PinVerifier(credential.saltHex(), credential.hashHex());
        assertTrue(verifier.isConfigured());
        assertTrue(verifier.verify("739164"));
    }

    @Test
    public void rejectsIncorrectPasscode() {
        PinVerifier.Credential credential =
                PinVerifier.createCredential("739164".toCharArray());
        assertNotNull(credential);
        PinVerifier verifier = new PinVerifier(credential.saltHex(), credential.hashHex());
        assertFalse(verifier.verify("739165"));
    }

    @Test
    public void createsFreshSaltEveryTime() {
        PinVerifier.Credential first =
                PinVerifier.createCredential("739164".toCharArray());
        PinVerifier.Credential second =
                PinVerifier.createCredential("739164".toCharArray());
        assertNotNull(first);
        assertNotNull(second);
        assertNotEquals(first.saltHex(), second.saltHex());
        assertNotEquals(first.hashHex(), second.hashHex());
    }

    @Test
    public void rejectsWrongLengthNonNumericAndMissingCredentials() {
        PinVerifier.Credential credential =
                PinVerifier.createCredential("739164".toCharArray());
        assertNotNull(credential);
        PinVerifier verifier = new PinVerifier(credential.saltHex(), credential.hashHex());
        assertFalse(verifier.verify("73916"));
        assertFalse(verifier.verify("73916x"));
        assertFalse(verifier.verify(null));
        assertFalse(new PinVerifier("", "").isConfigured());
        assertFalse(new PinVerifier("xyz", "1234").isConfigured());
        assertFalse(PinVerifier.createCredential("12345".toCharArray()) != null);
        assertFalse(PinVerifier.createCredential("12a456".toCharArray()) != null);
    }
}
