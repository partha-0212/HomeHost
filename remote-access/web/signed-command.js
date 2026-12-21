// Shared binary-signing format for browser -> Android remote command envelopes.
// The payload is signed by digest, not by re-serializing JSON, so exact bytes are bound.

export const REMOTE_COMMAND_CONTRACT = Object.freeze({
  version: 1,
  domain: "MOCHI-HUB-REMOTE-COMMAND-V1",
  maxPayloadBytes: 64 * 1024,
  maxLifetimeMs: 120_000,
  maxStringBytes: 256,
  maxSafeInteger: Number.MAX_SAFE_INTEGER,
  nonceBytes: 32,
  signatureBytes: 64
});
export const REMOTE_COMMAND_CAPABILITIES = Object.freeze([
  "DEVICE_STATUS_READ", "FILES_LIST", "FILES_READ", "FILES_WRITE", "FILES_DELETE",
  "NOTIFICATIONS_READ", "CAMERA_VIEW", "MICROPHONE_STREAM", "CALLS_MANAGE",
  "MESSAGES_SYNC", "NOTES_SYNC", "NETWORK_STATUS_READ", "STORAGE_STATUS_READ",
  "SECURITY_STATUS_READ", "DIAGNOSTICS_READ"
]);
export const REMOTE_COMMAND_OPERATIONS = Object.freeze([
  "READ", "LIST", "DOWNLOAD", "UPLOAD", "MKDIR", "RENAME", "DELETE",
  "OPEN", "CLOSE", "START", "END", "SYNC", "ACK"
]);

const DOMAIN = new TextEncoder().encode(REMOTE_COMMAND_CONTRACT.domain);
const VERSION = REMOTE_COMMAND_CONTRACT.version;
const MAX_PAYLOAD_BYTES = REMOTE_COMMAND_CONTRACT.maxPayloadBytes;
const MAX_LIFETIME_MS = REMOTE_COMMAND_CONTRACT.maxLifetimeMs;
const CAPABILITIES = new Set(REMOTE_COMMAND_CAPABILITIES);
const OPERATIONS = new Set(REMOTE_COMMAND_OPERATIONS);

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

function hasUnpairedSurrogate(value) {
  for (let index = 0; index < value.length; index++) {
    const unit = value.charCodeAt(index);
    if (unit >= 0xD800 && unit <= 0xDBFF) {
      const next = value.charCodeAt(index + 1);
      if (!(next >= 0xDC00 && next <= 0xDFFF)) return true;
      index++;
    } else if (unit >= 0xDC00 && unit <= 0xDFFF) {
      return true;
    }
  }
  return false;
}

function encodeString(value) {
  const text = String(value);
  if (hasUnpairedSurrogate(text)) throw new Error("Invalid command string field.");
  const bytes = new TextEncoder().encode(text);
  if (bytes.length < 1 || bytes.length > REMOTE_COMMAND_CONTRACT.maxStringBytes) throw new Error("Invalid command string field.");
  const length = new Uint8Array(4);
  new DataView(length.buffer).setUint32(0, bytes.length, false);
  return concat([length, bytes]);
}

function encodeLong(value) {
  const integer = Number(value);
  if (!Number.isSafeInteger(integer) || integer < 0) throw new Error("Invalid command integer field.");
  const bytes = new Uint8Array(8);
  new DataView(bytes.buffer).setBigUint64(0, BigInt(integer), false);
  return bytes;
}

/**
 * Exact protocol-v1 transcript shared with RemoteCommandEnvelope.encodeForSignature().
 * Exported so the cross-platform fixture exercises the same encoder used for live commands.
 */
export function encodeRemoteCommandTranscript(fields, nonceBytes, payloadDigest) {
  if (!(nonceBytes instanceof Uint8Array) || nonceBytes.length !== 32) {
    throw new Error("Command nonce must contain 256 bits.");
  }
  if (!(payloadDigest instanceof Uint8Array) || payloadDigest.length !== 32) {
    throw new Error("Command digest must be 32 bytes.");
  }
  if (!fields || !CAPABILITIES.has(fields.capability) || !OPERATIONS.has(fields.operation)) {
    throw new Error("Unknown capability or operation.");
  }
  return concat([
    DOMAIN,
    new Uint8Array([0, 0, 0, VERSION]),
    encodeString(fields.ownerUid),
    encodeString(fields.controllerId),
    encodeString(fields.targetDeviceId),
    encodeString(fields.sessionId),
    encodeString(fields.operationId),
    encodeString(fields.capability),
    encodeString(fields.operation),
    encodeLong(fields.sequence),
    encodeLong(fields.issuedAt),
    encodeLong(fields.expiresAt),
    new Uint8Array([0, 0, 0, nonceBytes.length]),
    nonceBytes,
    new Uint8Array([0, 0, 0, payloadDigest.length]),
    payloadDigest
  ]);
}

export async function createSignedRemoteCommand(identity, fields, payloadBytes) {
  if (!identity?.privateKey) throw new Error("Controller signing identity is missing.");
  if (!(payloadBytes instanceof Uint8Array) || payloadBytes.length > MAX_PAYLOAD_BYTES) {
    throw new Error("Command payload exceeds the protocol limit.");
  }
  const ownerUid = requiredString(fields.ownerUid, 128, "owner UID");
  const controllerId = identifier(fields.controllerId, 128, "controller ID");
  const targetDeviceId = identifier(fields.targetDeviceId, 64, "target device ID", 16);
  const sessionId = identifier(fields.sessionId, 128, "session ID", 16);
  const operationId = identifier(fields.operationId, 128, "operation ID", 16);
  if (!CAPABILITIES.has(fields.capability) || !OPERATIONS.has(fields.operation)) {
    throw new Error("Unknown capability or operation.");
  }
  const sequence = Number(fields.sequence);
  const issuedAt = Number(fields.issuedAt);
  const expiresAt = Number(fields.expiresAt);
  if (!Number.isSafeInteger(sequence) || sequence < 1
      || !Number.isSafeInteger(issuedAt) || issuedAt <= 0
      || !Number.isSafeInteger(expiresAt) || expiresAt <= issuedAt
      || expiresAt - issuedAt > MAX_LIFETIME_MS) {
    throw new Error("Command sequence or time window is invalid.");
  }
  const nonceBytes = decodeBase64Url(fields.nonce);
  if (nonceBytes.length !== 32) throw new Error("Command nonce must contain 256 bits.");

  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", payloadBytes));
  const normalizedFields = {
    ownerUid, controllerId, targetDeviceId, sessionId, operationId,
    capability: fields.capability, operation: fields.operation,
    sequence, issuedAt, expiresAt
  };
  const transcript = encodeRemoteCommandTranscript(normalizedFields, nonceBytes, digest);
  const signature = new Uint8Array(await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    identity.privateKey,
    transcript
  ));
  if (signature.length !== 64) throw new Error("Browser ECDSA signature is not 64-byte P1363.");
  return {
    version: VERSION,
    ownerUid,
    controllerId,
    targetDeviceId,
    sessionId,
    operationId,
    capability: fields.capability,
    operation: fields.operation,
    sequence,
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
  const padded = text + "=".repeat((4 - text.length % 4) % 4);
  return Uint8Array.from(atob(padded), character => character.charCodeAt(0));
}

function requiredString(value, maximum, label) {
  if (typeof value !== "string" || value.length < 1 || value.length > maximum
      || value !== value.trim()) throw new Error("Invalid " + label + ".");
  return value;
}

function identifier(value, maximum, label, minimum = 1) {
  const result = requiredString(value, maximum, label);
  if (result.length < minimum || !/^[A-Za-z0-9_-]+$/.test(result)) {
    throw new Error("Invalid " + label + ".");
  }
  return result;
}

function toBase64Url(bytes) {
  let binary = "";
  for (const value of bytes) binary += String.fromCharCode(value);
  return btoa(binary).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/g, "");
}
