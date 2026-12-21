package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

/**
 * Host-owned safety-key verifier. The plugin never receives the verifier or
 * a provision/reset method. An unset owner verifier always fails closed.
 *
 * The owner setup path is deliberately native-only; no v1 WebMessage method
 * can provision, rotate, clear or reveal this credential.
 */
public final class PluginSafetyKeyVerifier implements NerdsOnlyHostApi.SafetyKeyChecker {
    private static final String PREFS = "nerds_only_owner_access";
    private static final String PREF_CIPHERTEXT = "verifier_ciphertext";
    private static final String PREF_IV = "verifier_iv";
    private static final String PREF_FAILURES = "failed_attempts";
    private static final String PREF_LOCK_UNTIL = "lock_until_epoch_ms";
    private static final String KEY_ALIAS = "homehost.nerds-only.owner-verifier.v1";
    private static final int PBKDF2_ITERATIONS = 310_000;
    private static final int SALT_BYTES = 16;
    private static final int VERIFIER_BYTES = 32;
    private static final int GCM_IV_BYTES = 12;
    private static final int MAX_FAILURES = 5;
    private static final long LOCKOUT_MS = 30_000L;
    private static final int MAX_KEY_CHARS = 256;

    private final SharedPreferences preferences;
    private final SecureRandom random = new SecureRandom();

    public PluginSafetyKeyVerifier(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Called only by a future developer/owner-controlled native provisioning
     * flow. It is intentionally not exposed through Settings, WebView or SDK v1.
     * Existing verifiers cannot be overwritten by this one-time provision method.
     */
    synchronized boolean provisionForOwnerSetup(char[] ownerKey) {
        if (ownerKey == null || ownerKey.length < 12 || ownerKey.length > MAX_KEY_CHARS
                || preferences.contains(PREF_CIPHERTEXT)) {
            return false;
        }
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] derived = null;
        byte[] plaintext = null;
        try {
            derived = derive(ownerKey, salt);
            plaintext = ByteBuffer.allocate(SALT_BYTES + VERIFIER_BYTES)
                    .put(salt).put(derived).array();
            EncryptedRecord record = encrypt(plaintext);
            return preferences.edit()
                    .putString(PREF_CIPHERTEXT, Base64.encodeToString(record.ciphertext, Base64.NO_WRAP))
                    .putString(PREF_IV, Base64.encodeToString(record.iv, Base64.NO_WRAP))
                    .remove(PREF_FAILURES)
                    .remove(PREF_LOCK_UNTIL)
                    .commit();
        } catch (GeneralSecurityException | RuntimeException unavailable) {
            return false;
        } finally {
            Arrays.fill(ownerKey, '\0');
            Arrays.fill(salt, (byte) 0);
            if (derived != null) Arrays.fill(derived, (byte) 0);
            if (plaintext != null) Arrays.fill(plaintext, (byte) 0);
        }
    }

    @Override
    public synchronized boolean verify(char[] candidate) {
        if (candidate == null || candidate.length == 0 || candidate.length > MAX_KEY_CHARS) {
            recordFailure();
            return false;
        }
        if (isRateLimited()) {
            Arrays.fill(candidate, '\0');
            return false;
        }

        byte[] verifierRecord = decryptVerifier();
        if (verifierRecord == null || verifierRecord.length != SALT_BYTES + VERIFIER_BYTES) {
            // An unset or inaccessible owner verifier always fails closed and still
            // consumes an attempt so repeated probes cannot bypass host rate limits.
            recordFailure();
            Arrays.fill(candidate, '\0');
            return false;
        }

        byte[] salt = Arrays.copyOfRange(verifierRecord, 0, SALT_BYTES);
        byte[] expected = Arrays.copyOfRange(verifierRecord, SALT_BYTES,
                SALT_BYTES + VERIFIER_BYTES);
        byte[] actual = null;
        try {
            actual = derive(candidate, salt);
            boolean accepted = MessageDigest.isEqual(expected, actual);
            if (accepted) {
                preferences.edit().remove(PREF_FAILURES).remove(PREF_LOCK_UNTIL).apply();
            } else {
                recordFailure();
            }
            return accepted;
        } catch (GeneralSecurityException | RuntimeException unavailable) {
            recordFailure();
            return false;
        } finally {
            Arrays.fill(candidate, '\0');
            Arrays.fill(verifierRecord, (byte) 0);
            Arrays.fill(salt, (byte) 0);
            Arrays.fill(expected, (byte) 0);
            if (actual != null) Arrays.fill(actual, (byte) 0);
        }
    }

    private boolean isRateLimited() {
        long lockUntil = preferences.getLong(PREF_LOCK_UNTIL, 0L);
        long now = System.currentTimeMillis();
        if (lockUntil <= now) {
            if (lockUntil != 0L) {
                preferences.edit().remove(PREF_LOCK_UNTIL).remove(PREF_FAILURES).apply();
            }
            return false;
        }
        return true;
    }

    private void recordFailure() {
        int failures = preferences.getInt(PREF_FAILURES, 0) + 1;
        if (failures >= MAX_FAILURES) {
            preferences.edit()
                    .putInt(PREF_FAILURES, 0)
                    .putLong(PREF_LOCK_UNTIL, System.currentTimeMillis() + LOCKOUT_MS)
                    .apply();
        } else {
            preferences.edit().putInt(PREF_FAILURES, failures).apply();
        }
    }

    private byte[] decryptVerifier() {
        String ciphertextText = preferences.getString(PREF_CIPHERTEXT, null);
        String ivText = preferences.getString(PREF_IV, null);
        if (ciphertextText == null || ivText == null) return null;
        byte[] ciphertext = null;
        byte[] iv = null;
        try {
            ciphertext = Base64.decode(ciphertextText, Base64.DEFAULT);
            iv = Base64.decode(ivText, Base64.DEFAULT);
            if (iv.length != GCM_IV_BYTES) return null;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getKeystoreKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(KEY_ALIAS.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return cipher.doFinal(ciphertext);
        } catch (GeneralSecurityException | IllegalArgumentException unavailable) {
            return null;
        } finally {
            if (ciphertext != null) Arrays.fill(ciphertext, (byte) 0);
            if (iv != null) Arrays.fill(iv, (byte) 0);
        }
    }

    private EncryptedRecord encrypt(byte[] plaintext) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKeystoreKey());
        cipher.updateAAD(KEY_ALIAS.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] ciphertext = cipher.doFinal(plaintext);
        return new EncryptedRecord(ciphertext, cipher.getIV());
    }

    private SecretKey getKeystoreKey() throws GeneralSecurityException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        try {
            keyStore.load(null);
        } catch (java.io.IOException error) {
            throw new GeneralSecurityException("Android Keystore could not be opened.", error);
        }
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static byte[] derive(char[] key, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(key, salt, PBKDF2_ITERATIONS, VERIFIER_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private static final class EncryptedRecord {
        final byte[] ciphertext;
        final byte[] iv;
        EncryptedRecord(byte[] ciphertext, byte[] iv) {
            this.ciphertext = ciphertext;
            this.iv = iv;
        }
    }
}
