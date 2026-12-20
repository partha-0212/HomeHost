// Ephemeral browser-controller signing key. The private CryptoKey remains memory-only.
// WebCrypto ECDSA signatures use the 64-byte P1363 r||s wire form used by Android.

const DOMAIN = new TextEncoder().encode("MOCHI-HUB-CONTROLLER-SESSION-V1");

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
  const data = new TextEncoder().encode(String(value));
  const length = new Uint8Array(4);
  new DataView(length.buffer).setUint32(0, data.length, false);
  return concat([length, data]);
}

function encodeLong(value) {
  const data = new Uint8Array(8);
  new DataView(data.buffer).setBigUint64(0, BigInt(value), false);
  return data;
}

export async function createEphemeralControllerIdentity() {
  const pair = await crypto.subtle.generateKey(
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign", "verify"]
  );
  const publicJwk = await crypto.subtle.exportKey("jwk", pair.publicKey);
  return Object.freeze({
    privateKey: pair.privateKey,
    publicKey: pair.publicKey,
    publicJwk,
    createdAt: Date.now()
  });
}

/**
 * Produces the exact P1363 signature format consumed by the Android verifier.
 * The public JWK is shared in the controller session record; the private key never is.
 */
export async function signControllerSession(identity, {
  ownerUid, targetDeviceId, controllerSessionId, nonce, issuedAt, expiresAt, capabilityDigest
}) {
  if (!identity || !identity.privateKey) throw new Error("Controller session key is missing.");
  if (!ownerUid || !targetDeviceId || !controllerSessionId || !nonce || !capabilityDigest) {
    throw new Error("Controller session transcript is incomplete.");
  }
  if (!(expiresAt > issuedAt) || expiresAt - issuedAt > 10 * 60 * 1000) {
    throw new Error("Controller session lifetime is invalid.");
  }
  const nonceBytes = Uint8Array.from(atob(nonce.replace(/-/g, "+").replace(/_/g, "/")), c => c.charCodeAt(0));
  if (nonceBytes.length !== 32) throw new Error("Controller nonce must contain 256 random bits.");

  const transcript = concat([
    DOMAIN,
    encodeString(ownerUid),
    encodeString(targetDeviceId),
    encodeString(controllerSessionId),
    encodeString(capabilityDigest),
    encodeString(nonce),
    encodeLong(issuedAt),
    encodeLong(expiresAt)
  ]);
  const signature = new Uint8Array(await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    identity.privateKey,
    transcript
  ));
  if (signature.length !== 64) throw new Error("Browser returned an unsupported ECDSA signature encoding.");
  return { transcript, signature };
}

export async function verifyControllerSession(publicJwk, transcript, signature) {
  const key = await crypto.subtle.importKey(
    "jwk",
    publicJwk,
    { name: "ECDSA", namedCurve: "P-256" },
    true,
    ["verify"]
  );
  return crypto.subtle.verify(
    { name: "ECDSA", hash: "SHA-256" },
    key,
    signature,
    transcript
  );
}

/** Call on sign-out, page reload, controller switch or session expiry. */
export function clearControllerIdentity(identity) {
  // CryptoKey cannot be zeroed by JavaScript. Dropping all references makes it eligible
  // for collection; no private key is placed in localStorage, IndexedDB or URL state.
  return null;
}
