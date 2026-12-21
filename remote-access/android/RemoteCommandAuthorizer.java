package com.mochihub.remote;

import java.security.PublicKey;

/**
 * Receiving-side fail-closed verification pipeline. No command may execute until account,
 * target, active session, controller, signature, payload, time, capability and replay checks pass.
 */
public final class RemoteCommandAuthorizer {
    private RemoteCommandAuthorizer() { }

    public static final class Result {
        public final boolean allowed;
        public final String denialCode;

        private Result(boolean allowed, String denialCode) {
            this.allowed = allowed;
            this.denialCode = denialCode;
        }

        static Result allow() { return new Result(true, "ok"); }
        static Result deny(String reason) { return new Result(false, reason); }
    }

    public static Result authorize(RemoteCommandEnvelope envelope, byte[] signatureP1363,
                                   byte[] payloadBytes, PublicKey controllerKey,
                                   RemoteCapabilityPolicy.Context localContext,
                                   String expectedControllerId, String expectedSessionId,
                                   RemoteCommandReplayGuard replayGuard, long nowMillis) {
        if (envelope == null || localContext == null || replayGuard == null) {
            return Result.deny("authorization_context_missing");
        }

        // The receiving device's current account/session facts are authoritative.
        if (!localContext.accountAuthenticated) return Result.deny("missing_account_auth");
        if (!envelope.ownerUid.equals(localContext.ownerUid)) return Result.deny("wrong_account");
        if (!envelope.targetDeviceId.equals(localContext.localDeviceId)) {
            return Result.deny("wrong_target_device");
        }
        if (!localContext.sessionVerified) return Result.deny("session_not_verified");
        if (localContext.sessionRevoked) return Result.deny("session_revoked");
        if (localContext.sessionExpiresAtMillis <= nowMillis) return Result.deny("session_expired");
        if (!localContext.controllerApproved) return Result.deny("controller_not_authorized");

        if (expectedControllerId == null || expectedControllerId.trim().isEmpty()
                || !envelope.controllerId.equals(expectedControllerId)) {
            return Result.deny("wrong_controller_session");
        }
        if (expectedSessionId == null || expectedSessionId.trim().isEmpty()
                || !envelope.sessionId.equals(expectedSessionId)) {
            return Result.deny("wrong_session");
        }
        if (envelope.expiresAtMillis > localContext.sessionExpiresAtMillis) {
            return Result.deny("command_outlives_session");
        }

        // Malformed 64-byte signatures can fail while converting P1363 to DER.
        // Treat all encoding/provider verification failures as a denial, never an execution error.
        try {
            if (!envelope.verifySignature(controllerKey, signatureP1363)) {
                return Result.deny("invalid_signature");
            }
        } catch (Exception invalidSignature) {
            return Result.deny("invalid_signature");
        }

        RemoteCommandEnvelope.Verification verified;
        long lastSequence = replayGuard.lastSequence(envelope.sessionId);
        try {
            verified = envelope.verify(controllerKey, payloadBytes, nowMillis, lastSequence);
        } catch (Exception invalidCommand) {
            return Result.deny("command_verification_failed");
        }
        if (!verified.valid) return Result.deny(verified.reason);

        RemoteCapabilityPolicy.Context currentSessionContext = new RemoteCapabilityPolicy.Context(
                localContext.ownerUid, localContext.localDeviceId, localContext.accountAuthenticated,
                localContext.sessionVerified, localContext.controllerApproved, localContext.sessionRevoked,
                localContext.sessionExpiresAtMillis, lastSequence, localContext.storageScopeGranted,
                localContext.notificationAccessGranted, localContext.cameraPermissionGranted,
                localContext.microphonePermissionGranted,
                localContext.cameraForegroundServiceActive, localContext.microphoneForegroundServiceActive,
                localContext.cameraAvailable, localContext.microphoneAvailable,
                localContext.explicitConfirmationSatisfied, localContext.grantedCapabilities);
        RemoteCapabilityPolicy.Request request = new RemoteCapabilityPolicy.Request(
                envelope.ownerUid, envelope.targetDeviceId,
                envelope.capability, envelope.operation, envelope.sequence,
                envelope.issuedAtMillis, true, true);
        RemoteCapabilityPolicy.Decision policy = RemoteCapabilityPolicy.evaluate(request, currentSessionContext, nowMillis);
        if (!policy.allowed) return Result.deny(policy.reason.name().toLowerCase(java.util.Locale.ROOT));

        // Atomic sequence/nonce/operation-ID commit happens only after every prior check.
        if (!replayGuard.accept(envelope)) return Result.deny("replay_or_duplicate_operation");
        return Result.allow();
    }
}
