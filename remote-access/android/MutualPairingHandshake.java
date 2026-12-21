package com.mochihub.remote;

import java.security.KeyPair;
import java.security.PublicKey;
import java.util.Base64;

/**
 * Transport-independent, two-owner-approval pairing state machine.
 *
 * Firebase may carry the proof messages, but it cannot advance this state machine on its
 * own. Both devices verify signatures locally and only the explicit local approval methods
 * can move a flow past the consent boundary.
 */
public final class MutualPairingHandshake {
    private MutualPairingHandshake() { }

    public enum State {
        WAITING_LOCAL_APPROVAL,
        WAITING_RESPONDER_PROOF,
        WAITING_INITIATOR_APPROVAL,
        WAITING_INITIATOR_PROOF,
        WAITING_RESPONDER_COMMIT_ACK,
        WAITING_INITIATOR_COMMIT,
        WAITING_RESPONDER_CONFIRMATION,
        WAITING_RESPONDER_FINAL_COMMIT,
        WAITING_INITIATOR_FINAL_ACK,
        PAIRED,
        REJECTED,
        EXPIRED
    }

    public static final class VerifiedPairing {
        private final String ownerUid;
        private final String localDeviceId;
        private final String peerDeviceId;
        private final String peerPublicKeyBase64Url;
        private final String peerFingerprint;
        private final String pairingId;
        private final long pairedAtMillis;

        private VerifiedPairing(String ownerUid, String localDeviceId, String peerDeviceId,
                                String peerPublicKeyBase64Url, String peerFingerprint,
                                String pairingId, long pairedAtMillis) {
            this.ownerUid = ownerUid;
            this.localDeviceId = localDeviceId;
            this.peerDeviceId = peerDeviceId;
            this.peerPublicKeyBase64Url = peerPublicKeyBase64Url;
            this.peerFingerprint = peerFingerprint;
            this.pairingId = pairingId;
            this.pairedAtMillis = pairedAtMillis;
        }

        public String ownerUid() { return ownerUid; }
        public String localDeviceId() { return localDeviceId; }
        public String peerDeviceId() { return peerDeviceId; }
        public String peerPublicKeyBase64Url() { return peerPublicKeyBase64Url; }
        public String peerFingerprint() { return peerFingerprint; }
        public String pairingId() { return pairingId; }
        public long pairedAtMillis() { return pairedAtMillis; }
    }

    public static final class ResponderProof {
        public final String responderDeviceId;
        public final String publicKeyBase64Url;
        public final byte[] signatureP1363;

        ResponderProof(String deviceId, String publicKey, byte[] signature) {
            this.responderDeviceId = deviceId;
            this.publicKeyBase64Url = publicKey;
            this.signatureP1363 = signature.clone();
        }
    }

    public static final class Responder {
        private final PairingQrPayload invitation;
        private final String localDeviceId;
        private final KeyPair identity;
        private PairingTranscript transcript;
        private State state = State.WAITING_LOCAL_APPROVAL;
        private byte[] acceptedInitiatorFinalAck;
        private byte[] cachedResponderCommittedProof;
        private long committedAtMillis;

        public Responder(String signedInUid, String localDeviceId, KeyPair localIdentity,
                         PairingQrPayload invitation, long nowMillis) throws Exception {
            if (invitation == null || !invitation.isValidAt(nowMillis)) {
                throw new SecurityException("Pairing invitation is expired or invalid.");
            }
            if (!invitation.ownerUid.equals(clean(signedInUid))) {
                throw new SecurityException("Pairing invitation belongs to a different Firebase account.");
            }
            this.localDeviceId = requireDeviceId(localDeviceId);
            if (this.localDeviceId.equals(invitation.initiatorDeviceId)) {
                throw new SecurityException("A device cannot pair with itself.");
            }
            this.identity = requireIdentity(localIdentity);
            this.invitation = invitation;
        }

        public synchronized State state() { return state; }

        /** Must be called only after the responder owner explicitly approves on this phone. */
        public synchronized ResponderProof approveLocally(boolean approved, long nowMillis) throws Exception {
            requireState(State.WAITING_LOCAL_APPROVAL);
            requireNotExpired(nowMillis);
            if (!approved) {
                state = State.REJECTED;
                throw new SecurityException("Pairing was rejected on the receiving device.");
            }
            transcript = invitation.transcriptFor(localDeviceId, identity.getPublic().getEncoded());
            byte[] signature = PairingCrypto.sign(identity.getPrivate(),
                    transcript.encodeForProof("responder-approval"));
            state = State.WAITING_INITIATOR_PROOF;
            return new ResponderProof(localDeviceId,
                    Base64.getUrlEncoder().withoutPadding().encodeToString(identity.getPublic().getEncoded()),
                    signature);
        }

        /** Verifies the initiator's proof and returns the responder's signed commit acknowledgement. */
        public synchronized byte[] acceptInitiatorApproval(byte[] signature, long nowMillis) throws Exception {
            requireState(State.WAITING_INITIATOR_PROOF);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(invitation.publicKey(),
                    transcript.encodeForProof("initiator-approval"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Initiator pairing proof is invalid.");
            }
            state = State.WAITING_INITIATOR_COMMIT;
            return PairingCrypto.sign(identity.getPrivate(), transcript.encodeForProof("responder-commit-ack"));
        }

        /** Called after the initiator verifies the responder commit ACK and sends its signed commit. */
        public synchronized byte[] acceptInitiatorCommit(byte[] signature, long nowMillis) throws Exception {
            requireState(State.WAITING_INITIATOR_COMMIT);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(invitation.publicKey(),
                    transcript.encodeForProof("initiator-commit"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Initiator commit proof is invalid.");
            }
            byte[] confirmation = PairingCrypto.sign(identity.getPrivate(),
                    transcript.encodeForProof("responder-commit-confirm"));
            state = State.WAITING_INITIATOR_FINAL_ACK;
            return confirmation;
        }

        /**
         * The responder becomes paired only after it receives the initiator's final receipt.
         * Repeated identical receipts are idempotent and return the same cached signed result.
         */
        public synchronized byte[] acceptInitiatorFinalAck(byte[] signature, long nowMillis) throws Exception {
            if (state == State.PAIRED) {
                if (acceptedInitiatorFinalAck != null
                        && java.security.MessageDigest.isEqual(acceptedInitiatorFinalAck, signature)) {
                    return cachedResponderCommittedProof.clone();
                }
                throw new SecurityException("A different final pairing receipt was replayed.");
            }
            requireState(State.WAITING_INITIATOR_FINAL_ACK);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(invitation.publicKey(),
                    transcript.encodeForProof("initiator-final-ack"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Initiator final pairing receipt is invalid.");
            }
            acceptedInitiatorFinalAck = signature.clone();
            cachedResponderCommittedProof = PairingCrypto.sign(identity.getPrivate(),
                    transcript.encodeForProof("responder-pair-committed"));
            committedAtMillis = nowMillis;
            state = State.PAIRED;
            return cachedResponderCommittedProof.clone();
        }

        public synchronized VerifiedPairing verifiedPairing() throws Exception {
            if (state != State.PAIRED || transcript == null || committedAtMillis <= 0L) {
                throw new IllegalStateException("Pairing is not fully committed on the responder.");
            }
            return new VerifiedPairing(transcript.ownerUid, localDeviceId, invitation.initiatorDeviceId,
                    Base64.getUrlEncoder().withoutPadding().encodeToString(invitation.publicKeyEncoded),
                    invitation.publicKeyFingerprint, pairingId(transcript), committedAtMillis);
        }

        private void requireNotExpired(long nowMillis) {
            if (transcript != null ? !transcript.isValidAt(nowMillis) : !invitation.isValidAt(nowMillis)) {
                state = State.EXPIRED;
                throw new SecurityException("Pairing invitation expired.");
            }
        }

        private void requireState(State required) {
            if (state != required) throw new IllegalStateException("Pairing is in state " + state + ", expected " + required + ".");
        }
    }

    public static final class Initiator {
        private final PairingQrPayload invitation;
        private final KeyPair identity;
        private PairingTranscript transcript;
        private PublicKey responderPublicKey;
        private State state = State.WAITING_RESPONDER_PROOF;
        private byte[] cachedInitiatorFinalAck;
        private byte[] responderPublicKeyEncoded;
        private long committedAtMillis;

        public Initiator(String signedInUid, String localDeviceId, KeyPair localIdentity,
                         PairingQrPayload invitation, long nowMillis) throws Exception {
            if (invitation == null || !invitation.isValidAt(nowMillis)) {
                throw new SecurityException("Pairing invitation is expired or invalid.");
            }
            if (!invitation.ownerUid.equals(clean(signedInUid))
                    || !invitation.initiatorDeviceId.equals(requireDeviceId(localDeviceId))) {
                throw new SecurityException("Pairing invitation does not match this account/device.");
            }
            this.identity = requireIdentity(localIdentity);
            String localFingerprint = PairingQrPayload.fingerprintOf(identity.getPublic().getEncoded());
            if (!localFingerprint.equals(invitation.publicKeyFingerprint)) {
                throw new SecurityException("Local signing key does not match the QR invitation.");
            }
            this.invitation = invitation;
        }

        public synchronized State state() { return state; }

        /** Validates the responder identity and signature before showing the local approval prompt. */
        public synchronized void acceptResponderProof(ResponderProof proof, long nowMillis) throws Exception {
            requireState(State.WAITING_RESPONDER_PROOF);
            requireNotExpired(nowMillis);
            if (proof == null || proof.signatureP1363.length != 64) {
                state = State.REJECTED;
                throw new SecurityException("Responder proof is malformed.");
            }
            if (proof.responderDeviceId.equals(invitation.initiatorDeviceId)) {
                state = State.REJECTED;
                throw new SecurityException("Responder device identity is invalid.");
            }
            byte[] encoded = Base64.getUrlDecoder().decode(proof.publicKeyBase64Url);
            PublicKey candidate = java.security.KeyFactory.getInstance("EC")
                    .generatePublic(new java.security.spec.X509EncodedKeySpec(encoded));
            if (!P256KeyValidator.isP256(candidate)) {
                state = State.REJECTED;
                throw new SecurityException("Responder key is not P-256.");
            }
            transcript = invitation.transcriptFor(proof.responderDeviceId, encoded);
            if (!PairingCrypto.verify(candidate, transcript.encodeForProof("responder-approval"),
                    proof.signatureP1363)) {
                state = State.REJECTED;
                throw new SecurityException("Responder pairing proof is invalid.");
            }
            responderPublicKey = candidate;
            responderPublicKeyEncoded = encoded.clone();
            state = State.WAITING_LOCAL_APPROVAL;
        }

        /** Must be called only after the initiator owner explicitly approves on this phone. */
        public synchronized byte[] approveLocally(boolean approved, long nowMillis) throws Exception {
            requireState(State.WAITING_LOCAL_APPROVAL);
            requireNotExpired(nowMillis);
            if (!approved) {
                state = State.REJECTED;
                throw new SecurityException("Pairing was rejected on the initiating device.");
            }
            byte[] signature = PairingCrypto.sign(identity.getPrivate(),
                    transcript.encodeForProof("initiator-approval"));
            state = State.WAITING_RESPONDER_COMMIT_ACK;
            return signature;
        }

        /** Verifies responder commit acknowledgement, then returns the initiator's signed commit. */
        public synchronized byte[] acceptResponderCommitAck(byte[] signature, long nowMillis) throws Exception {
            requireState(State.WAITING_RESPONDER_COMMIT_ACK);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(responderPublicKey,
                    transcript.encodeForProof("responder-commit-ack"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Responder commit acknowledgement is invalid.");
            }
            byte[] commit = PairingCrypto.sign(identity.getPrivate(), transcript.encodeForProof("initiator-commit"));
            state = State.WAITING_RESPONDER_CONFIRMATION;
            return commit;
        }

        /** Pairing is not complete on the initiator until the final responder confirmation verifies. */
        public synchronized byte[] acceptResponderConfirmation(byte[] signature, long nowMillis) throws Exception {
            requireState(State.WAITING_RESPONDER_CONFIRMATION);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(responderPublicKey,
                    transcript.encodeForProof("responder-commit-confirm"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Responder final confirmation is invalid.");
            }
            cachedInitiatorFinalAck = PairingCrypto.sign(identity.getPrivate(),
                    transcript.encodeForProof("initiator-final-ack"));
            state = State.WAITING_RESPONDER_FINAL_COMMIT;
            return cachedInitiatorFinalAck.clone();
        }

        /** The initiator is paired only after the responder confirms that it persisted commit. */
        public synchronized void acceptResponderPairCommitted(byte[] signature, long nowMillis) throws Exception {
            if (state == State.PAIRED) return;
            requireState(State.WAITING_RESPONDER_FINAL_COMMIT);
            requireNotExpired(nowMillis);
            if (!PairingCrypto.verify(responderPublicKey,
                    transcript.encodeForProof("responder-pair-committed"), signature)) {
                state = State.REJECTED;
                throw new SecurityException("Responder commit receipt is invalid.");
            }
            committedAtMillis = nowMillis;
            state = State.PAIRED;
        }

        public synchronized VerifiedPairing verifiedPairing() throws Exception {
            if (state != State.PAIRED || transcript == null || responderPublicKeyEncoded == null
                    || committedAtMillis <= 0L) {
                throw new IllegalStateException("Pairing is not fully committed on the initiator.");
            }
            return new VerifiedPairing(transcript.ownerUid, invitation.initiatorDeviceId,
                    transcript.responderDeviceId,
                    Base64.getUrlEncoder().withoutPadding().encodeToString(responderPublicKeyEncoded),
                    transcript.responderKeyFingerprint, pairingId(transcript), committedAtMillis);
        }

        private void requireNotExpired(long nowMillis) {
            if (transcript != null ? !transcript.isValidAt(nowMillis) : !invitation.isValidAt(nowMillis)) {
                state = State.EXPIRED;
                throw new SecurityException("Pairing invitation expired.");
            }
        }

        private void requireState(State required) {
            if (state != required) throw new IllegalStateException("Pairing is in state " + state + ", expected " + required + ".");
        }
    }

    private static String pairingId(PairingTranscript transcript) throws Exception {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(transcript.encode());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static KeyPair requireIdentity(KeyPair identity) {
        if (identity == null || identity.getPrivate() == null || !P256KeyValidator.isP256(identity.getPublic())) {
            throw new IllegalArgumentException("A P-256 device signing identity is required.");
        }
        return identity;
    }

    private static String requireDeviceId(String value) {
        String id = clean(value);
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid device ID.");
        return id;
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }
}
