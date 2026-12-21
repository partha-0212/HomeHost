import { strict as assert } from "node:assert";
import { readFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

import {
  REMOTE_COMMAND_CONTRACT,
  REMOTE_COMMAND_CAPABILITIES,
  REMOTE_COMMAND_OPERATIONS
} from "./signed-command.js";
import { TURN_WORKER_CONTRACT } from "./turn-credentials.js";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");

async function readText(path) {
  return readFile(resolve(root, path), "utf8");
}

function parseProperties(source) {
  const values = new Map();
  for (const [index, rawLine] of source.split(/\r?\n/).entries()) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#") || line.startsWith("!")) continue;
    const separator = line.indexOf("=");
    assert.ok(separator > 0, "invalid property line " + (index + 1));
    const key = line.slice(0, separator).trim();
    const value = line.slice(separator + 1).trim();
    assert.ok(!values.has(key), "duplicate contract key: " + key);
    values.set(key, value);
  }
  return values;
}

function required(properties, key) {
  assert.ok(properties.has(key), "missing protocol contract key: " + key);
  return properties.get(key);
}

function number(properties, key) {
  const value = Number(required(properties, key));
  assert.ok(Number.isSafeInteger(value), "contract value must be a safe integer: " + key);
  return value;
}

function list(properties, key) {
  return required(properties, key).split(",");
}

function enumFromCatalogueId(id) {
  return id.split(".").map((part) => part.toUpperCase()).join("_");
}

function enumOperations(operations) {
  return operations.map((operation) => operation.toUpperCase());
}

function workerNumericConstant(source, name) {
  const expression = new RegExp("^const\\s+" + name + "\\s*=\\s*([0-9_]+)\\s*;", "m");
  const match = expression.exec(source);
  assert.ok(match, "Worker constant not found: " + name);
  return Number(match[1].replaceAll("_", ""));
}

const properties = parseProperties(await readText("shared/protocol-v1-contract.properties"));
const catalogue = JSON.parse(await readText("shared/capabilities.json"));
const workerSource = await readText("cloudflare/worker/src/index.ts");
const javaEnvelope = await readText("android/RemoteCommandEnvelope.java");
const javaTurnClient = await readText("android/WorkerTurnClient.java");

// Browser command signer, Java receiver and their signed bytes must expose one protocol.
const commandContract = {
  version: number(properties, "protocol.version"),
  domain: required(properties, "command.domain"),
  maxPayloadBytes: number(properties, "command.maxPayloadBytes"),
  maxLifetimeMs: number(properties, "command.maxLifetimeMs"),
  maxStringBytes: number(properties, "command.maxStringBytes"),
  maxSafeInteger: number(properties, "command.maxSafeInteger"),
  nonceBytes: number(properties, "command.nonceBytes"),
  signatureBytes: number(properties, "command.signatureBytes")
};
assert.deepEqual(REMOTE_COMMAND_CONTRACT, commandContract,
  "browser signer metadata must exactly match protocol-v1 fixture");
assert.deepEqual(REMOTE_COMMAND_CAPABILITIES, list(properties, "command.capabilityEnums"),
  "browser capability allow-list must match protocol-v1 fixture");
assert.deepEqual(REMOTE_COMMAND_OPERATIONS, list(properties, "command.operationEnums"),
  "browser operation allow-list must match protocol-v1 fixture");

assert.match(javaEnvelope, /MAX_SAFE_INTEGER\s*=\s*9_007_199_254_740_991L/,
  "Java must reject values JavaScript Number cannot represent exactly");
assert.match(javaEnvelope, /MAX_STRING_BYTES\s*=\s*256/,
  "Java string encoder must use the fixture's UTF-8 string bound");
assert.match(javaEnvelope, /MAX_PAYLOAD_BYTES\s*=\s*64 \* 1024/,
  "Java payload limit must match the signed command contract");
assert.match(javaEnvelope, /MAX_COMMAND_LIFETIME_MS\s*=\s*120_000L/,
  "Java command lifetime must match the signed command contract");

// The lowercase capability catalogue is the canonical product vocabulary.
// This verifies complete, one-to-one mapping to Java/JS enum names and operation sets.
const catalogueEntries = Object.entries(catalogue.capabilities || {});
const expectedCapabilityEnums = catalogueEntries.map(([id]) => enumFromCatalogueId(id)).sort();
assert.deepEqual([...REMOTE_COMMAND_CAPABILITIES].sort(), expectedCapabilityEnums,
  "all and only catalogue capabilities are exposed to the browser signer");
assert.equal(REMOTE_COMMAND_CAPABILITIES.length, catalogueEntries.length,
  "capability IDs must not map to duplicates");

for (const [id, definition] of catalogueEntries) {
  const enumName = enumFromCatalogueId(id);
  assert.equal(required(properties, "capability." + enumName + ".id"), id,
    enumName + " maps to the canonical catalogue ID");
  assert.deepEqual(list(properties, "capability." + enumName + ".operations"),
    enumOperations(definition.operations || []),
    enumName + " maps to exactly the catalogue operations");
}
const mappedKeys = [...properties.keys()].filter((key) => key.startsWith("capability.") && key.endsWith(".id"));
assert.equal(mappedKeys.length, catalogueEntries.length,
  "fixture contains one mapping for every catalogue capability");

// Browser TURN adapter, Android adapter and Worker use one HTTPS/bodyless/TTL/budget schema.
const turnContract = {
  method: required(properties, "turn.method"),
  path: required(properties, "turn.path"),
  requestBodyBytes: number(properties, "turn.requestBodyBytes"),
  ttlSeconds: number(properties, "turn.ttlSeconds"),
  expiryClockSkewMs: number(properties, "turn.expiryClockSkewMs"),
  issuanceStopBytes: number(properties, "turn.issuanceStopBytes"),
  maxResponseBytes: number(properties, "turn.maxResponseBytes"),
  maxIceServers: number(properties, "turn.maxIceServers"),
  maxUrlsPerServer: number(properties, "turn.maxUrlsPerServer"),
  maxIceUrlChars: number(properties, "turn.maxIceUrlChars"),
  maxCredentialFieldChars: number(properties, "turn.maxCredentialFieldChars"),
  successStatus: number(properties, "turn.successStatus"),
  preflightStatus: number(properties, "turn.preflightStatus"),
  relayProvider: required(properties, "turn.relayProvider"),
  requiredSuccessFields: list(properties, "turn.requiredSuccessFields"),
  errorCodes: list(properties, "turn.errorCodes"),
  errorStatus: Object.fromEntries(list(properties, "turn.errorCodes").map((code) =>
    [code, number(properties, "turn.errorStatus." + code)]))
};
assert.deepEqual(TURN_WORKER_CONTRACT, turnContract,
  "browser TURN adapter metadata must exactly match protocol-v1 fixture");

assert.equal(workerNumericConstant(workerSource, "CREDENTIAL_TTL_SECONDS"), turnContract.ttlSeconds);
assert.equal(workerNumericConstant(workerSource, "STOP_ISSUING_AT_BYTES"), turnContract.issuanceStopBytes);
assert.equal(workerNumericConstant(workerSource, "MAX_RESPONSE_BYTES"), turnContract.maxResponseBytes);
assert.equal(workerNumericConstant(workerSource, "MAX_ICE_SERVERS"), turnContract.maxIceServers);
assert.equal(workerNumericConstant(workerSource, "MAX_URLS_PER_SERVER"), turnContract.maxUrlsPerServer);
assert.equal(workerNumericConstant(workerSource, "MAX_ICE_URL_CHARS"), turnContract.maxIceUrlChars);
assert.equal(workerNumericConstant(workerSource, "MAX_CREDENTIAL_FIELD_CHARS"), turnContract.maxCredentialFieldChars);
assert.ok(workerSource.includes('url.pathname !== "' + turnContract.path + '"'),
  "Worker route must match the contract fixture");
assert.ok(workerSource.includes('"provider": "cloudflare-realtime-turn"')
  || workerSource.includes('provider: "cloudflare-realtime-turn"'),
  "Worker response must use the pinned provider name");
assert.ok(javaTurnClient.includes("status != TurnWorkerContract.SUCCESS_STATUS")
  && javaTurnClient.includes("TurnWorkerContract.expectedErrorStatus(code)")
  && javaTurnClient.includes("TurnWorkerContract.TTL_SECONDS")
  && javaTurnClient.includes("TurnWorkerContract.ISSUANCE_STOP_BYTES")
  && javaTurnClient.includes("TurnWorkerContract.MAX_RESPONSE_BYTES"),
  "native TURN client must consume shared Java HTTP/status/response constants");

for (const field of turnContract.requiredSuccessFields) {
  assert.ok(workerSource.includes(field + ":"),
    "Worker success payload must retain required field " + field);
}
for (const code of turnContract.errorCodes) {
  const status = turnContract.errorStatus[code];
  const index = workerSource.indexOf('error: "' + code + '"');
  assert.ok(index >= 0, "Worker implementation must retain the documented error code " + code);
  assert.ok(workerSource.slice(index, index + 450).includes(status + ", headers)"),
    "Worker status must match the protocol fixture for " + code);
}

console.log("protocol-contract: shared capability catalog, Java/JS command limits and browser/Android/Worker TURN contract passed.");
