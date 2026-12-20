package com.mochihub.remote;

import java.security.PublicKey;

/**
 * Receiving-side verification pipeline. All binding, signature, payload, lifetime,
 * capability policy and replay checks complete before the adapter executes an operation.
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
                                   RemoteCommandReplayGuard replayGuard, long nowMillis) throws Exception {
        if (envelope == null || localContext == null || replayGuard == null) {
            return Result.deny("authorization_context_missing");
        }
        if (!envelope.ownerUid.equals(localContext.ownerUid)) return Result.deny("wrong_account");
        if (!envelope.targetDeviceId.equals(localContext.localDeviceId)) return Result.deny("wrong_target_device");
        if (expectedControllerId == null || !envelope.controllerId.equals(expectedControllerId)) {
            return Result.deny("wrong_controller_session");
        }
        if (expectedSessionId == null || !envelope.sessionId.equals(expectedSessionId)) {
            return Result.deny("wrong_session");
        }
        if (!envelope.verifySignature(controllerKey, signatureP1363)) {
            return Result.deny("invalid_signature");
        }
        RemoteCommandEnvelope.Verification verified = envelope.verify(
                controllerKey, payloadBytes, nowMillis, replayGuard.lastSequence(envelope.sessionId));
        if (!verified.valid) return Result.deny(verified.reason);

        long lastSequence = replayGuard.lastSequence(envelope.sessionId);
        RemoteCapabilityPolicy.Context currentSessionContext = new RemoteCapabilityPolicy.Context(
                localContext.ownerUid, localContext.localDeviceId, localContext.accountAuthenticated,
                localContext.sessionVerified, localContext.controllerApproved, localContext.sessionRevoked,
                localContext.sessionExpiresAtMillis, lastSequence, localContext.storageScopeGranted,
                localContext.notificationAccessGranted, localContext.cameraPermissionGranted,
                localContext.microphonePermissionGranted, localContext.monitoringArmed,
                localContext.cameraForegroundServiceActive, localContext.microphoneForegroundServiceActive,
                localContext.cameraAvailable, localContext.microphoneAvailable, localContext.callStandbyEnabled,
                localContext.explicitConfirmationSatisfied, localContext.grantedCapabilities);
        RemoteCapabilityPolicy.Request request = new RemoteCapabilityPolicy.Request(
                envelope.ownerUid, envelope.targetDeviceId,
                envelope.capability, envelope.operation, envelope.sequence,
                envelope.issuedAtMillis, true, true);
        RemoteCapabilityPolicy.Decision policy = RemoteCapabilityPolicy.evaluate(request, currentSessionContext, nowMillis);
        if (!policy.allowed) return Result.deny(policy.reason.name().toLowerCase(java.util.Locale.ROOT));

        // Atomic replay commit happens only after all account/session/signature/payload/policy checks.
        if (!replayGuard.accept(envelope)) return Result.deny("replay_or_duplicate_nonce");
        return Result.allow();
    }
}
