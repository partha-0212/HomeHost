package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Arrays;

public final class FileTransferReceiptTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String UID = "owner-uid";
    private static final String SENDER = "sender_device_0000001";
    private static final String RECEIVER = "receiver_device_0000001";
    private static final String SESSION = "session_000000000001";

    public static void main(String[] args) throws Exception {
        testValidReceipt();
        testTamperedSignatureRejected();
        testWrongSessionRejected();
        testWrongDigestRejected();
        testExpiredReceiptRejected();
        System.out.println("FileTransferReceiptTest: 5/5 checks passed");
    }

    private static void testValidReceipt() throws Exception {
        KeyPair target = p256();
        byte[] id = transferId();
        byte[] hash = digest();
        FileTransferReceipt receipt = receipt(id, hash, target);
        FileTransferReceipt.Verified verified = verify(receipt, target, receipt.sign(target.getPrivate()), SESSION, id, hash, NOW);
        check(verified.sizeBytes() == 321L, "size matches");
        check(Arrays.equals(verified.transferId(), id), "transfer ID matches");
        check(verified.sha256Hex().equals(hex(hash)), "whole-file hash matches");
    }

    private static void testTamperedSignatureRejected() throws Exception {
        KeyPair target = p256();
        byte[] id = transferId();
        byte[] hash = digest();
        FileTransferReceipt receipt = receipt(id, hash, target);
        byte[] signature = receipt.sign(target.getPrivate());
        signature[0] ^= 1;
        boolean rejected = false;
        try { verify(receipt, target, signature, SESSION, id, hash, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "tampered receipt signature rejected");
    }

    private static void testWrongSessionRejected() throws Exception {
        KeyPair target = p256();
        byte[] id = transferId();
        byte[] hash = digest();
        FileTransferReceipt receipt = receipt(id, hash, target);
        boolean rejected = false;
        try { verify(receipt, target, receipt.sign(target.getPrivate()), "session_000000000002", id, hash, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "receipt from wrong session rejected");
    }

    private static void testWrongDigestRejected() throws Exception {
        KeyPair target = p256();
        byte[] id = transferId();
        byte[] hash = digest();
        FileTransferReceipt receipt = receipt(id, hash, target);
        byte[] different = digest();
        boolean rejected = false;
        try { verify(receipt, target, receipt.sign(target.getPrivate()), SESSION, id, different, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "receipt for different content rejected");
    }

    private static void testExpiredReceiptRejected() throws Exception {
        KeyPair target = p256();
        byte[] id = transferId();
        byte[] hash = digest();
        FileTransferReceipt receipt = receipt(id, hash, target);
        boolean rejected = false;
        try { verify(receipt, target, receipt.sign(target.getPrivate()), SESSION, id, hash,
                NOW + FileTransferReceipt.MAX_RECEIPT_AGE_MS + 1L); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "expired receipt rejected");
    }

    private static FileTransferReceipt receipt(byte[] id, byte[] hash, KeyPair key) {
        return FileTransferReceipt.create(UID, SENDER, RECEIVER, SESSION, id,
                "backup.bin", 321L, hash, NOW);
    }

    private static FileTransferReceipt.Verified verify(FileTransferReceipt receipt, KeyPair key,
            byte[] signature, String session, byte[] id, byte[] hash, long now) throws Exception {
        return FileTransferReceipt.verify(receipt, key.getPublic(), signature,
                UID, SENDER, RECEIVER, session, id, 321L, hash, now);
    }

    private static KeyPair p256() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static byte[] transferId() {
        byte[] value = new byte[16];
        new SecureRandom().nextBytes(value);
        return value;
    }

    private static byte[] digest() {
        byte[] value = new byte[32];
        new SecureRandom().nextBytes(value);
        return value;
    }

    private static String hex(byte[] value) {
        StringBuilder out = new StringBuilder();
        for (byte b : value) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
