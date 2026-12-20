// Shared binary-signing format for browser -> Android remote command envelopes.
// The payload is signed by digest, not by re-serializing JSON, so exact bytes are bound.

const DOMAIN = new TextEncoder().encode("MOCHI-HUB-REMOTE-COMMAND-V1");
const MAX_PAYLOAD_BYTES = 64 * 1024;
const MAX_LIFETIME_MS = 120_000;

function concat(parts) {
  const total = parts.reduce((n, part) => n + part.length, 0);
  const output = new Uint8Array(total);
  let offset = 0;
  for (const part of parts) {
    output.set(part, offset);
    offset += part.length;
  }
  return output;
}

function encodeString(value) {
  const bytes = new TextEncoder().encode(String(value));
  if (bytes.length < 1 || bytes.length > 256) throw new Error("Invalid command string field.");
  const length = new Uint8Array(4);
  new DataView(length.buffer).setUint32(0, bytes.length, false);
  return concat([length, bytes]);
}

function encodeLong(value) {
  const bytes = new Uint8Array(8);
  new DataView(bytes.buffer).setBigUint64(0, BigInt(value), false);
  return bytes;
}

export async function createSignedRemoteCommand(identity, fields, payloadBytes) {
  if (!identity?.privateKey) throw new Error("Controller signing identity is missing.");
  if (!(payloadBytes instanceof Uint8Array) || payloadBytes.length > MAX_PAYLOAD_BYTES) {
    throw new Error("Command payload exceeds the protocol limit.");
  }
  const issuedAt = Number(fields.issuedAt);
  const expiresAt = Number(fields.expiresAt);
  if (!Number.isSafeInteger(issuedAt) || !Number.isSafeInteger(expiresAt)
      || expiresAt <= issuedAt || expiresAt - issuedAt > MAX_LIFETIME_MS) {
    throw new Error("Command time window is invalid.");
  }
  const nonce = decodeBase64Url(fields.nonce);
  if (nonce.length !== 32) throw new Error("Command nonce must contain 256 bits.");

  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", payloadBytes));
  const signed = concat([
    DOMAIN,
    new Uint8Array([0, 0, 0, 1]),
    encodeString(fields.ownerUid),
    encodeString(fields.controllerId),
    encodeString(fields.targetDeviceId),
    encodeString(fields.sessionId),
    encodeString(fields.operationId),
    encodeString(fields.capability),
    encodeString(fields.operation),
    encodeLong(fields.sequence),
    encodeLong(issuedAt),
    encodeLong(expiresAt),
    new Uint8Array([0, 0, 0, nonce.length]),
    nonce,
    new Uint8Array([0, 0, 0, digest.length]),
    digest
  ]);
  const signature = new Uint8Array(await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    identity.privateKey,
    signed
  ));
  if (signature.length !== 64) throw new Error("Browser ECDSA signature is not 64-byte P1363.");
  return {
    version: 1,
    ownerUid: fields.ownerUid,
    controllerId: fields.controllerId,
    targetDeviceId: fields.targetDeviceId,
    sessionId: fields.sessionId,
    operationId: fields.operationId,
    capability: fields.capability,
    operation: fields.operation,
    sequence: Number(fields.sequence),
    issuedAt,
    expiresAt,
    nonce: fields.nonce,
    payloadDigest: toBase64Url(digest),
    signature: toBase64Url(signature),
    payload: payloadBytes
  };
}

function decodeBase64Url(value) {
  const text = String(value || "").replace(/-/g, "+").replace(/_/g, "/");
  return Uint8Array.from(atob(text), character => character.charCodeAt(0));
}

function toBase64Url(bytes) {
  let binary = "";
  for (const value of bytes) binary += String.fromCharCode(value);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}
