package com.mochihub.remote;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;

/**
 * Versioned signed remote command envelope. The exact payload bytes are bound by SHA-256;
 * the signed metadata uses a fixed binary encoding, avoiding JSON key-order ambiguity.
 */
public final class RemoteCommandEnvelope {
    public static final int VERSION = 1;
    public static final int MAX_PAYLOAD_BYTES = 64 * 1024;
    public static final int MAX_STRING_BYTES = 256;
    public static final long MAX_COMMAND_LIFETIME_MS = 120_000L;
    // JavaScript Number and Java long must represent the same protocol-v1 integers.
    public static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;
    public static final String DOMAIN_NAME = "MOCHI-HUB-REMOTE-COMMAND-V1";
    private static final byte[] DOMAIN = DOMAIN_NAME.getBytes(StandardCharsets.US_ASCII);

    public final String ownerUid;
    public final String controllerId;
    public final String targetDeviceId;
    public final String sessionId;
    public final String operationId;
    public final RemoteCapabilityPolicy.Capability capability;
    public final RemoteCapabilityPolicy.Operation operation;
    public final long sequence;
    public final long issuedAtMillis;
    public final long expiresAtMillis;
    private final byte[] nonce;
    private final byte[] payloadDigest;

    private RemoteCommandEnvelope(String ownerUid, String controllerId, String targetDeviceId,
                                  String sessionId, String operationId,
                                  RemoteCapabilityPolicy.Capability capability,
                                  RemoteCapabilityPolicy.Operation operation,
                                  long sequence, long issuedAtMillis, long expiresAtMillis,
                                  byte[] nonce, byte[] payloadDigest) {
        this.ownerUid = required(ownerUid, 128, "owner UID");
        this.controllerId = required(controllerId, 128, "controller ID");
        if (!this.controllerId.matches("[A-Za-z0-9_-]{1,128}")) {
            throw new IllegalArgumentException("Controller ID is invalid.");
        }
        this.targetDeviceId = deviceId(targetDeviceId);
        this.sessionId = identifier(sessionId, "session ID");
        this.operationId = identifier(operationId, "operation ID");
        if (capability == null || operation == null) throw new IllegalArgumentException("Capability and operation are required.");
        this.capability = capability;
        this.operation = operation;
        if (sequence < 1L || sequence > MAX_SAFE_INTEGER) throw new IllegalArgumentException("Command sequence is invalid.");
        if (issuedAtMillis <= 0L || issuedAtMillis > MAX_SAFE_INTEGER
                || expiresAtMillis <= issuedAtMillis || expiresAtMillis > MAX_SAFE_INTEGER
                || expiresAtMillis - issuedAtMillis > MAX_COMMAND_LIFETIME_MS) {
            throw new IllegalArgumentException("Command time window is invalid.");
        }
        if (nonce == null || nonce.length != 32) throw new IllegalArgumentException("Command nonce must be 256 bits.");
        if (payloadDigest == null || payloadDigest.length != 32) throw new IllegalArgumentException("Payload digest must be SHA-256.");
        this.sequence = sequence;
        this.issuedAtMillis = issuedAtMillis;
        this.expiresAtMillis = expiresAtMillis;
        this.nonce = nonce.clone();
        this.payloadDigest = payloadDigest.clone();
    }

    public static RemoteCommandEnvelope create(String ownerUid, String controllerId, String targetDeviceId,
                                               String sessionId, String operationId,
                                               RemoteCapabilityPolicy.Capability capability,
                                               RemoteCapabilityPolicy.Operation operation,
                                               long sequence, long issuedAtMillis, long expiresAtMillis,
                                               byte[] nonce, byte[] payloadBytes) throws Exception {
        if (payloadBytes == null || payloadBytes.length > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("Command payload exceeds the protocol size limit.");
        }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(payloadBytes);
        return new RemoteCommandEnvelope(ownerUid, controllerId, targetDeviceId, sessionId, operationId,
                capability, operation, sequence, issuedAtMillis, expiresAtMillis, nonce, digest);
    }

    public byte[] encodeForSignature() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write(DOMAIN);
            out.writeInt(VERSION);
            writeString(out, ownerUid);
            writeString(out, controllerId);
            writeString(out, targetDeviceId);
            writeString(out, sessionId);
            writeString(out, operationId);
            writeString(out, capability.name());
            writeString(out, operation.name());
            out.writeLong(sequence);
            out.writeLong(issuedAtMillis);
            out.writeLong(expiresAtMillis);
            out.writeInt(nonce.length);
            out.write(nonce);
            out.writeInt(payloadDigest.length);
            out.write(payloadDigest);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode remote command envelope.", impossible);
        }
    }

    public byte[] sign(PrivateKey privateKey) throws Exception {
        return PairingCrypto.sign(privateKey, encodeForSignature());
    }

    public Verification verify(PublicKey controllerKey, byte[] payloadBytes,
                               long nowMillis, long lastAcceptedSequence) throws Exception {
        if (!P256KeyValidator.isP256(controllerKey)) return Verification.deny("invalid_controller_key");
        if (payloadBytes == null || payloadBytes.length > MAX_PAYLOAD_BYTES) return Verification.deny("payload_size_invalid");
        if (!MessageDigest.isEqual(payloadDigest,
                MessageDigest.getInstance("SHA-256").digest(payloadBytes))) return Verification.deny("payload_digest_mismatch");
        if (nowMillis < issuedAtMillis - 30_000L || nowMillis >= expiresAtMillis) {
            return Verification.deny("command_expired_or_not_yet_valid");
        }
        if (sequence <= lastAcceptedSequence) return Verification.deny("sequence_replay");
        return Verification.allow();
    }

    public boolean verifySignature(PublicKey controllerKey, byte[] signatureP1363) throws Exception {
        return PairingCrypto.verify(controllerKey, encodeForSignature(), signatureP1363);
    }

    public String nonceBase64Url() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        if (!isWellFormedUtf16(value)) throw new IllegalArgumentException("Command string field is invalid.");
        byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
        if (utf8.length == 0 || utf8.length > MAX_STRING_BYTES) throw new IllegalArgumentException("Command string field is invalid.");
        out.writeInt(utf8.length);
        out.write(utf8);
    }

    private static boolean isWellFormedUtf16(String value) {
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (Character.isHighSurrogate(current)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) return false;
                i++;
            } else if (Character.isLowSurrogate(current)) {
                return false;
            }
        }
        return true;
    }

    private static String required(String value, int max, String label) {
        if (value == null || value.isEmpty() || value.length() > max || hasEdgeWhitespace(value)) {
            throw new IllegalArgumentException("Invalid " + label + ".");
        }
        return value;
    }

    private static boolean hasEdgeWhitespace(String value) {
        int first = value.codePointAt(0);
        int last = value.codePointBefore(value.length());
        return isEcmaWhitespace(first) || isEcmaWhitespace(last);
    }

    /** Exact ECMAScript WhiteSpace + LineTerminator set used by String.trim(). */
    private static boolean isEcmaWhitespace(int codePoint) {
        switch (codePoint) {
            case 0x0009: // TAB
            case 0x000A: // LF
            case 0x000B: // VT
            case 0x000C: // FF
            case 0x000D: // CR
            case 0x0020: // SPACE
            case 0x00A0: // NO-BREAK SPACE
            case 0x1680:
            case 0x2028: // LINE SEPARATOR
            case 0x2029: // PARAGRAPH SEPARATOR
            case 0x202F:
            case 0x205F:
            case 0x3000:
            case 0xFEFF: // ZERO WIDTH NO-BREAK SPACE / BOM
                return true;
            default:
                return codePoint >= 0x2000 && codePoint <= 0x200A;
        }
    }

    private static String deviceId(String value) {
        String id = required(value, 64, "device ID");
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid device ID.");
        return id;
    }

    private static String identifier(String value, String label) {
        String id = required(value, 128, label);
        if (!id.matches("[A-Za-z0-9_-]{16,128}")) throw new IllegalArgumentException("Invalid " + label + ".");
        return id;
    }

    public static final class Verification {
        public final boolean valid;
        public final String reason;

        private Verification(boolean valid, String reason) {
            this.valid = valid;
            this.reason = reason;
        }

        static Verification allow() { return new Verification(true, "ok"); }
        static Verification deny(String reason) { return new Verification(false, reason); }
    }
}
