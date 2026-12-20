package com.mochihub.remote;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypted app-private trust store. It accepts only an immutable VerifiedPairing emitted
 * by MutualPairingHandshake after both peers have completed the signed final-commit exchange.
 *
 * Firebase pairing nodes are not authoritative. Each Android device enforces this local store.
 */
public final class PairingTrustStore {
    private static final String KEY_ALIAS = "mochi_pairing_trust_aes_v1";
    private static final String FILE_NAME = "remote_pairing_trust_v1.enc";
    private static final byte[] MAGIC = new byte[] { 'M', 'H', 'P', 'T', '1' };
    private static final int IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int MAX_STORE_BYTES = 1024 * 1024;
    private static final int MAX_PEERS = 100;

    private final AtomicFile file;
    private final String ownerUid;
    private final String localDeviceId;
    private final byte[] associatedData;
    private final SecureRandom random = new SecureRandom();

    public PairingTrustStore(Context context, String ownerUid, String localDeviceId) {
        if (context == null) throw new IllegalArgumentException("Application context is required.");
        this.ownerUid = required(ownerUid, "owner UID");
        this.localDeviceId = required(localDeviceId, "local device ID");
        if (!this.localDeviceId.matches("[A-Za-z0-9_-]{16,64}")) {
            throw new IllegalArgumentException("Local device ID is invalid.");
        }
        Context app = context.getApplicationContext();
        this.file = new AtomicFile(new File(app.getFilesDir(), FILE_NAME));
        this.associatedData = ("MochiHub:PairingTrustStore:v1:" + this.ownerUid + ":" + this.localDeviceId)
                .getBytes(StandardCharsets.UTF_8);
    }

    /** Persists the peer only after the signed two-sided pairing state machine is complete. */
    public synchronized void putVerified(MutualPairingHandshake.VerifiedPairing verified) throws Exception {
        if (verified == null) throw new IllegalArgumentException("Verified pairing result is required.");
        if (!ownerUid.equals(verified.ownerUid()) || !localDeviceId.equals(verified.localDeviceId())) {
            throw new SecurityException("Verified pairing does not belong to this account and local device.");
        }
        String peerId = required(verified.peerDeviceId(), "peer device ID");
        if (peerId.equals(localDeviceId) || !peerId.matches("[A-Za-z0-9_-]{16,64}")) {
            throw new SecurityException("Peer device ID is invalid.");
        }

        byte[] encodedKey = Base64.getUrlDecoder().decode(verified.peerPublicKeyBase64Url());
        java.security.PublicKey key = KeyFactory.getInstance("EC")
                .generatePublic(new X509EncodedKeySpec(encodedKey));
        if (!P256KeyValidator.isP256(key)) throw new SecurityException("Peer signing key is not P-256.");
        String fingerprint = PairingQrPayload.fingerprintOf(encodedKey);
        if (!fingerprint.equals(verified.peerFingerprint())) {
            throw new SecurityException("Peer public key fingerprint does not match the verified pairing.");
        }
        if (verified.pairingId() == null || !verified.pairingId().matches("[A-Za-z0-9_-]{32,64}")) {
            throw new SecurityException("Pairing transcript identifier is invalid.");
        }
        if (verified.pairedAtMillis() <= 0L) throw new SecurityException("Pairing timestamp is invalid.");

        JSONObject root = readRoot();
        JSONArray peers = root.optJSONArray("peers");
        if (peers == null) peers = new JSONArray();

        int existingIndex = indexOf(peers, peerId);
        if (existingIndex >= 0) {
            JSONObject existing = peers.getJSONObject(existingIndex);
            String existingFingerprint = existing.optString("fingerprint", "");
            String existingPairingId = existing.optString("pairingId", "");
            long revokedAt = existing.optLong("revokedAtMillis", 0L);
            if (revokedAt == 0L && !existingFingerprint.equals(fingerprint)) {
                throw new SecurityException("An active peer key cannot be silently replaced. Revoke it first.");
            }
            if (revokedAt == 0L && existingPairingId.equals(verified.pairingId())) return;
            peers.remove(existingIndex);
        }
        if (peers.length() >= MAX_PEERS) throw new IllegalStateException("Local paired-device limit reached.");

        JSONObject record = new JSONObject();
        record.put("peerDeviceId", peerId);
        record.put("publicKeyBase64Url", verified.peerPublicKeyBase64Url());
        record.put("fingerprint", fingerprint);
        record.put("pairingId", verified.pairingId());
        record.put("pairedAtMillis", verified.pairedAtMillis());
        record.put("revokedAtMillis", 0L);
        peers.put(record);
        root.put("peers", peers);
        writeRoot(root);
    }

    /** Revocation is a durable local deny record; caller must also close active peer sessions. */
    public synchronized void revoke(String peerDeviceId, long revokedAtMillis) throws Exception {
        String peerId = required(peerDeviceId, "peer device ID");
        if (revokedAtMillis <= 0L) throw new IllegalArgumentException("Revocation timestamp is invalid.");
        JSONObject root = readRoot();
        JSONArray peers = root.optJSONArray("peers");
        if (peers == null) return;
        int index = indexOf(peers, peerId);
        if (index < 0) return;
        JSONObject record = peers.getJSONObject(index);
        if (record.optLong("revokedAtMillis", 0L) == 0L) {
            record.put("revokedAtMillis", revokedAtMillis);
            peers.put(index, record);
            root.put("peers", peers);
            writeRoot(root);
        }
    }

    public synchronized boolean isTrusted(String peerDeviceId, String expectedFingerprint) throws Exception {
        String peerId = required(peerDeviceId, "peer device ID");
        String expected = required(expectedFingerprint, "peer fingerprint").toLowerCase(java.util.Locale.ROOT);
        JSONObject root = readRoot();
        JSONArray peers = root.optJSONArray("peers");
        if (peers == null) return false;
        int index = indexOf(peers, peerId);
        if (index < 0) return false;
        JSONObject record = peers.getJSONObject(index);
        return record.optLong("revokedAtMillis", 0L) == 0L
                && expected.equals(record.optString("fingerprint", ""));
    }

    public synchronized List<Peer> list() throws Exception {
        JSONObject root = readRoot();
        JSONArray peers = root.optJSONArray("peers");
        if (peers == null || peers.length() == 0) return Collections.emptyList();
        ArrayList<Peer> result = new ArrayList<>();
        for (int i = 0; i < peers.length(); i++) {
            JSONObject item = peers.getJSONObject(i);
            String peerId = item.optString("peerDeviceId", "");
            String keyText = item.optString("publicKeyBase64Url", "");
            byte[] keyBytes = Base64.getUrlDecoder().decode(keyText);
            java.security.PublicKey key = KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));
            String fingerprint = PairingQrPayload.fingerprintOf(keyBytes);
            if (!P256KeyValidator.isP256(key) || !fingerprint.equals(item.optString("fingerprint", ""))) {
                throw new SecurityException("Local paired-device trust record failed key validation.");
            }
            result.add(new Peer(peerId, keyText, fingerprint,
                    item.optString("pairingId", ""), item.optLong("pairedAtMillis", 0L),
                    item.optLong("revokedAtMillis", 0L)));
        }
        result.sort(Comparator.comparing(peer -> peer.deviceId));
        return Collections.unmodifiableList(result);
    }

    public static final class Peer {
        public final String deviceId;
        public final String publicKeyBase64Url;
        public final String fingerprint;
        public final String pairingId;
        public final long pairedAtMillis;
        public final long revokedAtMillis;

        private Peer(String deviceId, String key, String fingerprint, String pairingId,
                     long pairedAt, long revokedAt) {
            this.deviceId = deviceId;
            this.publicKeyBase64Url = key;
            this.fingerprint = fingerprint;
            this.pairingId = pairingId;
            this.pairedAtMillis = pairedAt;
            this.revokedAtMillis = revokedAt;
        }

        public boolean isActive() { return revokedAtMillis == 0L; }
    }

    private JSONObject readRoot() throws Exception {
        if (!file.getBaseFile().exists()) {
            JSONObject initial = new JSONObject();
            initial.put("schemaVersion", 1);
            initial.put("ownerUid", ownerUid);
            initial.put("localDeviceId", localDeviceId);
            initial.put("peers", new JSONArray());
            return initial;
        }

        byte[] encrypted = readBounded();
        if (encrypted.length < MAGIC.length + IV_BYTES + 16
                || encrypted.length > MAX_STORE_BYTES
                || !MessageDigest.isEqual(MAGIC, java.util.Arrays.copyOf(encrypted, MAGIC.length))) {
            throw new SecurityException("Encrypted pairing trust store header is invalid.");
        }
        byte[] iv = java.util.Arrays.copyOfRange(encrypted, MAGIC.length, MAGIC.length + IV_BYTES);
        byte[] ciphertext = java.util.Arrays.copyOfRange(encrypted, MAGIC.length + IV_BYTES, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        cipher.updateAAD(associatedData);
        byte[] plain = cipher.doFinal(ciphertext);
        JSONObject root = new JSONObject(new String(plain, StandardCharsets.UTF_8));
        if (root.optInt("schemaVersion", -1) != 1
                || !ownerUid.equals(root.optString("ownerUid", ""))
                || !localDeviceId.equals(root.optString("localDeviceId", ""))) {
            throw new SecurityException("Pairing trust store belongs to a different account or local device.");
        }
        return root;
    }

    private void writeRoot(JSONObject root) throws Exception {
        root.put("schemaVersion", 1);
        root.put("ownerUid", ownerUid);
        root.put("localDeviceId", localDeviceId);
        byte[] plain = root.toString().getBytes(StandardCharsets.UTF_8);
        if (plain.length > MAX_STORE_BYTES - 128) throw new IllegalStateException("Pairing trust store is too large.");

        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        cipher.updateAAD(associatedData);
        byte[] ciphertext = cipher.doFinal(plain);
        ByteBuffer output = ByteBuffer.allocate(MAGIC.length + IV_BYTES + ciphertext.length);
        output.put(MAGIC).put(iv).put(ciphertext);

        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            stream.write(output.array());
            file.finishWrite(stream);
            stream = null;
        } catch (Exception error) {
            if (stream != null) file.failWrite(stream);
            throw error;
        }
    }

    private byte[] readBounded() throws IOException {
        try (FileInputStream input = file.openRead(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) != -1) {
                if (output.size() + count > MAX_STORE_BYTES) {
                    throw new SecurityException("Pairing trust store exceeds the maximum size.");
                }
                output.write(chunk, 0, count);
            }
            return output.toByteArray();
        }
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static int indexOf(JSONArray peers, String deviceId) throws Exception {
        for (int i = 0; i < peers.length(); i++) {
            if (deviceId.equals(peers.getJSONObject(i).optString("peerDeviceId", ""))) return i;
        }
        return -1;
    }

    private static String required(String value, String label) {
        if (value == null || value.trim().isEmpty() || value.length() > 256) {
            throw new IllegalArgumentException("Invalid " + label + ".");
        }
        return value.trim();
    }
}
