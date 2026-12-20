package com.mochihub.remote;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;

/** Signed receiver completion receipt, bound to the exact account, peer, session and transfer. */
public final class FileTransferReceipt {
    private static final byte[] DOMAIN = "MOCHI-HUB-FILE-RECEIPT-V1".getBytes(StandardCharsets.US_ASCII);
    public static final long MAX_RECEIPT_AGE_MS = 600_000L;

    private final String ownerUid;
    private final String senderDeviceId;
    private final String receiverDeviceId;
    private final String sessionId;
    private final byte[] transferId;
    private final String fileName;
    private final long sizeBytes;
    private final byte[] sha256;
    private final long completedAtMillis;

    private FileTransferReceipt(String ownerUid, String senderDeviceId, String receiverDeviceId,
            String sessionId, byte[] transferId, String fileName, long sizeBytes,
            byte[] sha256, long completedAtMillis) {
        this.ownerUid = required(ownerUid, 128, "owner UID");
        this.senderDeviceId = deviceId(senderDeviceId);
        this.receiverDeviceId = deviceId(receiverDeviceId);
        if (this.senderDeviceId.equals(this.receiverDeviceId)) {
            throw new IllegalArgumentException("Sender and receiver device IDs must differ.");
        }
        this.sessionId = identifier(sessionId, "session ID");
        FileTransferChunkCodec.validateTransferId(transferId);
        this.transferId = transferId.clone();
        this.fileName = safeName(fileName);
        if (sizeBytes < 0L) throw new IllegalArgumentException("Receipt size is invalid.");
        if (sha256 == null || sha256.length != 32) throw new IllegalArgumentException("Receipt SHA-256 must be 32 bytes.");
        if (completedAtMillis <= 0L) throw new IllegalArgumentException("Receipt completion time is invalid.");
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256.clone();
        this.completedAtMillis = completedAtMillis;
    }

    public static FileTransferReceipt create(String ownerUid, String senderDeviceId,
            String receiverDeviceId, String sessionId, byte[] transferId, String fileName,
            long sizeBytes, byte[] sha256, long completedAtMillis) {
        return new FileTransferReceipt(ownerUid, senderDeviceId, receiverDeviceId,
                sessionId, transferId, fileName, sizeBytes, sha256, completedAtMillis);
    }

    public byte[] encodeForSignature() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write(DOMAIN);
            out.writeInt(1);
            writeString(out, ownerUid);
            writeString(out, senderDeviceId);
            writeString(out, receiverDeviceId);
            writeString(out, sessionId);
            out.writeInt(transferId.length);
            out.write(transferId);
            writeString(out, fileName);
            out.writeLong(sizeBytes);
            out.writeInt(sha256.length);
            out.write(sha256);
            out.writeLong(completedAtMillis);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode file receipt.", impossible);
        }
    }

    public byte[] sign(PrivateKey receiverPrivateKey) throws Exception {
        return PairingCrypto.sign(receiverPrivateKey, encodeForSignature());
    }

    /** Verifies the receipt against a pinned peer key and the active sender-side session context. */
    public static Verified verify(FileTransferReceipt receipt, PublicKey receiverPublicKey,
            byte[] signatureP1363, String expectedOwnerUid, String expectedSenderDeviceId,
            String expectedReceiverDeviceId, String expectedSessionId, byte[] expectedTransferId,
            long expectedSizeBytes, byte[] expectedSha256, long nowMillis) throws Exception {
        if (receipt == null || !P256KeyValidator.isP256(receiverPublicKey)
                || expectedTransferId == null || expectedTransferId.length != FileTransferChunkCodec.TRANSFER_ID_BYTES
                || expectedSha256 == null || expectedSha256.length != 32) {
            throw new SecurityException("Receipt, transfer context or receiver key is invalid.");
        }
        if (!receipt.ownerUid.equals(expectedOwnerUid)
                || !receipt.senderDeviceId.equals(expectedSenderDeviceId)
                || !receipt.receiverDeviceId.equals(expectedReceiverDeviceId)
                || !receipt.sessionId.equals(expectedSessionId)
                || !MessageDigest.isEqual(receipt.transferId, expectedTransferId)
                || receipt.sizeBytes != expectedSizeBytes
                || expectedSha256 == null || expectedSha256.length != 32
                || !MessageDigest.isEqual(receipt.sha256, expectedSha256)) {
            throw new SecurityException("File receipt does not match the active transfer context.");
        }
        if (receipt.completedAtMillis > nowMillis + 30_000L
                || nowMillis - receipt.completedAtMillis > MAX_RECEIPT_AGE_MS) {
            throw new SecurityException("File receipt is outside the accepted time window.");
        }
        if (!PairingCrypto.verify(receiverPublicKey, receipt.encodeForSignature(), signatureP1363)) {
            throw new SecurityException("File receipt signature is invalid.");
        }
        return new Verified(receipt);
    }

    public static final class Verified {
        private final String ownerUid;
        private final String senderDeviceId;
        private final String receiverDeviceId;
        private final String sessionId;
        private final byte[] transferId;
        private final String fileName;
        private final long sizeBytes;
        private final byte[] sha256;
        private final long completedAtMillis;

        private Verified(FileTransferReceipt receipt) {
            this.ownerUid = receipt.ownerUid;
            this.senderDeviceId = receipt.senderDeviceId;
            this.receiverDeviceId = receipt.receiverDeviceId;
            this.sessionId = receipt.sessionId;
            this.transferId = receipt.transferId.clone();
            this.fileName = receipt.fileName;
            this.sizeBytes = receipt.sizeBytes;
            this.sha256 = receipt.sha256.clone();
            this.completedAtMillis = receipt.completedAtMillis;
        }

        public String ownerUid() { return ownerUid; }
        public String senderDeviceId() { return senderDeviceId; }
        public String receiverDeviceId() { return receiverDeviceId; }
        public String sessionId() { return sessionId; }
        public byte[] transferId() { return transferId.clone(); }
        public String fileName() { return fileName; }
        public long sizeBytes() { return sizeBytes; }
        public byte[] sha256() { return sha256.clone(); }
        public String sha256Hex() { return toHex(sha256); }
        public long completedAtMillis() { return completedAtMillis; }
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        if (data.length == 0 || data.length > 256) throw new IllegalArgumentException("Receipt string field is invalid.");
        out.writeInt(data.length);
        out.write(data);
    }

    private static String required(String value, int max, String label) {
        if (value == null || value.trim().isEmpty() || value.length() > max) throw new IllegalArgumentException("Invalid " + label + ".");
        return value.trim();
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

    private static String safeName(String value) {
        String name = required(value, 180, "filename");
        if (".".equals(name) || "..".equals(name)) throw new IllegalArgumentException("Receipt filename is invalid.");
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '/' || c == '\\\\' || Character.isISOControl(c)) {
                throw new IllegalArgumentException("Receipt filename is invalid.");
            }
        }
        return name;
    }

    private static String toHex(byte[] data) {
        StringBuilder out = new StringBuilder(data.length * 2);
        for (byte value : data) out.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
        return out.toString();
    }
}
