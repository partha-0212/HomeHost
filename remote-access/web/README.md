# Browser transport adapter

turn-credentials.js is a small adapter intended to be imported by the existing browser app after the Worker is deployed and configured.

The normal path calls createInitialIceConfiguration and passes the returned configuration to RTCPeerConnection. It uses ICE policy all, preserving direct P2P while gathering TURN candidates as a fallback.

Only after the first ICE attempt reaches failed should the signalling layer call switchToRelayAndRestart. The current Android WebRtcHost must first be upgraded to accept an ICE-restart offer and a new ICE-candidate generation; do not wire this helper into the current page until both offerer and answerer support renegotiation.

inspectSelectedIceRoute reports the actual selected candidate pair. Do not show a direct route merely because a DataChannel is open.
