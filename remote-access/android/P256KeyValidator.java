package com.mochihub.remote;

import java.security.AlgorithmParameters;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECFieldFp;

/** Strictly accepts secp256r1/P-256 public keys; other EC curves are not protocol-compatible. */
public final class P256KeyValidator {
    private P256KeyValidator() { }

    public static boolean isP256(PublicKey key) {
        if (!(key instanceof ECPublicKey)) return false;
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            ECParameterSpec expected = parameters.getParameterSpec(ECParameterSpec.class);
            ECParameterSpec actual = ((ECPublicKey) key).getParams();
            if (actual == null || expected == null) return false;
            if (!(actual.getCurve().getField() instanceof ECFieldFp)
                    || !(expected.getCurve().getField() instanceof ECFieldFp)) return false;
            ECFieldFp actualField = (ECFieldFp) actual.getCurve().getField();
            ECFieldFp expectedField = (ECFieldFp) expected.getCurve().getField();
            return actualField.getP().equals(expectedField.getP())
                    && actual.getCurve().getA().equals(expected.getCurve().getA())
                    && actual.getCurve().getB().equals(expected.getCurve().getB())
                    && actual.getGenerator().equals(expected.getGenerator())
                    && actual.getOrder().equals(expected.getOrder())
                    && actual.getCofactor() == expected.getCofactor();
        } catch (Exception error) {
            return false;
        }
    }
}
