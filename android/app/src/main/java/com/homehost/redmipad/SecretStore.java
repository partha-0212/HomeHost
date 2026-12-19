package com.homehost.redmipad;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** Small Android-Keystore-backed encrypted secret store. Secrets never enter Firebase or the web bundle. */
public final class SecretStore {
    private static final String PREFS = "homehost_secure";
    private static final String KEY_ALIAS = "homehost_local_secret_key_v1";
    private SecretStore() { }

    public static synchronized void put(Context context, String name, String value) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (value == null || value.trim().isEmpty()) {
            prefs.edit().remove(name).apply();
            return;
        }
        byte[] encrypted = encrypt(value);
        prefs.edit().putString(name, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply();
    }

    public static synchronized String get(Context context, String name) {
        String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(name, "");
        if (encoded == null || encoded.isEmpty()) return "";
        try {
            return decrypt(Base64.decode(encoded, Base64.NO_WRAP));
        } catch (Exception error) {
            android.util.Log.e("HomeHost", "Could not decrypt local setting " + name, error);
            return "";
        }
    }

    public static synchronized byte[] encrypt(String plainText) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey());
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        ByteBuffer buffer = ByteBuffer.allocate(4 + iv.length + ciphertext.length);
        buffer.putInt(iv.length);
        buffer.put(iv);
        buffer.put(ciphertext);
        return buffer.array();
    }

    public static synchronized String decrypt(byte[] encoded) throws Exception {
        ByteBuffer buffer = ByteBuffer.wrap(encoded);
        int ivLength = buffer.getInt();
        if (ivLength <= 0 || ivLength > 32 || buffer.remaining() <= ivLength) {
            throw new IllegalArgumentException("Invalid encrypted record.");
        }
        byte[] iv = new byte[ivLength];
        buffer.get(iv);
        byte[] ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new javax.crypto.spec.GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    private static SecretKey getKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }
}
