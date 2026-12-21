package com.mochihub.remote;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Canonical, domain-separated transcript shared by both Android peers.
 *
 * Fields are encoded in a fixed order with explicit lengths. This avoids signing ambiguous
 * JSON or relying on property ordering across Java and JavaScript implementations.
 */
public final class PairingTranscript {
    public static final int PROTOCOL_VERSION = 1;
    public static final long MAX_INVITATION_LIFETIME_MS = 180_000L;
    private static final byte[] DOMAIN = "MOCHI-HUB-PAIRING-V1".getBytes(StandardCharsets.US_ASCII);

    public final String ownerUid;
    public final String initiatorDeviceId;
    public final String responderDeviceId;
    public final String initiatorKeyFingerprint;
    public final String responderKeyFingerprint;
    public final byte[] nonce;
    public final long issuedAtMillis;
    public final long expiresAtMillis;

    public PairingTranscript(String ownerUid, String initiatorDeviceId, String responderDeviceId,
                             String initiatorKeyFingerprint, String responderKeyFingerprint,
                             byte[] nonce, long issuedAtMillis, long expiresAtMillis) {
        this.ownerUid = require(ownerUid, 128, "owner UID");
        this.initiatorDeviceId = requireDeviceId(initiatorDeviceId);
        this.responderDeviceId = requireDeviceId(responderDeviceId);
        if (this.initiatorDeviceId.equals(this.responderDeviceId)) {
            throw new IllegalArgumentException("A device cannot pair with itself.");
        }
        this.initiatorKeyFingerprint = requireFingerprint(initiatorKeyFingerprint);
        this.responderKeyFingerprint = requireFingerprint(responderKeyFingerprint);
        if (nonce == null || nonce.length != 32) throw new IllegalArgumentException("Pairing nonce must contain 256 random bits.");
        this.nonce = nonce.clone();
        if (issuedAtMillis <= 0 || expiresAtMillis <= issuedAtMillis
                || expiresAtMillis - issuedAtMillis > MAX_INVITATION_LIFETIME_MS) {
            throw new IllegalArgumentException("Pairing invitation lifetime is invalid.");
        }
        this.issuedAtMillis = issuedAtMillis;
        this.expiresAtMillis = expiresAtMillis;
    }

    /** Purpose-separated payload so a signature from one handshake phase cannot be replayed as another. */
    public byte[] encodeForProof(String purpose) {
        if (!("responder-approval".equals(purpose)
                || "initiator-approval".equals(purpose)
                || "responder-commit-ack".equals(purpose)
                || "initiator-commit".equals(purpose)
                || "responder-commit-confirm".equals(purpose)
                || "initiator-final-ack".equals(purpose)
                || "responder-pair-committed".equals(purpose))) {
            throw new IllegalArgumentException("Unknown pairing proof purpose.");
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write("MOCHI-HUB-PAIRING-PROOF-V1".getBytes(StandardCharsets.US_ASCII));
            writeString(out, purpose);
            byte[] transcript = encode();
            out.writeInt(transcript.length);
            out.write(transcript);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode pairing proof.", impossible);
        }
    }

    public byte[] encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write(DOMAIN);
            out.writeInt(PROTOCOL_VERSION);
            writeString(out, ownerUid);
            writeString(out, initiatorDeviceId);
            writeString(out, responderDeviceId);
            writeString(out, initiatorKeyFingerprint);
            writeString(out, responderKeyFingerprint);
            out.writeInt(nonce.length);
            out.write(nonce);
            out.writeLong(issuedAtMillis);
            out.writeLong(expiresAtMillis);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode pairing transcript.", impossible);
        }
    }

    public boolean isValidAt(long nowMillis) {
        return nowMillis >= issuedAtMillis - 30_000L && nowMillis < expiresAtMillis;
    }

    public String nonceBase64Url() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
    }

    public static Invitation createInvitation(long nowMillis, SecureRandom random) {
        if (random == null) throw new IllegalArgumentException("SecureRandom is required.");
        byte[] nonce = new byte[32];
        random.nextBytes(nonce);
        return new Invitation(nonce, nowMillis, nowMillis + MAX_INVITATION_LIFETIME_MS);
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String require(String value, int maxLength, String label) {
        if (value == null || value.trim().isEmpty() || value.length() > maxLength) {
            throw new IllegalArgumentException("Invalid " + label + ".");
        }
        return value.trim();
    }

    private static String requireDeviceId(String value) {
        String id = require(value, 64, "device ID");
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid device ID.");
        return id;
    }

    private static String requireFingerprint(String value) {
        String fingerprint = require(value, 64, "key fingerprint").toLowerCase(java.util.Locale.ROOT);
        if (!fingerprint.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid public-key fingerprint.");
        return fingerprint;
    }

    public static final class Invitation {
        public final byte[] nonce;
        public final long issuedAtMillis;
        public final long expiresAtMillis;

        private Invitation(byte[] nonce, long issuedAt, long expiresAt) {
            this.nonce = nonce.clone();
            this.issuedAtMillis = issuedAt;
            this.expiresAtMillis = expiresAt;
        }

        public boolean isValidAt(long nowMillis) {
            return nowMillis >= issuedAtMillis - 30_000L && nowMillis < expiresAtMillis;
        }

        public String nonceBase64Url() {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
        }
    }
}
