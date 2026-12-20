package com.mochihub.remote;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.Arrays;

/** Binary, bounded chunk framing for reliable WebRTC DataChannel file streams. */
public final class FileTransferChunkCodec {
    public static final int TRANSFER_ID_BYTES = 16;
    public static final int DIGEST_BYTES = 32;
    public static final int MAX_CHUNK_BYTES = 64 * 1024;
    public static final int DEFAULT_CHUNK_BYTES = 32 * 1024;
    public static final int HEADER_BYTES = 4 + TRANSFER_ID_BYTES + 8 + 8 + 4 + DIGEST_BYTES;
    private static final byte[] MAGIC = new byte[] { 'M', 'H', 'X', '1' };

    private FileTransferChunkCodec() { }

    public static byte[] encode(byte[] transferId, long chunkIndex, long offset, byte[] payload) throws Exception {
        validateTransferId(transferId);
        if (chunkIndex < 0L || offset < 0L) throw new IllegalArgumentException("Chunk index and offset must be non-negative.");
        if (payload == null || payload.length == 0 || payload.length > MAX_CHUNK_BYTES) {
            throw new IllegalArgumentException("Chunk payload size is outside protocol bounds.");
        }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload);
        ByteBuffer buffer = ByteBuffer.allocate(HEADER_BYTES + payload.length).order(ByteOrder.BIG_ENDIAN);
        buffer.put(MAGIC);
        buffer.put(transferId);
        buffer.putLong(chunkIndex);
        buffer.putLong(offset);
        buffer.putInt(payload.length);
        buffer.put(digest);
        buffer.put(payload);
        return buffer.array();
    }

    public static Chunk decode(byte[] frame) throws Exception {
        if (frame == null || frame.length < HEADER_BYTES + 1
                || frame.length > HEADER_BYTES + MAX_CHUNK_BYTES) {
            throw new IllegalArgumentException("Chunk frame length is invalid.");
        }
        ByteBuffer buffer = ByteBuffer.wrap(frame).order(ByteOrder.BIG_ENDIAN);
        byte[] magic = new byte[4];
        buffer.get(magic);
        if (!MessageDigest.isEqual(MAGIC, magic)) throw new IllegalArgumentException("Chunk frame magic is invalid.");

        byte[] transferId = new byte[TRANSFER_ID_BYTES];
        buffer.get(transferId);
        long chunkIndex = buffer.getLong();
        long offset = buffer.getLong();
        int payloadLength = buffer.getInt();
        if (chunkIndex < 0L || offset < 0L || payloadLength <= 0
                || payloadLength > MAX_CHUNK_BYTES || payloadLength != buffer.remaining() - DIGEST_BYTES) {
            throw new IllegalArgumentException("Chunk header fields are invalid.");
        }
        byte[] digest = new byte[DIGEST_BYTES];
        buffer.get(digest);
        byte[] payload = new byte[payloadLength];
        buffer.get(payload);
        byte[] actual = MessageDigest.getInstance("SHA-256").digest(payload);
        if (!MessageDigest.isEqual(digest, actual)) throw new SecurityException("Chunk SHA-256 digest mismatch.");
        return new Chunk(transferId, chunkIndex, offset, payload, digest);
    }

    public static void validateTransferId(byte[] transferId) {
        if (transferId == null || transferId.length != TRANSFER_ID_BYTES) {
            throw new IllegalArgumentException("Transfer ID must contain exactly 128 random bits.");
        }
    }

    public static final class Chunk {
        public final byte[] transferId;
        public final long chunkIndex;
        public final long offset;
        public final byte[] payload;
        public final byte[] digest;

        private Chunk(byte[] id, long index, long offset, byte[] payload, byte[] digest) {
            this.transferId = id.clone();
            this.chunkIndex = index;
            this.offset = offset;
            this.payload = payload.clone();
            this.digest = digest.clone();
        }
    }
}
