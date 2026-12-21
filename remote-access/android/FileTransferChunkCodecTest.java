package com.mochihub.remote;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public final class FileTransferChunkCodecTest {
    public static void main(String[] args) throws Exception {
        byte[] id = new byte[16];
        new SecureRandom().nextBytes(id);
        byte[] payload = new byte[] { 1, 2, 3, 4, 5 };
        byte[] frame = FileTransferChunkCodec.encode(id, 7L, 21L, payload);
        FileTransferChunkCodec.Chunk decoded = FileTransferChunkCodec.decode(frame);
        check(Arrays.equals(id, decoded.transferId), "transfer ID round trip");
        check(decoded.chunkIndex == 7L && decoded.offset == 21L, "index and offset round trip");
        check(Arrays.equals(payload, decoded.payload), "payload round trip");

        byte[] corrupted = frame.clone();
        corrupted[corrupted.length - 1] ^= 1;
        boolean rejected = false;
        try { FileTransferChunkCodec.decode(corrupted); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "chunk digest tampering rejected");

        rejected = false;
        try { FileTransferChunkCodec.encode(new byte[8], 0L, 0L, payload); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "short transfer ID rejected");

        System.out.println("FileTransferChunkCodecTest: 5/5 checks passed");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
