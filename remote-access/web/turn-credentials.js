// Browser adapter for the same Cloudflare Worker used by Android.
// Pass the current Firebase User object; the ID token is never persisted or placed in a URL.

export const TURN_WORKER_CONTRACT = Object.freeze({
  method: "POST",
  path: "/turn-credentials",
  requestBodyBytes: 0,
  ttlSeconds: 600,
  expiryClockSkewMs: 60_000,
  issuanceStopBytes: 200_000_000_000,
  maxResponseBytes: 65_536,
  maxIceServers: 16,
  maxUrlsPerServer: 16,
  maxIceUrlChars: 512,
  maxCredentialFieldChars: 2_048,
  successStatus: 200,
  preflightStatus: 204,
  relayProvider: "cloudflare-realtime-turn",
  requiredSuccessFields: Object.freeze(["iceServers", "ttlSeconds", "expiresAt", "relay"]),
  errorCodes: Object.freeze([
    "not_found", "unauthorized", "origin_denied", "owner_account_required",
    "method_not_allowed", "invalid_content_length", "request_too_large",
    "request_body_not_allowed", "relay_budget_reached", "relay_unavailable"
  ]),
  errorStatus: Object.freeze({
    not_found: 404,
    unauthorized: 401,
    origin_denied: 403,
    owner_account_required: 403,
    method_not_allowed: 405,
    invalid_content_length: 400,
    request_too_large: 413,
    request_body_not_allowed: 400,
    relay_budget_reached: 429,
    relay_unavailable: 503
  })
});
const DIRECT_STUN = [{ urls: "stun:stun.cloudflare.com:3478" }];
const { path: WORKER_PATH, ttlSeconds: TTL_SECONDS, expiryClockSkewMs: MAX_CLOCK_SKEW_MS,
  maxResponseBytes: MAX_RESPONSE_BYTES, maxIceServers: MAX_ICE_SERVERS,
  maxUrlsPerServer: MAX_URLS_PER_SERVER, maxIceUrlChars: MAX_ICE_URL_CHARS,
  maxCredentialFieldChars: MAX_CREDENTIAL_CHARS, issuanceStopBytes: ISSUANCE_STOP_BYTES
} = TURN_WORKER_CONTRACT;

async function readBoundedJson(response) {
  let body = "";
  if (response.body && typeof response.body.getReader === "function") {
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let totalBytes = 0;
    try {
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        totalBytes += value.byteLength;
        if (totalBytes > MAX_RESPONSE_BYTES) {
          await reader.cancel();
          throw new Error("TURN Worker response exceeded the protocol size limit.");
        }
        body += decoder.decode(value, { stream: true });
      }
      body += decoder.decode();
    } finally {
      reader.releaseLock?.();
    }
  } else {
    body = await response.text();
    if (new TextEncoder().encode(body).length > MAX_RESPONSE_BYTES) {
      throw new Error("TURN Worker response exceeded the protocol size limit.");
    }
  }
  try {
    return JSON.parse(body);
  } catch {
    throw new Error("TURN Worker returned malformed JSON.");
  }
}

function validateWorkerResult(result, nowMillis = Date.now()) {
  if (!result || typeof result !== "object"
      || !TURN_WORKER_CONTRACT.requiredSuccessFields.every((field) =>
        Object.prototype.hasOwnProperty.call(result, field))
      || !Array.isArray(result.iceServers)
      || result.iceServers.length < 1 || result.iceServers.length > MAX_ICE_SERVERS) {
    throw new Error("TURN Worker returned an invalid ICE server list.");
  }
  if (result.ttlSeconds !== TTL_SECONDS || !Number.isSafeInteger(result.expiresAt)
      || result.expiresAt <= nowMillis
      || result.expiresAt > nowMillis + TTL_SECONDS * 1000 + MAX_CLOCK_SKEW_MS) {
    throw new Error("TURN Worker returned missing, expired or overlong credentials.");
  }
  const relay = result.relay;
  if (!relay || relay.provider !== TURN_WORKER_CONTRACT.relayProvider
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
  if (signal?.aborted) {
    const error = new Error("TURN request aborted.");
    error.name = "AbortError";
    throw error;
  }
  if (!firebaseUser || typeof firebaseUser.getIdToken !== "function") {
    throw new Error("A signed-in Firebase user is required.");
  }

  const idToken = await firebaseUser.getIdToken();
  if (signal?.aborted) {
    const error = new Error("TURN request aborted.");
    error.name = "AbortError";
    throw error;
  }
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
  if (response.status !== TURN_WORKER_CONTRACT.successStatus) {
    const candidate = typeof result?.error === "string"
      && TURN_WORKER_CONTRACT.errorCodes.includes(result.error)
      ? result.error : "relay_unavailable";
    const code = TURN_WORKER_CONTRACT.errorStatus[candidate] === response.status
      ? candidate : "relay_unavailable";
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
