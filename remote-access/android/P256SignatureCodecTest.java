package com.mochihub.remote;

import java.util.Arrays;

public final class P256SignatureCodecTest {
    public static void main(String[] args) {
        testP1363DerRoundTripWithSignPadding();
        testCanonicalLeadingZeroPadding();
        testLongFormLengthRejected();
        testNegativeIntegerRejected();
        testTruncatedIntegerRejected();
        testMalformedSequenceLengthRejected();
        testTrailingBytesRejected();
        testWrongP1363LengthRejected();
        testRedundantLeadingZeroRejected();
        testZeroScalarRejected();
        testScalarAtCurveOrderRejected();
        System.out.println("P256SignatureCodecTest: 11/11 checks passed");
    }

    private static void testP1363DerRoundTripWithSignPadding() {
        byte[] raw = new byte[64];
        raw[0] = (byte) 0x80;
        raw[32] = 0x7f;
        raw[63] = 0x01;
        byte[] der = P256SignatureCodec.p1363ToDer(raw);
        check((der[4] & 0xff) == 0x00, "positive DER integer has required sign-padding byte");
        check(Arrays.equals(raw, P256SignatureCodec.derToP1363(der)), "P1363 -> DER -> P1363 round trip");
    }

    private static void testCanonicalLeadingZeroPadding() {
        byte[] der = hex("300702020080020101");
        byte[] raw = P256SignatureCodec.derToP1363(der);
        check(raw[31] == (byte) 0x80 && raw[63] == 0x01, "one required DER leading zero is removed");
    }

    private static void testLongFormLengthRejected() {
        expectReject(hex("308106020101020101"), "long-form sequence length");
    }

    private static void testNegativeIntegerRejected() {
        expectReject(hex("3006020180020101"), "negative DER INTEGER");
    }

    private static void testTruncatedIntegerRejected() {
        expectReject(hex("3006020201020101"), "truncated DER INTEGER");
    }

    private static void testMalformedSequenceLengthRejected() {
        expectReject(hex("3007020101020101"), "mismatched sequence length");
    }

    private static void testTrailingBytesRejected() {
        expectReject(hex("300602010102010100"), "trailing DER bytes");
    }

    private static void testWrongP1363LengthRejected() {
        boolean rejected = false;
        try { P256SignatureCodec.p1363ToDer(new byte[63]); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "wrong P1363 signature size rejected");
    }

    private static void testRedundantLeadingZeroRejected() {
        expectReject(hex("300702020001020101"), "redundant positive INTEGER padding");
    }

    private static void testZeroScalarRejected() {
        expectReject(hex("3006020100020101"), "zero ECDSA scalar");
    }

    private static void testScalarAtCurveOrderRejected() {
        byte[] raw = new byte[64];
        byte[] order = hex("FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551");
        System.arraycopy(order, 0, raw, 0, 32);
        raw[63] = 1;
        boolean rejected = false;
        try { P256SignatureCodec.p1363ToDer(raw); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "scalar equal to P-256 order rejected");
    }

    private static void expectReject(byte[] der, String label) {
        boolean rejected = false;
        try { P256SignatureCodec.derToP1363(der); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, label + " rejected");
    }

    private static byte[] hex(String value) {
        byte[] result = new byte[value.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }

    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
    }
}
