package com.mochihub.remote;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;

/**
 * Resumable sender backed by the original source file plus an app-private durable outbox
 * manifest. It deliberately does not duplicate multi-GB files into a second outbox copy.
 * The source must remain present and unchanged until a verified final receiver receipt.
 */
public final class ResumableFileSender implements AutoCloseable {
    private static final int MAX_MANIFEST_BYTES = 16 * 1024;

    private final File sourceFile;
    private final String sourceCanonicalPath;
    private final File journalFile;
    private final Binding binding;
    private final byte[] transferId;
    private final String transferIdHex;
    private final String sourceFingerprint;
    private final String fileName;
    private final long expectedSize;
    private final long sourceModifiedAt;
    private final int chunkSize;
    private final byte[] expectedSha256;
    private RandomAccessFile input;
    private long sentBytes;
    private long acknowledgedBytes;
    private boolean closed;
    private boolean completed;

    public static ResumableFileSender create(File source, File appPrivateJournalDirectory,
            byte[] transferId, int chunkSize, Binding binding) throws Exception {
        return new ResumableFileSender(source, appPrivateJournalDirectory, transferId,
                chunkSize, binding, false, 0L);
    }

    /**
     * remoteDurableOffset must come from the authenticated receiver's transfer-resume response,
     * not from a controller-supplied local value.
     */
    public static ResumableFileSender resume(File source, File appPrivateJournalDirectory,
            byte[] transferId, int chunkSize, Binding binding, long remoteDurableOffset) throws Exception {
        return new ResumableFileSender(source, appPrivateJournalDirectory, transferId,
                chunkSize, binding, true, remoteDurableOffset);
    }

    private ResumableFileSender(File source, File journalDirectory, byte[] transferId,
            int chunkSize, Binding binding, boolean resume, long remoteDurableOffset) throws Exception {
        FileTransferChunkCodec.validateTransferId(transferId);
        if (source == null || journalDirectory == null) throw new IllegalArgumentException("Source and journal directory are required.");
        this.sourceFile = source.getCanonicalFile();
        this.sourceCanonicalPath = this.sourceFile.getPath();
        if (!sourceFile.isFile() || !sourceFile.canRead()) throw new SecurityException("Source file is unavailable.");
        if (chunkSize < 1024 || chunkSize > FileTransferChunkCodec.MAX_CHUNK_BYTES) {
            throw new IllegalArgumentException("Chunk size is outside protocol bounds.");
        }
        this.fileName = safeName(sourceFile.getName());
        this.expectedSize = sourceFile.length();
        this.sourceModifiedAt = sourceFile.lastModified();
        this.chunkSize = chunkSize;
        if (binding == null) throw new IllegalArgumentException("Authenticated transfer binding is required.");
        this.binding = binding;
        this.transferId = transferId.clone();
        this.transferIdHex = toHex(transferId);
        File journalDir = journalDirectory.getCanonicalFile();
        if (!journalDir.isDirectory() || !journalDir.canWrite()) {
            throw new SecurityException("Private transfer journal directory is unavailable.");
        }
        this.journalFile = new File(journalDir, "mochi-send-" + transferIdHex + ".journal").getCanonicalFile();
        if (!journalDir.getCanonicalPath().equals(journalFile.getParent())) {
            throw new SecurityException("Sender journal path escaped private storage.");
        }

        byte[] hash = sha256(sourceFile);
        verifySourceMetadata();
        this.expectedSha256 = hash;
        this.sourceFingerprint = fingerprint(expectedSize, sourceModifiedAt, expectedSha256);

        if (resume) {
            loadManifest();
            if (remoteDurableOffset < acknowledgedBytes || remoteDurableOffset > sentBytes
                    || remoteDurableOffset > expectedSize
                    || (remoteDurableOffset != expectedSize && remoteDurableOffset % chunkSize != 0L)) {
                throw new SecurityException("Receiver durable offset conflicts with the sender outbox checkpoint.");
            }
            sentBytes = remoteDurableOffset;
            acknowledgedBytes = remoteDurableOffset;
            persistManifest();
        } else {
            if (journalFile.exists()) throw new IllegalStateException("An outbox journal already exists; resume or cancel that transfer first.");
            sentBytes = 0L;
            acknowledgedBytes = 0L;
            persistManifest();
        }
        input = new RandomAccessFile(sourceFile, "r");
        input.seek(sentBytes);
    }

    /** Returns the next bounded binary frame, or null once every source byte has been sent. */
    public synchronized byte[] nextFrame() throws Exception {
        ensureOpen();
        verifySourceMetadata();
        if (sentBytes >= expectedSize) return null;
        int count = (int) Math.min((long) chunkSize, expectedSize - sentBytes);
        byte[] payload = new byte[count];
        input.seek(sentBytes);
        input.readFully(payload);
        byte[] frame = FileTransferChunkCodec.encode(transferId, sentBytes / chunkSize, sentBytes, payload);
        long previousSentBytes = sentBytes;
        sentBytes = Math.addExact(sentBytes, count);
        // Persist the highest frame boundary before handing bytes to the transport. On resume,
        // the receiver's authenticated durable offset must not exceed this recorded watermark.
        try {
            persistManifest();
        } catch (Exception error) {
            sentBytes = previousSentBytes;
            throw error;
        }
        return frame;
    }

    /** Persist a cumulative durable ACK received from the authenticated receiver. */
    public synchronized void acknowledge(long durableOffset) throws Exception {
        ensureOpen();
        if (durableOffset < acknowledgedBytes || durableOffset > sentBytes || durableOffset > expectedSize
                || (durableOffset != expectedSize && durableOffset % chunkSize != 0L)) {
            throw new SecurityException("Receiver ACK offset is invalid or non-monotonic.");
        }
        long previousAcknowledgedBytes = acknowledgedBytes;
        acknowledgedBytes = durableOffset;
        try {
            persistManifest();
        } catch (Exception error) {
            acknowledgedBytes = previousAcknowledgedBytes;
            throw error;
        }
    }

    public synchronized void verifyFinalReceipt(FileTransferReceipt.Verified receipt) throws Exception {
        ensureOpen();
        if (receipt == null || acknowledgedBytes != expectedSize
                || !binding.ownerUid.equals(receipt.ownerUid())
                || !binding.senderDeviceId.equals(receipt.senderDeviceId())
                || !binding.receiverDeviceId.equals(receipt.receiverDeviceId())
                || !binding.sessionId.equals(receipt.sessionId())
                || receipt.sizeBytes() != expectedSize
                || !MessageDigest.isEqual(transferId, receipt.transferId())
                || !MessageDigest.isEqual(expectedSha256, receipt.sha256())) {
            throw new SecurityException("A verified receiver receipt for this complete transfer is required.");
        }
        verifySourceMetadata();
        byte[] currentHash = sha256(sourceFile);
        if (!MessageDigest.isEqual(expectedSha256, currentHash)) {
            throw new SecurityException("Original source file changed before completion.");
        }
        input.close();
        input = null;
        if (journalFile.exists() && !journalFile.delete()) {
            throw new IllegalStateException("Transfer completed, but the sender outbox journal could not be removed.");
        }
        completed = true;
        closed = true;
    }

    public synchronized long sentBytes() { return sentBytes; }
    public synchronized long acknowledgedBytes() { return acknowledgedBytes; }
    public long expectedSize() { return expectedSize; }
    public int chunkSize() { return chunkSize; }
    public String fileName() { return fileName; }
    public String sourceFingerprint() { return sourceFingerprint; }
    public String expectedSha256Hex() { return toHex(expectedSha256); }
    public byte[] transferId() { return transferId.clone(); }
    public synchronized boolean isCompleted() { return completed; }

    /** Explicit cancel drops only the sender journal; it never deletes the user's original source. */
    public synchronized void cancel() throws Exception {
        if (input != null) {
            input.close();
            input = null;
        }
        closed = true;
        if (journalFile.exists() && !journalFile.delete()) throw new IllegalStateException("Could not remove cancelled sender journal.");
    }

    @Override public synchronized void close() throws Exception {
        if (closed) return;
        verifySourceMetadata();
        if (input != null) {
            input.close();
            input = null;
        }
        closed = true; // manifest remains for later resume
    }

    private void loadManifest() throws Exception {
        if (!journalFile.isFile() || journalFile.length() > MAX_MANIFEST_BYTES) {
            throw new IllegalStateException("No valid sender outbox journal exists.");
        }
        Properties properties = new Properties();
        try (FileInputStream stream = new FileInputStream(journalFile)) {
            properties.load(stream);
        }
        if (!"1".equals(properties.getProperty("version"))
                || !transferIdHex.equals(properties.getProperty("transferId"))
                || !Long.toString(expectedSize).equals(properties.getProperty("expectedSize"))
                || !Integer.toString(chunkSize).equals(properties.getProperty("chunkSize"))
                || !sourceFingerprint.equals(properties.getProperty("sourceFingerprint"))
                || !fileName.equals(properties.getProperty("fileName"))
                || !binding.ownerUid.equals(properties.getProperty("ownerUid"))
                || !binding.senderDeviceId.equals(properties.getProperty("senderDeviceId"))
                || !binding.receiverDeviceId.equals(properties.getProperty("receiverDeviceId"))
                || !binding.sessionId.equals(properties.getProperty("sessionId"))
                || !toHex(expectedSha256).equals(properties.getProperty("expectedSha256"))) {
            throw new SecurityException("Source file or transfer manifest changed; resume is unsafe.");
        }
        sentBytes = Long.parseLong(properties.getProperty("sentBytes", "-1"));
        acknowledgedBytes = Long.parseLong(properties.getProperty("acknowledgedBytes", "-1"));
        if (sentBytes < 0L || sentBytes > expectedSize
                || (sentBytes != expectedSize && sentBytes % chunkSize != 0L)
                || acknowledgedBytes < 0L || acknowledgedBytes > sentBytes
                || (acknowledgedBytes != expectedSize && acknowledgedBytes % chunkSize != 0L)) {
            throw new SecurityException("Sender outbox sent/ACK checkpoint is invalid.");
        }
    }

    private void persistManifest() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("version", "1");
        properties.setProperty("transferId", transferIdHex);
        properties.setProperty("fileName", fileName);
        properties.setProperty("ownerUid", binding.ownerUid);
        properties.setProperty("senderDeviceId", binding.senderDeviceId);
        properties.setProperty("receiverDeviceId", binding.receiverDeviceId);
        properties.setProperty("sessionId", binding.sessionId);
        properties.setProperty("expectedSize", Long.toString(expectedSize));
        properties.setProperty("sourceFingerprint", sourceFingerprint);
        properties.setProperty("expectedSha256", toHex(expectedSha256));
        properties.setProperty("chunkSize", Integer.toString(chunkSize));
        properties.setProperty("sentBytes", Long.toString(sentBytes));
        properties.setProperty("acknowledgedBytes", Long.toString(acknowledgedBytes));
        File temporary = new File(journalFile.getParentFile(), journalFile.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            properties.store(output, "Mochi Hub sender outbox checkpoint v1");
            output.getFD().sync();
        }
        try {
            Files.move(temporary.toPath(), journalFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            temporary.delete();
            throw new java.io.IOException("Sender journal atomic update is not supported.", unsupported);
        }
    }

    private void verifySourceMetadata() throws Exception {
        if (!sourceFile.getCanonicalPath().equals(sourceCanonicalPath)
                || !sourceFile.isFile() || sourceFile.length() != expectedSize
                || sourceFile.lastModified() != sourceModifiedAt) {
            throw new SecurityException("Source file changed during transfer; refusing to send an inconsistent file.");
        }
    }

    private static byte[] sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        return digest.digest();
    }

    private static String fingerprint(long size, long modified, byte[] sha256) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update((size + ":" + modified + ":" + toHex(sha256)).getBytes(StandardCharsets.UTF_8));
        return toHex(digest.digest());
    }

    private static String safeName(String input) {
        if (input == null) throw new IllegalArgumentException("Source filename is required.");
        String name = input.replace('/', '_').replace('\\', '_').trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) throw new IllegalArgumentException("Source filename is invalid.");
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) throw new IllegalArgumentException("Source filename contains a control character.");
        }
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
    }

    private void ensureOpen() {
        if (closed || completed || input == null) throw new IllegalStateException("File sender is closed.");
    }

    public static final class Binding {
        public final String ownerUid;
        public final String senderDeviceId;
        public final String receiverDeviceId;
        public final String sessionId;

        public Binding(String ownerUid, String senderDeviceId, String receiverDeviceId, String sessionId) {
            this.ownerUid = required(ownerUid, 128, "owner UID");
            this.senderDeviceId = deviceId(senderDeviceId);
            this.receiverDeviceId = deviceId(receiverDeviceId);
            this.sessionId = identifier(sessionId, "session ID");
            if (this.senderDeviceId.equals(this.receiverDeviceId)) {
                throw new IllegalArgumentException("Transfer sender and receiver must differ.");
            }
        }

        private static String required(String value, int max, String label) {
            if (value == null || value.trim().isEmpty() || value.length() > max) {
                throw new IllegalArgumentException("Invalid " + label + ".");
            }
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
    }

    private static String toHex(byte[] data) {
        StringBuilder out = new StringBuilder(data.length * 2);
        for (byte value : data) out.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
        return out.toString();
    }
}
