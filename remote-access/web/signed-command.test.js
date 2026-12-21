import { strict as assert } from "node:assert";
import { webcrypto } from "node:crypto";
if (!globalThis.crypto?.subtle) Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });

const { createEphemeralControllerIdentity } = await import("./controller-session-crypto.js");
const { createSignedRemoteCommand } = await import("./signed-command.js");

const identity = await createEphemeralControllerIdentity();
const bytes = webcrypto.getRandomValues(new Uint8Array(32));
const nonce = Buffer.from(bytes).toString("base64url");
const now = Date.now();
const fields = {
  ownerUid: "owner-uid",
  controllerId: "browser-controller-0001",
  targetDeviceId: "device_A_000000001",
  sessionId: "session_000000000001",
  operationId: "operation_00000000001",
  capability: "FILES_LIST",
  operation: "LIST",
  sequence: 1,
  issuedAt: now,
  expiresAt: now + 30_000,
  nonce
};
const payload = new TextEncoder().encode('{"path":"Pictures"}');
const command = await createSignedRemoteCommand(identity, fields, payload);
assert.equal(command.version, 1);
assert.equal(Buffer.from(command.signature, "base64url").length, 64);
assert.equal(Buffer.from(command.payloadDigest, "base64url").length, 32);
assert.deepEqual(command.payload, payload);
console.log("signed-command: 4 assertions passed");
