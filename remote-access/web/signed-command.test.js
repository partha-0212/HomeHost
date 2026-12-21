import { strict as assert } from "node:assert";
import { webcrypto } from "node:crypto";
if (!globalThis.crypto?.subtle) Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });

const { createEphemeralControllerIdentity } = await import("./controller-session-crypto.js");
const { createSignedRemoteCommand, REMOTE_COMMAND_CONTRACT } = await import("./signed-command.js");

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
assert.equal(Buffer.from(command.nonce, "base64url").length, REMOTE_COMMAND_CONTRACT.nonceBytes);
assert.ok(identity.privateKey.extractable === false, "signing key must remain non-extractable");

async function rejectsWith(fieldsOverride = {}, payloadOverride = payload, pattern = undefined) {
  const changed = { ...fields, ...fieldsOverride };
  if (pattern) {
    await assert.rejects(
      () => createSignedRemoteCommand(identity, changed, payloadOverride),
      pattern
    );
  } else {
    await assert.rejects(() => createSignedRemoteCommand(identity, changed, payloadOverride));
  }
}

await rejectsWith({ capability: "ROOT_SHELL" }, payload, /Unknown capability or operation/);
await rejectsWith({ operation: "EXECUTE" }, payload, /Unknown capability or operation/);
await rejectsWith({ sequence: Number.MAX_SAFE_INTEGER + 1 }, payload, /sequence or time window/);
await rejectsWith({ sequence: 1.5 }, payload, /sequence or time window/);
await rejectsWith({ issuedAt: 0 }, payload, /sequence or time window/);
await rejectsWith({ issuedAt: Number.MAX_SAFE_INTEGER + 1 }, payload, /sequence or time window/);
await rejectsWith({ expiresAt: Date.now() + REMOTE_COMMAND_CONTRACT.maxLifetimeMs + 1 },
  payload, /sequence or time window/);
await rejectsWith({ expiresAt: now }, payload, /sequence or time window/);
await rejectsWith({ nonce: Buffer.from(new Uint8Array(31)).toString("base64url") },
  payload, /nonce must contain 256 bits/);
await rejectsWith({}, new Uint8Array(REMOTE_COMMAND_CONTRACT.maxPayloadBytes + 1),
  /payload exceeds the protocol limit/);
await rejectsWith({ ownerUid: "€".repeat(86) }, payload, /Invalid command string field/);
await rejectsWith({ ownerUid: " owner-uid" }, payload, /Invalid owner UID/);
await rejectsWith({ ownerUid: "owner-uid " }, payload, /Invalid owner UID/);
await rejectsWith({ ownerUid: "\u00A0owner-uid" }, payload, /Invalid owner UID/);
await rejectsWith({ ownerUid: "\uFEFFowner-uid" }, payload, /Invalid owner UID/);
await rejectsWith({ ownerUid: "\uD800" }, payload, /Invalid command string field/);
await rejectsWith({ ownerUid: "\uDC00" }, payload, /Invalid command string field/);
await assert.doesNotReject(() => createSignedRemoteCommand(identity,
  { ...fields, ownerUid: "\u001Cowner-uid" }, payload),
  "Java control separators outside ECMAScript trim whitespace remain accepted consistently");

console.log("signed-command: positive encoding plus 17 fail-closed boundary cases passed");
