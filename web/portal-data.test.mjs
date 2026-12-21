import test from "node:test";
import assert from "node:assert/strict";
import {
  boundedText,
  normaliseIceServers,
  normaliseDeviceEntries,
  normaliseTurnStatus,
  normaliseFileItems,
  normaliseNotesResponse,
  normaliseNotificationItems,
  parsePortalMessage,
  normaliseNoteText
} from "./portal-data.mjs";

const now = 1_800_000_000_000;

test("device selection is based on enrolled inventory, never telemetry-only records", () => {
  const entries = normaliseDeviceEntries(
    {
      phone_A: { name: "  Main phone " },
      phone_B: null,
      phone_C: { name: { injected: true } },
      "bad/id": { name: "invalid path key" }
    },
    {
      phone_A: { status: "online", lastSeen: now - 1000 },
      phone_B: { status: "online", lastSeen: now - 1000 },
      phone_C: { status: "online", lastSeen: now - 1000 },
      phone_D: { status: "online", lastSeen: now - 1000 }
    },
    now
  );
  assert.equal(entries.length, 1);
  assert.equal(entries[0].deviceId, "phone_A");
  assert.equal(entries[0].deviceName, "Main phone");
  assert.equal(entries[0].health.state, "ONLINE");
});

test("malformed inventory and telemetry do not become enrolled or live devices", () => {
  assert.deepEqual(normaliseDeviceEntries([], { phone: { status: "online", lastSeen: now } }, now), []);
  const [entry] = normaliseDeviceEntries({ phone: {} }, { phone: [] }, now);
  assert.equal(entry.health.state, "UNKNOWN");
  assert.equal(entry.deviceName, "Android device");
});

test("TURN status does not coerce strings into a granted/enabled state", () => {
  assert.deepEqual(normaliseTurnStatus({
    enabled: "false", monthEgressBytes: "900", capBytes: -3, status: { message: "unexpected" }
  }), {
    enabled: null, usedBytes: null, capBytes: 250_000_000_000,
    status: "", usageVerified: false
  });
  assert.equal(normaliseTurnStatus({ enabled: true, monthEgressBytes: 1200 }).enabled, true);
});

test("file records require bounded display-safe name/path and typed directory state", () => {
  assert.deepEqual(normaliseFileItems([
    { name: "notes.txt", path: "Documents/notes.txt", directory: false, size: 12, mimeType: "text/plain" },
    { name: { html: "<img>" }, path: "bad", directory: false, size: 1 },
    { name: "missing-path", directory: true },
    { name: "Folder", path: "Folder", directory: true, size: -1 },
    { name: "Too large", path: "Too large", directory: false, size: 9e20 }
  ]), [
    { name: "notes.txt", path: "Documents/notes.txt", directory: false, size: 12, mimeType: "text/plain" },
    { name: "Folder", path: "Folder", directory: true, size: null, mimeType: "application/octet-stream" },
    { name: "Too large", path: "Too large", directory: false, size: null, mimeType: "application/octet-stream" }
  ]);
  assert.equal(normaliseFileItems(new Array(501).fill({ name: "x", path: "x", directory: true })).length, 500);
});

test("notes and notification records reject malformed entries and cap untrusted text", () => {
  const notes = normaliseNotesResponse({
    availability: "current",
    detail: "Readable",
    sourceCount: 1,
    items: [{ id: "n1", title: "Title", sizeBytes: 12, modifiedAt: now }, { id: {}, title: "bad" }]
  });
  assert.equal(notes.availability, "CURRENT");
  assert.equal(notes.items.length, 1);
  assert.equal(notes.items[0].sizeBytes, 12);
  assert.equal(notes.items[0].modifiedAt, now);

  const notifications = normaliseNotificationItems([
    { title: "Alert", postedAt: now, messages: [{ sender: "Alice", text: "Hello" }, "<script>bad</script>"] },
    null
  ]);
  assert.equal(notifications.length, 1);
  assert.deepEqual(notifications[0].messages, [{ sender: "Alice", text: "Hello" }]);
});

test("message parsing rejects oversized, primitive and malformed JSON payloads", () => {
  assert.equal(parsePortalMessage("{"), null);
  assert.equal(parsePortalMessage('"text"'), null);
  assert.equal(parsePortalMessage('{"type":"listResult"}', 5), null);
  assert.deepEqual(parsePortalMessage('{"type":"listResult"}'), { type: "listResult" });
});

test("display text and note content remove control characters and enforce length limits", () => {
  assert.equal(boundedText("  safe\u0000 text  ", 20), "safe text");
  assert.equal(boundedText({ value: "no" }, 20, "fallback"), "fallback");
  assert.equal(normaliseNoteText("x".repeat(1_000_005)).length, 1_000_000);
});

test("ICE server parsing drops malformed entries and never enables TURN without credentials", () => {
  assert.deepEqual(normaliseIceServers([
    null,
    { urls: "turn:relay.example:3478" },
    { urls: ["stun:stun.example:3478", "turns:relay.example:5349"] },
    { urls: "turns:secure.example:5349", username: "u", credential: "p" }
  ]), [
    { urls: "stun:stun.example:3478" },
    { urls: "turns:secure.example:5349", username: "u", credential: "p" }
  ]);
  assert.deepEqual(normaliseIceServers([{ urls: "turn:relay.example:3478" }]), [
    { urls: "stun:stun.cloudflare.com:3478" }
  ]);
});
