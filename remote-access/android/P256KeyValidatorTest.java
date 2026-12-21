package com.mochihub.remote;

import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;

public final class P256KeyValidatorTest {
    public static void main(String[] args) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        check(P256KeyValidator.isP256(generator.generateKeyPair().getPublic()), "P-256 accepted");

        generator.initialize(new ECGenParameterSpec("secp384r1"));
        check(!P256KeyValidator.isP256(generator.generateKeyPair().getPublic()), "P-384 rejected");

        generator.initialize(new ECGenParameterSpec("secp521r1"));
        check(!P256KeyValidator.isP256(generator.generateKeyPair().getPublic()), "P-521 rejected");

        System.out.println("P256KeyValidatorTest: 3/3 checks passed");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
