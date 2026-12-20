package com.mochihub.remote;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Arrays;

public final class MutualPairingHandshakeTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final String UID = "owner-uid";
    private static final String DEVICE_A = "device_A_000000001";
    private static final String DEVICE_B = "device_B_000000002";

    public static void main(String[] args) throws Exception {
        testCompleteTwoOwnerApprovalHandshake();
        testResponderConsentIsRequired();
        testInitiatorConsentIsRequired();
        testTamperedResponderProofRejected();
        testWrongAccountRejected();
        testExpiredInvitationRejected();
        testOutOfOrderMessageRejected();
        testDroppedFinalAckRemainsPendingAndCanResume();
        System.out.println("MutualPairingHandshakeTest: 8/8 checks passed");
    }

    private static void testCompleteTwoOwnerApprovalHandshake() throws Exception {
        KeyPair a = p256();
        KeyPair b = p256();
        PairingQrPayload invitation = invitation(a);
        MutualPairingHandshake.Responder responder =
                new MutualPairingHandshake.Responder(UID, DEVICE_B, b, invitation, NOW);
        MutualPairingHandshake.Initiator initiator =
                new MutualPairingHandshake.Initiator(UID, DEVICE_A, a, invitation, NOW);

        MutualPairingHandshake.ResponderProof proof = responder.approveLocally(true, NOW);
        initiator.acceptResponderProof(proof, NOW);
        byte[] initiatorApproval = initiator.approveLocally(true, NOW);
        byte[] responderCommitAck = responder.acceptInitiatorApproval(initiatorApproval, NOW);
        byte[] initiatorCommit = initiator.acceptResponderCommitAck(responderCommitAck, NOW);
        byte[] responderConfirmation = responder.acceptInitiatorCommit(initiatorCommit, NOW);
        byte[] initiatorFinalAck = initiator.acceptResponderConfirmation(responderConfirmation, NOW);

        equal(MutualPairingHandshake.State.WAITING_INITIATOR_FINAL_ACK, responder.state(),
                "responder must remain pending until final initiator receipt");
        equal(MutualPairingHandshake.State.WAITING_RESPONDER_FINAL_COMMIT, initiator.state(),
                "initiator must wait for responder commit receipt");

        byte[] responderCommitted = responder.acceptInitiatorFinalAck(initiatorFinalAck, NOW);
        equal(MutualPairingHandshake.State.PAIRED, responder.state(), "responder committed");
        check(Arrays.equals(responderCommitted, responder.acceptInitiatorFinalAck(initiatorFinalAck, NOW)),
                "duplicate final ack returns the same cached commit receipt");
        initiator.acceptResponderPairCommitted(responderCommitted, NOW);
        equal(MutualPairingHandshake.State.PAIRED, initiator.state(), "initiator committed");

        MutualPairingHandshake.VerifiedPairing responderRecord = responder.verifiedPairing();
        MutualPairingHandshake.VerifiedPairing initiatorRecord = initiator.verifiedPairing();
        equal(responderRecord.pairingId(), initiatorRecord.pairingId(), "both devices bind the same pairing transcript");
        equal(responderRecord.peerFingerprint(), PairingQrPayload.fingerprintOf(a.getPublic().getEncoded()),
                "responder records initiator's pinned public key");
        equal(initiatorRecord.peerFingerprint(), PairingQrPayload.fingerprintOf(b.getPublic().getEncoded()),
                "initiator records responder's pinned public key");
        equal(DEVICE_B, initiatorRecord.peerDeviceId(), "initiator records exact remote device ID");
        equal(DEVICE_A, responderRecord.peerDeviceId(), "responder records exact remote device ID");
    }

    private static void testResponderConsentIsRequired() throws Exception {
        KeyPair a = p256();
        KeyPair b = p256();
        MutualPairingHandshake.Responder responder =
                new MutualPairingHandshake.Responder(UID, DEVICE_B, b, invitation(a), NOW);
        boolean rejected = false;
        try { responder.approveLocally(false, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "responder owner rejection enforced");
        equal(MutualPairingHandshake.State.REJECTED, responder.state(), "responder rejected state");
    }

    private static void testInitiatorConsentIsRequired() throws Exception {
        KeyPair a = p256();
        KeyPair b = p256();
        PairingQrPayload invite = invitation(a);
        MutualPairingHandshake.Responder responder =
                new MutualPairingHandshake.Responder(UID, DEVICE_B, b, invite, NOW);
        MutualPairingHandshake.Initiator initiator =
                new MutualPairingHandshake.Initiator(UID, DEVICE_A, a, invite, NOW);
        initiator.acceptResponderProof(responder.approveLocally(true, NOW), NOW);
        boolean rejected = false;
        try { initiator.approveLocally(false, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "initiator owner rejection enforced");
        equal(MutualPairingHandshake.State.REJECTED, initiator.state(), "initiator rejected state");
    }

    private static void testTamperedResponderProofRejected() throws Exception {
        KeyPair a = p256();
        KeyPair b = p256();
        PairingQrPayload invite = invitation(a);
        MutualPairingHandshake.Responder responder =
                new MutualPairingHandshake.Responder(UID, DEVICE_B, b, invite, NOW);
        MutualPairingHandshake.Initiator initiator =
                new MutualPairingHandshake.Initiator(UID, DEVICE_A, a, invite, NOW);
        MutualPairingHandshake.ResponderProof proof = responder.approveLocally(true, NOW);
        byte[] tampered = proof.signatureP1363.clone();
        tampered[0] ^= 1;
        MutualPairingHandshake.ResponderProof bad = new MutualPairingHandshake.ResponderProof(
                proof.responderDeviceId, proof.publicKeyBase64Url, tampered);
        boolean rejected = false;
        try { initiator.acceptResponderProof(bad, NOW); }
        catch (SecurityException expected) { rejected = true; }
        check(rejected, "tampered responder proof rejected");
    }

    private static void testWrongAccountRejected() throws Exception {
        KeyPair a = p256();
        boolean rejected = false;
        try {
            new MutualPairingHandshake.Responder("different-account", DEVICE_B, p256(), invitation(a), NOW);
        } catch (SecurityException expected) { rejected = true; }
        check(rejected, "cross-account pairing rejected");
    }

    private static void testExpiredInvitationRejected() throws Exception {
        KeyPair a = p256();
        PairingQrPayload invite = invitation(a);
        boolean rejected = false;
        try {
            new MutualPairingHandshake.Responder(UID, DEVICE_B, p256(), invite, invite.expiresAtMillis);
        } catch (SecurityException expected) { rejected = true; }
        check(rejected, "expired invitation rejected");
    }

    private static void testOutOfOrderMessageRejected() throws Exception {
        KeyPair a = p256();
        PairingQrPayload invite = invitation(a);
        MutualPairingHandshake.Initiator initiator =
                new MutualPairingHandshake.Initiator(UID, DEVICE_A, a, invite, NOW);
        boolean rejected = false;
        try { initiator.approveLocally(true, NOW); }
        catch (IllegalStateException expected) { rejected = true; }
        check(rejected, "out-of-order approval rejected");
    }

    private static void testDroppedFinalAckRemainsPendingAndCanResume() throws Exception {
        KeyPair a = p256();
        KeyPair b = p256();
        PairingQrPayload invite = invitation(a);
        MutualPairingHandshake.Responder responder =
                new MutualPairingHandshake.Responder(UID, DEVICE_B, b, invite, NOW);
        MutualPairingHandshake.Initiator initiator =
                new MutualPairingHandshake.Initiator(UID, DEVICE_A, a, invite, NOW);

        MutualPairingHandshake.ResponderProof proof = responder.approveLocally(true, NOW);
        initiator.acceptResponderProof(proof, NOW);
        byte[] initiatorApproval = initiator.approveLocally(true, NOW);
        byte[] responderAck = responder.acceptInitiatorApproval(initiatorApproval, NOW);
        byte[] initiatorCommit = initiator.acceptResponderCommitAck(responderAck, NOW);
        byte[] responderConfirmation = responder.acceptInitiatorCommit(initiatorCommit, NOW);
        byte[] finalAck = initiator.acceptResponderConfirmation(responderConfirmation, NOW);

        // Simulate a lost final message: neither side reports fully paired yet.
        equal(MutualPairingHandshake.State.WAITING_INITIATOR_FINAL_ACK, responder.state(), "responder pending after lost receipt");
        equal(MutualPairingHandshake.State.WAITING_RESPONDER_FINAL_COMMIT, initiator.state(), "initiator pending after lost receipt");

        // Retry the identical idempotent proof; pairing converges safely.
        byte[] committed = responder.acceptInitiatorFinalAck(finalAck, NOW);
        initiator.acceptResponderPairCommitted(committed, NOW);
        equal(MutualPairingHandshake.State.PAIRED, responder.state(), "responder paired after retry");
        equal(MutualPairingHandshake.State.PAIRED, initiator.state(), "initiator paired after retry");
    }

    private static PairingQrPayload invitation(KeyPair identity) throws Exception {
        byte[] nonce = new byte[32];
        new SecureRandom().nextBytes(nonce);
        return PairingQrPayload.create(UID, DEVICE_A, identity.getPublic().getEncoded(),
                nonce, NOW, NOW + 60_000L);
    }

    private static KeyPair p256() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void equal(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) throw new AssertionError(message + ": expected " + expected + " but got " + actual);
    }
}
