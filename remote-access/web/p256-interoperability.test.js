import { strict as assert } from "node:assert";
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { join } from "node:path";
import { webcrypto } from "node:crypto";

if (!globalThis.crypto?.subtle) {
  Object.defineProperty(globalThis, "crypto", { value: webcrypto, configurable: true });
}

const { encodeRemoteCommandTranscript } = await import("./signed-command.js");

function readProperties(path) {
  const values = {};
  for (const line of readFileSync(path, "utf8").split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const separator = trimmed.indexOf("=");
    if (separator < 1) throw new Error("Invalid interoperability fixture property.");
    values[trimmed.slice(0, separator)] = trimmed.slice(separator + 1);
  }
  return values;
}

function hex(bytes) {
  return Buffer.from(bytes).toString("hex");
}

const [mode, fixturePath, outputDirectory] = process.argv.slice(2);
if (!["prepare", "verify-java"].includes(mode) || !fixturePath || !outputDirectory) {
  throw new Error("Usage: node p256-interoperability.test.js <prepare|verify-java> <fixture.properties> <output-directory>");
}

const fixture = readProperties(fixturePath);
const payload = Buffer.from(fixture.payloadBase64, "base64");
const nonce = Buffer.from(fixture.nonceHex, "hex");
const digest = new Uint8Array(await webcrypto.subtle.digest("SHA-256", payload));
const transcriptFields = {
  ownerUid: fixture.ownerUid,
  controllerId: fixture.controllerId,
  targetDeviceId: fixture.targetDeviceId,
  sessionId: fixture.sessionId,
  operationId: fixture.operationId,
  capability: fixture.capability,
  operation: fixture.operation,
  sequence: Number(fixture.sequence),
  issuedAt: Number(fixture.issuedAtMillis),
  expiresAt: Number(fixture.expiresAtMillis)
};
const transcript = encodeRemoteCommandTranscript(transcriptFields, nonce, digest);
assert.equal(hex(transcript), fixture.transcriptHex, "browser transcript bytes must match the pinned Java fixture");

const privateKey = await webcrypto.subtle.importKey(
  "pkcs8",
  Buffer.from(fixture.privateKeyPkcs8Base64, "base64"),
  { name: "ECDSA", namedCurve: "P-256" },
  false,
  ["sign"]
);
const publicKey = await webcrypto.subtle.importKey(
  "spki",
  Buffer.from(fixture.publicKeySpkiBase64, "base64"),
  { name: "ECDSA", namedCurve: "P-256" },
  true,
  ["verify"]
);
assert.equal(privateKey.extractable, false, "test controller private key import must be non-exportable");
assert.equal(publicKey.extractable, true, "P-256 public key may be imported for verification");

mkdirSync(outputDirectory, { recursive: true });
if (mode === "prepare") {
  const browserSignature = new Uint8Array(await webcrypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    privateKey,
    transcript
  ));
  assert.equal(browserSignature.length, 64, "WebCrypto signature must be raw 64-byte P1363 r||s");
  assert.equal(await webcrypto.subtle.verify(
    { name: "ECDSA", hash: "SHA-256" }, publicKey, browserSignature, transcript
  ), true, "browser verifies its own P1363 signature");
  writeFileSync(join(outputDirectory, "browser-signature.p1363"), browserSignature);
  console.log("P256InteropBrowserPrepare: exact transcript and 64-byte P1363 signature ready");
} else {
  const javaSignature = readFileSync(join(outputDirectory, "java-signature.p1363"));
  assert.equal(javaSignature.length, 64, "Java signature must be raw 64-byte P1363 r||s");
  assert.equal(await webcrypto.subtle.verify(
    { name: "ECDSA", hash: "SHA-256" }, publicKey, javaSignature, transcript
  ), true, "browser must verify Java's P1363 signature over the same transcript");
  const tampered = new Uint8Array(javaSignature);
  tampered[0] ^= 1;
  assert.equal(await webcrypto.subtle.verify(
    { name: "ECDSA", hash: "SHA-256" }, publicKey, tampered, transcript
  ), false, "browser rejects a tampered Java signature");
  console.log("P256InteropBrowserVerify: Java P1363 signature verified; tampering rejected");
}
