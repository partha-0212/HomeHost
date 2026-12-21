import { resolveDeviceState } from "./device-status.mjs";

const MAX_DEVICE_NAME = 96;
const MAX_FILE_NAME = 255;
const MAX_FILE_PATH = 4096;
const MAX_MIME_TYPE = 128;
const MAX_NOTE_ID = 256;
const MAX_NOTE_TEXT = 1_000_000;
const MAX_NOTIFICATION_TEXT = 4000;

export function isRecord(value) {
  if (!value || typeof value !== "object" || Array.isArray(value)) return false;
  const prototype = Object.getPrototypeOf(value);
  return prototype === Object.prototype || prototype === null;
}

export function boundedText(value, maximum = 512, fallback = "") {
  if (typeof value !== "string") return fallback;
  const clean = value.replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/g, "").trim();
  if (!clean) return fallback;
  return clean.length > maximum ? clean.slice(0, maximum - 1) + "…" : clean;
}

export function finiteNonNegative(value) {
  return typeof value === "number" && Number.isFinite(value) && value >= 0
    ? value : null;
}

export function normaliseDeviceEntries(inventory, telemetry, now = Date.now()) {
  if (!isRecord(inventory)) return [];
  const live = isRecord(telemetry) ? telemetry : {};
  return Object.entries(inventory)
    .filter(([deviceId, metadata]) => isValidKey(deviceId) && isRecord(metadata)
      && (!Object.prototype.hasOwnProperty.call(metadata, "name") || typeof metadata.name === "string"))
    .map(([deviceId, metadata]) => {
      const status = isRecord(live[deviceId]) ? live[deviceId] : null;
      const model = [status?.manufacturer, status?.model]
        .map(value => boundedText(value, 48))
        .filter(Boolean)
        .join(" ");
      const name = boundedText(metadata.name, MAX_DEVICE_NAME)
        || boundedText(status?.name, MAX_DEVICE_NAME)
        || boundedText(model, MAX_DEVICE_NAME)
        || "Android device";
      return {
        deviceId,
        metadata,
        telemetry: status,
        deviceName: name,
        health: resolveDeviceState(status, now)
      };
    })
    .sort((a, b) => a.deviceId.localeCompare(b.deviceId));
}

export function normaliseIceServers(value) {
  const list = Array.isArray(value) ? value : (isRecord(value) ? Object.values(value) : []);
  const servers = list.flatMap(server => {
    if (!isRecord(server)) return [];
    const supplied = Array.isArray(server.urls) ? server.urls : [server.urls];
    const urls = supplied.map(url => boundedText(url, 512))
      .filter(url => /^(stun|stuns|turn|turns):/i.test(url));
    if (!urls.length) return [];

    const username = boundedText(server.username, 1024);
    const credential = boundedText(server.credential, 1024);
    const stunUrls = urls.filter(url => /^stuns?:/i.test(url));
    const turnUrls = urls.filter(url => /^turns?:/i.test(url));
    const usableUrls = turnUrls.length && (!username || !credential)
      ? stunUrls : urls;
    if (!usableUrls.length) return [];

    return [{
      urls: usableUrls.length === 1 ? usableUrls[0] : usableUrls,
      ...(turnUrls.length && username && credential ? { username, credential } : {})
    }];
  });
  return servers.length ? servers : [{ urls: "stun:stun.cloudflare.com:3478" }];
}

export function normaliseTurnStatus(value) {
  if (!isRecord(value)) return null;
  const usedBytes = finiteNonNegative(value.monthEgressBytes);
  const reportedCap = finiteNonNegative(value.capBytes);
  const capBytes = reportedCap !== null && reportedCap > 0 ? reportedCap : 250_000_000_000;
  return {
    enabled: typeof value.enabled === "boolean" ? value.enabled : null,
    usedBytes,
    capBytes,
    status: boundedText(value.status, 160),
    usageVerified: usedBytes !== null
  };
}

export function normaliseFileItems(value) {
  if (!Array.isArray(value)) return [];
  return value.slice(0, 500).flatMap(item => {
    if (!isRecord(item)) return [];
    const name = boundedText(item.name, MAX_FILE_NAME);
    const path = boundedText(item.path, MAX_FILE_PATH);
    if (!name || !path || typeof item.directory !== "boolean") return [];
    const reportedSize = finiteNonNegative(item.size);
    const size = reportedSize !== null && Number.isSafeInteger(reportedSize) ? reportedSize : null;
    return [{
      name,
      path,
      directory: item.directory,
      size,
      mimeType: boundedText(item.mimeType, MAX_MIME_TYPE, "application/octet-stream")
    }];
  });
}

export function normaliseNotesResponse(value) {
  if (!isRecord(value)) {
    return { availability: "UNKNOWN", detail: "", sourceCount: null, items: [] };
  }
  const allowed = new Set(["CURRENT", "DENIED", "UNAVAILABLE", "UNKNOWN"]);
  const reported = boundedText(value.availability, 24, "UNKNOWN").toUpperCase();
  const availability = allowed.has(reported) ? reported : "UNKNOWN";
  const sourceCount = Number.isSafeInteger(value.sourceCount) && value.sourceCount >= 0
    ? value.sourceCount : null;
  const items = Array.isArray(value.items) ? value.items.slice(0, 200).flatMap(note => {
    if (!isRecord(note)) return [];
    const id = boundedText(note.id, MAX_NOTE_ID);
    const title = boundedText(note.title, MAX_FILE_NAME, "Untitled note");
    if (!id) return [];
    return [{
      id,
      title,
      source: boundedText(note.source, 160, "Selected folder"),
      mimeType: boundedText(note.mimeType, MAX_MIME_TYPE, "text/plain"),
      sizeBytes: finiteNonNegative(note.sizeBytes),
      modifiedAt: finiteTimestamp(note.modifiedAt)
    }];
  }) : [];
  return {
    availability,
    detail: boundedText(value.detail, 500),
    sourceCount,
    items
  };
}

export function normaliseNotificationItems(value) {
  if (!Array.isArray(value)) return [];
  return value.slice(0, 100).flatMap(item => {
    if (!isRecord(item)) return [];
    const messages = Array.isArray(item.messages) ? item.messages.slice(0, 50).flatMap(message => {
      if (!isRecord(message)) return [];
      const sender = boundedText(message.sender, 160);
      const text = boundedText(message.text, MAX_NOTIFICATION_TEXT);
      return sender || text ? [{ sender, text }] : [];
    }) : [];
    return [{
      appName: boundedText(item.appName, 160),
      packageName: boundedText(item.packageName, 200),
      postedAt: finiteTimestamp(item.postedAt),
      conversationTitle: boundedText(item.conversationTitle, 255),
      title: boundedText(item.title, 255),
      text: boundedText(item.text, MAX_NOTIFICATION_TEXT),
      subText: boundedText(item.subText, 1000),
      messages
    }];
  });
}

export function parsePortalMessage(raw, maximumCharacters = 1_000_000) {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > maximumCharacters) return null;
  try {
    const value = JSON.parse(raw);
    return isRecord(value) ? value : null;
  } catch {
    return null;
  }
}

export function normaliseNoteText(value) {
  return boundedText(value, MAX_NOTE_TEXT);
}

function finiteTimestamp(value) {
  if (typeof value !== "number" || !Number.isSafeInteger(value) || value < 0 || value > 8_640_000_000_000_000) {
    return null;
  }
  return value;
}

function isValidKey(value) {
  return typeof value === "string" && value.length > 0 && value.trim() === value
    && !/[.#$\[\]\/\u0000-\u001f\u007f]/u.test(value)
    && new TextEncoder().encode(value).byteLength <= 768;
}
