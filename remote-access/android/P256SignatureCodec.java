package com.mochihub.remote;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.Arrays;

/**
 * Strict DER <-> IEEE P1363 adapter for secp256r1 ECDSA.
 * Wire signatures are exactly 64 bytes: r(32) || s(32).
 */
public final class P256SignatureCodec {
    private static final int COMPONENT_BYTES = 32;
    private static final BigInteger P256_ORDER = new BigInteger(
            "FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16);

    private P256SignatureCodec() { }

    public static byte[] derToP1363(byte[] der) {
        if (der == null || der.length < 8 || (der[0] & 0xff) != 0x30) {
            throw new IllegalArgumentException("Invalid ECDSA DER sequence.");
        }
        Cursor cursor = new Cursor(der);
        cursor.position = 1;
        int sequenceLength = cursor.readLength();
        if (sequenceLength != der.length - cursor.position) {
            throw new IllegalArgumentException("Invalid ECDSA DER sequence length.");
        }
        byte[] r = cursor.readInteger();
        byte[] s = cursor.readInteger();
        if (cursor.position != der.length) throw new IllegalArgumentException("Trailing ECDSA DER data.");
        byte[] raw = new byte[COMPONENT_BYTES * 2];
        putComponent(r, raw, 0);
        putComponent(s, raw, COMPONENT_BYTES);
        return raw;
    }

    public static byte[] p1363ToDer(byte[] raw) {
        if (raw == null || raw.length != COMPONENT_BYTES * 2) {
            throw new IllegalArgumentException("P-256 P1363 signature must be exactly 64 bytes.");
        }
        validateRawComponent(raw, 0);
        validateRawComponent(raw, COMPONENT_BYTES);
        byte[] r = integerBytes(raw, 0);
        byte[] s = integerBytes(raw, COMPONENT_BYTES);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeInteger(body, r);
        writeInteger(body, s);
        byte[] sequence = body.toByteArray();
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        result.write(0x30);
        result.write(sequence.length);
        result.write(sequence, 0, sequence.length);
        return result.toByteArray();
    }

    private static void putComponent(byte[] integer, byte[] output, int offset) {
        int start = 0;
        if (integer.length > 1 && integer[0] == 0) {
            if ((integer[1] & 0x80) == 0) {
                throw new IllegalArgumentException("Non-canonical ECDSA INTEGER padding.");
            }
            start = 1;
        }
        int length = integer.length - start;
        if (length < 1 || length > COMPONENT_BYTES) {
            throw new IllegalArgumentException("ECDSA integer exceeds the P-256 field size.");
        }
        System.arraycopy(integer, start, output, offset + COMPONENT_BYTES - length, length);
        validateRawComponent(output, offset);
    }

    private static void validateRawComponent(byte[] raw, int offset) {
        byte[] value = Arrays.copyOfRange(raw, offset, offset + COMPONENT_BYTES);
        BigInteger scalar = new BigInteger(1, value);
        if (scalar.signum() == 0 || scalar.compareTo(P256_ORDER) >= 0) {
            throw new IllegalArgumentException("ECDSA component is outside the P-256 scalar range.");
        }
    }

    private static byte[] integerBytes(byte[] raw, int offset) {
        int start = offset;
        int end = offset + COMPONENT_BYTES;
        while (start < end - 1 && raw[start] == 0) start++;
        byte[] value = Arrays.copyOfRange(raw, start, end);
        if ((value[0] & 0x80) != 0) {
            byte[] positive = new byte[value.length + 1];
            System.arraycopy(value, 0, positive, 1, value.length);
            return positive;
        }
        return value;
    }

    private static void writeInteger(ByteArrayOutputStream output, byte[] value) {
        output.write(0x02);
        output.write(value.length);
        output.write(value, 0, value.length);
    }

    private static final class Cursor {
        final byte[] input;
        int position;
        Cursor(byte[] input) { this.input = input; }

        int readLength() {
            if (position >= input.length) throw new IllegalArgumentException("Truncated DER length.");
            int first = input[position++] & 0xff;
            if (first >= 0x80) {
                throw new IllegalArgumentException("Long-form DER lengths are not expected for P-256.");
            }
            return first;
        }

        byte[] readInteger() {
            if (position >= input.length || (input[position++] & 0xff) != 0x02) {
                throw new IllegalArgumentException("Expected ECDSA DER INTEGER.");
            }
            int length = readLength();
            if (length < 1 || position + length > input.length) {
                throw new IllegalArgumentException("Invalid ECDSA DER INTEGER length.");
            }
            byte[] value = Arrays.copyOfRange(input, position, position + length);
            position += length;
            if ((value[0] & 0x80) != 0) throw new IllegalArgumentException("Negative ECDSA integer.");
            return value;
        }
    }
}
