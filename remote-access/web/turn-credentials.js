// Browser adapter for the same Cloudflare Worker used by Android.
// Pass the current Firebase User object; the ID token is never persisted or placed in a URL.

const DIRECT_STUN = [{ urls: "stun:stun.cloudflare.com:3478" }];
const WORKER_PATH = "/turn-credentials";
const TTL_SECONDS = 600;
const MAX_CLOCK_SKEW_MS = 60_000;
const MAX_RESPONSE_BYTES = 65_536;
const MAX_ICE_SERVERS = 16;
const MAX_URLS_PER_SERVER = 16;
const MAX_ICE_URL_CHARS = 512;
const MAX_CREDENTIAL_CHARS = 2_048;
const ISSUANCE_STOP_BYTES = 200_000_000_000;

async function readBoundedJson(response) {
  const body = await response.text();
  if (new TextEncoder().encode(body).length > MAX_RESPONSE_BYTES) {
    throw new Error("TURN Worker response exceeded the protocol size limit.");
  }
  try {
    return JSON.parse(body);
  } catch {
    throw new Error("TURN Worker returned malformed JSON.");
  }
}

function validateWorkerResult(result, nowMillis = Date.now()) {
  if (!result || typeof result !== "object" || !Array.isArray(result.iceServers)
      || result.iceServers.length < 1 || result.iceServers.length > MAX_ICE_SERVERS) {
    throw new Error("TURN Worker returned an invalid ICE server list.");
  }
  if (result.ttlSeconds !== TTL_SECONDS || !Number.isSafeInteger(result.expiresAt)
      || result.expiresAt <= nowMillis
      || result.expiresAt > nowMillis + TTL_SECONDS * 1000 + MAX_CLOCK_SKEW_MS) {
    throw new Error("TURN Worker returned missing, expired or overlong credentials.");
  }
  const relay = result.relay;
  if (!relay || relay.provider !== "cloudflare-realtime-turn"
      || !Number.isSafeInteger(relay.monthEgressBytes) || relay.monthEgressBytes < 0
      || relay.monthEgressBytes >= ISSUANCE_STOP_BYTES
      || relay.issuanceStopBytes !== ISSUANCE_STOP_BYTES) {
    throw new Error("TURN Worker returned invalid relay budget metadata.");
  }

  let hasAuthenticatedTurn = false;
  for (const server of result.iceServers) {
    if (!server || typeof server !== "object") throw new Error("TURN Worker returned an invalid ICE server.");
    const urls = Array.isArray(server.urls) ? server.urls : [server.urls];
    if (urls.length < 1 || urls.length > MAX_URLS_PER_SERVER) {
      throw new Error("TURN Worker returned an invalid ICE URL list.");
    }
    for (const value of urls) {
      if (typeof value !== "string" || value.length < 1 || value.length > MAX_ICE_URL_CHARS
          || !/^(stun|stuns|turn|turns):/i.test(value)) {
        throw new Error("TURN Worker returned an invalid ICE URL.");
      }
      if (/^turns?:/i.test(value)) {
        if (typeof server.username !== "string" || server.username.length < 1
            || server.username.length > MAX_CREDENTIAL_CHARS
            || typeof server.credential !== "string" || server.credential.length < 1
            || server.credential.length > MAX_CREDENTIAL_CHARS) {
          throw new Error("TURN Worker returned unauthenticated TURN credentials.");
        }
        hasAuthenticatedTurn = true;
      }
    }
  }
  if (!hasAuthenticatedTurn) throw new Error("TURN Worker returned no authenticated TURN server.");
  return result;
}

export async function fetchTurnCredentials(workerUrl, firebaseUser, signal) {
  let endpoint;
  try {
    endpoint = new URL(String(workerUrl || ""));
  } catch {
    throw new Error("TURN Worker URL is invalid.");
  }
  if (endpoint.protocol !== "https:" || endpoint.username || endpoint.password
      || endpoint.search || endpoint.hash || endpoint.pathname !== WORKER_PATH) {
    throw new Error("TURN Worker URL must be the exact HTTPS credential endpoint.");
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

  const result = await readBoundedJson(response);
  if (!response.ok) {
    const code = typeof result?.error === "string" && result.error.length <= 64
      ? result.error : "relay_unavailable";
    const failure = new Error(code);
    failure.code = code;
    throw failure;
  }
  return validateWorkerResult(result);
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
