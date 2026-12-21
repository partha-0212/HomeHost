// Browser adapter for the same Cloudflare Worker used by Android.
// Pass the current Firebase User object; the ID token is never persisted or placed in a URL.

const DIRECT_STUN = [{ urls: "stun:stun.cloudflare.com:3478" }];

export async function fetchTurnCredentials(workerUrl, firebaseUser, signal) {
  if (!String(workerUrl || "").startsWith("https://")) {
    throw new Error("TURN Worker URL must use HTTPS.");
  }
  if (!firebaseUser || typeof firebaseUser.getIdToken !== "function") {
    throw new Error("A signed-in Firebase user is required.");
  }

  const idToken = await firebaseUser.getIdToken();
  const response = await fetch(workerUrl, {
    method: "POST",
    headers: {
      Authorization: "Bearer " + idToken
    },
    // Worker endpoint is deliberately bodyless: only the Firebase ID token is sent.
    cache: "no-store",
    credentials: "omit",
    redirect: "error",
    signal
  });

  if (!response.ok) {
    let code = "relay_unavailable";
    try {
      const error = await response.json();
      code = String(error.error || code);
    } catch { /* Do not surface raw response bodies. */ }
    const failure = new Error(code);
    failure.code = code;
    throw failure;
  }

  const result = await response.json();
  if (!Array.isArray(result.iceServers) || !Number.isFinite(Number(result.expiresAt))) {
    throw new Error("TURN Worker returned an invalid ICE configuration.");
  }
  const hasTurn = result.iceServers.some((server) => {
    const urls = Array.isArray(server.urls) ? server.urls : [server.urls];
    return urls.some((url) => /^turns?:/i.test(String(url)))
      && typeof server.username === "string"
      && typeof server.credential === "string";
  });
  if (!hasTurn || Number(result.expiresAt) <= Date.now()) {
    throw new Error("TURN credentials are missing or expired.");
  }
  return result;
}

/** Start with TURN and STUN candidates available; ICE can choose the best route. */
export async function createInitialIceConfiguration(workerUrl, firebaseUser, signal) {
  try {
    const turn = await fetchTurnCredentials(workerUrl, firebaseUser, signal);
    return {
      configuration: { iceServers: turn.iceServers, iceTransportPolicy: "all" },
      relayAvailable: true,
      expiresAt: Number(turn.expiresAt),
      relayStatus: "Cloudflare TURN fallback ready"
    };
  } catch (error) {
    return {
      configuration: { iceServers: DIRECT_STUN, iceTransportPolicy: "all" },
      relayAvailable: false,
      expiresAt: 0,
      relayStatus: "Direct STUN only; relay unavailable: " + String(error.code || "worker_error")
    };
  }
}

/**
 * Call only after the first ICE attempt reaches failed. The existing signalling layer
 * must handle negotiationneeded and exchange the new offer. The caller must enforce
 * one fallback attempt per session.
 */
export async function switchToRelayAndRestart(peerConnection, workerUrl, firebaseUser, signal) {
  if (!peerConnection || peerConnection.signalingState === "closed") {
    throw new Error("Peer connection is not active.");
  }
  const turn = await fetchTurnCredentials(workerUrl, firebaseUser, signal);
  const current = peerConnection.getConfiguration();
  peerConnection.setConfiguration({
    ...current,
    iceServers: turn.iceServers,
    iceTransportPolicy: "relay"
  });
  peerConnection.restartIce();
  return {
    expiresAt: Number(turn.expiresAt),
    relayStatus: "Relay-only ICE restart requested"
  };
}

/** Uses the selected candidate pair, not a guess based on whether WebRTC is connected. */
export async function inspectSelectedIceRoute(peerConnection) {
  if (!peerConnection || peerConnection.connectionState !== "connected") return "route-unresolved";
  const stats = await peerConnection.getStats();
  let selectedPair = null;
  for (const item of stats.values()) {
    if (item.type === "candidate-pair" && item.state === "succeeded"
        && (item.selected === true || item.nominated === true)) {
      selectedPair = item;
      if (item.selected === true) break;
    }
  }
  if (!selectedPair) return "route-unresolved";
  const local = stats.get(selectedPair.localCandidateId);
  const remote = stats.get(selectedPair.remoteCandidateId);
  if ((local && local.candidateType === "relay") || (remote && remote.candidateType === "relay")) {
    return "cloudflare-turn-relay";
  }
  return "direct-p2p";
}


/**
 * Renew credentials before the current relay credential expires. Only relayed sessions
 * need an ICE restart; direct P2P sessions stay untouched. The host signalling adapter
 * must handle negotiationneeded and exchange the restart offer/answer.
 */
export async function refreshRelayCredentialsForActivePeer(peerConnection, workerUrl, firebaseUser, signal) {
  const route = await inspectSelectedIceRoute(peerConnection);
  if (route !== "cloudflare-turn-relay") {
    return { refreshed: false, route, reason: "The selected route is not using TURN." };
  }
  const turn = await fetchTurnCredentials(workerUrl, firebaseUser, signal);
  const current = peerConnection.getConfiguration();
  const policy = current.iceTransportPolicy === "relay" ? "relay" : "all";
  peerConnection.setConfiguration({
    ...current,
    iceServers: turn.iceServers,
    iceTransportPolicy: policy
  });
  peerConnection.restartIce();
  return {
    refreshed: true,
    expiresAt: Number(turn.expiresAt),
    relayStatus: "TURN credentials renewed; ICE restart requested"
  };
}
