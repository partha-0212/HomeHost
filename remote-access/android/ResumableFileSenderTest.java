package com.mochihub.remote;

import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public final class ResumableFileSenderTest {
    private static final int CHUNK = FileTransferChunkCodec.DEFAULT_CHUNK_BYTES;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "crash-writer".equals(args[0])) {
            runCrashWriter(new File(args[1]), new File(args[2]), new File(args[3]));
            return;
        }
        testSendPauseResumeAndFinalReceipt();
        testAbruptProcessDeathResendsFromAuthenticatedRemoteOffset();
        testActiveSenderLockPreventsConcurrentResume();
        testManifestFailureDoesNotAdvanceSentWatermark();
        testSourceChangeRefusesResume();
        testAckBoundsEnforced();
        testCancelDoesNotDeleteOriginal();
        testReceiverOffsetBeyondSentWatermarkRejected();
        testSourceChangeDuringTransferRejected();
        System.out.println("ResumableFileSenderTest: 9/9 checks passed");
    }

    private static void testSendPauseResumeAndFinalReceipt() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-root").toFile();
        File journal = new File(root, "outbox");
        check(journal.mkdir(), "private journal directory created");
        File receiverDir = new File(root, "receiver");
        check(receiverDir.mkdir(), "receiver directory created");
        byte[] data = data(CHUNK * 2 + 111);
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data);
        byte[] id = transferId();

        ResumableFileSender sender = ResumableFileSender.create(source, journal, id, CHUNK, binding());
        ResumableFileReceiver receiver = ResumableFileReceiver.create(receiverDir, "source.bin",
                id, data.length, CHUNK, sender.sourceFingerprint(), hexBytes(sender.expectedSha256Hex()));
        byte[] first = sender.nextFrame();
        receiver.acceptFrame(first);
        sender.close();
        receiver.close();

        long remoteOffset;
        try (ResumableFileReceiver resumedReceiver = ResumableFileReceiver.resume(receiverDir, "source.bin",
                id, data.length, CHUNK, sender.sourceFingerprint(), hexBytes(sender.expectedSha256Hex()))) {
            remoteOffset = resumedReceiver.durableBytes();
        }

        ResumableFileSender resumedSender = ResumableFileSender.resume(source, journal, id, CHUNK, binding(), remoteOffset);
        ResumableFileReceiver resumedReceiver = ResumableFileReceiver.resume(receiverDir, "source.bin",
                id, data.length, CHUNK, resumedSender.sourceFingerprint(), hexBytes(resumedSender.expectedSha256Hex()));

        byte[] frame;
        ResumableFileReceiver.Ack lastAck = null;
        while ((frame = resumedSender.nextFrame()) != null) {
            lastAck = resumedReceiver.acceptFrame(frame);
            if (lastAck.shouldAcknowledge) resumedSender.acknowledge(lastAck.durableBytes);
        }
        if (resumedReceiver.durableBytes() < data.length) {
            lastAck = resumedReceiver.checkpoint();
            resumedSender.acknowledge(lastAck.durableBytes);
        }
        ResumableFileReceiver.Receipt receiverResult = resumedReceiver.finish();
        KeyPairHolder targetIdentity = KeyPairHolder.create();
        ResumableFileSender.Binding binding = binding();
        FileTransferReceipt unsignedReceipt = FileTransferReceipt.create(
                binding.ownerUid, binding.senderDeviceId, binding.receiverDeviceId,
                binding.sessionId, id, receiverResult.destination.getName(),
                receiverResult.sizeBytes, hexBytes(receiverResult.sha256), System.currentTimeMillis());
        byte[] receiptSignature = unsignedReceipt.sign(targetIdentity.privateKey);
        FileTransferReceipt.Verified verifiedReceipt = FileTransferReceipt.verify(
                unsignedReceipt, targetIdentity.publicKey, receiptSignature,
                binding.ownerUid, binding.senderDeviceId, binding.receiverDeviceId,
                binding.sessionId, id, data.length, hexBytes(receiverResult.sha256),
                System.currentTimeMillis());
        resumedSender.verifyFinalReceipt(verifiedReceipt);
        ResumableFileReceiver.Receipt receipt = receiverResult;
        check(resumedSender.isCompleted(), "sender completed after verified receiver receipt");
        check(!new File(journal, "mochi-send-" + hex(id) + ".journal").exists(), "sender journal removed after receipt");
        check(Arrays.equals(Files.readAllBytes(receipt.destination.toPath()), data), "receiver bytes match original source");
    }

    private static void testAbruptProcessDeathResendsFromAuthenticatedRemoteOffset() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-crash").toFile();
        File journal = new File(root, "outbox");
        check(journal.mkdir(), "crash outbox created");
        File source = new File(root, "source.bin");
        File emittedFrame = new File(root, "first-frame.bin");
        byte[] data = data(CHUNK * 2 + 77);
        Files.write(source.toPath(), data);
        byte[] id = fixedTransferId();

        Process child = new ProcessBuilder(
                new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(),
                "-cp", System.getProperty("java.class.path"),
                ResumableFileSenderTest.class.getName(),
                "crash-writer", source.getAbsolutePath(), journal.getAbsolutePath(), emittedFrame.getAbsolutePath())
                .redirectErrorStream(true)
                .start();
        check(child.waitFor() == 0, "sender crash-writer subprocess halted");
        check(emittedFrame.isFile(), "child persisted the first frame for comparison");

        ResumableFileSender recovered = ResumableFileSender.resume(
                source, journal, id, CHUNK, binding(), 0L);
        check(recovered.sentBytes() == 0L, "sender rewinds to receiver's last authenticated durable offset");
        check(recovered.acknowledgedBytes() == 0L, "lost ACK was not guessed after a crash");
        byte[] resent = recovered.nextFrame();
        check(Arrays.equals(resent, Files.readAllBytes(emittedFrame.toPath())),
                "same first chunk is retransmitted byte-for-byte after uncertain delivery");
        recovered.acknowledge(CHUNK);
        recovered.close();

        ResumableFileSender recoveredAfterAck = ResumableFileSender.resume(
                source, journal, id, CHUNK, binding(), CHUNK);
        check(recoveredAfterAck.sentBytes() == CHUNK, "authenticated receiver offset advances sender resume point");
        check(recoveredAfterAck.acknowledgedBytes() == CHUNK, "resume records the authenticated durable ACK");
        recoveredAfterAck.close();
        check(new File(journal, "mochi-send-" + hex(id) + ".journal").isFile(),
                "sender outbox remains until a verified final receipt");
    }

    private static void runCrashWriter(File source, File journal, File emittedFrame) throws Exception {
        ResumableFileSender sender = ResumableFileSender.create(
                source, journal, fixedTransferId(), CHUNK, binding());
        byte[] frame = sender.nextFrame(); // Persists sent watermark before returning the frame.
        Files.write(emittedFrame.toPath(), frame);
        Runtime.getRuntime().halt(0); // Simulate process death before an authenticated ACK.
    }

    private static void testActiveSenderLockPreventsConcurrentResume() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-lock").toFile();
        File journal = new File(root, "outbox");
        check(journal.mkdir(), "sender lock journal directory created");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(CHUNK));
        byte[] id = transferId();
        ResumableFileSender active = ResumableFileSender.create(source, journal, id, CHUNK, binding());
        boolean rejected = false;
        try { ResumableFileSender.resume(source, journal, id, CHUNK, binding(), 0L); }
        catch (IllegalStateException expected) { rejected = true; }
        check(rejected, "second live sender cannot own the same outbox");
        active.close();
        try (ResumableFileSender resumed = ResumableFileSender.resume(
                source, journal, id, CHUNK, binding(), 0L)) {
            check(resumed.sentBytes() == 0L, "sender can resume after orderly lock release");
        }
    }

    private static void testManifestFailureDoesNotAdvanceSentWatermark() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-manifest-failure").toFile();
        File journal = new File(root, "outbox");
        check(journal.mkdir(), "manifest failure journal directory created");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(CHUNK * 2));
        byte[] id = transferId();
        ResumableFileSender sender = ResumableFileSender.create(source, journal, id, CHUNK, binding());
        File temporaryAsDirectory = new File(journal, "mochi-send-" + hex(id) + ".journal.tmp");
        check(temporaryAsDirectory.mkdir(), "inject atomic manifest temporary-path failure");
        boolean rejected = false;
        try { sender.nextFrame(); } catch (java.io.IOException expected) { rejected = true; }
        check(rejected, "failed manifest persist surfaced to caller");
        check(sender.sentBytes() == 0L, "failed manifest persist rolls back the in-memory sent watermark");
        byte[] frame = sender.nextFrame();
        check(frame != null && sender.sentBytes() == CHUNK, "retry succeeds after persistence failure is removed");
        sender.cancel();
    }

    private static void testSourceChangeRefusesResume() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-change").toFile();
        File journal = new File(root, "outbox"); check(journal.mkdir(), "journal dir");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(1000));
        byte[] id = transferId();
        ResumableFileSender sender = ResumableFileSender.create(source, journal, id, CHUNK, binding());
        sender.close();
        Files.write(source.toPath(), data(1000));
        boolean rejected = false;
        try { ResumableFileSender.resume(source, journal, id, CHUNK, binding(), 0L); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "changed source content cannot resume");
    }

    private static void testAckBoundsEnforced() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-ack").toFile();
        File journal = new File(root, "outbox"); check(journal.mkdir(), "journal dir");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(CHUNK * 2));
        ResumableFileSender sender = ResumableFileSender.create(source, journal, transferId(), CHUNK, binding());
        sender.nextFrame();
        boolean rejected = false;
        try { sender.acknowledge(CHUNK * 2L); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "ACK beyond sent bytes rejected");
        sender.cancel();
    }

    private static void testCancelDoesNotDeleteOriginal() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-cancel").toFile();
        File journal = new File(root, "outbox"); check(journal.mkdir(), "journal dir");
        File source = new File(root, "source.bin");
        byte[] content = data(1234);
        Files.write(source.toPath(), content);
        ResumableFileSender sender = ResumableFileSender.create(source, journal, transferId(), CHUNK, binding());
        sender.cancel();
        check(source.exists(), "cancel preserves original source");
        check(Arrays.equals(Files.readAllBytes(source.toPath()), content), "source bytes remain unchanged");
    }

    private static void testReceiverOffsetBeyondSentWatermarkRejected() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-offset").toFile();
        File journal = new File(root, "outbox"); check(journal.mkdir(), "journal dir");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(CHUNK * 2));
        byte[] id = transferId();
        ResumableFileSender sender = ResumableFileSender.create(source, journal, id, CHUNK, binding());
        sender.nextFrame();
        sender.close();
        boolean rejected = false;
        try { ResumableFileSender.resume(source, journal, id, CHUNK, binding(), CHUNK * 2L); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "receiver resume offset beyond recorded sent watermark rejected");
    }

    private static void testSourceChangeDuringTransferRejected() throws Exception {
        File root = Files.createTempDirectory("mochi-sender-midchange").toFile();
        File journal = new File(root, "outbox"); check(journal.mkdir(), "journal dir");
        File source = new File(root, "source.bin");
        Files.write(source.toPath(), data(CHUNK * 2));
        ResumableFileSender sender = ResumableFileSender.create(source, journal, transferId(), CHUNK, binding());
        sender.nextFrame();
        Files.write(source.toPath(), data(CHUNK * 2));
        java.nio.file.Files.setLastModifiedTime(source.toPath(),
                java.nio.file.attribute.FileTime.fromMillis(source.lastModified() + 10_000L));
        boolean rejected = false;
        try { sender.nextFrame(); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "source mutation during active transfer rejected");
        sender.cancel();
    }

    private static ResumableFileSender.Binding binding() {
        return new ResumableFileSender.Binding("owner-uid", "sender_device_0000001",
                "receiver_device_0000001", "session_000000000001");
    }

    private static final class KeyPairHolder {
        final java.security.PrivateKey privateKey;
        final java.security.PublicKey publicKey;
        private KeyPairHolder(java.security.KeyPair pair) {
            privateKey = pair.getPrivate();
            publicKey = pair.getPublic();
        }
        static KeyPairHolder create() throws Exception {
            java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
            generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
            return new KeyPairHolder(generator.generateKeyPair());
        }
    }

    private static byte[] data(int size) {
        byte[] bytes = new byte[size];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    private static byte[] fixedTransferId() {
        byte[] bytes = new byte[16];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) (i + 1);
        return bytes;
    }

    private static byte[] transferId() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    private static byte[] hexBytes(String value) {
        byte[] bytes = new byte[value.length() / 2];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
        return bytes;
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
