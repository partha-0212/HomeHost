import { createRemoteJWKSet, jwtVerify } from "jose";

interface Env {
  FIREBASE_PROJECT_ID: string;
  OWNER_UID: string;
  CF_ACCOUNT_ID: string;
  ALLOWED_WEB_ORIGIN: string;
  TURN_KEY_ID: string;
  TURN_KEY_API_TOKEN: string;
  TURN_ANALYTICS_TOKEN: string;
}

interface IceServer {
  urls: string | string[];
  username?: string;
  credential?: string;
}

interface CloudflareTurnResponse {
  iceServers?: IceServer[];
}

const firebaseKeys = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
);

const STOP_ISSUING_AT_BYTES = 200_000_000_000;
const CREDENTIAL_TTL_SECONDS = 600;
const MAX_RESPONSE_BYTES = 65_536;
const MAX_ICE_SERVERS = 16;
const MAX_URLS_PER_SERVER = 16;
const MAX_ICE_URL_CHARS = 512;
const MAX_CREDENTIAL_FIELD_CHARS = 2_048;
const TURN_API_ROOT = "https://rtc.live.cloudflare.com/v1/turn/keys";
const ANALYTICS_API = "https://api.cloudflare.com/client/v4/graphql";
let turnLookupCookie: string | undefined;

function responseJson(data: unknown, status: number, headers: Headers): Response {
  headers.set("Content-Type", "application/json; charset=utf-8");
  headers.set("Cache-Control", "no-store, max-age=0");
  headers.set("Pragma", "no-cache");
  return new Response(JSON.stringify(data), { status: status, headers: headers });
}

function makeCorsHeaders(request: Request, env: Env): Headers {
  const headers = new Headers();
  headers.set("Access-Control-Allow-Methods", "POST, OPTIONS");
  headers.set("Access-Control-Allow-Headers", "Authorization, Content-Type");
  headers.set("Access-Control-Max-Age", "600");
  headers.set("Vary", "Origin");
  const origin = request.headers.get("Origin");
  if (origin && origin === env.ALLOWED_WEB_ORIGIN) {
    headers.set("Access-Control-Allow-Origin", origin);
  }
  return headers;
}

async function verifyFirebaseIdToken(request: Request, env: Env): Promise<string> {
  const authorization = request.headers.get("Authorization") || "";
  const match = /^Bearer\s+([^\s]+)$/i.exec(authorization);
  if (!match) throw new Error("unauthorized");

  const expectedIssuer = "https://securetoken.google.com/" + env.FIREBASE_PROJECT_ID;
  const verified = await jwtVerify(match[1], firebaseKeys, {
    algorithms: ["RS256"],
    issuer: expectedIssuer,
    audience: env.FIREBASE_PROJECT_ID,
    clockTolerance: 5
  });

  const claims = verified.payload;
  const nowSeconds = Math.floor(Date.now() / 1000);
  if (verified.protectedHeader.alg !== "RS256") throw new Error("unauthorized");
  if (typeof claims.sub !== "string" || claims.sub.length === 0 || claims.sub.length > 128) {
    throw new Error("unauthorized");
  }
  if (typeof claims.iat !== "number" || !Number.isSafeInteger(claims.iat)
      || claims.iat <= 0 || claims.iat > nowSeconds + 5) {
    throw new Error("unauthorized");
  }
  if (typeof claims.exp !== "number" || !Number.isSafeInteger(claims.exp)
      || claims.exp <= nowSeconds || claims.exp <= claims.iat) {
    throw new Error("unauthorized");
  }
  if (typeof claims.auth_time !== "number" || !Number.isSafeInteger(claims.auth_time)
      || claims.auth_time < 0 || claims.auth_time > nowSeconds + 5
      || claims.auth_time > claims.iat + 5) {
    throw new Error("unauthorized");
  }
  if (claims.user_id !== undefined
      && (typeof claims.user_id !== "string" || claims.user_id !== claims.sub)) {
    throw new Error("unauthorized");
  }
  return claims.sub;
}

async function monthlyTurnEgressBytes(env: Env): Promise<number> {
  if (!/^[A-Fa-f0-9]{32}$/.test(env.CF_ACCOUNT_ID || "")) {
    throw new Error("Invalid Cloudflare account configuration.");
  }

  const now = new Date();
  const start = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), 1)).toISOString();
  const end = now.toISOString();
  const query = 'query { viewer { accounts(filter: { accountTag: "' + env.CF_ACCOUNT_ID
    + '" }) { callsTurnUsageAdaptiveGroups(filter: { date_geq: "' + start
    + '", date_leq: "' + end
    + '" }, limit: 10000, orderBy: [sum_egressBytes_DESC]) { dimensions { keyId } sum { egressBytes } } } } }';

  const response = await fetch(ANALYTICS_API, {
    method: "POST",
    headers: {
      "Authorization": "Bearer " + env.TURN_ANALYTICS_TOKEN,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ query: query })
  });
  if (!response.ok) throw new Error("Cloudflare Analytics unavailable.");

  const body = await response.json() as {
    errors?: unknown[];
    data?: {
      viewer?: {
        accounts?: Array<{
          callsTurnUsageAdaptiveGroups?: Array<{ sum?: { egressBytes?: number | string } }>;
        }>;
      };
    };
  };
  if (body.errors && body.errors.length > 0) throw new Error("Cloudflare Analytics query failed.");
  const groups = body.data?.viewer?.accounts?.[0]?.callsTurnUsageAdaptiveGroups;
  if (!groups || groups.length >= 10000) throw new Error("TURN usage data missing or incomplete.");

  let total = 0;
  for (const group of groups) {
    const raw = group.sum?.egressBytes;
    if (typeof raw !== "number" && typeof raw !== "string") throw new Error("TURN usage group missing egressBytes.");
    const value = Number(raw);
    if (!Number.isSafeInteger(value) || value < 0) throw new Error("Invalid TURN usage value.");
    total += value;
  }
  if (!Number.isSafeInteger(total)) throw new Error("TURN usage total overflow.");
  return total;
}

function hasAuthenticatedTurn(servers: IceServer[]): boolean {
  return servers.some((server) => {
    const urls = Array.isArray(server.urls) ? server.urls : [server.urls];
    return urls.some((url) => /^turns?:/i.test(url))
      && typeof server.username === "string" && server.username.length > 0
      && typeof server.credential === "string" && server.credential.length > 0;
  });
}

function isBoundedIceServerList(servers: IceServer[]): boolean {
  if (!Array.isArray(servers) || servers.length < 1 || servers.length > MAX_ICE_SERVERS) return false;
  for (const server of servers) {
    if (!server || typeof server !== "object") return false;
    const urls = Array.isArray(server.urls) ? server.urls : [server.urls];
    if (urls.length < 1 || urls.length > MAX_URLS_PER_SERVER) return false;
    for (const url of urls) {
      if (typeof url !== "string" || url.length < 1 || url.length > MAX_ICE_URL_CHARS
          || !/^(stun|stuns|turn|turns):/i.test(url)) return false;
      if (/^turns?:/i.test(url)
          && (typeof server.username !== "string" || server.username.length < 1
            || server.username.length > MAX_CREDENTIAL_FIELD_CHARS
            || typeof server.credential !== "string" || server.credential.length < 1
            || server.credential.length > MAX_CREDENTIAL_FIELD_CHARS)) return false;
    }
    if (server.username !== undefined
        && (typeof server.username !== "string" || server.username.length > MAX_CREDENTIAL_FIELD_CHARS)) return false;
    if (server.credential !== undefined
        && (typeof server.credential !== "string" || server.credential.length > MAX_CREDENTIAL_FIELD_CHARS)) return false;
  }
  return hasAuthenticatedTurn(servers);
}

function isValidWebOrigin(value: string): boolean {
  try {
    const parsed = new URL(value);
    return parsed.protocol === "https:"
      && parsed.origin === value
      && parsed.username.length === 0
      && parsed.password.length === 0;
  } catch {
    return false;
  }
}

function isConfigured(env: Env): boolean {
  return typeof env.FIREBASE_PROJECT_ID === "string" && env.FIREBASE_PROJECT_ID.trim().length > 0
    && typeof env.OWNER_UID === "string" && env.OWNER_UID.length > 0 && env.OWNER_UID.length <= 128
    && !Array.from(env.OWNER_UID).some((character) => character.trim().length === 0)
    && /^[A-Fa-f0-9]{32}$/.test(env.CF_ACCOUNT_ID || "")
    && isValidWebOrigin(env.ALLOWED_WEB_ORIGIN || "")
    && /^[A-Za-z0-9_-]{10,80}$/.test(env.TURN_KEY_ID || "")
    && typeof env.TURN_KEY_API_TOKEN === "string" && env.TURN_KEY_API_TOKEN.trim().length > 0
    && typeof env.TURN_ANALYTICS_TOKEN === "string" && env.TURN_ANALYTICS_TOKEN.trim().length > 0;
}

async function opaqueOwnerTag(uid: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(uid));
  return Array.from(new Uint8Array(digest).slice(0, 8),
    (byte) => byte.toString(16).padStart(2, "0")).join("");
}

async function generateIceServers(env: Env, ownerUid: string): Promise<IceServer[]> {
  if (!/^[A-Za-z0-9_-]{10,80}$/.test(env.TURN_KEY_ID || "")) {
    throw new Error("TURN key ID is not configured.");
  }

  const headers = new Headers({
    "Authorization": "Bearer " + env.TURN_KEY_API_TOKEN,
    "Content-Type": "application/json"
  });
  if (turnLookupCookie) headers.set("Cookie", turnLookupCookie);

  const endpoint = TURN_API_ROOT + "/" + encodeURIComponent(env.TURN_KEY_ID)
    + "/credentials/generate-ice-servers";
  const response = await fetch(endpoint, {
    method: "POST",
    headers: headers,
    body: JSON.stringify({
      ttl: CREDENTIAL_TTL_SECONDS,
      customIdentifier: "mochi-" + await opaqueOwnerTag(ownerUid)
    })
  });

  const setCookie = response.headers.get("Set-Cookie");
  if (setCookie) turnLookupCookie = setCookie.split(";")[0];

  if (!response.ok) throw new Error("Cloudflare TURN credential generation failed.");
  const result = await response.json() as CloudflareTurnResponse;
  if (!Array.isArray(result.iceServers) || !isBoundedIceServerList(result.iceServers)) {
    throw new Error("Cloudflare returned an invalid or unauthenticated ICE server list.");
  }
  return result.iceServers;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const headers = makeCorsHeaders(request, env);
    const url = new URL(request.url);

    if (url.pathname !== "/turn-credentials") return responseJson({ error: "not_found" }, 404, headers);
    if (request.method === "OPTIONS") {
      const origin = request.headers.get("Origin");
      if (origin && origin !== env.ALLOWED_WEB_ORIGIN) return responseJson({ error: "origin_denied" }, 403, headers);
      return new Response(null, { status: 204, headers: headers });
    }
    if (request.method !== "POST") return responseJson({ error: "method_not_allowed" }, 405, headers);

    const origin = request.headers.get("Origin");
    if (origin && origin !== env.ALLOWED_WEB_ORIGIN) return responseJson({ error: "origin_denied" }, 403, headers);

    // The credential endpoint has no request body. Reject it rather than accepting ignored
    // attacker-controlled bytes or allowing a missing/invalid Content-Length to bypass limits.
    const rawContentLength = request.headers.get("Content-Length");
    if (rawContentLength !== null) {
      if (!/^[0-9]+$/.test(rawContentLength)) return responseJson({ error: "invalid_content_length" }, 400, headers);
      const contentLength = Number(rawContentLength);
      if (!Number.isSafeInteger(contentLength)) return responseJson({ error: "invalid_content_length" }, 400, headers);
      if (contentLength > 1024) return responseJson({ error: "request_too_large" }, 413, headers);
      if (contentLength > 0) return responseJson({ error: "request_body_not_allowed" }, 400, headers);
    }
    if (request.body !== null) return responseJson({ error: "request_body_not_allowed" }, 400, headers);

    if (!isConfigured(env)) {
      return responseJson({
        error: "relay_unavailable",
        message: "Relay credentials are unavailable. Direct peer-to-peer may still connect."
      }, 503, headers);
    }

    let uid: string;
    try {
      uid = await verifyFirebaseIdToken(request, env);
    } catch {
      return responseJson({ error: "unauthorized" }, 401, headers);
    }

    try {
      // Fail closed for relay: if Analytics cannot verify current use, issue no new TURN
      // credentials. This does not block direct STUN/P2P negotiation.
      if (uid !== env.OWNER_UID) {
        return responseJson({ error: "owner_account_required" }, 403, headers);
      }

      const usedBytes = await monthlyTurnEgressBytes(env);
      if (usedBytes >= STOP_ISSUING_AT_BYTES) {
        return responseJson({
          error: "relay_budget_reached",
          egressBytes: usedBytes,
          issuanceStopBytes: STOP_ISSUING_AT_BYTES
        }, 429, headers);
      }

      const iceServers = await generateIceServers(env, uid);
      const payload = {
        iceServers: iceServers,
        ttlSeconds: CREDENTIAL_TTL_SECONDS,
        expiresAt: Date.now() + CREDENTIAL_TTL_SECONDS * 1000,
        relay: {
          provider: "cloudflare-realtime-turn",
          monthEgressBytes: usedBytes,
          issuanceStopBytes: STOP_ISSUING_AT_BYTES
        }
      };
      if (new TextEncoder().encode(JSON.stringify(payload)).length > MAX_RESPONSE_BYTES) {
        throw new Error("TURN response exceeds the protocol size limit.");
      }
      return responseJson(payload, 200, headers);
    } catch {
      // Do not leak secrets, analytics query text or provider errors to clients.
      return responseJson({
        error: "relay_unavailable",
        message: "Relay credentials are unavailable. Direct peer-to-peer may still connect."
      }, 503, headers);
    }
  }
};
