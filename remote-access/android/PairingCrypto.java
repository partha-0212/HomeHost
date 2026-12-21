package com.mochihub.remote;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;

/** Shared Java-side P-256 ECDSA signing and verification with P1363 wire signatures. */
public final class PairingCrypto {
    private PairingCrypto() { }

    public static byte[] sign(PrivateKey key, byte[] domainSeparatedMessage) throws Exception {
        if (key == null || domainSeparatedMessage == null
                || domainSeparatedMessage.length == 0 || domainSeparatedMessage.length > 16 * 1024) {
            throw new IllegalArgumentException("Pairing signature input is invalid.");
        }
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(key);
        signer.update(domainSeparatedMessage);
        return P256SignatureCodec.derToP1363(signer.sign());
    }

    public static boolean verify(PublicKey key, byte[] domainSeparatedMessage, byte[] signatureP1363) throws Exception {
        if (!P256KeyValidator.isP256(key) || domainSeparatedMessage == null
                || domainSeparatedMessage.length == 0 || domainSeparatedMessage.length > 16 * 1024
                || signatureP1363 == null || signatureP1363.length != 64) return false;
        try {
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(key);
            verifier.update(domainSeparatedMessage);
            return verifier.verify(P256SignatureCodec.p1363ToDer(signatureP1363));
        } catch (IllegalArgumentException malformedP1363) {
            return false;
        }
    }
}
