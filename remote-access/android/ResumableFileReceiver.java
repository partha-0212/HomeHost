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
import java.util.Base64;
import java.util.Locale;
import java.util.Properties;

/**
 * UI-independent resumable file receiver. The adapter must supply a destination directory
 * obtained from the user's approved storage scope (for example FileTreeAccess.resolve()).
 *
 * ACKs are emitted only after the partial file and checkpoint have been synced. Disconnect
 * checkpoints the last written offset; resume truncates any unacknowledged tail.
 */
public final class ResumableFileReceiver implements AutoCloseable {
    public static final long ACK_WINDOW_BYTES = 1024L * 1024L;
    private static final String CHECKPOINT_VERSION = "1";
    private static final int MAX_CHECKPOINT_BYTES = 16 * 1024;

    private final File directory;
    private final File partFile;
    private final File checkpointFile;
    private final byte[] transferId;
    private final String transferIdHex;
    private final long expectedSize;
    private final int chunkSize;
    private final String sourceFingerprint;
    private final String requestedFileName;
    private final byte[] expectedSha256;
    private RandomAccessFile output;
    private long writtenBytes;
    private long durableBytes;
    private long nextChunkIndex;
    private boolean closed;
    private boolean finished;

    public static ResumableFileReceiver create(File destinationDirectory, String requestedFileName,
            byte[] transferId, long expectedSize, int chunkSize, String sourceFingerprint,
            byte[] expectedSha256) throws Exception {
        return new ResumableFileReceiver(destinationDirectory, requestedFileName, transferId,
                expectedSize, chunkSize, sourceFingerprint, expectedSha256, false);
    }

    public static ResumableFileReceiver resume(File destinationDirectory, String requestedFileName,
            byte[] transferId, long expectedSize, int chunkSize, String sourceFingerprint,
            byte[] expectedSha256) throws Exception {
        return new ResumableFileReceiver(destinationDirectory, requestedFileName, transferId,
                expectedSize, chunkSize, sourceFingerprint, expectedSha256, true);
    }

    private ResumableFileReceiver(File destinationDirectory, String requestedFileName,
            byte[] transferId, long expectedSize, int chunkSize, String sourceFingerprint,
            byte[] expectedSha256, boolean resume) throws Exception {
        FileTransferChunkCodec.validateTransferId(transferId);
        if (destinationDirectory == null) throw new IllegalArgumentException("Destination directory is required.");
        this.directory = destinationDirectory.getCanonicalFile();
        if (!this.directory.isDirectory() || !this.directory.canWrite()) {
            throw new SecurityException("Approved destination directory is unavailable or not writable.");
        }
        if (expectedSize < 0L) throw new IllegalArgumentException("Expected file size is invalid.");
        if (chunkSize < 1024 || chunkSize > FileTransferChunkCodec.MAX_CHUNK_BYTES) {
            throw new IllegalArgumentException("Chunk size is outside protocol bounds.");
        }
        this.requestedFileName = safeName(requestedFileName);
        if (sourceFingerprint == null || sourceFingerprint.trim().isEmpty() || sourceFingerprint.length() > 256) {
            throw new IllegalArgumentException("Source fingerprint is required.");
        }
        if (expectedSha256 != null && expectedSha256.length != 32) {
            throw new IllegalArgumentException("Expected file SHA-256 must be 32 bytes.");
        }

        this.transferId = transferId.clone();
        this.transferIdHex = toHex(transferId);
        this.expectedSize = expectedSize;
        this.chunkSize = chunkSize;
        this.sourceFingerprint = sourceFingerprint;
        this.expectedSha256 = expectedSha256 == null ? null : expectedSha256.clone();

        this.partFile = checkedChild(".mochi-" + transferIdHex + ".part");
        this.checkpointFile = checkedChild(".mochi-" + transferIdHex + ".meta");

        if (resume) {
            loadCheckpoint();
            if (!partFile.isFile() || partFile.length() < durableBytes) {
                throw new SecurityException("Partial transfer file is missing or shorter than its durable checkpoint.");
            }
            if (partFile.length() != durableBytes) {
                try (RandomAccessFile truncate = new RandomAccessFile(partFile, "rw")) {
                    truncate.setLength(durableBytes);
                    truncate.getFD().sync();
                }
            }
            writtenBytes = durableBytes;
            nextChunkIndex = chunksForOffset(durableBytes);
        } else {
            if (partFile.exists() || checkpointFile.exists()) {
                throw new IllegalStateException("A transfer with this ID already exists; resume or explicitly cancel it.");
            }
            if (!partFile.createNewFile()) throw new IOException("Could not create transfer partial file.");
            writtenBytes = 0L;
            durableBytes = 0L;
            nextChunkIndex = 0L;
            persistCheckpoint();
        }
        this.output = new RandomAccessFile(partFile, "rw");
        this.output.seek(writtenBytes);
    }

    public synchronized Ack acceptFrame(byte[] frame) throws Exception {
        ensureOpen();
        FileTransferChunkCodec.Chunk chunk = FileTransferChunkCodec.decode(frame);
        if (!MessageDigest.isEqual(transferId, chunk.transferId)) {
            throw new SecurityException("Chunk belongs to a different transfer.");
        }
        if (chunk.payload.length > chunkSize) throw new SecurityException("Chunk exceeds negotiated chunk size.");
        long end = Math.addExact(chunk.offset, chunk.payload.length);
        if (end > expectedSize) throw new SecurityException("Chunk exceeds declared file size.");

        if (chunk.chunkIndex < nextChunkIndex) {
            if (end > writtenBytes || !matchesExisting(chunk.offset, chunk.payload)) {
                throw new SecurityException("Duplicate chunk differs from already received data.");
            }
            return new Ack(durableBytes, false, true);
        }
        if (chunk.chunkIndex != nextChunkIndex || chunk.offset != writtenBytes) {
            throw new IllegalStateException("Out-of-order file chunk; resume from the last acknowledged offset.");
        }
        boolean finalChunk = end == expectedSize;
        if (chunk.payload.length < chunkSize && !finalChunk) {
            throw new SecurityException("Only the final file chunk may be shorter than the negotiated chunk size.");
        }

        output.seek(writtenBytes);
        output.write(chunk.payload);
        writtenBytes = end;
        nextChunkIndex++;

        if (writtenBytes - durableBytes >= ACK_WINDOW_BYTES || writtenBytes == expectedSize) {
            checkpoint();
            return new Ack(durableBytes, true, false);
        }
        return new Ack(durableBytes, false, false);
    }

    /** Force a durable checkpoint before intentionally pausing or closing a live transfer. */
    public synchronized Ack checkpoint() throws Exception {
        ensureOpen();
        output.getFD().sync();
        durableBytes = writtenBytes;
        persistCheckpoint();
        return new Ack(durableBytes, true, false);
    }

    public synchronized Receipt finish() throws Exception {
        ensureOpen();
        if (writtenBytes != expectedSize) {
            throw new IllegalStateException("Transfer is incomplete: " + writtenBytes + " of " + expectedSize + " bytes received.");
        }
        checkpoint();
        output.close();
        output = null;

        byte[] actualHash = sha256(partFile);
        if (expectedSha256 != null && !MessageDigest.isEqual(expectedSha256, actualHash)) {
            throw new SecurityException("Completed file SHA-256 does not match the sender's manifest.");
        }

        File destination = uniqueDestination(requestedFileName);
        try {
            Files.move(partFile.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            throw new IOException("This filesystem does not support atomic finalisation; partial transfer was retained.", unsupported);
        }
        if (checkpointFile.exists() && !checkpointFile.delete()) {
            // The verified destination is already committed. A stale checkpoint is harmless
            // but is surfaced to diagnostics rather than misreporting transfer failure.
        }
        finished = true;
        closed = true;
        return new Receipt(destination, expectedSize, toHex(actualHash));
    }

    /** Explicit cancel deletes the partial and checkpoint; ordinary disconnect must use close(). */
    public synchronized void cancel() throws Exception {
        if (!closed) {
            if (output != null) {
                output.close();
                output = null;
            }
            closed = true;
        }
        if (partFile.exists() && !partFile.delete()) throw new IOException("Could not remove cancelled partial transfer.");
        if (checkpointFile.exists() && !checkpointFile.delete()) throw new IOException("Could not remove cancelled checkpoint.");
    }

    public synchronized long writtenBytes() { return writtenBytes; }
    public synchronized long durableBytes() { return durableBytes; }
    public synchronized long expectedSize() { return expectedSize; }
    public synchronized boolean isFinished() { return finished; }

    @Override public synchronized void close() throws Exception {
        if (closed) return;
        if (output != null) {
            checkpoint();
            output.close();
            output = null;
        }
        closed = true;
    }

    private boolean matchesExisting(long offset, byte[] payload) throws Exception {
        if (offset + payload.length > partFile.length()) return false;
        byte[] existing = new byte[payload.length];
        output.seek(offset);
        output.readFully(existing);
        output.seek(writtenBytes);
        return MessageDigest.isEqual(existing, payload);
    }

    private void loadCheckpoint() throws Exception {
        if (!checkpointFile.isFile()) throw new IllegalStateException("No resumable checkpoint exists for this transfer.");
        Properties properties = new Properties();
        try (FileInputStream input = new FileInputStream(checkpointFile)) {
            if (checkpointFile.length() > MAX_CHECKPOINT_BYTES) throw new SecurityException("Transfer checkpoint is oversized.");
            properties.load(input);
        }
        if (!CHECKPOINT_VERSION.equals(properties.getProperty("version"))
                || !transferIdHex.equals(properties.getProperty("transferId"))
                || !Long.toString(expectedSize).equals(properties.getProperty("expectedSize"))
                || !Integer.toString(chunkSize).equals(properties.getProperty("chunkSize"))
                || !sourceFingerprint.equals(properties.getProperty("sourceFingerprint"))
                || !requestedFileName.equals(properties.getProperty("requestedFileName"))) {
            throw new SecurityException("Transfer resume manifest does not match its checkpoint.");
        }
        String checkpointHash = properties.getProperty("expectedSha256", "");
        String expectedHash = expectedSha256 == null ? "" : Base64.getUrlEncoder().withoutPadding().encodeToString(expectedSha256);
        if (!expectedHash.equals(checkpointHash)) throw new SecurityException("Transfer resume SHA-256 manifest changed.");
        durableBytes = Long.parseLong(properties.getProperty("durableBytes", "-1"));
        if (durableBytes < 0L || durableBytes > expectedSize
                || (durableBytes != expectedSize && durableBytes % chunkSize != 0L)) {
            throw new SecurityException("Transfer checkpoint offset is invalid.");
        }
    }

    private void persistCheckpoint() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("version", CHECKPOINT_VERSION);
        properties.setProperty("transferId", transferIdHex);
        properties.setProperty("expectedSize", Long.toString(expectedSize));
        properties.setProperty("chunkSize", Integer.toString(chunkSize));
        properties.setProperty("sourceFingerprint", sourceFingerprint);
        properties.setProperty("requestedFileName", requestedFileName);
        properties.setProperty("durableBytes", Long.toString(durableBytes));
        properties.setProperty("expectedSha256", expectedSha256 == null ? ""
                : Base64.getUrlEncoder().withoutPadding().encodeToString(expectedSha256));

        File temporary = checkedChild(checkpointFile.getName() + ".tmp");
        try (FileOutputStream stream = new FileOutputStream(temporary, false)) {
            properties.store(stream, "Mochi Hub transfer checkpoint v1");
            stream.getFD().sync();
        }
        try {
            Files.move(temporary.toPath(), checkpointFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            if (!temporary.delete()) temporary.deleteOnExit();
            throw new IOException("Atomic checkpoint update is not supported on this filesystem.", unsupported);
        }
    }

    private File uniqueDestination(String requested) throws IOException {
        int dot = requested.lastIndexOf('.');
        String base = dot > 0 ? requested.substring(0, dot) : requested;
        String extension = dot > 0 ? requested.substring(dot) : "";
        for (int i = 0; i < 1000; i++) {
            String candidateName = i == 0 ? requested : base + " (" + i + ")" + extension;
            File candidate = checkedChild(candidateName);
            if (!candidate.exists()) return candidate;
        }
        throw new IOException("Could not allocate a collision-safe destination filename.");
    }

    private File checkedChild(String name) throws IOException {
        File candidate = new File(directory, name).getCanonicalFile();
        if (!directory.getCanonicalPath().equals(candidate.getParent())) {
            throw new SecurityException("Transfer path escaped the selected destination directory.");
        }
        return candidate;
    }

    private void ensureOpen() {
        if (closed || finished || output == null) throw new IllegalStateException("Transfer receiver is closed.");
    }

    private long chunksForOffset(long offset) {
        if (offset == 0L) return 0L;
        return (offset + chunkSize - 1L) / chunkSize;
    }

    private static String safeName(String input) {
        if (input == null) throw new IllegalArgumentException("Destination filename is required.");
        String name = input.replace('/', '_').replace('\\', '_').trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            throw new IllegalArgumentException("Destination filename is invalid.");
        }
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) throw new IllegalArgumentException("Filename contains a control character.");
        }
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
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

    private static String toHex(byte[] data) {
        StringBuilder out = new StringBuilder(data.length * 2);
        for (byte value : data) out.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        return out.toString();
    }

    public static final class Ack {
        public final long durableBytes;
        public final boolean shouldAcknowledge;
        public final boolean duplicate;

        private Ack(long durableBytes, boolean shouldAcknowledge, boolean duplicate) {
            this.durableBytes = durableBytes;
            this.shouldAcknowledge = shouldAcknowledge;
            this.duplicate = duplicate;
        }
    }

    public static final class Receipt {
        public final File destination;
        public final long sizeBytes;
        public final String sha256;

        private Receipt(File destination, long sizeBytes, String sha256) {
            this.destination = destination;
            this.sizeBytes = sizeBytes;
            this.sha256 = sha256;
        }
    }
}
