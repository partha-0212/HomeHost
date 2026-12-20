package com.mochihub.remote;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Bounded, versioned one-time QR invitation. The QR transports the initiator's public key
 * and a random nonce; it is not itself proof of approval and cannot complete pairing alone.
 */
public final class PairingQrPayload {
    private static final String PREFIX = "mochi-pair:v1:";
    private static final byte[] DOMAIN = "MOCHI-HUB-PAIR-INVITE-V1".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_QR_BYTES = 2048;

    public final String ownerUid;
    public final String initiatorDeviceId;
    public final byte[] publicKeyEncoded;
    public final String publicKeyFingerprint;
    public final byte[] nonce;
    public final long issuedAtMillis;
    public final long expiresAtMillis;

    private PairingQrPayload(String ownerUid, String deviceId, byte[] publicKey,
                              String fingerprint, byte[] nonce, long issuedAt, long expiresAt) {
        this.ownerUid = require(ownerUid, 128, "owner UID");
        this.initiatorDeviceId = requireDeviceId(deviceId);
        if (publicKey == null || publicKey.length < 64 || publicKey.length > 512) {
            throw new IllegalArgumentException("Invalid P-256 public key encoding.");
        }
        this.publicKeyEncoded = publicKey.clone();
        this.publicKeyFingerprint = requireFingerprint(fingerprint);
        this.nonce = nonce == null ? null : nonce.clone();
        if (this.nonce == null || this.nonce.length != 32) throw new IllegalArgumentException("Pairing nonce must be 256 bits.");
        if (issuedAt <= 0 || expiresAt <= issuedAt
                || expiresAt - issuedAt > PairingTranscript.MAX_INVITATION_LIFETIME_MS) {
            throw new IllegalArgumentException("Pairing QR lifetime is invalid.");
        }
        this.issuedAtMillis = issuedAt;
        this.expiresAtMillis = expiresAt;
        try {
            if (!fingerprintOf(this.publicKeyEncoded).equals(this.publicKeyFingerprint)) {
                throw new IllegalArgumentException("Pairing QR public-key fingerprint does not match its key.");
            }
            PublicKey decoded = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(this.publicKeyEncoded));
            if (!P256KeyValidator.isP256(decoded)) throw new IllegalArgumentException("Pairing key is not secp256r1/P-256.");
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Pairing QR public-key validation failed.", ex);
        }
    }

    public static PairingQrPayload create(String ownerUid, String deviceId, byte[] publicKeyEncoded,
                                          byte[] nonce, long issuedAtMillis, long expiresAtMillis) throws Exception {
        return new PairingQrPayload(ownerUid, deviceId, publicKeyEncoded,
                fingerprintOf(publicKeyEncoded), nonce, issuedAtMillis, expiresAtMillis);
    }

    public String toQrText() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write(DOMAIN);
            out.writeInt(1);
            writeString(out, ownerUid, 128);
            writeString(out, initiatorDeviceId, 64);
            writeBytes(out, publicKeyEncoded, 512);
            writeString(out, publicKeyFingerprint, 64);
            writeBytes(out, nonce, 32);
            out.writeLong(issuedAtMillis);
            out.writeLong(expiresAtMillis);
            out.flush();
            byte[] payload = bytes.toByteArray();
            if (payload.length > MAX_QR_BYTES) throw new IllegalStateException("Pairing QR payload exceeded its size limit.");
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode pairing QR payload.", impossible);
        }
    }

    public static PairingQrPayload parse(String qrText, long nowMillis) {
        if (qrText == null || !qrText.startsWith(PREFIX) || qrText.length() > MAX_QR_BYTES * 2) {
            throw new IllegalArgumentException("Unsupported or oversized pairing QR.");
        }
        try {
            byte[] encoded = Base64.getUrlDecoder().decode(qrText.substring(PREFIX.length()));
            if (encoded.length > MAX_QR_BYTES) throw new IllegalArgumentException("Pairing QR is oversized.");
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(encoded));
            byte[] domain = new byte[DOMAIN.length];
            in.readFully(domain);
            if (!MessageDigest.isEqual(domain, DOMAIN)) throw new IllegalArgumentException("Wrong pairing QR domain.");
            if (in.readInt() != 1) throw new IllegalArgumentException("Unsupported pairing QR version.");
            String uid = readString(in, 128);
            String device = readString(in, 64);
            byte[] publicKey = readBytes(in, 512);
            String fingerprint = readString(in, 64);
            byte[] nonce = readBytes(in, 32);
            long issued = in.readLong();
            long expires = in.readLong();
            if (in.available() != 0) throw new IllegalArgumentException("Trailing pairing QR data.");
            PairingQrPayload result = new PairingQrPayload(uid, device, publicKey, fingerprint, nonce, issued, expires);
            if (nowMillis < issued - 30_000L || nowMillis >= expires) {
                throw new IllegalArgumentException("Pairing QR has expired or is not yet valid.");
            }
            return result;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed pairing QR.", ex);
        }
    }

    public PublicKey publicKey() throws Exception {
        return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(publicKeyEncoded));
    }

    public PairingTranscript transcriptFor(String responderDeviceId, byte[] responderPublicKeyEncoded) throws Exception {
        return new PairingTranscript(ownerUid, initiatorDeviceId, responderDeviceId,
                publicKeyFingerprint, fingerprintOf(responderPublicKeyEncoded), nonce,
                issuedAtMillis, expiresAtMillis);
    }

    public boolean isValidAt(long nowMillis) {
        return nowMillis >= issuedAtMillis - 30_000L && nowMillis < expiresAtMillis;
    }

    public static String fingerprintOf(byte[] publicKeyEncoded) throws Exception {
        if (publicKeyEncoded == null) throw new IllegalArgumentException("Public key is required.");
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(publicKeyEncoded);
        StringBuilder value = new StringBuilder(64);
        for (byte b : digest) value.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        return value.toString();
    }

    private static void writeString(DataOutputStream out, String value, int max) throws IOException {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        if (data.length == 0 || data.length > max) throw new IllegalArgumentException("Invalid pairing QR string field.");
        out.writeInt(data.length);
        out.write(data);
    }

    private static void writeBytes(DataOutputStream out, byte[] value, int max) throws IOException {
        if (value == null || value.length == 0 || value.length > max) throw new IllegalArgumentException("Invalid pairing QR binary field.");
        out.writeInt(value.length);
        out.write(value);
    }

    private static String readString(DataInputStream in, int max) throws IOException {
        byte[] data = readBytes(in, max);
        String value = new String(data, StandardCharsets.UTF_8);
        if (value.trim().isEmpty()) throw new IllegalArgumentException("Empty pairing QR text field.");
        return value;
    }

    private static byte[] readBytes(DataInputStream in, int max) throws IOException {
        int length = in.readInt();
        if (length <= 0 || length > max || length > in.available()) throw new IllegalArgumentException("Pairing QR field length is invalid.");
        byte[] data = new byte[length];
        in.readFully(data);
        return data;
    }

    private static String require(String value, int max, String label) {
        if (value == null || value.trim().isEmpty() || value.length() > max) throw new IllegalArgumentException("Invalid " + label + ".");
        return value.trim();
    }

    private static String requireDeviceId(String value) {
        String id = require(value, 64, "device ID");
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid device ID.");
        return id;
    }

    private static String requireFingerprint(String value) {
        String fp = require(value, 64, "fingerprint").toLowerCase(java.util.Locale.ROOT);
        if (!fp.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid key fingerprint.");
        return fp;
    }
}
