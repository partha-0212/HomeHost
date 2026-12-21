package com.mochihub.remote;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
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
    private final File checkpointTempFile;
    private final File lockFile;
    private FileChannel lockChannel;
    private FileLock transferLock;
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
    private String checkpointState = "receiving";
    private String finalDestinationName;
    private Receipt completedReceipt;
    private boolean receiptAcknowledged;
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
        if (expectedSha256 == null || expectedSha256.length != 32) {
            throw new IllegalArgumentException("A whole-file SHA-256 manifest is required for resumable transfer v1.");
        }

        this.transferId = transferId.clone();
        this.transferIdHex = toHex(transferId);
        this.expectedSize = expectedSize;
        this.chunkSize = chunkSize;
        this.sourceFingerprint = sourceFingerprint;
        this.expectedSha256 = expectedSha256 == null ? null : expectedSha256.clone();

        this.partFile = checkedChild(".mochi-" + transferIdHex + ".part");
        this.checkpointFile = checkedChild(".mochi-" + transferIdHex + ".meta");
        this.checkpointTempFile = checkedChild(checkpointFile.getName() + ".tmp");
        this.lockFile = checkedChild(".mochi-" + transferIdHex + ".lock");

        acquireTransferLock();
        boolean createdPartial = false;
        try {
            // A stale temporary checkpoint can only be left by a terminated writer. The
            // per-transfer lock ensures no live writer still owns it.
            if (checkpointTempFile.exists() && !checkpointTempFile.delete()) {
                throw new IOException("Could not remove stale transfer checkpoint temporary file.");
            }
            if (resume) {
                loadCheckpoint();
                if (!"receiving".equals(checkpointState)) {
                    recoverFinalization();
                    return;
                }
                if (!partFile.isFile() || partFile.length() < durableBytes) {
                    throw new SecurityException("Partial transfer file is missing or shorter than its durable checkpoint.");
                }
                if (partFile.length() != durableBytes) {
                    try (RandomAccessFile truncate = new RandomAccessFile(partFile, "rw")) {
                        truncate.setLength(durableBytes);
                        truncate.getFD().sync();
                    }
                    syncDirectoryBestEffort(directory);
                }
                writtenBytes = durableBytes;
                nextChunkIndex = chunksForOffset(durableBytes);
            } else {
                if (partFile.exists() || checkpointFile.exists()) {
                    throw new IllegalStateException("A transfer with this ID already exists; resume or explicitly cancel it.");
                }
                if (!partFile.createNewFile()) throw new IOException("Could not create transfer partial file.");
                createdPartial = true;
                writtenBytes = 0L;
                durableBytes = 0L;
                nextChunkIndex = 0L;
                persistCheckpoint();
            }
            this.output = new RandomAccessFile(partFile, "rw");
            this.output.seek(writtenBytes);
        } catch (Exception error) {
            if (output != null) {
                try { output.close(); } catch (Exception closeError) { error.addSuppressed(closeError); }
                output = null;
            }
            if (createdPartial) {
                deleteQuietly(partFile);
                deleteQuietly(checkpointFile);
                deleteQuietly(checkpointTempFile);
            }
            try { releaseTransferLock(); } catch (Exception lockError) { error.addSuppressed(lockError); }
            throw error;
        }
    }

    public synchronized Ack acceptFrame(byte[] frame) throws Exception {
        ensureOpen();
        FileTransferChunkCodec.Chunk chunk = FileTransferChunkCodec.decode(frame);
        if (!MessageDigest.isEqual(transferId, chunk.transferId)) {
            throw new SecurityException("Chunk belongs to a different transfer.");
        }
        if (chunk.payload.length > chunkSize) throw new SecurityException("Chunk exceeds negotiated chunk size.");
        long expectedOffset;
        try {
            expectedOffset = Math.multiplyExact(chunk.chunkIndex, (long) chunkSize);
        } catch (ArithmeticException overflow) {
            throw new SecurityException("Chunk index overflows the negotiated offset.", overflow);
        }
        if (expectedOffset >= expectedSize || chunk.offset != expectedOffset) {
            throw new SecurityException("Chunk index and byte offset are inconsistent.");
        }
        long remaining = expectedSize - expectedOffset;
        int expectedPayloadBytes = (int) Math.min((long) chunkSize, remaining);
        if (chunk.payload.length != expectedPayloadBytes) {
            throw new SecurityException("Chunk payload length does not match its canonical position.");
        }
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
        long previousDurableBytes = durableBytes;
        durableBytes = writtenBytes;
        try {
            persistCheckpoint();
        } catch (Exception error) {
            // No ACK may be issued for a file offset whose checkpoint rename failed.
            durableBytes = previousDurableBytes;
            throw error;
        }
        return new Ack(durableBytes, true, false);
    }

    public synchronized Receipt finish() throws Exception {
        if (finished && completedReceipt != null) return completedReceipt;
        ensureOpen();
        if (writtenBytes != expectedSize) {
            throw new IllegalStateException("Transfer is incomplete: " + writtenBytes + " of " + expectedSize + " bytes received.");
        }
        checkpoint();
        output.close();
        output = null;

        File destination = null;
        boolean finalizationCheckpointPersisted = false;
        try {
            byte[] actualHash = sha256(partFile);
            if (!MessageDigest.isEqual(expectedSha256, actualHash)) {
                throw new SecurityException("Completed file SHA-256 does not match the sender's manifest.");
            }

            destination = reserveDestination(requestedFileName);
            finalDestinationName = destination.getName();
            checkpointState = "finalizing";
            // Persist the chosen final name before the atomic move. If the process dies
            // immediately after the move, resume can verify the committed file and recover
            // the exact receipt target rather than treating a completed file as a lost partial.
            persistCheckpoint();
            finalizationCheckpointPersisted = true;

            try {
                Files.move(partFile.toPath(), destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                syncDirectoryBestEffort(directory);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException("This filesystem does not support atomic finalisation; partial transfer was retained.", unsupported);
            }

            checkpointState = "completed";
            persistCheckpoint();
            completedReceipt = new Receipt(destination, expectedSize, toHex(actualHash));
            finished = true;
            closed = true;
            releaseTransferLock();
            return completedReceipt;
        } catch (Exception error) {
            // Before the finalizing marker is durable, the destination is only a reservation
            // and can be removed. After that marker, leave both files/metadata untouched so
            // a later resume can finish or recognize the atomic commit.
            if (!finalizationCheckpointPersisted) deleteQuietly(destination);
            closed = true;
            try { releaseTransferLock(); } catch (Exception lockError) { error.addSuppressed(lockError); }
            throw error;
        }
    }

    /** Explicit cancel deletes the partial and checkpoint; ordinary disconnect must use close(). */
    public synchronized void cancel() throws Exception {
        if (finished) throw new IllegalStateException("A committed transfer cannot be cancelled; acknowledge its receipt instead.");
        if ("finalizing".equals(checkpointState)) {
            if (!partFile.exists()) {
                throw new IllegalStateException("The final rename may already have committed; resume to recover its receipt instead of cancelling.");
            }
            File reservedDestination = checkedChild(finalDestinationName);
            if (reservedDestination.exists()) {
                if (reservedDestination.length() != 0L) {
                    throw new SecurityException("Cannot cancel because the checkpointed final path contains non-reservation data.");
                }
                if (!reservedDestination.delete()) {
                    throw new IOException("Could not remove the reserved final destination during cancel.");
                }
            }
        }
        Exception failure = null;
        if (output != null) {
            try { output.close(); } catch (Exception error) { failure = error; }
            output = null;
        }
        closed = true;
        for (File file : new File[] { partFile, checkpointFile, checkpointTempFile }) {
            try {
                if (file.exists() && !file.delete()) throw new IOException("Could not remove cancelled transfer file: " + file.getName());
            } catch (Exception error) {
                if (failure == null) failure = error;
                else failure.addSuppressed(error);
            }
        }
        try { releaseTransferLock(); } catch (Exception error) {
            if (failure == null) failure = error;
            else failure.addSuppressed(error);
        }
        if (failure != null) throw failure;
    }

    public synchronized long writtenBytes() { return writtenBytes; }
    public synchronized long durableBytes() { return durableBytes; }
    public synchronized long expectedSize() { return expectedSize; }
    public synchronized boolean isFinished() { return finished; }

    /** True while a committed file still has a durable receipt-recovery marker. */
    public synchronized boolean hasPendingFinalReceipt() {
        return finished && completedReceipt != null && checkpointFile.isFile() && !receiptAcknowledged;
    }

    /**
     * Call only after the signed final receipt has been delivered over the active authenticated
     * session. Until then the completed checkpoint remains available for crash recovery/retry.
     */
    public synchronized void acknowledgeReceiptDelivered() throws IOException {
        if (!finished || completedReceipt == null || receiptAcknowledged) {
            throw new IllegalStateException("No pending completed-transfer receipt exists.");
        }
        if (checkpointFile.exists() && !checkpointFile.delete()) {
            throw new IOException("Could not remove acknowledged transfer completion checkpoint.");
        }
        deleteQuietly(checkpointTempFile);
        syncDirectoryBestEffort(directory);
        receiptAcknowledged = true;
    }

    @Override public synchronized void close() throws Exception {
        if (closed) return;
        Exception failure = null;
        if (output != null) {
            try { checkpoint(); } catch (Exception error) { failure = error; }
            try { output.close(); } catch (Exception error) {
                if (failure == null) failure = error;
                else failure.addSuppressed(error);
            }
            output = null;
        }
        closed = true;
        try { releaseTransferLock(); } catch (Exception error) {
            if (failure == null) failure = error;
            else failure.addSuppressed(error);
        }
        if (failure != null) throw failure;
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
        String expectedHash = Base64.getUrlEncoder().withoutPadding().encodeToString(expectedSha256);
        if (!expectedHash.equals(checkpointHash)) throw new SecurityException("Transfer resume SHA-256 manifest changed.");
        durableBytes = Long.parseLong(properties.getProperty("durableBytes", "-1"));
        if (durableBytes < 0L || durableBytes > expectedSize
                || (durableBytes != expectedSize && durableBytes % chunkSize != 0L)) {
            throw new SecurityException("Transfer checkpoint offset is invalid.");
        }
        checkpointState = properties.getProperty("state", "receiving");
        if (!"receiving".equals(checkpointState)
                && !"finalizing".equals(checkpointState)
                && !"completed".equals(checkpointState)) {
            throw new SecurityException("Transfer checkpoint state is invalid.");
        }
        if (!"receiving".equals(checkpointState)) {
            if (durableBytes != expectedSize) {
                throw new SecurityException("Finalizing transfer checkpoint is not at the declared file size.");
            }
            finalDestinationName = safeName(properties.getProperty("finalDestinationName", ""));
            String finalHash = properties.getProperty("finalSha256", "");
            if (!toHex(expectedSha256).equals(finalHash)) {
                throw new SecurityException("Final transfer checkpoint hash does not match its manifest.");
            }
        }
    }

    /** Complete an interrupted final rename or recover its receipt after process death. */
    private void recoverFinalization() throws Exception {
        if (finalDestinationName == null) throw new SecurityException("Final destination is missing from the transfer checkpoint.");
        File destination = checkedChild(finalDestinationName);
        if (partFile.exists()) {
            if (partFile.length() != expectedSize
                    || !MessageDigest.isEqual(expectedSha256, sha256(partFile))) {
                throw new SecurityException("Finalizing partial file does not match its whole-file manifest.");
            }
            if (!destination.exists() && !destination.createNewFile()) {
                throw new IOException("Could not reserve the checkpointed final destination.");
            }
            if (destination.length() > 0L
                    && (destination.length() != expectedSize
                    || !MessageDigest.isEqual(expectedSha256, sha256(destination)))) {
                throw new SecurityException("Checkpointed final destination is occupied by different data.");
            }
            try {
                Files.move(partFile.toPath(), destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException("This filesystem does not support atomic finalisation recovery.", unsupported);
            }
            syncDirectoryBestEffort(directory);
        } else if (!destination.isFile() || destination.length() != expectedSize
                || !MessageDigest.isEqual(expectedSha256, sha256(destination))) {
            throw new SecurityException("Neither the partial nor the committed destination matches the final checkpoint.");
        }

        if (!"completed".equals(checkpointState)) {
            checkpointState = "completed";
            persistCheckpoint();
        }
        durableBytes = expectedSize;
        writtenBytes = expectedSize;
        nextChunkIndex = chunksForOffset(expectedSize);
        completedReceipt = new Receipt(destination, expectedSize, toHex(expectedSha256));
        finished = true;
        closed = true;
        releaseTransferLock();
    }

    private void acquireTransferLock() throws IOException {
        lockChannel = FileChannel.open(lockFile.toPath(),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            transferLock = lockChannel.tryLock();
        } catch (OverlappingFileLockException alreadyLocked) {
            releaseTransferLock();
            throw new IllegalStateException("This transfer is already active in this process.", alreadyLocked);
        }
        if (transferLock == null) {
            releaseTransferLock();
            throw new IllegalStateException("This transfer is already active in another process.");
        }
    }

    private void releaseTransferLock() throws IOException {
        IOException failure = null;
        if (transferLock != null) {
            try { transferLock.release(); } catch (IOException error) { failure = error; }
            transferLock = null;
        }
        if (lockChannel != null) {
            try { lockChannel.close(); } catch (IOException error) {
                if (failure == null) failure = error;
                else failure.addSuppressed(error);
            }
            lockChannel = null;
        }
        if (failure != null) throw failure;
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            try { Files.deleteIfExists(file.toPath()); } catch (Exception ignored) { }
        }
    }

    private static void syncDirectoryBestEffort(File directory) {
        try (FileChannel channel = FileChannel.open(directory.toPath(), StandardOpenOption.READ)) {
            channel.force(true);
        } catch (Exception unsupportedByFilesystem) {
            // Data and metadata files are individually synced before atomic rename. Some Android
            // document/storage providers do not allow opening a directory channel for fsync.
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
        properties.setProperty("expectedSha256",
                Base64.getUrlEncoder().withoutPadding().encodeToString(expectedSha256));
        properties.setProperty("state", checkpointState);
        if (!"receiving".equals(checkpointState)) {
            properties.setProperty("finalDestinationName", finalDestinationName);
            properties.setProperty("finalSha256", toHex(expectedSha256));
        }

        try {
            try (FileOutputStream stream = new FileOutputStream(checkpointTempFile, false)) {
                properties.store(stream, "Mochi Hub transfer checkpoint v1");
                stream.getFD().sync();
            }
            Files.move(checkpointTempFile.toPath(), checkpointFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            syncDirectoryBestEffort(directory);
        } catch (AtomicMoveNotSupportedException unsupported) {
            deleteQuietly(checkpointTempFile);
            throw new IOException("Atomic checkpoint update is not supported on this filesystem.", unsupported);
        } catch (Exception error) {
            deleteQuietly(checkpointTempFile);
            throw error;
        }
    }

    private File reserveDestination(String requested) throws IOException {
        int dot = requested.lastIndexOf('.');
        String base = dot > 0 ? requested.substring(0, dot) : requested;
        String extension = dot > 0 ? requested.substring(dot) : "";
        for (int i = 0; i < 1000; i++) {
            String candidateName = i == 0 ? requested : base + " (" + i + ")" + extension;
            File candidate = checkedChild(candidateName);
            // createNewFile is an atomic exclusive reservation; two transfer IDs cannot
            // both choose the same final path between a check and their subsequent rename.
            if (candidate.createNewFile()) return candidate;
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
