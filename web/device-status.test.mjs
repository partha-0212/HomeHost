import test from "node:test";
import assert from "node:assert/strict";
import {
  DEVICE_STALE_AFTER_MS,
  resolveDeviceState,
  capabilityLabel,
  callReadinessLabel
} from "./device-status.mjs";

const now = 1_800_000_000_000;

test("missing status is UNKNOWN, not ONLINE from inventory metadata", () => {
  assert.equal(resolveDeviceState(null, now).state, "UNKNOWN");
});

test("fresh online heartbeat is ONLINE", () => {
  assert.equal(resolveDeviceState({ status: "online", lastSeen: now - 30_000 }, now).state, "ONLINE");
});

test("online heartbeat older than the host freshness window is STALE", () => {
  assert.equal(
    resolveDeviceState({ status: "online", lastSeen: now - DEVICE_STALE_AFTER_MS - 1 }, now).state,
    "STALE"
  );
});

test("explicit offline host state remains OFFLINE", () => {
  assert.equal(resolveDeviceState({ status: "offline", lastSeen: now - 5_000_000 }, now).state, "OFFLINE");
});

test("fresh starting/connecting states remain distinct from ONLINE", () => {
  assert.equal(resolveDeviceState({ status: "starting", lastSeen: now - 1_000 }, now).state, "CONNECTING");
});

test("unrecognised status and invalid/future heartbeats are UNKNOWN", () => {
  assert.equal(resolveDeviceState({ status: "maybe", lastSeen: now }, now).state, "UNKNOWN");
  assert.equal(resolveDeviceState({ status: "online", lastSeen: 0 }, now).state, "UNKNOWN");
  assert.equal(resolveDeviceState({ status: "online", lastSeen: now + 120_000 }, now).state, "UNKNOWN");
});

test("permission and call readiness never default missing telemetry to granted", () => {
  assert.equal(capabilityLabel({}, "cameraPermission"), "Unknown");
  assert.equal(capabilityLabel({ cameraPermission: false }, "cameraPermission"), "Not granted");
  assert.equal(capabilityLabel({ cameraPermission: true }, "cameraPermission"), "Granted");
  assert.equal(callReadinessLabel({ callStandbyEnabled: true, cameraPermission: true }), "Unknown");
  assert.equal(callReadinessLabel({
    callStandbyEnabled: true, cameraPermission: true, microphonePermission: true
  }), "Ready");
  assert.equal(callReadinessLabel({
    callStandbyEnabled: true, cameraPermission: false, microphonePermission: true
  }), "Not ready");
});
