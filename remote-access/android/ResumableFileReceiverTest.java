package com.mochihub.remote;

import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public final class ResumableFileReceiverTest {
    private static final int CHUNK = FileTransferChunkCodec.DEFAULT_CHUNK_BYTES;

    public static void main(String[] args) throws Exception {
        testPauseResumeAndVerifiedCommit();
        testDuplicateChunkIsIdempotent();
        testChangedSourceFingerprintRejected();
        testDestinationCollisionDoesNotOverwrite();
        testHashMismatchDoesNotCommit();
        testOutOfOrderChunkRejected();
        testMissingFullHashRejected();
        System.out.println("ResumableFileReceiverTest: 7/7 checks passed");
    }

    private static void testPauseResumeAndVerifiedCommit() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-resume").toFile();
        byte[] data = data(CHUNK * 2 + 123);
        byte[] id = transferId();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "backup.bin", id, data.length, CHUNK, "size+mtime+source-hash", hash);

        byte[] first = chunk(id, 0, 0, data, 0, CHUNK);
        receiver.acceptFrame(first);
        receiver.close(); // durable pause/checkpoint

        ResumableFileReceiver resumed = ResumableFileReceiver.resume(
                dir, "backup.bin", id, data.length, CHUNK, "size+mtime+source-hash", hash);
        resumed.acceptFrame(chunk(id, 1, CHUNK, data, CHUNK, CHUNK));
        resumed.acceptFrame(chunk(id, 2, CHUNK * 2L, data, CHUNK * 2, 123));
        ResumableFileReceiver.Receipt receipt = resumed.finish();
        check(receipt.sizeBytes == data.length, "resumed transfer byte count");
        check(receipt.sha256.equals(hex(hash)), "final whole-file SHA-256 verified");
        check(Arrays.equals(Files.readAllBytes(receipt.destination.toPath()), data), "final file bytes match");
    }

    private static void testDuplicateChunkIsIdempotent() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-duplicate").toFile();
        byte[] data = data(CHUNK * 2);
        byte[] id = transferId();
        byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(dir, "duplicate.bin",
                id, data.length, CHUNK, "fingerprint", expectedHash);
        byte[] first = chunk(id, 0, 0, data, 0, CHUNK);
        receiver.acceptFrame(first);
        ResumableFileReceiver.Ack duplicate = receiver.acceptFrame(first);
        check(duplicate.duplicate, "duplicate chunk recognised");
        check(receiver.writtenBytes() == CHUNK, "duplicate did not append bytes");
        receiver.acceptFrame(chunk(id, 1, CHUNK, data, CHUNK, CHUNK));
        receiver.finish();
    }

    private static void testChangedSourceFingerprintRejected() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-source").toFile();
        byte[] id = transferId();
        byte[] sourceData = data(CHUNK);
        byte[] sourceHash = MessageDigest.getInstance("SHA-256").digest(sourceData);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(dir, "source.bin",
                id, CHUNK, CHUNK, "fingerprint-v1", sourceHash);
        receiver.acceptFrame(chunk(id, 0, 0, data(CHUNK), 0, CHUNK));
        receiver.close();
        boolean rejected = false;
        try {
            ResumableFileReceiver.resume(dir, "source.bin", id, CHUNK, CHUNK, "fingerprint-v2", sourceHash);
        } catch (SecurityException expected) { rejected = true; }
        check(rejected, "changed source fingerprint rejected");
    }

    private static void testDestinationCollisionDoesNotOverwrite() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-collision").toFile();
        File existing = new File(dir, "same.bin");
        Files.write(existing.toPath(), new byte[] { 99 });
        byte[] id = transferId();
        byte[] content = data(1024);
        byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(dir, "same.bin",
                id, content.length, CHUNK, "fingerprint", expectedHash);
        receiver.acceptFrame(chunk(id, 0, 0, content, 0, content.length));
        ResumableFileReceiver.Receipt receipt = receiver.finish();
        check("same (1).bin".equals(receipt.destination.getName()), "collision-safe suffix allocated");
        check(Arrays.equals(Files.readAllBytes(existing.toPath()), new byte[] { 99 }), "existing file not overwritten");
    }

    private static void testHashMismatchDoesNotCommit() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-hash").toFile();
        byte[] id = transferId();
        byte[] content = data(2000);
        byte[] wrongHash = new byte[32];
        ResumableFileReceiver receiver = ResumableFileReceiver.create(dir, "hash.bin",
                id, content.length, CHUNK, "fingerprint", wrongHash);
        receiver.acceptFrame(chunk(id, 0, 0, content, 0, content.length));
        boolean rejected = false;
        try { receiver.finish(); } catch (SecurityException expected) { rejected = true; }
        check(rejected, "whole-file hash mismatch rejected");
        check(!new File(dir, "hash.bin").exists(), "mismatched file not committed");
        receiver.cancel();
    }

    private static void testOutOfOrderChunkRejected() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-order").toFile();
        byte[] id = transferId();
        byte[] content = data(CHUNK * 2);
        byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(dir, "order.bin",
                id, content.length, CHUNK, "fingerprint", expectedHash);
        boolean rejected = false;
        try { receiver.acceptFrame(chunk(id, 1, CHUNK, content, CHUNK, CHUNK)); }
        catch (IllegalStateException expected) { rejected = true; }
        check(rejected, "out-of-order chunk rejected");
        receiver.cancel();
    }

    private static void testMissingFullHashRejected() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-nohash").toFile();
        boolean rejected = false;
        try {
            ResumableFileReceiver.create(dir, "nohash.bin", transferId(), 100L, CHUNK, "fingerprint", null);
        } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "resumable transfer requires a whole-file hash");
    }

    private static byte[] chunk(byte[] id, long index, long offset, byte[] source, int start, int length) throws Exception {
        return FileTransferChunkCodec.encode(id, index, offset, Arrays.copyOfRange(source, start, start + length));
    }

    private static byte[] data(int length) {
        byte[] value = new byte[length];
        new SecureRandom().nextBytes(value);
        return value;
    }

    private static byte[] transferId() {
        byte[] value = new byte[16];
        new SecureRandom().nextBytes(value);
        return value;
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
