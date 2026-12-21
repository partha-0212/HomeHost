package com.mochihub.remote;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Android Keystore-backed per-installation P-256 signing identity.
 * The private key is generated inside AndroidKeyStore and is never exported.
 */
public final class RemoteDeviceKeyStore {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "mochi_remote_device_signing_v1";
    private RemoteDeviceKeyStore() { }

    public static KeyPair getOrCreate() throws Exception {
        KeyStore store = KeyStore.getInstance(ANDROID_KEYSTORE);
        store.load(null);
        java.security.Key existing = store.getKey(KEY_ALIAS, null);
        java.security.cert.Certificate certificate = store.getCertificate(KEY_ALIAS);
        if (existing instanceof java.security.PrivateKey && certificate != null) {
            return new KeyPair(certificate.getPublicKey(), (java.security.PrivateKey) existing);
        }

        KeyPairGenerator generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(false)
                .build();
        generator.initialize(spec);
        return generator.generateKeyPair();
    }

    public static String publicKeyBase64Url() throws Exception {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(getOrCreate().getPublic().getEncoded());
    }

    public static String publicKeyFingerprint() throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(getOrCreate().getPublic().getEncoded());
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte value : digest) out.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return out.toString();
    }

    /** Wire format is P1363 r||s (64 bytes), interoperable with WebCrypto ECDSA. */
    public static byte[] sign(byte[] transcript) throws Exception {
        if (transcript == null || transcript.length == 0 || transcript.length > 16 * 1024) {
            throw new IllegalArgumentException("Signed transcript length is invalid.");
        }
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(getOrCreate().getPrivate());
        signer.update(transcript);
        return P256SignatureCodec.derToP1363(signer.sign());
    }

    public static boolean verify(String publicKeyBase64Url, byte[] transcript, byte[] signatureP1363) throws Exception {
        if (publicKeyBase64Url == null || transcript == null || signatureP1363 == null
                || transcript.length == 0 || transcript.length > 16 * 1024) return false;
        byte[] encodedKey = Base64.getUrlDecoder().decode(publicKeyBase64Url);
        java.security.PublicKey publicKey = KeyFactory.getInstance("EC")
                .generatePublic(new X509EncodedKeySpec(encodedKey));
        if (!P256KeyValidator.isP256(publicKey)) return false;
        try {
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(publicKey);
            verifier.update(transcript);
            return verifier.verify(P256SignatureCodec.p1363ToDer(signatureP1363));
        } catch (IllegalArgumentException malformedP1363) {
            return false;
        }
    }

    public static void deleteLocalIdentity() throws Exception {
        KeyStore store = KeyStore.getInstance(ANDROID_KEYSTORE);
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS);
    }
}
