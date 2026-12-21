import { strict as assert } from "node:assert";
import { webcrypto } from "node:crypto";

if (!globalThis.crypto?.subtle) Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });

const { createEphemeralControllerIdentity, signControllerSession, verifyControllerSession } =
  await import("./controller-session-crypto.js");
const { fetchTurnCredentials, refreshRelayCredentialsForActivePeer } = await import("./turn-credentials.js");

const identity = await createEphemeralControllerIdentity();
assert.equal(identity.privateKey.extractable, false, "private key must not be exportable");
assert.equal(identity.publicKey.extractable, true, "public key may be shared");
const nonceBytes = webcrypto.getRandomValues(new Uint8Array(32));
const nonce = Buffer.from(nonceBytes).toString("base64url");
const fields = {
  ownerUid: "owner-uid",
  targetDeviceId: "device_A_000000001",
  controllerSessionId: "browser-session-123",
  nonce,
  issuedAt: Date.now(),
  expiresAt: Date.now() + 60_000,
  capabilityDigest: "sha256:example-capability-hash"
};
const signed = await signControllerSession(identity, fields);
assert.equal(signed.signature.length, 64, "wire signature must use P1363");
assert.equal(await verifyControllerSession(identity.publicJwk, signed.transcript, signed.signature), true);
const tampered = new Uint8Array(signed.transcript);
tampered[tampered.length - 1] ^= 1;
assert.equal(await verifyControllerSession(identity.publicJwk, tampered, signed.signature), false);
const previousFetch = globalThis.fetch;
let mockTurnStatus = 200;
let mockTurnStreamChunks = null;
let mockStreamCancelled = false;
let mockTurnResponse = {
  iceServers: [
    { urls: ["stun:stun.cloudflare.com:3478"] },
    { urls: ["turn:turn.cloudflare.com:3478?transport=udp"], username: "short-lived-user", credential: "short-lived-password" }
  ],
  ttlSeconds: 600,
  expiresAt: Date.now() + 600_000,
  relay: {
    provider: "cloudflare-realtime-turn",
    monthEgressBytes: 12_345,
    issuanceStopBytes: 200_000_000_000
  }
};
globalThis.fetch = async (_url, init = {}) => {
  assert.equal(init.method, "POST", "TURN credential request uses POST");
  assert.equal(init.body, undefined, "TURN credential request must not send a request body");
  assert.equal(new Headers(init.headers).has("Content-Type"), false,
    "bodyless TURN credential request does not advertise JSON content");
  assert.equal(init.cache, "no-store", "TURN credential request disables caching");
  assert.equal(init.credentials, "omit", "Firebase bearer token is sent without ambient cookies");
  assert.equal(init.redirect, "error", "TURN credential redirects are rejected");
  const chunks = mockTurnStreamChunks;
  const body = Array.isArray(chunks) ? {
    getReader() {
      let index = 0;
      return {
        async read() {
          return index < chunks.length
            ? { done: false, value: chunks[index++] }
            : { done: true, value: undefined };
        },
        async cancel() { mockStreamCancelled = true; },
        releaseLock() {}
      };
    }
  } : null;
  return { status: mockTurnStatus, ok: mockTurnStatus >= 200 && mockTurnStatus < 300,
    body, text: async () => JSON.stringify(mockTurnResponse) };
};
const candidateStats = new Map([
  ["pair", { id: "pair", type: "candidate-pair", state: "succeeded", nominated: true, localCandidateId: "local", remoteCandidateId: "remote" }],
  ["local", { id: "local", type: "local-candidate", candidateType: "relay" }],
  ["remote", { id: "remote", type: "remote-candidate", candidateType: "host" }]
]);
const fakePeer = {
  connectionState: "connected",
  signalingState: "stable",
  currentConfig: { iceServers: [], iceTransportPolicy: "all" },
  getStats: async () => candidateStats,
  getConfiguration() { return this.currentConfig; },
  setConfiguration(value) { this.currentConfig = value; },
  restartIce() { this.restarted = true; }
};
const firebaseUser = { getIdToken: async () => "test-firebase-id-token" };
const refreshed = await refreshRelayCredentialsForActivePeer(
  fakePeer, "https://example.workers.dev/turn-credentials", firebaseUser
);
assert.equal(refreshed.refreshed, true, "relay credentials should refresh while TURN is selected");
assert.equal(fakePeer.restarted, true, "relay credential refresh should request ICE restart");
assert.equal(fakePeer.currentConfig.iceServers.length, 2, "fresh STUN and TURN servers should be installed");

const directStats = new Map([
  ["pair", { id: "pair", type: "candidate-pair", state: "succeeded", nominated: true, localCandidateId: "local", remoteCandidateId: "remote" }],
  ["local", { id: "local", type: "local-candidate", candidateType: "srflx" }],
  ["remote", { id: "remote", type: "remote-candidate", candidateType: "host" }]
]);
const directPeer = {
  ...fakePeer,
  currentConfig: { iceServers: [], iceTransportPolicy: "all" },
  getStats: async () => directStats,
  restarted: false
};
const directResult = await refreshRelayCredentialsForActivePeer(
  directPeer, "https://example.workers.dev/turn-credentials", firebaseUser
);
assert.equal(directResult.refreshed, false, "direct P2P sessions must not be restarted for TURN renewal");
assert.equal(directPeer.restarted, false, "direct route stays unchanged");

// Exercise the ReadableStream path used by real browser fetch responses.
mockTurnStreamChunks = [new TextEncoder().encode(JSON.stringify(mockTurnResponse))];
const streamedTurnResponse = await fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser);
assert.equal(streamedTurnResponse.ttlSeconds, 600, "streamed Worker success response is parsed");
mockTurnStreamChunks = null;

// Both adapters must reject responses that disagree with the Worker contract.
mockTurnResponse = { ...mockTurnResponse, ttlSeconds: 300 };
await assert.rejects(() => fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser), /missing, expired or overlong credentials/);
mockTurnResponse = { ...mockTurnResponse, ttlSeconds: 600, expiresAt: Date.now() + 3_600_000 };
await assert.rejects(() => fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser), /overlong credentials/);
mockTurnResponse = {
  ...mockTurnResponse,
  expiresAt: Date.now() + 600_000,
  iceServers: [{ urls: "stun:stun.cloudflare.com:3478" }]
};
await assert.rejects(() => fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser), /authenticated TURN server/);
mockTurnResponse = { ...mockTurnResponse, iceServers: [
  { urls: "turn:turn.cloudflare.com:3478", username: "u", credential: "p" }
], relay: { provider: "other", monthEgressBytes: 1, issuanceStopBytes: 200_000_000_000 } };
await assert.rejects(() => fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser), /budget metadata/);
mockTurnResponse = { ...mockTurnResponse, relay: {
  provider: "cloudflare-realtime-turn", monthEgressBytes: 12_345, issuanceStopBytes: 200_000_000_000
}, padding: "x".repeat(65_537) };
mockTurnStreamChunks = [new TextEncoder().encode(JSON.stringify(mockTurnResponse))];
mockStreamCancelled = false;
await assert.rejects(() => fetchTurnCredentials(
  "https://example.workers.dev/turn-credentials", firebaseUser), /response exceeded/);
assert.equal(mockStreamCancelled, true, "oversized streamed response reader is cancelled");
mockTurnStreamChunks = null;
await assert.rejects(() => fetchTurnCredentials(
  "http://example.workers.dev/turn-credentials", firebaseUser), /exact HTTPS/);

// Only documented Worker code/status pairs are surfaced to the caller.
mockTurnResponse = { error: "unauthorized" };
mockTurnStatus = 401;
await assert.rejects(
  () => fetchTurnCredentials("https://example.workers.dev/turn-credentials", firebaseUser),
  (error) => error.code === "unauthorized");
mockTurnResponse = { error: "unauthorized" };
mockTurnStatus = 403;
await assert.rejects(
  () => fetchTurnCredentials("https://example.workers.dev/turn-credentials", firebaseUser),
  (error) => error.code === "relay_unavailable");
mockTurnResponse = { ...mockTurnResponse, error: undefined };
mockTurnStatus = 201;
await assert.rejects(
  () => fetchTurnCredentials("https://example.workers.dev/turn-credentials", firebaseUser),
  /relay_unavailable/);

globalThis.fetch = previousFetch;
console.log("controller-session-crypto: controller and TURN contract checks passed");
