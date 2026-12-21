import test from "node:test";
import assert from "node:assert/strict";
import { generateKeyPair, exportJWK, SignJWT } from "jose";

import worker from "../.test-dist/index.js";

const PROJECT = "homehost-worker-test";
const OWNER_UID = "owner_firebase_uid_for_tests_0001";
const OTHER_UID = "another_firebase_uid_for_tests_0002";
const ORIGIN = "https://homehost.example.com";
const JWKS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const ANALYTICS_URL = "https://api.cloudflare.com/client/v4/graphql";
const TURN_URL_PREFIX = "https://rtc.live.cloudflare.com/v1/turn/keys/";
const TURN_KEY_ID = "0123456789abcdef01234567";
const CF_ACCOUNT_ID = "0123456789abcdef0123456789abcdef";

const { publicKey, privateKey } = await generateKeyPair("RS256", { modulusLength: 2048 });
const signingJwk = await exportJWK(publicKey);
signingJwk.kid = "worker-test-signing-key";
signingJwk.alg = "RS256";
signingJwk.use = "sig";

const validIceServers = [
  { urls: ["stun:stun.cloudflare.com:3478"] },
  {
    urls: ["turn:turn.cloudflare.com:3478?transport=udp", "turns:turn.cloudflare.com:5349?transport=tcp"],
    username: "short-lived-turn-user",
    credential: "short-lived-turn-password"
  }
];

function usageResponse(egressBytes = "12345") {
  return {
    data: {
      viewer: {
        accounts: [{
          callsTurnUsageAdaptiveGroups: [{ sum: { egressBytes } }]
        }]
      }
    }
  };
}

function jsonResponse(value, status = 200, headers = {}) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { "Content-Type": "application/json", ...headers }
  });
}

const state = {
  analyticsResponse: usageResponse(),
  analyticsStatus: 200,
  turnResponse: { iceServers: validIceServers },
  turnStatus: 200,
  turnSetCookie: null,
  analyticsCalls: 0,
  turnCalls: 0,
  jwksCalls: 0,
  lastAnalyticsBody: null,
  lastTurnHeaders: null,
  lastTurnBody: null
};

function resetMocks() {
  state.analyticsResponse = usageResponse();
  state.analyticsStatus = 200;
  state.turnResponse = { iceServers: validIceServers };
  state.turnStatus = 200;
  state.turnSetCookie = null;
  state.analyticsCalls = 0;
  state.turnCalls = 0;
  state.lastAnalyticsBody = null;
  state.lastTurnHeaders = null;
  state.lastTurnBody = null;
}

globalThis.fetch = async (input, init = {}) => {
  const url = input instanceof Request ? input.url
    : input instanceof URL ? input.href : String(input);

  if (url === JWKS_URL) {
    state.jwksCalls += 1;
    return jsonResponse({ keys: [signingJwk] }, 200, { "Cache-Control": "public, max-age=300" });
  }
  if (url === ANALYTICS_URL) {
    state.analyticsCalls += 1;
    state.lastAnalyticsBody = init.body ? JSON.parse(String(init.body)) : null;
    return jsonResponse(state.analyticsResponse, state.analyticsStatus);
  }
  if (url.startsWith(TURN_URL_PREFIX)) {
    state.turnCalls += 1;
    state.lastTurnHeaders = new Headers(init.headers || {});
    state.lastTurnBody = init.body ? JSON.parse(String(init.body)) : null;
    const headers = state.turnSetCookie ? { "Set-Cookie": state.turnSetCookie } : {};
    return jsonResponse(state.turnResponse, state.turnStatus, headers);
  }
  throw new Error("Unexpected external fetch in Worker unit test: " + url);
};

const env = {
  FIREBASE_PROJECT_ID: PROJECT,
  OWNER_UID,
  CF_ACCOUNT_ID,
  ALLOWED_WEB_ORIGIN: ORIGIN,
  TURN_KEY_ID,
  TURN_KEY_API_TOKEN: "test-turn-key-secret",
  TURN_ANALYTICS_TOKEN: "test-analytics-read-token"
};

async function makeToken(uid = OWNER_UID, options = {}) {
  const now = Math.floor(Date.now() / 1000);
  const issuedAt = options.issuedAt ?? now;
  const payload = {};
  if (options.includeAuthTime !== false) payload.auth_time = options.authTime ?? now;
  if (options.includeUserId !== false) payload.user_id = options.userId ?? uid;

  let builder = new SignJWT(payload)
    .setProtectedHeader({ alg: options.alg || "RS256", kid: signingJwk.kid })
    .setIssuer(options.issuer ?? "https://securetoken.google.com/" + PROJECT)
    .setAudience(options.audience ?? PROJECT);

  if (options.includeSub !== false) builder = builder.setSubject(options.subject ?? uid);
  if (options.includeIat !== false) builder = builder.setIssuedAt(issuedAt);
  if (options.includeExp !== false) builder = builder.setExpirationTime(options.expiresAt ?? now + 3600);
  return builder.sign(privateKey);
}

function makeRequest({
  path = "/turn-credentials",
  method = "POST",
  token,
  origin,
  body,
  headers = {}
} = {}) {
  const requestHeaders = new Headers(headers);
  if (token) requestHeaders.set("Authorization", "Bearer " + token);
  if (origin) requestHeaders.set("Origin", origin);
  return new Request("https://worker.example" + path, {
    method,
    headers: requestHeaders,
    ...(body === undefined ? {} : { body })
  });
}

async function call(options = {}, runtimeEnv = env) {
  return worker.fetch(makeRequest(options), runtimeEnv);
}

async function responseBody(response) {
  return response.json();
}

test("Cloudflare TURN issuer rejects invalid requests, budgets and provider failures", async (t) => {
  await t.test("unknown route and wrong method never call external services", async () => {
    resetMocks();
    const missing = await worker.fetch(makeRequest({ path: "/not-turn", method: "GET" }), env);
    assert.equal(missing.status, 404);
    assert.equal(missing.headers.get("Cache-Control"), "no-store, max-age=0");
    const method = await worker.fetch(makeRequest({ method: "GET" }), env);
    assert.equal(method.status, 405);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("CORS preflight is exact-origin only", async () => {
    resetMocks();
    const allowed = await worker.fetch(makeRequest({ method: "OPTIONS", origin: ORIGIN }), env);
    assert.equal(allowed.status, 204);
    assert.equal(allowed.headers.get("Access-Control-Allow-Origin"), ORIGIN);
    assert.match(allowed.headers.get("Access-Control-Allow-Headers"), /Authorization/);

    const denied = await worker.fetch(makeRequest({ method: "OPTIONS", origin: "https://evil.example" }), env);
    assert.equal(denied.status, 403);
    assert.equal(denied.headers.get("Access-Control-Allow-Origin"), null);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("missing and malformed bearer credentials are rejected", async () => {
    resetMocks();
    const missing = await call();
    assert.equal(missing.status, 401);
    const malformed = await worker.fetch(makeRequest({
      headers: { Authorization: "Basic not-a-bearer-token" }
    }), env);
    assert.equal(malformed.status, 401);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("expired, wrong-project and malformed Firebase claims are rejected", async () => {
    resetMocks();
    const now = Math.floor(Date.now() / 1000);
    const expired = await makeToken(OWNER_UID, { expiresAt: now - 1 });
    assert.equal((await call({ token: expired })).status, 401);

    const wrongProject = await makeToken(OWNER_UID, { audience: "different-project" });
    assert.equal((await call({ token: wrongProject })).status, 401);

    const wrongIssuer = await makeToken(OWNER_UID, { issuer: "https://securetoken.google.com/other-project" });
    assert.equal((await call({ token: wrongIssuer })).status, 401);

    const missingExpiration = await makeToken(OWNER_UID, { includeExp: false });
    assert.equal((await call({ token: missingExpiration })).status, 401);

    const missingAuthTime = await makeToken(OWNER_UID, { includeAuthTime: false });
    assert.equal((await call({ token: missingAuthTime })).status, 401);

    const mismatchedUserId = await makeToken(OWNER_UID, { userId: OTHER_UID });
    assert.equal((await call({ token: mismatchedUserId })).status, 401);

    const futureIssued = await makeToken(OWNER_UID, { issuedAt: now + 60, authTime: now + 60 });
    assert.equal((await call({ token: futureIssued })).status, 401);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("wrong browser origin and non-empty bodies are rejected", async () => {
    resetMocks();
    const token = await makeToken();
    const wrongOrigin = await call({ token, origin: "https://attacker.example" });
    assert.equal(wrongOrigin.status, 403);

    const body = await call({ token, body: "{}" });
    assert.equal(body.status, 400);
    assert.equal((await responseBody(body)).error, "request_body_not_allowed");

    const oversized = await call({ token, body: "x".repeat(2048), headers: { "Content-Length": "2048" } });
    assert.equal(oversized.status, 413);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("incomplete deployment configuration fails before token verification", async () => {
    resetMocks();
    const missingSecret = { ...env, TURN_ANALYTICS_TOKEN: "" };
    const response = await call({}, missingSecret);
    assert.equal(response.status, 503);
    assert.equal((await responseBody(response)).error, "relay_unavailable");

    const malformedOrigin = { ...env, ALLOWED_WEB_ORIGIN: "https://homehost.example.com/path" };
    assert.equal((await call({}, malformedOrigin)).status, 503);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("Firebase-authenticated non-owner cannot consume TURN issuance", async () => {
    resetMocks();
    const token = await makeToken(OTHER_UID);
    const response = await call({ token });
    assert.equal(response.status, 403);
    assert.equal((await responseBody(response)).error, "owner_account_required");
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });

  await t.test("valid owner receives short-lived authenticated TURN credentials", async () => {
    resetMocks();
    state.turnSetCookie = "turn_lookup=worker-test-cookie; Path=/; Secure; HttpOnly";
    const token = await makeToken();
    const response = await call({ token, origin: ORIGIN });
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "no-store, max-age=0");
    assert.equal(response.headers.get("Pragma"), "no-cache");
    assert.equal(response.headers.get("Access-Control-Allow-Origin"), ORIGIN);

    const body = await responseBody(response);
    assert.equal(body.ttlSeconds, 600);
    assert.ok(body.expiresAt > Date.now());
    assert.equal(body.relay.provider, "cloudflare-realtime-turn");
    assert.equal(body.relay.monthEgressBytes, 12345);
    assert.equal(body.relay.issuanceStopBytes, 200_000_000_000);
    const returnedUrls = body.iceServers.flatMap((server) =>
      Array.isArray(server.urls) ? server.urls : [server.urls]);
    assert.ok(returnedUrls.some((url) => String(url).startsWith("turn:")));
    assert.ok(returnedUrls.some((url) => String(url).startsWith("turns:")));
    assert.equal(state.analyticsCalls, 1);
    assert.equal(state.turnCalls, 1);
    assert.equal(state.lastTurnHeaders.get("Authorization"), "Bearer test-turn-key-secret");
    assert.equal(state.lastTurnBody.ttl, 600);
    assert.match(state.lastTurnBody.customIdentifier, /^mochi-[a-f0-9]{16}$/);
    assert.equal(state.lastTurnBody.customIdentifier.includes(OWNER_UID), false);
  });

  await t.test("Android caller with no Origin is allowed after account verification", async () => {
    resetMocks();
    const token = await makeToken();
    const response = await call({ token });
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Access-Control-Allow-Origin"), null);
    assert.equal(state.turnCalls, 1);
  });

  await t.test("turn lookup cookie is reused only on the backend request", async () => {
    resetMocks();
    state.turnSetCookie = "turn_lookup=worker-test-cookie; Path=/; Secure; HttpOnly";
    const token = await makeToken();
    assert.equal((await call({ token })).status, 200);
    state.turnSetCookie = null;
    assert.equal((await call({ token })).status, 200);
    assert.equal(state.lastTurnHeaders.get("Cookie"), "turn_lookup=worker-test-cookie");
  });

  await t.test("monthly egress at the 200 GB threshold blocks new TURN credentials", async () => {
    resetMocks();
    state.analyticsResponse = usageResponse("200000000000");
    const response = await call({ token: await makeToken() });
    assert.equal(response.status, 429);
    const body = await responseBody(response);
    assert.equal(body.error, "relay_budget_reached");
    assert.equal(body.egressBytes, 200_000_000_000);
    assert.equal(state.analyticsCalls, 1);
    assert.equal(state.turnCalls, 0);
  });

  const analyticsFailures = [
    ["HTTP unavailable", () => { state.analyticsStatus = 503; }],
    ["GraphQL errors", () => { state.analyticsResponse = { errors: [{ message: "private provider detail" }] }; }],
    ["missing account groups", () => { state.analyticsResponse = { data: { viewer: { accounts: [] } } }; }],
    ["truncated query groups", () => {
      state.analyticsResponse = { data: { viewer: { accounts: [{
        callsTurnUsageAdaptiveGroups: Array.from({ length: 10000 }, () => ({ sum: { egressBytes: "1" } }))
      }] } } };
    }],
    ["missing egress value", () => { state.analyticsResponse = { data: { viewer: { accounts: [{
      callsTurnUsageAdaptiveGroups: [{ sum: {} }]
    }] } } }; }],
    ["invalid negative egress", () => { state.analyticsResponse = usageResponse("-1"); }],
    ["unsafe integer egress", () => { state.analyticsResponse = usageResponse("9007199254740992"); }],
    ["invalid non-numeric egress", () => { state.analyticsResponse = usageResponse("not-a-number"); }]
  ];

  for (const [label, arrange] of analyticsFailures) {
    await t.test("Analytics " + label + " fails closed", async () => {
      resetMocks();
      arrange();
      const response = await call({ token: await makeToken() });
      assert.equal(response.status, 503);
      const body = await responseBody(response);
      assert.equal(body.error, "relay_unavailable");
      assert.equal(body.message, "Relay credentials are unavailable. Direct peer-to-peer may still connect.");
      assert.equal(JSON.stringify(body).includes("private provider detail"), false);
      assert.equal(state.analyticsCalls, 1);
      assert.equal(state.turnCalls, 0);
    });
  }

  await t.test("Cloudflare TURN provider failure is sanitized", async () => {
    resetMocks();
    state.turnStatus = 500;
    state.turnResponse = { message: "private TURN API response with secret-like detail" };
    const response = await call({ token: await makeToken() });
    assert.equal(response.status, 503);
    const body = await responseBody(response);
    assert.equal(body.error, "relay_unavailable");
    assert.equal(JSON.stringify(body).includes("private TURN API response"), false);
    assert.equal(state.turnCalls, 1);
  });

  await t.test("TURN response without authenticated TURN entries is rejected", async () => {
    resetMocks();
    state.turnResponse = {
      iceServers: [
        { urls: ["stun:stun.cloudflare.com:3478"] },
        { urls: ["turn:turn.cloudflare.com:3478"], username: "", credential: "" }
      ]
    };
    const response = await call({ token: await makeToken() });
    assert.equal(response.status, 503);
    assert.equal(state.turnCalls, 1);
    assert.equal((await responseBody(response)).error, "relay_unavailable");
  });

  await t.test("provider ICE response item counts and fields are bounded", async () => {
    resetMocks();
    state.turnResponse = { iceServers: Array.from({ length: 17 }, () => validIceServers[1]) };
    const tooManyServers = await call({ token: await makeToken() });
    assert.equal(tooManyServers.status, 503);
    assert.equal((await responseBody(tooManyServers)).error, "relay_unavailable");

    resetMocks();
    state.turnResponse = {
      iceServers: [
        { urls: Array.from({ length: 17 }, () => "stun:stun.cloudflare.com:3478") },
        validIceServers[1]
      ]
    };
    const tooManyUrls = await call({ token: await makeToken() });
    assert.equal(tooManyUrls.status, 503);

    resetMocks();
    state.turnResponse = {
      iceServers: [
        { urls: ["turn:turn.cloudflare.com:3478"], username: "u", credential: "p".repeat(2049) }
      ]
    };
    const oversizedCredential = await call({ token: await makeToken() });
    assert.equal(oversizedCredential.status, 503);

    resetMocks();
    const longStunUrl = "stun:" + "a".repeat(507);
    const longTurnUrl = "turn:" + "b".repeat(507);
    state.turnResponse = {
      iceServers: Array.from({ length: 16 }, (_, index) => ({
        urls: Array.from({ length: 16 }, (_, urlIndex) =>
          index === 0 && urlIndex === 0 ? longTurnUrl : longStunUrl),
        ...(index === 0 ? { username: "u", credential: "p" } : {})
      }))
    };
    const oversizedDocument = await call({ token: await makeToken() });
    assert.equal(oversizedDocument.status, 503);
    assert.equal((await responseBody(oversizedDocument)).error, "relay_unavailable");
  });

  await t.test("invalid account ID and TURN key ID are rejected by configuration validation", async () => {
    resetMocks();
    assert.equal((await call({}, { ...env, CF_ACCOUNT_ID: "not-an-account-id" })).status, 503);
    assert.equal((await call({}, { ...env, TURN_KEY_ID: "short" })).status, 503);
    assert.equal(state.analyticsCalls, 0);
    assert.equal(state.turnCalls, 0);
  });
});
