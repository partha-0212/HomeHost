import { strict as assert } from "node:assert";
import { webcrypto } from "node:crypto";

if (!globalThis.crypto?.subtle) Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });

const { createEphemeralControllerIdentity, signControllerSession, verifyControllerSession } =
  await import("./controller-session-crypto.js");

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
console.log("controller-session-crypto: 4 assertions passed");
