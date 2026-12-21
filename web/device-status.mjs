export const DEVICE_STALE_AFTER_MS = 90_000;
const FUTURE_CLOCK_TOLERANCE_MS = 60_000;

/**
 * Resolve transport reachability only from the host's measured deviceStatus
 * record. The older devices inventory is metadata, not proof of liveness.
 */
export function resolveDeviceState(record, now = Date.now()) {
  if (!record || typeof record !== "object") {
    return { state: "UNKNOWN", lastSeen: null, detail: "No live status report." };
  }

  const lastSeen = Number(record.lastSeen);
  const rawStatus = String(record.status || "").trim().toLowerCase();
  if (!Number.isFinite(lastSeen) || lastSeen <= 0 || lastSeen > now + FUTURE_CLOCK_TOLERANCE_MS) {
    return { state: "UNKNOWN", lastSeen: null, detail: "Heartbeat timestamp is unavailable or invalid." };
  }

  if (rawStatus === "offline") {
    return { state: "OFFLINE", lastSeen, detail: "The host reports that this device is offline." };
  }

  const age = Math.max(0, now - lastSeen);
  if (age > DEVICE_STALE_AFTER_MS) {
    return { state: "STALE", lastSeen, detail: "Last heartbeat is older than 90 seconds; reachability is unconfirmed." };
  }

  if (rawStatus === "online") {
    return { state: "ONLINE", lastSeen, detail: "Recent host heartbeat received." };
  }

  if (rawStatus === "connecting" || rawStatus === "starting") {
    return { state: "CONNECTING", lastSeen, detail: "The host is starting or connecting." };
  }

  return { state: "UNKNOWN", lastSeen, detail: "The host has not reported a recognised state." };
}

export function capabilityLabel(record, field) {
  const value = record && record[field];
  if (typeof value !== "boolean") return "Unknown";
  return value ? "Granted" : "Not granted";
}

export function callReadinessLabel(record) {
  if (!record || typeof record !== "object") return "Unknown";
  const values = [record.callStandbyEnabled, record.cameraPermission, record.microphonePermission];
  if (values.some(value => value === false)) return "Not ready";
  if (values.every(value => value === true)) return "Ready";
  return "Unknown";
}
