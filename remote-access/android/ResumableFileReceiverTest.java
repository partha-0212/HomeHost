package com.mochihub.remote;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public final class ResumableFileReceiverTest {
    private static final int CHUNK = FileTransferChunkCodec.DEFAULT_CHUNK_BYTES;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "crash-writer".equals(args[0])) {
            runCrashWriter(new File(args[1]), new File(args[2]));
            return;
        }
        testPauseResumeAndVerifiedCommit();
        testAbruptProcessDeathTruncatesUncheckpointedTail();
        testFinalizationCrashBeforeAtomicMoveRecoversReceipt();
        testFinalizationCrashAfterAtomicMoveRecoversReceipt();
        testActiveReceiverLockPreventsConcurrentResume();
        testCheckpointFailureDoesNotAdvanceDurableOffset();
        testPartialShorterThanCheckpointRejected();
        testDuplicateChunkIsIdempotent();
        testNonCanonicalDuplicateFrameRejected();
        testChangedSourceFingerprintRejected();
        testDestinationCollisionDoesNotOverwrite();
        testConcurrentFinalizationReservesDistinctNames();
        testHashMismatchDoesNotCommit();
        testOutOfOrderChunkRejected();
        testMissingFullHashRejected();
        System.out.println("ResumableFileReceiverTest: 15/15 checks passed");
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

    private static void testAbruptProcessDeathTruncatesUncheckpointedTail() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-crash").toFile();
        File source = new File(dir, "expected.bin");
        byte[] data = data(CHUNK * 34 + 19);
        Files.write(source.toPath(), data);
        byte[] id = fixedTransferId();

        Process child = new ProcessBuilder(
                new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(),
                "-cp", System.getProperty("java.class.path"),
                ResumableFileReceiverTest.class.getName(),
                "crash-writer", dir.getAbsolutePath(), source.getAbsolutePath())
                .redirectErrorStream(true)
                .start();
        int exit = child.waitFor();
        check(exit == 0, "crash-writer subprocess exited cleanly via Runtime.halt");

        File partial = new File(dir, ".mochi-" + hex(id) + ".part");
        long durable = CHUNK * 32L;
        check(partial.length() == durable + CHUNK,
                "crash left one full uncheckpointed chunk beyond the last durable ACK");

        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver resumed = ResumableFileReceiver.resume(
                dir, "crash.bin", id, data.length, CHUNK, "crash-fingerprint", hash);
        check(resumed.durableBytes() == durable, "resume recovered the exact last durable offset");
        check(resumed.writtenBytes() == durable, "uncheckpointed tail was discarded from in-memory state");
        check(partial.length() == durable, "uncheckpointed tail truncated from disk before accepting new frames");

        for (int index = (int) (durable / CHUNK); index * (long) CHUNK < data.length; index++) {
            int offset = index * CHUNK;
            int length = (int) Math.min((long) CHUNK, data.length - offset);
            resumed.acceptFrame(chunk(id, index, offset, data, offset, length));
        }
        ResumableFileReceiver.Receipt receipt = resumed.finish();
        check(Arrays.equals(Files.readAllBytes(receipt.destination.toPath()), data),
                "recovered transfer commits the exact original bytes");
    }

    private static void runCrashWriter(File dir, File source) throws Exception {
        byte[] id = fixedTransferId();
        byte[] data = Files.readAllBytes(source.toPath());
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "crash.bin", id, data.length, CHUNK, "crash-fingerprint", hash);
        for (int index = 0; index <= 32; index++) {
            int offset = index * CHUNK;
            receiver.acceptFrame(chunk(id, index, offset, data, offset, CHUNK));
        }
        // Simulate a process being killed after a write but before the next checkpoint.
        Runtime.getRuntime().halt(0);
    }

    private static void testFinalizationCrashBeforeAtomicMoveRecoversReceipt() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-finalizing-before-move").toFile();
        byte[] id = transferId();
        byte[] data = data(4096);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "recover-before.bin", id, data.length, CHUNK, "finalize-before", hash);
        receiver.acceptFrame(chunk(id, 0, 0, data, 0, data.length));
        receiver.close();

        String committedName = "recover-before-final.bin";
        writeFinalizationCheckpoint(new File(dir, ".mochi-" + hex(id) + ".meta"),
                committedName, hex(hash));
        check(new File(dir, committedName).createNewFile(), "simulate reserved destination before atomic rename");

        ResumableFileReceiver recovered = ResumableFileReceiver.resume(
                dir, "recover-before.bin", id, data.length, CHUNK, "finalize-before", hash);
        ResumableFileReceiver.Receipt receipt = recovered.finish();
        check(committedName.equals(receipt.destination.getName()), "recovery uses checkpointed final destination name");
        check(Arrays.equals(Files.readAllBytes(receipt.destination.toPath()), data),
                "recovery completes the interrupted atomic rename with exact bytes");
        check(recovered.hasPendingFinalReceipt(), "completion marker retained until receipt delivery");
        recovered.acknowledgeReceiptDelivered();
        check(!new File(dir, ".mochi-" + hex(id) + ".meta").exists(),
                "completion marker removed only after receipt acknowledgement");
    }

    private static void testFinalizationCrashAfterAtomicMoveRecoversReceipt() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-finalizing-after-move").toFile();
        byte[] id = transferId();
        byte[] data = data(5000);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "recover-after.bin", id, data.length, CHUNK, "finalize-after", hash);
        receiver.acceptFrame(chunk(id, 0, 0, data, 0, data.length));
        receiver.close();

        String committedName = "recover-after-final.bin";
        writeFinalizationCheckpoint(new File(dir, ".mochi-" + hex(id) + ".meta"),
                committedName, hex(hash));
        Files.move(new File(dir, ".mochi-" + hex(id) + ".part").toPath(),
                new File(dir, committedName).toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);

        ResumableFileReceiver recovered = ResumableFileReceiver.resume(
                dir, "recover-after.bin", id, data.length, CHUNK, "finalize-after", hash);
        ResumableFileReceiver.Receipt receipt = recovered.finish();
        check(committedName.equals(receipt.destination.getName()), "receipt recovers after process death immediately after rename");
        check(Arrays.equals(Files.readAllBytes(receipt.destination.toPath()), data),
                "recovered committed file matches its pinned full-file hash");
        check(recovered.hasPendingFinalReceipt(), "recovered completion exposes a pending receipt marker");
        recovered.acknowledgeReceiptDelivered();
    }

    private static void writeFinalizationCheckpoint(File checkpoint, String destinationName, String hash)
            throws Exception {
        java.util.Properties properties = new java.util.Properties();
        try (java.io.FileInputStream input = new java.io.FileInputStream(checkpoint)) {
            properties.load(input);
        }
        properties.setProperty("state", "finalizing");
        properties.setProperty("finalDestinationName", destinationName);
        properties.setProperty("finalSha256", hash);
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(checkpoint, false)) {
            properties.store(output, "simulated crash during finalization");
            output.getFD().sync();
        }
    }

    private static void testActiveReceiverLockPreventsConcurrentResume() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-lock").toFile();
        byte[] id = transferId();
        byte[] content = data(CHUNK);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver first = ResumableFileReceiver.create(
                dir, "lock.bin", id, content.length, CHUNK, "lock-fingerprint", hash);
        boolean rejected = false;
        try {
            ResumableFileReceiver.resume(dir, "lock.bin", id, content.length, CHUNK, "lock-fingerprint", hash);
        } catch (IllegalStateException expected) { rejected = true; }
        check(rejected, "second live receiver cannot acquire the same transfer lock");
        first.close();
        try (ResumableFileReceiver resumed = ResumableFileReceiver.resume(
                dir, "lock.bin", id, content.length, CHUNK, "lock-fingerprint", hash)) {
            check(resumed.durableBytes() == 0L, "lock is released after an orderly pause");
        }
    }

    private static void testCheckpointFailureDoesNotAdvanceDurableOffset() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-checkpoint-failure").toFile();
        byte[] id = transferId();
        // Keep the transfer incomplete so acceptFrame does not trigger its final-chunk checkpoint.
        byte[] content = data(CHUNK * 2);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "checkpoint.bin", id, content.length, CHUNK, "checkpoint-fingerprint", hash);
        receiver.acceptFrame(chunk(id, 0, 0, content, 0, CHUNK));
        File tempAsDirectory = new File(dir, ".mochi-" + hex(id) + ".meta.tmp");
        check(tempAsDirectory.mkdir(), "inject checkpoint temp-path failure");
        boolean rejected = false;
        try { receiver.checkpoint(); } catch (IOException expected) { rejected = true; }
        check(rejected, "failed checkpoint update surfaced to caller");
        check(receiver.writtenBytes() == CHUNK, "written offset preserved after checkpoint failure");
        check(receiver.durableBytes() == 0L, "failed metadata replace does not advance durable offset");
        receiver.checkpoint();
        check(receiver.durableBytes() == CHUNK, "successful retry advances durable offset");
        receiver.cancel();
    }

    private static void testPartialShorterThanCheckpointRejected() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-short-partial").toFile();
        byte[] id = transferId();
        byte[] content = data(CHUNK * 2);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "short.bin", id, content.length, CHUNK, "short-fingerprint", hash);
        receiver.acceptFrame(chunk(id, 0, 0, content, 0, CHUNK));
        receiver.checkpoint();
        receiver.close();
        File partial = new File(dir, ".mochi-" + hex(id) + ".part");
        try (java.io.RandomAccessFile truncate = new java.io.RandomAccessFile(partial, "rw")) {
            truncate.setLength(CHUNK - 1L);
        }
        boolean rejected = false;
        try {
            ResumableFileReceiver.resume(dir, "short.bin", id, content.length, CHUNK, "short-fingerprint", hash);
        } catch (SecurityException expected) { rejected = true; }
        check(rejected, "resume rejects a partial shorter than the durable checkpoint");
    }

    private static void testNonCanonicalDuplicateFrameRejected() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-bad-duplicate").toFile();
        byte[] id = transferId();
        byte[] content = data(CHUNK * 2);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
        ResumableFileReceiver receiver = ResumableFileReceiver.create(
                dir, "duplicate-offset.bin", id, content.length, CHUNK, "duplicate-fingerprint", hash);
        receiver.acceptFrame(chunk(id, 0, 0, content, 0, CHUNK));
        boolean rejected = false;
        try { receiver.acceptFrame(chunk(id, 0, 1, content, 1, CHUNK)); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "duplicate chunk index with a non-canonical offset rejected");
        receiver.cancel();
    }

    private static void testConcurrentFinalizationReservesDistinctNames() throws Exception {
        File dir = Files.createTempDirectory("mochi-transfer-race-finalize").toFile();
        File existing = new File(dir, "same.bin");
        Files.write(existing.toPath(), new byte[] { 42 });
        byte[] a = data(4096);
        byte[] b = data(4096);
        byte[] idA = transferId();
        byte[] idB = transferId();
        ResumableFileReceiver one = ResumableFileReceiver.create(dir, "same.bin", idA,
                a.length, CHUNK, "race-a", MessageDigest.getInstance("SHA-256").digest(a));
        ResumableFileReceiver two = ResumableFileReceiver.create(dir, "same.bin", idB,
                b.length, CHUNK, "race-b", MessageDigest.getInstance("SHA-256").digest(b));
        one.acceptFrame(chunk(idA, 0, 0, a, 0, a.length));
        two.acceptFrame(chunk(idB, 0, 0, b, 0, b.length));
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<ResumableFileReceiver.Receipt> receiptA =
                new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<ResumableFileReceiver.Receipt> receiptB =
                new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Throwable> error =
                new java.util.concurrent.atomic.AtomicReference<>();
        Thread threadA = new Thread(() -> finishAfterLatch(one, start, receiptA, error));
        Thread threadB = new Thread(() -> finishAfterLatch(two, start, receiptB, error));
        threadA.start();
        threadB.start();
        start.countDown();
        threadA.join();
        threadB.join();
        if (error.get() != null) throw new AssertionError("Concurrent receiver finalization failed.", error.get());
        check(receiptA.get() != null && receiptB.get() != null, "both concurrent transfers finalized");
        check(!receiptA.get().destination.getName().equals(receiptB.get().destination.getName()),
                "exclusive reservations allocate different final paths");
        check(Arrays.equals(Files.readAllBytes(existing.toPath()), new byte[] { 42 }),
                "concurrent finalization did not replace the original existing file");
        check(Arrays.equals(Files.readAllBytes(receiptA.get().destination.toPath()), a),
                "first concurrent file has the expected bytes");
        check(Arrays.equals(Files.readAllBytes(receiptB.get().destination.toPath()), b),
                "second concurrent file has the expected bytes");
    }

    private static void finishAfterLatch(ResumableFileReceiver receiver,
            java.util.concurrent.CountDownLatch start,
            java.util.concurrent.atomic.AtomicReference<ResumableFileReceiver.Receipt> result,
            java.util.concurrent.atomic.AtomicReference<Throwable> error) {
        try {
            start.await();
            result.set(receiver.finish());
        } catch (Throwable failure) {
            error.compareAndSet(null, failure);
        }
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
        receiver.acceptFrame(chunk(id, 0, 0, sourceData, 0, CHUNK));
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

    private static byte[] fixedTransferId() {
        byte[] value = new byte[16];
        for (int i = 0; i < value.length; i++) value[i] = (byte) (i + 1);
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
