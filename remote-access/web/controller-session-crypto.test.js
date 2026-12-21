import { strict as assert } from "node:assert";
import { webcrypto } from "node:crypto";

if (!globalThis.crypto?.subtle) Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });

const { createEphemeralControllerIdentity, signControllerSession, verifyControllerSession } =
  await import("./controller-session-crypto.js");
const { refreshRelayCredentialsForActivePeer } = await import("./turn-credentials.js");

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
globalThis.fetch = async (_url, init = {}) => {
  assert.equal(init.method, "POST", "TURN credential request uses POST");
  assert.equal(init.body, undefined, "TURN credential request must not send a request body");
  assert.equal(new Headers(init.headers).has("Content-Type"), false,
    "bodyless TURN credential request does not advertise JSON content");
  assert.equal(init.cache, "no-store", "TURN credential request disables caching");
  assert.equal(init.credentials, "omit", "Firebase bearer token is sent without ambient cookies");
  return {
    ok: true,
    json: async () => ({
      iceServers: [
        { urls: ["stun:stun.cloudflare.com:3478"] },
        { urls: ["turn:turn.cloudflare.com:3478?transport=udp"], username: "short-lived-user", credential: "short-lived-password" }
      ],
      expiresAt: Date.now() + 600_000
    })
  };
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

globalThis.fetch = previousFetch;
console.log("controller-session-crypto: 15 assertions passed");
