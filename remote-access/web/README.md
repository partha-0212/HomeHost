# Browser transport adapter

turn-credentials.js is a small adapter intended to be imported by the existing browser app after the Worker is deployed and configured.

The normal path calls createInitialIceConfiguration and passes the returned configuration to RTCPeerConnection. It uses ICE policy all, preserving direct P2P while gathering TURN candidates as a fallback.

Only after the first ICE attempt reaches failed should the signalling layer call switchToRelayAndRestart. The current Android WebRtcHost must first be upgraded to accept an ICE-restart offer and a new ICE-candidate generation; do not wire this helper into the current page until both offerer and answerer support renegotiation.

inspectSelectedIceRoute reports the actual selected candidate pair. Do not show a direct route merely because a DataChannel is open.


The isolated controller-session helper generates a non-extractable P-256 WebCrypto key pair in memory and signs the bound controller transcript. Only the public JWK is shared. WebCrypto produces a 64-byte P1363 ECDSA signature, matching Android's verifier after DER/P1363 conversion. The private CryptoKey is not persisted in localStorage, IndexedDB or URLs. This helper is not wired into the portal UI yet.


## Signed remote commands

The browser uses `signed-command.js` to sign capability-scoped requests. It binds the exact UTF-8 payload bytes by SHA-256 and uses the same fixed binary field order and 64-byte P-256 P1363 signature expected by Android. Do not pass an arbitrary parsed object as an authority token: build the bounded operation payload, preserve those exact bytes, and send the payload and signed envelope together. The target verifies both before parsing or executing the operation.

This adapter is not yet wired into the live portal. Runtime integration must obtain the controller key only from the authenticated active controller session and must bind the command to the exact selected Android device and session.
