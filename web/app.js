import { initializeApp } from "https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js";
import {
  getAuth, onAuthStateChanged, signInWithEmailAndPassword,
  createUserWithEmailAndPassword, signOut, setPersistence, browserSessionPersistence
} from "https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js";
import {
  getDatabase, ref, get, set, push, onValue, onChildAdded, remove, onDisconnect
} from "https://www.gstatic.com/firebasejs/13.5.1/firebase-database.js";
import { capabilityLabel, callReadinessLabel } from "./device-status.mjs";
import { firebaseUserPath, validateKey } from "./firebase-paths.mjs";
import { boundedText, finiteNonNegative, isRecord, normaliseDeviceEntries, normaliseFileItems, normaliseIceServers as normalisePortalIceServers, normaliseNotesResponse, normaliseNotificationItems, normaliseNoteText, normaliseTurnStatus, parsePortalMessage } from "./portal-data.mjs";
import { createSessionEpoch } from "./session-epoch.mjs";

const $ = (id) => document.getElementById(id);
const cfg = window.HOMEHOST_FIREBASE_CONFIG;
const secureBadge = $("secureBadge");
if (secureBadge) {
  const secureOrigin = window.isSecureContext && window.location.protocol === "https:";
  secureBadge.textContent = secureOrigin ? "HTTPS · SECURE" : "INSECURE LINK";
  secureBadge.classList.toggle("insecure", !secureOrigin);
}
const configReady = cfg && cfg.apiKey && !cfg.apiKey.startsWith("REPLACE_") && cfg.projectId && !cfg.projectId.startsWith("REPLACE_");
let auth = null;
let db = null;
let currentUser = null;
let peer = null;
let dataChannel = null;
let activeDevice = null;
let activeSessionRef = null;
let callPeer = null;
let callSessionRef = null;
let callMicStream = null;
let callSessionUnsubscribers = [];
let activeIceServers = [{ urls: "stun:stun.cloudflare.com:3478" }];
let currentPath = "";
let activeDownload = null;
let activeUpload = false;
let uploadReadyResolve = null;
let uploadReadyReject = null;
let uploadCompleteResolve = null;
let uploadCompleteReject = null;
let uploadAckBytes = 0;
let uploadAckWaiters = [];
let sessionUnsubscribers = [];
let deviceInventory = {};
let deviceTelemetry = {};
let deviceOverviewUnsubscribers = [];
let deviceFreshnessTimer = null;
let inventoryLoaded = false;
let telemetryLoaded = false;
let inventoryError = "";
let telemetryError = "";
let uploadBytesSent = 0;
let activeUploadSize = 0;
let activeUploadState = null;
let activeConnectAbort = null;
let transferHideTimer = null;
const remoteSessionEpoch = createSessionEpoch();
const callSessionEpoch = createSessionEpoch();

const supportsLargeSave = window.isSecureContext && typeof window.showSaveFilePicker === "function";
$("browserSupport").textContent = supportsLargeSave
  ? "Large-file streaming supported in this browser."
  : "Large-file downloads require a compatible Chromium browser (Chrome for Android 132+).";

function show(panelId) {
  for (const id of ["authPanel", "devicePanel", "remotePanel"]) $(id).classList.add("hidden");
  $(panelId).classList.remove("hidden");
}
function authError(message) { $("authError").textContent = message || ""; }
function withTimeout(promise, milliseconds, message) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(message)), milliseconds);
    promise.then(value => { clearTimeout(timer); resolve(value); }, error => { clearTimeout(timer); reject(error); });
  });
}

async function describeIceRoute(connection) {
  if (!connection || connection.connectionState !== "connected") return "Route resolving";
  try {
    const stats = await connection.getStats();
    let selected = null;
    for (const item of stats.values()) {
      if (item.type === "candidate-pair" && item.state === "succeeded" &&
          (item.selected === true || item.nominated === true)) {
        selected = item;
        if (item.selected === true) break;
      }
    }
    if (!selected) return "WebRTC · route active";
    const local = stats.get(selected.localCandidateId);
    const remote = stats.get(selected.remoteCandidateId);
    const relayed = (local && local.candidateType === "relay") || (remote && remote.candidateType === "relay");
    return relayed ? "Cloudflare TURN relay" : "Direct peer-to-peer";
  } catch {
    return "WebRTC · route active";
  }
}

function normaliseIceServers(value) {
  return normalisePortalIceServers(value);
}

function niceSize(value) {
  if (!Number.isFinite(value) || value < 0) return "Unknown size";
  const units = ["B", "KB", "MB", "GB", "TB"];
  let n = value, i = 0;
  while (n >= 1024 && i < units.length - 1) { n /= 1024; i++; }
  return `${n.toFixed(i === 0 ? 0 : 1)} ${units[i]}`;
}
function setConnection(message, connected = false, transport = "") {
  $("connectionText").textContent = message;
  $("connectionDot").classList.toggle("online", connected);
  $("transport").textContent = transport;
}
function showTransfer(name, detail = "Preparing…") {
  if (transferHideTimer !== null) {
    clearTimeout(transferHideTimer);
    transferHideTimer = null;
  }
  $("transferPanel").classList.remove("hidden");
  $("transferName").textContent = boundedText(name, 255, "Transfer");
  $("transferPercent").textContent = "0%";
  $("progressFill").style.width = "0%";
  $("transferDetail").textContent = boundedText(detail, 500, "Preparing…");
}
function updateTransfer(done, total) {
  const pct = total > 0 ? Math.min(100, done / total * 100) : 0;
  $("transferPercent").textContent = `${pct.toFixed(1)}%`;
  $("progressFill").style.width = `${pct}%`;
  $("transferDetail").textContent = `${niceSize(done)} of ${niceSize(total)}`;
}
function hideTransfer() {
  if (transferHideTimer !== null) {
    clearTimeout(transferHideTimer);
    transferHideTimer = null;
  }
  $("transferPanel").classList.add("hidden");
}
function safeText(value) { return boundedText(value, 4000); }

async function collectClientInfo() {
  const info = {
    platform: navigator.userAgentData?.platform || navigator.platform || "",
    model: "",
    userAgent: navigator.userAgent || "",
    language: navigator.language || ""
  };
  // High-entropy model data is optional and may be withheld by the browser.
  // Missing model information stays blank; the UI must not guess a handset.
  if (navigator.userAgentData?.getHighEntropyValues) {
    try {
      const hints = await navigator.userAgentData.getHighEntropyValues(["model", "platformVersion"]);
      info.model = hints.model || "";
      if (!info.platform && hints.platform) info.platform = hints.platform;
    } catch { }
  }
  return info;
}

if (!configReady) {
  authError("Firebase is not configured yet. Complete the Firebase setup and edit web/firebase-config.js as described in START-HERE.md.");
  show("authPanel");
} else {
  const app = initializeApp(cfg);
  auth = getAuth(app);
  db = getDatabase(app);
}

$("signIn").addEventListener("click", async () => {
  authError("");
  if (!configReady) return;
  try {
    await setPersistence(auth, browserSessionPersistence);
    await signInWithEmailAndPassword(auth, $("email").value.trim(), $("password").value);
  } catch (e) { authError(e.message); }
});
$("createAccount").addEventListener("click", async () => {
  authError("");
  if (!configReady) return;
  try {
    await setPersistence(auth, browserSessionPersistence);
    await createUserWithEmailAndPassword(auth, $("email").value.trim(), $("password").value);
  } catch (e) { authError(e.message); }
});
$("signOut").addEventListener("click", async () => { await disconnectRemote(); await signOut(auth); });

if (auth) onAuthStateChanged(auth, async user => {
  const previousUid = currentUser?.uid || null;
  const nextUid = user?.uid || null;
  if (previousUid && previousUid !== nextUid) {
    await disconnectRemote();
  }
  currentUser = user;
  if (!user) {
    stopDeviceOverview();
    await disconnectRemote();
    show("authPanel");
    return;
  }
  $("password").value = "";
  loadDevices();
  show("devicePanel");
});

function stopDeviceOverview() {
  for (const off of deviceOverviewUnsubscribers.splice(0)) {
    try { off(); } catch { }
  }
  if (deviceFreshnessTimer !== null) {
    clearInterval(deviceFreshnessTimer);
    deviceFreshnessTimer = null;
  }
}

function loadDevices() {
  stopDeviceOverview();
  if (!currentUser || !db) return;

  deviceInventory = {};
  deviceTelemetry = {};
  inventoryLoaded = false;
  telemetryLoaded = false;
  inventoryError = "";
  telemetryError = "";
  $("deviceInfo").textContent = "Loading enrolled devices and live host status…";

  const uid = currentUser.uid;
  deviceOverviewUnsubscribers.push(onValue(
    ref(db, firebaseUserPath(uid, "devices")),
    snapshot => {
      if (currentUser?.uid !== uid) return;
      deviceInventory = isRecord(snapshot.val()) ? snapshot.val() : {};
      inventoryLoaded = true;
      renderDevices();
    },
    error => {
      if (currentUser?.uid !== uid) return;
      inventoryLoaded = true;
      inventoryError = boundedText(error?.message, 180, "Device inventory could not be read.");
      renderDevices();
    }
  ));
  deviceOverviewUnsubscribers.push(onValue(
    ref(db, firebaseUserPath(uid, "deviceStatus")),
    snapshot => {
      if (currentUser?.uid !== uid) return;
      deviceTelemetry = isRecord(snapshot.val()) ? snapshot.val() : {};
      telemetryLoaded = true;
      telemetryError = "";
      renderDevices();
    },
    error => {
      if (currentUser?.uid !== uid) return;
      telemetryLoaded = true;
      deviceTelemetry = {};
      telemetryError = boundedText(error?.message, 180, "Live status could not be read.");
      renderDevices();
    }
  ));

  // A stopped heartbeat must age into STALE even when Firebase sends no new event.
  deviceFreshnessTimer = setInterval(() => {
    if (!$("devicePanel").classList.contains("hidden")) renderDevices();
  }, 15_000);
}

function renderDevices() {
  const list = $("devices");
  list.replaceChildren();
  if (!inventoryLoaded || !telemetryLoaded) {
    $("deviceInfo").textContent = "Loading enrolled devices and live host status…";
    return;
  }

  const entries = normaliseDeviceEntries(deviceInventory, deviceTelemetry, Date.now());
  if (!entries.length) {
    $("deviceInfo").textContent = inventoryError
      ? "Device inventory unavailable: " + boundedText(inventoryError, 180)
      : "No enrolled HomeHost devices are registered yet. Open HomeHost on each Android phone and complete account setup.";
    if (telemetryError) $("deviceInfo").textContent += " Live status unavailable: " + boundedText(telemetryError, 180);
    return;
  }

  for (const entry of entries) {
    const { deviceId, telemetry, health, deviceName } = entry;
    const button = document.createElement("button");
    button.className = "device-card";
    button.disabled = health.state !== "ONLINE";
    button.title = health.detail;
    button.setAttribute("aria-label", deviceName + ", " + health.state);

    const left = document.createElement("div");
    left.className = "device-card-main";
    const name = document.createElement("div");
    name.className = "device-name";
    name.textContent = deviceName;

    const details = document.createElement("div");
    details.className = "device-sub";
    details.textContent = health.lastSeen
      ? "Last heartbeat " + new Date(health.lastSeen).toLocaleString()
      : "No verified live heartbeat";

    const capabilityRow = document.createElement("div");
    capabilityRow.className = "device-capabilities";
    const capabilities = [
      ["Storage", capabilityLabel(telemetry, "sharedStorageAccess")],
      ["Notifications", capabilityLabel(telemetry, "notificationAccess")],
      ["Camera", capabilityLabel(telemetry, "cameraPermission")],
      ["Calls", callReadinessLabel(telemetry)]
    ];
    for (const [label, value] of capabilities) {
      const chip = document.createElement("span");
      chip.className = "device-capability";
      chip.textContent = label + ": " + value;
      capabilityRow.append(chip);
    }
    left.append(name, details, capabilityRow);

    const status = document.createElement("span");
    status.className = "device-status " + health.state.toLowerCase();
    status.textContent = health.state === "ONLINE" ? "ONLINE · SELECT" : health.state;
    button.append(left, status);
    button.addEventListener("click", () => connectDevice(deviceId, deviceName));
    list.append(button);
  }

  $("deviceInfo").textContent = entries.length + " enrolled device" + (entries.length === 1 ? "" : "s")
    + " · only a recent measured host heartbeat is selectable. Switching targets closes the previous session first.";
  if (inventoryError) $("deviceInfo").textContent += " Inventory warning: " + boundedText(inventoryError, 180);
  if (telemetryError) $("deviceInfo").textContent += " Live status unavailable: " + boundedText(telemetryError, 180)
    + "; devices without a measured status remain UNKNOWN.";
}

async function readDeviceIceServers(uid, deviceId) {
  const snapshot = await get(ref(db, firebaseUserPath(uid, "devices", deviceId, "iceServers")));
  return normaliseIceServers(snapshot.exists() ? snapshot.val() : null);
}

function waitForTurnCheck(uid, deviceId, timeoutMs = 65000, signal) {
  // The host may publish STUN-only servers while its relay check is running.
  // Abort the wait immediately when the selected target or account changes.
  const statusRef = ref(db, firebaseUserPath(uid, "devices", deviceId, "turnStatus"));
  return new Promise((resolve, reject) => {
    let finished = false;
    let off = () => {};
    const finish = async () => {
      if (finished) return;
      finished = true;
      clearTimeout(timer);
      off();
      signal?.removeEventListener("abort", abort);
      try { resolve(await readDeviceIceServers(uid, deviceId)); }
      catch { resolve([{ urls: "stun:stun.cloudflare.com:3478" }]); }
    };
    const abort = () => {
      if (finished) return;
      finished = true;
      clearTimeout(timer);
      off();
      signal?.removeEventListener("abort", abort);
      const error = new Error("The selected device session changed.");
      error.name = "AbortError";
      reject(error);
    };
    const timer = setTimeout(finish, timeoutMs);
    const stopListening = onValue(statusRef, snapshot => {
      if (signal?.aborted) { abort(); return; }
      if (!snapshot.exists()) return;
      const status = boundedText(snapshot.child("status").val(), 80).toLowerCase();
      if (status && !status.includes("being checked")) finish();
    }, () => finish());
    off = stopListening;
    signal?.addEventListener("abort", abort, { once: true });
    if (finished) off();
    if (signal?.aborted) abort();
  });
}

async function connectDevice(deviceId, name) {
  const targetId = validateKey(deviceId, "HomeHost device ID");
  const generation = remoteSessionEpoch.next();
  await teardownRemoteResources();
  const user = currentUser;
  const uid = user?.uid;
  if (!uid || !remoteSessionEpoch.isCurrent(generation)) return;

  const deviceName = boundedText(name, 96, "Android device");
  const controller = new AbortController();
  activeConnectAbort = controller;
  activeDevice = targetId;
  currentPath = "";
  $("deviceTitle").textContent = deviceName;
  show("remotePanel");
  setConnection("Negotiating a peer-to-peer connection…", false, "ICE checking");

  const isCurrent = () => remoteSessionEpoch.isCurrent(generation)
    && currentUser?.uid === uid && activeDevice === targetId;
  let createdSessionRef = null;

  try {
    activeIceServers = await waitForTurnCheck(uid, targetId, 65000, controller.signal);
    if (!isCurrent()) return;

    sessionUnsubscribers.push(onValue(
      ref(db, firebaseUserPath(uid, "devices", targetId, "iceServers")),
      snapshot => {
        if (!isCurrent()) return;
        activeIceServers = normaliseIceServers(snapshot.exists() ? snapshot.val() : null);
        const configuration = { iceServers: activeIceServers, iceTransportPolicy: "all" };
        try { if (peer) peer.setConfiguration(configuration); } catch (error) { console.warn("Could not update file connection ICE servers", error); }
        try { if (callPeer) callPeer.setConfiguration(configuration); } catch (error) { console.warn("Could not update call ICE servers", error); }
      },
      error => {
        if (isCurrent()) $("relayBudget").textContent = "ICE configuration unavailable: " + boundedText(error?.message, 180, "read failed");
      }
    ));
    sessionUnsubscribers.push(onValue(
      ref(db, firebaseUserPath(uid, "devices", targetId, "turnStatus")),
      snapshot => {
        if (!isCurrent()) return;
        const status = normaliseTurnStatus(snapshot.val());
        const line = $("relayBudget");
        if (!status) { line.textContent = "TURN relay budget: no verified report."; return; }
        const usageText = status.usageVerified
          ? (status.usedBytes / 1e9).toFixed(2) + " / " + (status.capBytes / 1e9).toFixed(0) + " GB this UTC month"
          : "usage not verified";
        const enabledText = status.enabled === true ? "TURN fallback enabled"
          : status.enabled === false ? "TURN fallback disabled" : "TURN state unknown";
        line.textContent = enabledText + " · " + usageText + (status.status ? " · " + status.status : "");
      },
      error => {
        if (isCurrent()) $("relayBudget").textContent = "TURN status unavailable: " + boundedText(error?.message, 180, "read failed");
      }
    ));
    sessionUnsubscribers.push(onValue(
      ref(db, firebaseUserPath(uid, "devices", targetId, "callStandbyEnabled")),
      snapshot => {
        if (!isCurrent()) return;
        const reported = snapshot.val();
        const ready = reported === true;
        $("callIndicator").textContent = ready ? "CALLS READY" : reported === false ? "CALL STANDBY OFF" : "CALL STATE UNKNOWN";
        $("callIndicator").classList.toggle("offline", !ready);
        if (!callPeer) {
          $("callStatus").textContent = ready
            ? "Device call standby is enabled. You can start a call."
            : reported === false
              ? "Call standby is off on this device. Enable it locally before starting a call."
              : "The device has not reported call-standby readiness.";
        }
      },
      error => {
        if (isCurrent()) {
          $("callIndicator").textContent = "CALL STATE UNKNOWN";
          $("callIndicator").classList.add("offline");
          $("callStatus").textContent = "Call readiness unavailable: " + boundedText(error?.message, 180, "read failed");
        }
      }
    ));

    const base = firebaseUserPath(uid, "devices", targetId, "sessions");
    const sessionId = crypto.randomUUID().replaceAll("-", "");
    createdSessionRef = ref(db, base + "/" + sessionId);
    activeSessionRef = createdSessionRef;
    await onDisconnect(createdSessionRef).remove();
    if (!isCurrent()) {
      try { await remove(createdSessionRef); } catch { }
      if (activeSessionRef === createdSessionRef) activeSessionRef = null;
      return;
    }

    const connection = new RTCPeerConnection({ iceServers: activeIceServers, iceTransportPolicy: "all" });
    peer = connection;
    const channel = connection.createDataChannel("homehost-file-v1", { ordered: true });
    dataChannel = channel;
    channel.binaryType = "arraybuffer";
    channel.bufferedAmountLowThreshold = 256 * 1024;
    channel.onopen = () => {
      if (!isCurrent() || peer !== connection || dataChannel !== channel) return;
      setConnection("Connected", true, "WebRTC route resolving");
      requestList("");
      loadNotes();
    };
    channel.onclose = () => {
      if (!isCurrent() || dataChannel !== channel) return;
      setConnection("Connection closed", false, "Disconnected");
      rejectPendingTransfers(new Error("The device connection closed."));
    };
    channel.onerror = () => {
      if (isCurrent() && dataChannel === channel) setConnection("Data channel error", false, "Connection issue");
    };
    channel.onmessage = event => handleDataMessage(event, channel, generation, uid, targetId);

    connection.oniceconnectionstatechange = () => {
      if (!isCurrent() || peer !== connection) return;
      const state = connection.iceConnectionState;
      if (state === "connected" || state === "completed") {
        describeIceRoute(connection).then(route => {
          if (isCurrent() && peer === connection) setConnection("Connected", true, route);
        });
      } else if (state === "failed" || state === "disconnected") {
        setConnection("Connection " + state, false, "No working ICE route");
      }
    };

    const hostCandidatesRef = ref(db, base + "/" + sessionId + "/hostCandidates");
    const answerRef = ref(db, base + "/" + sessionId + "/answer");
    const pendingHostCandidates = [];
    sessionUnsubscribers.push(onChildAdded(hostCandidatesRef, async candidateSnap => {
      if (!isCurrent() || peer !== connection || !candidateSnap.exists()) return;
      const value = candidateSnap.val();
      if (!isRecord(value)) return;
      try {
        const candidate = new RTCIceCandidate(value);
        if (!connection.remoteDescription) { pendingHostCandidates.push(candidate); return; }
        await connection.addIceCandidate(candidate);
      } catch (error) {
        if (isCurrent()) console.warn("ICE candidate rejected", error);
      }
    }));
    sessionUnsubscribers.push(onValue(answerRef, async answerSnap => {
      if (!isCurrent() || peer !== connection || !answerSnap.exists() || connection.currentRemoteDescription) return;
      const answer = answerSnap.val();
      if (!isRecord(answer) || answer.type !== "answer" || typeof answer.sdp !== "string" || answer.sdp.length > 65536) {
        setConnection("Device returned an invalid WebRTC answer", false, "Signalling error");
        return;
      }
      try {
        await connection.setRemoteDescription(new RTCSessionDescription(answer));
        if (!isCurrent() || peer !== connection) return;
        for (const candidate of pendingHostCandidates.splice(0)) {
          if (!isCurrent() || peer !== connection) return;
          await connection.addIceCandidate(candidate);
        }
      } catch (error) {
        if (isCurrent()) setConnection("Could not accept device answer: " + boundedText(error?.message, 180, "invalid answer"), false, "Signalling error");
      }
    }));

    let sessionReady = false;
    const pendingCandidates = [];
    connection.onicecandidate = async event => {
      if (!isCurrent() || peer !== connection || !event.candidate) return;
      const candidate = event.candidate.toJSON();
      if (!sessionReady) { pendingCandidates.push(candidate); return; }
      try { await push(ref(db, base + "/" + sessionId + "/browserCandidates"), candidate); }
      catch (error) {
        if (isCurrent()) setConnection("Could not publish ICE candidate: " + boundedText(error?.message, 180, "signalling failed"), false, "Signalling error");
      }
    };

    const offer = await connection.createOffer();
    if (!isCurrent() || peer !== connection) return;
    await connection.setLocalDescription(offer);
    if (!isCurrent() || peer !== connection) return;
    const clientInfo = await collectClientInfo();
    if (!isCurrent() || peer !== connection) return;
    await set(createdSessionRef, {
      createdAt: Date.now(),
      status: "waiting",
      clientInfo,
      offer: { type: connection.localDescription.type, sdp: connection.localDescription.sdp }
    });
    if (!isCurrent() || peer !== connection) return;
    sessionReady = true;
    for (const candidate of pendingCandidates) {
      if (!isCurrent() || peer !== connection) return;
      await push(ref(db, base + "/" + sessionId + "/browserCandidates"), candidate);
    }
  } catch (error) {
    if (createdSessionRef) {
      if (activeSessionRef === createdSessionRef) activeSessionRef = null;
      try { await remove(createdSessionRef); } catch { }
    }
    if (isCurrent()) {
      for (const off of sessionUnsubscribers.splice(0)) { try { off(); } catch { } }
      rejectPendingTransfers(new Error("The device connection could not be established."));
      if (dataChannel) { try { dataChannel.close(); } catch { } dataChannel = null; }
      if (peer) { try { peer.close(); } catch { } peer = null; }
      activeDevice = null;
      setConnection("Could not connect: " + boundedText(error?.message, 220, "Connection failed"), false, "Failed");
    }
  } finally {
    if (activeConnectAbort === controller) activeConnectAbort = null;
  }
}

function requestList(path) {
  currentPath = boundedText(path, 4096);
  if (!dataChannel || dataChannel.readyState !== "open") return;
  try {
    dataChannel.send(JSON.stringify({ type: "list", path: currentPath }));
    const loading = document.createElement("p");
    loading.className = "muted";
    loading.textContent = "Loading folder…";
    $("fileList").replaceChildren(loading);
    $("breadcrumb").textContent = "/" + currentPath;
  } catch (error) {
    $("fileList").replaceChildren();
    $("deviceInfo").textContent = "Could not request this folder: " + boundedText(error?.message, 180, "request failed");
  }
}

async function handleDataMessage(event, channel, generation, uid, deviceId) {
  const isCurrent = () => remoteSessionEpoch.isCurrent(generation)
    && dataChannel === channel && currentUser?.uid === uid && activeDevice === deviceId;
  if (!isCurrent()) return;

  if (typeof event.data !== "string") {
    const download = activeDownload;
    if (!download) return;
    let chunk;
    try {
      chunk = event.data instanceof Blob ? await event.data.arrayBuffer() : event.data;
    } catch {
      download.failure = new Error("The received file chunk could not be read.");
      clearTimeout(download.startTimer);
      activeDownload = null;
      try { await download.writer.abort(); } catch { }
      if (isCurrent()) $("transferDetail").textContent = download.failure.message;
      try { if (channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
      return;
    }
    if (!isCurrent() || activeDownload !== download) return;
    const bytes = chunk instanceof ArrayBuffer
      ? new Uint8Array(chunk)
      : ArrayBuffer.isView(chunk)
        ? new Uint8Array(chunk.buffer, chunk.byteOffset, chunk.byteLength)
        : null;
    if (!bytes || bytes.byteLength === 0 || bytes.byteLength > 1_048_576
        || download.received + bytes.byteLength > download.expected) {
      download.failure = new Error("The device sent an invalid, oversized or excess file chunk.");
      clearTimeout(download.startTimer);
      activeDownload = null;
      try { await download.writer.abort(); } catch { }
      if (isCurrent()) $("transferDetail").textContent = download.failure.message;
      try { if (channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
      return;
    }
    download.received += bytes.byteLength;
    download.queue = download.queue.then(async () => {
      if (!isCurrent() || activeDownload !== download) return;
      await download.writer.write(bytes);
      if (!isCurrent() || activeDownload !== download) return;
      download.written += bytes.byteLength;
      updateTransfer(download.written, download.expected);
      if (download.written - download.lastAck >= 1024 * 1024 && channel.readyState === "open") {
        channel.send(JSON.stringify({ type: "downloadAck", bytes: download.written }));
        download.lastAck = download.written;
      }
    }).catch(async error => {
      download.failure = error;
      if (isCurrent() && activeDownload === download) {
        activeDownload = null;
        clearTimeout(download.startTimer);
        try { await download.writer.abort(); } catch { }
        $("transferDetail").textContent = "Transfer failed: " + boundedText(error?.message, 220, "write failed");
        try { if (channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
      }
    });
    return;
  }

  const msg = parsePortalMessage(event.data);
  if (!msg || typeof msg.type !== "string" || msg.type.length > 64 || !isCurrent()) return;

  if (msg.type === "listResult") {
    renderFiles(msg.items, boundedText(msg.path, 4096));
  } else if (msg.type === "fileStart") {
    if (!activeDownload) return;
    const fullSize = finiteNonNegative(msg.size);
    const offset = msg.offset === undefined ? 0 : finiteNonNegative(msg.offset);
    if (fullSize === null || offset === null || !Number.isSafeInteger(fullSize)
        || !Number.isSafeInteger(offset) || offset !== 0 || fullSize !== activeDownload.expected) {
      const download = activeDownload;
      activeDownload = null;
      clearTimeout(download.startTimer);
      try { await download.writer.abort(); } catch { }
      if (isCurrent()) $("transferDetail").textContent = "The device returned invalid size or unsupported resume metadata. Download aborted.";
      try { if (isCurrent() && channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
      return;
    }
    clearTimeout(activeDownload.startTimer);
    activeDownload.expected = fullSize;
    activeDownload.lastAck = 0;
    showTransfer(boundedText(msg.name, 255, "Download"), "Receiving file directly from your device…");
    updateTransfer(0, activeDownload.expected);
  } else if (msg.type === "fileEnd") {
    if (!activeDownload) return;
    const download = activeDownload;
    try {
      await download.queue;
      if (!isCurrent() || activeDownload !== download) return;
      if (download.failure) throw download.failure;
      if (download.received !== download.expected || download.written !== download.expected) {
        throw new Error("Size mismatch: received " + download.written + " bytes, expected " + download.expected + ".");
      }
      await download.writer.close();
      if (!isCurrent() || activeDownload !== download) return;
      clearTimeout(download.startTimer);
      activeDownload = null;
      updateTransfer(download.written, download.expected);
      $("transferDetail").textContent = "Saved and size-verified.";
      transferHideTimer = setTimeout(hideTransfer, 3500);
    } catch (error) {
      try { await download.writer.abort(); } catch { }
      if (!isCurrent() || activeDownload !== download) return;
      clearTimeout(download.startTimer);
      activeDownload = null;
      $("transferDetail").textContent = "Transfer failed: " + boundedText(error?.message, 220, "write failed");
    }
  } else if (msg.type === "uploadReady") {
    if (uploadReadyResolve) { uploadReadyResolve(msg); uploadReadyResolve = null; uploadReadyReject = null; }
  } else if (msg.type === "uploadComplete") {
    if (uploadCompleteResolve) { uploadCompleteResolve(msg); uploadCompleteResolve = null; uploadCompleteReject = null; }
  } else if (msg.type === "notificationHistoryResult") {
    const items = normaliseNotificationItems(msg.items);
    renderNotifications(items);
    $("notificationInfo").textContent = msg.available === true
      ? "Showing " + items.length + " recent stored notification events. History is retained locally on the device for up to 30 days."
      : msg.available === false
        ? "Notification Access is not enabled on the device. Enable it in HomeHost settings first."
        : "The device did not report whether notification history is available.";
  } else if (msg.type === "notesListResult") {
    renderNotes(msg);
  } else if (msg.type === "noteReadResult") {
    const modifiedAt = finiteNonNegative(msg.modifiedAt);
    $("noteReaderTitle").textContent = boundedText(msg.title, 255, "Note");
    $("noteReaderMeta").textContent = [
      boundedText(msg.mimeType, 128),
      boundedText(msg.source, 160),
      modifiedAt !== null && modifiedAt <= 8_640_000_000_000_000 ? new Date(modifiedAt).toLocaleString() : ""
    ].filter(Boolean).join(" · ");
    $("noteContent").textContent = normaliseNoteText(msg.text);
    $("noteReader").classList.remove("hidden");
    $("notesInfo").textContent = "Opened read-only. The original note remains unchanged on the host.";
  } else if (msg.type === "notesError") {
    $("notesInfo").textContent = "Notes request failed: " + boundedText(msg.message, 300, "Unknown error");
  } else if (msg.type === "uploadAck") {
    const acknowledged = finiteNonNegative(msg.bytes);
    if (acknowledged !== null && Number.isSafeInteger(acknowledged)
        && acknowledged <= uploadBytesSent && acknowledged <= activeUploadSize) {
      uploadAckBytes = Math.max(uploadAckBytes, acknowledged);
      const pending = uploadAckWaiters.splice(0);
      for (const waiter of pending) {
        if (uploadAckBytes >= waiter.target) { clearTimeout(waiter.timer); waiter.resolve(); }
        else uploadAckWaiters.push(waiter);
      }
    }
  } else if (msg.type === "error") {
    const message = boundedText(msg.message, 300, "The device reported an error.");
    const error = new Error(message);
    if (uploadReadyReject) { uploadReadyReject(error); uploadReadyReject = null; uploadReadyResolve = null; }
    if (uploadCompleteReject) { uploadCompleteReject(error); uploadCompleteReject = null; uploadCompleteResolve = null; }
    if (activeDownload) {
      const download = activeDownload;
      activeDownload = null;
      clearTimeout(download.startTimer);
      try { await download.writer.abort(); } catch { }
    }
    if (isCurrent()) $("transferDetail").textContent = "Error: " + message;
  }
}

function loadNotes() {
  if (!dataChannel || dataChannel.readyState !== "open") {
    $("notesInfo").textContent = "Connect to the host first.";
    return;
  }
  $("notesInfo").textContent = "Loading the host's selected read-only note sources…";
  $("notesList").replaceChildren();
  $("noteReader").classList.add("hidden");
  dataChannel.send(JSON.stringify({ type: "notesList" }));
}

function renderNotes(response) {
  const safe = normaliseNotesResponse(response);
  const list = $("notesList");
  list.replaceChildren();
  const items = safe.items;
  const status = safe.availability;
  const detail = safe.detail;
  const count = safe.sourceCount === null ? "an unknown number of" : safe.sourceCount;
  $("notesInfo").textContent = status === "CURRENT"
    ? items.length + " readable text note(s) indexed from " + count + " selected folder(s). Read-only access."
    : detail || "Notes index: " + status.toLowerCase() + ".";
  if (!items.length) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = status === "CURRENT"
      ? "No supported text notes were found inside the selected folders."
      : "No verified note list is available. Select readable note folders on the host in J.A.R.V.I.S. → Notes, then refresh.";
    list.append(empty);
    return;
  }
  for (const note of items) {
    const card = document.createElement("article");
    card.className = "note-item";
    const meta = document.createElement("div");
    meta.className = "note-meta";
    const title = document.createElement("div");
    title.className = "notification-title";
    title.textContent = note.title;
    const sub = document.createElement("div");
    sub.className = "tiny muted";
    const sizeText = note.sizeBytes === null
      ? "Size unknown" : (note.sizeBytes / 1024).toFixed(note.sizeBytes < 10240 ? 1 : 0) + " KB";
    const modified = note.modifiedAt !== null
      ? new Date(note.modifiedAt).toLocaleString() : "Modified time unknown";
    sub.textContent = [note.source, note.mimeType, sizeText, modified].join(" · ");
    meta.append(title, sub);
    const read = document.createElement("button");
    read.className = "secondary file-action";
    read.textContent = "Read";
    read.addEventListener("click", () => readNote(note.id));
    card.append(meta, read);
    list.append(card);
  }
}

function readNote(id) {
  const noteId = boundedText(id, 256);
  if (!noteId) { $("notesInfo").textContent = "The device returned an invalid note identifier."; return; }
  if (!dataChannel || dataChannel.readyState !== "open") {
    $("notesInfo").textContent = "Connect to the host first.";
    return;
  }
  $("notesInfo").textContent = "Opening note over the encrypted WebRTC channel…";
  $("noteReader").classList.add("hidden");
  dataChannel.send(JSON.stringify({ type: "notesRead", id: noteId }));
}

function loadNotificationHistory() {
  if (!dataChannel || dataChannel.readyState !== "open") {
    $("notificationInfo").textContent = "Connect to the device first.";
    return;
  }
  $("notificationInfo").textContent = "Loading encrypted local history from the device…";
  dataChannel.send(JSON.stringify({ type: "notificationHistory", limit: 20 }));
}

function renderNotifications(items) {
  const safeItems = normaliseNotificationItems(items);
  const list = $("notificationList");
  list.replaceChildren();
  if (!safeItems.length) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = Array.isArray(items) && items.length
      ? "The device returned no valid notification entries."
      : "No notification events have been stored yet.";
    list.append(empty);
    return;
  }
  for (const item of safeItems) {
    const card = document.createElement("article");
    card.className = "notification-item";
    const top = document.createElement("div");
    top.className = "notification-top";
    const app = document.createElement("span");
    app.textContent = item.appName || item.packageName || "Application";
    const time = document.createElement("time");
    time.textContent = item.postedAt !== null ? new Date(item.postedAt).toLocaleString() : "Time unknown";
    top.append(app, time);
    const title = document.createElement("div");
    title.className = "notification-title";
    title.textContent = item.conversationTitle || item.title || "Notification";
    const body = document.createElement("div");
    body.className = "notification-body";
    const messageLines = item.messages.map(message =>
      [message.sender, message.text].filter(Boolean).join(": ")
    ).filter(Boolean);
    body.textContent = item.text || messageLines.join("\n") || item.subText;
    card.append(top, title, body);
    if (item.subText) {
      const sub = document.createElement("div");
      sub.className = "tiny muted";
      sub.textContent = item.subText;
      card.append(sub);
    }
    list.append(card);
  }
}

async function startVideoCall() {
  if (!activeDevice || !currentUser) return;
  if (callPeer) { $("callStatus").textContent = "A call is already active."; return; }
  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
    $("callStatus").textContent = "This browser does not support microphone access. Use a current browser over HTTPS.";
    return;
  }

  const generation = callSessionEpoch.next();
  const remoteGeneration = remoteSessionEpoch.current();
  const uid = currentUser.uid;
  const deviceId = activeDevice;
  let stream = null;
  let createdCallRef = null;
  const isCurrent = () => callSessionEpoch.isCurrent(generation)
    && remoteSessionEpoch.isCurrent(remoteGeneration)
    && currentUser?.uid === uid && activeDevice === deviceId;

  try {
    $("startCall").disabled = true;
    $("callStatus").textContent = "Requesting microphone permission…";
    stream = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: true, noiseSuppression: true },
      video: false
    });
    if (!isCurrent()) {
      for (const track of stream.getTracks()) track.stop();
      return;
    }

    callMicStream = stream;
    const base = firebaseUserPath(uid, "devices", deviceId, "sessions");
    const sessionId = crypto.randomUUID().replaceAll("-", "");
    createdCallRef = ref(db, base + "/" + sessionId);
    callSessionRef = createdCallRef;
    await onDisconnect(createdCallRef).remove();
    if (!isCurrent()) {
      if (callSessionRef === createdCallRef) callSessionRef = null;
      try { await remove(createdCallRef); } catch { }
      for (const track of stream.getTracks()) track.stop();
      if (callMicStream === stream) callMicStream = null;
      return;
    }

    const connection = new RTCPeerConnection({
      iceServers: activeIceServers,
      iceTransportPolicy: "all"
    });
    callPeer = connection;
    connection.addTransceiver("video", { direction: "recvonly" });
    for (const track of stream.getAudioTracks()) connection.addTrack(track, stream);

    connection.ontrack = async event => {
      if (!isCurrent() || callPeer !== connection) {
        for (const track of event.streams?.[0]?.getTracks?.() || [event.track]) track.stop();
        return;
      }
      const remoteStream = event.streams?.[0] || new MediaStream([event.track]);
      $("remoteVideo").srcObject = remoteStream;
      $("remoteVideo").classList.remove("hidden");
      try {
        await $("remoteVideo").play();
      } catch (error) {
        if (isCurrent() && callPeer === connection) {
          $("callStatus").textContent = "Tap the video to allow playback: " + boundedText(error?.message, 180, "playback blocked");
        }
      }
    };

    connection.onconnectionstatechange = () => {
      if (!isCurrent() || callPeer !== connection) return;
      const state = connection.connectionState;
      if (state === "connected") {
        describeIceRoute(connection).then(route => {
          if (isCurrent() && callPeer === connection) {
            $("callStatus").textContent = "Connected · device camera + two-way audio · " + route;
          }
        });
      } else {
        $("callStatus").textContent = "Call connection: " + state;
      }
      if (state === "failed") {
        const closing = endVideoCall();
        const closedGeneration = callSessionEpoch.current();
        closing.then(() => {
          if (callSessionEpoch.isCurrent(closedGeneration)
              && remoteSessionEpoch.isCurrent(remoteGeneration)
              && currentUser?.uid === uid && activeDevice === deviceId) {
            $("callStatus").textContent = "Call failed. Check relay status and device standby, then try again.";
          }
        });
      }
    };

    const hostCandidatesRef = ref(db, base + "/" + sessionId + "/hostCandidates");
    const answerRef = ref(db, base + "/" + sessionId + "/answer");
    const errorRef = ref(db, base + "/" + sessionId + "/error");
    const pendingHostCandidates = [];
    callSessionUnsubscribers.push(onChildAdded(hostCandidatesRef, async candidateSnap => {
      if (!isCurrent() || callPeer !== connection || !candidateSnap.exists()) return;
      const value = candidateSnap.val();
      if (!isRecord(value)) return;
      try {
        const candidate = new RTCIceCandidate(value);
        if (!connection.remoteDescription) { pendingHostCandidates.push(candidate); return; }
        await connection.addIceCandidate(candidate);
      } catch (error) {
        if (isCurrent()) console.warn("Call ICE candidate rejected", error);
      }
    }));
    callSessionUnsubscribers.push(onValue(answerRef, async answerSnap => {
      if (!isCurrent() || callPeer !== connection || !answerSnap.exists() || connection.currentRemoteDescription) return;
      const answer = answerSnap.val();
      if (!isRecord(answer) || answer.type !== "answer" || typeof answer.sdp !== "string" || answer.sdp.length > 65536) {
        $("callStatus").textContent = "The device returned an invalid call answer.";
        return;
      }
      try {
        await connection.setRemoteDescription(new RTCSessionDescription(answer));
        if (!isCurrent() || callPeer !== connection) return;
        for (const candidate of pendingHostCandidates.splice(0)) {
          if (!isCurrent() || callPeer !== connection) return;
          await connection.addIceCandidate(candidate);
        }
      } catch (error) {
        if (isCurrent()) $("callStatus").textContent = "Could not accept device call answer: " + boundedText(error?.message, 180, "invalid answer");
      }
    }));
    callSessionUnsubscribers.push(onValue(errorRef, async errorSnap => {
      if (!isCurrent() || !errorSnap.exists()) return;
      const message = boundedText(errorSnap.val(), 300, "The device rejected the call.");
      const closing = endVideoCall();
      const closedGeneration = callSessionEpoch.current();
      await closing;
      if (callSessionEpoch.isCurrent(closedGeneration)
          && remoteSessionEpoch.isCurrent(remoteGeneration)
          && currentUser?.uid === uid && activeDevice === deviceId) {
        $("callStatus").textContent = message;
      }
    }));

    let sessionReady = false;
    const pendingCandidates = [];
    connection.onicecandidate = async event => {
      if (!isCurrent() || callPeer !== connection || !event.candidate) return;
      const candidate = event.candidate.toJSON();
      if (!sessionReady) { pendingCandidates.push(candidate); return; }
      try { await push(ref(db, base + "/" + sessionId + "/browserCandidates"), candidate); }
      catch (error) {
        if (isCurrent()) $("callStatus").textContent = "Could not publish call candidate: " + boundedText(error?.message, 180, "signalling failed");
      }
    };

    const offer = await connection.createOffer();
    if (!isCurrent() || callPeer !== connection) return;
    await connection.setLocalDescription(offer);
    if (!isCurrent() || callPeer !== connection) return;
    const clientInfo = await collectClientInfo();
    if (!isCurrent() || callPeer !== connection) return;
    await set(createdCallRef, {
      kind: "call",
      createdAt: Date.now(),
      status: "waiting",
      clientInfo,
      offer: { type: connection.localDescription.type, sdp: connection.localDescription.sdp }
    });
    if (!isCurrent() || callPeer !== connection) return;
    sessionReady = true;
    for (const candidate of pendingCandidates) {
      if (!isCurrent() || callPeer !== connection) return;
      await push(ref(db, base + "/" + sessionId + "/browserCandidates"), candidate);
    }
    $("endCall").disabled = false;
    $("callStatus").textContent = "Calling device…";
  } catch (error) {
    if (createdCallRef) {
      if (callSessionRef === createdCallRef) callSessionRef = null;
      try { await remove(createdCallRef); } catch { }
    }
    if (isCurrent()) {
      const closing = endVideoCall();
      const closedGeneration = callSessionEpoch.current();
      await closing;
      if (callSessionEpoch.isCurrent(closedGeneration)
          && remoteSessionEpoch.isCurrent(remoteGeneration)
          && currentUser?.uid === uid && activeDevice === deviceId) {
        $("callStatus").textContent = "Could not start call: " + boundedText(error?.message, 220, "call failed");
      }
    } else if (stream) {
      for (const track of stream.getTracks()) track.stop();
    }
  } finally {
    if (callSessionEpoch.isCurrent(generation)
        && remoteSessionEpoch.isCurrent(remoteGeneration)
        && currentUser?.uid === uid && activeDevice === deviceId) {
      $("startCall").disabled = false;
    }
  }
}

async function endVideoCall() {
  callSessionEpoch.next();
  for (const off of callSessionUnsubscribers.splice(0)) { try { off(); } catch { } }

  const connection = callPeer;
  callPeer = null;
  if (connection) { try { connection.close(); } catch { } }

  const microphone = callMicStream;
  callMicStream = null;
  if (microphone) {
    for (const track of microphone.getTracks()) { try { track.stop(); } catch { } }
  }

  const video = $("remoteVideo");
  const remoteStream = video.srcObject;
  video.srcObject = null;
  if (remoteStream) {
    for (const track of remoteStream.getTracks()) { try { track.stop(); } catch { } }
  }
  video.classList.add("hidden");

  const sessionRef = callSessionRef;
  callSessionRef = null;
  $("endCall").disabled = true;
  $("startCall").disabled = false;
  if ($("callStatus")) $("callStatus").textContent = "No active call.";
  if (sessionRef) { try { await remove(sessionRef); } catch { } }
}

$("loadNotifications").addEventListener("click", loadNotificationHistory);
$("loadNotes").addEventListener("click", loadNotes);
$("closeNoteReader").addEventListener("click", () => $("noteReader").classList.add("hidden"));
$("startCall").addEventListener("click", startVideoCall);
$("endCall").addEventListener("click", endVideoCall);

function renderFiles(items, path) {
  currentPath = boundedText(path, 4096);
  $("breadcrumb").textContent = "/" + currentPath;
  const list = $("fileList");
  list.replaceChildren();
  const safeItems = normaliseFileItems(items);
  if (!safeItems.length) {
    const p = document.createElement("p");
    p.className = "muted";
    p.textContent = Array.isArray(items) && items.length
      ? "The device returned no valid file entries."
      : "This folder is empty.";
    list.append(p);
    return;
  }
  for (const item of safeItems) {
    const row = document.createElement("div");
    row.className = "file-row";
    const icon = document.createElement("div");
    icon.className = "file-icon";
    icon.textContent = item.directory ? "📁" : iconFor(item.mimeType, item.name);
    const meta = document.createElement("div");
    meta.className = "file-meta";
    const name = document.createElement("div");
    name.className = "file-name";
    name.textContent = item.name;
    const detail = document.createElement("div");
    detail.className = "file-detail";
    detail.textContent = item.directory ? "Folder"
      : item.size === null ? "Size unavailable · " + item.mimeType : niceSize(item.size) + " · " + item.mimeType;
    meta.append(name, detail);
    row.append(icon, meta);
    if (item.directory) {
      const open = document.createElement("button");
      open.className = "secondary file-action";
      open.textContent = "Open";
      open.addEventListener("click", () => requestList(item.path));
      row.append(open);
    } else {
      const download = document.createElement("button");
      download.className = "primary file-action";
      download.textContent = "Download";
      download.disabled = !supportsLargeSave || item.size === null;
      download.title = !supportsLargeSave
        ? "Use a compatible browser to stream large files safely"
        : item.size === null ? "The device did not report a valid file size" : "Stream to a file on this phone";
      download.addEventListener("click", () => downloadFile(item));
      row.append(download);
    }
    list.append(row);
  }
}
function iconFor(mime, name) {
  const type = (mime || "").toLowerCase();
  const ext = (name || "").split(".").pop().toLowerCase();
  if (type.startsWith("video/") || ["mp4","mkv","mov","webm"].includes(ext)) return "🎬";
  if (type.startsWith("image/")) return "🖼️";
  if (type.includes("pdf") || ext === "pdf") return "📕";
  if (["zip","7z","rar","gz"].includes(ext)) return "🗜️";
  if (type.startsWith("audio/")) return "🎵";
  return "📄";
}

async function downloadFile(item) {
  if (activeDownload || activeUpload) { alert("Only one transfer can run at a time. Finish or cancel the current transfer first."); return; }
  if (!supportsLargeSave) { alert("This browser cannot stream large files directly to storage. Open HomeHost in a current Chrome for Android browser (version 132 or newer). The application will not try to load a multi-gigabyte file into RAM."); return; }
  if (!dataChannel || dataChannel.readyState !== "open") { alert("The device is not connected."); return; }
  if (!isRecord(item) || typeof item.name !== "string" || typeof item.path !== "string"
      || !Number.isSafeInteger(item.size) || item.size < 0) {
    alert("The device did not provide valid file metadata. Refresh the folder before downloading.");
    return;
  }

  const channel = dataChannel;
  const generation = remoteSessionEpoch.current();
  const uid = currentUser?.uid;
  const deviceId = activeDevice;
  const isCurrent = () => remoteSessionEpoch.isCurrent(generation)
    && dataChannel === channel && currentUser?.uid === uid && activeDevice === deviceId;

  let writer = null;
  let download = null;
  try {
    const handle = await window.showSaveFilePicker({ suggestedName: boundedText(item.name, 255, "download") });
    if (!isCurrent()) return;
    writer = await handle.createWritable();
    if (!isCurrent()) {
      try { await writer.abort(); } catch { }
      return;
    }

    download = {
      writer,
      written: 0,
      received: 0,
      expected: item.size,
      queue: Promise.resolve(),
      lastAck: 0,
      failure: null,
      startTimer: null
    };
    activeDownload = download;
    showTransfer(item.name, "Waiting for device…");
    channel.send(JSON.stringify({ type: "download", path: item.path, offset: 0 }));
    download.startTimer = setTimeout(async () => {
      if (!isCurrent() || activeDownload !== download) return;
      activeDownload = null;
      try { await writer.abort(); } catch { }
      try { if (channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
      if (isCurrent()) $("transferDetail").textContent = "The device did not start the download. Check the connection and try again.";
    }, 60000);
  } catch (error) {
    if (download && activeDownload === download) {
      activeDownload = null;
      clearTimeout(download.startTimer);
    }
    if (writer) { try { await writer.abort(); } catch { } }
    if (error?.name !== "AbortError" && isCurrent()) {
      $("transferDetail").textContent = "Could not start download: " + boundedText(error?.message, 220, "file access failed");
    }
  }
}

async function waitForBuffer(channel, max = 512 * 1024) {
  const deadline = Date.now() + 60000;
  while (channel.readyState === "open" && channel.bufferedAmount > max) {
    if (Date.now() > deadline) throw new Error("Upload stalled because the connection stopped accepting data.");
    await new Promise(resolve => setTimeout(resolve, 50));
  }
  if (channel.readyState !== "open") throw new Error("The device connection closed during upload.");
}

function waitForUploadAck(targetBytes) {
  if (uploadAckBytes >= targetBytes) return Promise.resolve();
  return new Promise((resolve, reject) => {
    const waiter = { target: targetBytes, resolve, reject, timer: null };
    waiter.timer = setTimeout(() => {
      uploadAckWaiters = uploadAckWaiters.filter(item => item !== waiter);
      reject(new Error("The device stopped writing the uploaded file."));
    }, 60000);
    uploadAckWaiters.push(waiter);
  });
}

function rejectPendingTransfers(error) {
  if (uploadReadyReject) { uploadReadyReject(error); uploadReadyReject = null; uploadReadyResolve = null; }
  if (uploadCompleteReject) { uploadCompleteReject(error); uploadCompleteReject = null; uploadCompleteResolve = null; }
  for (const waiter of uploadAckWaiters.splice(0)) { clearTimeout(waiter.timer); waiter.reject(error); }
}

$("uploadInput").addEventListener("change", async event => {
  const file = event.target.files && event.target.files[0];
  event.target.value = "";
  if (!file || !dataChannel || dataChannel.readyState !== "open") return;
  if (activeDownload || activeUpload) { alert("Only one transfer can run at a time. Finish or cancel the current transfer first."); return; }
  if (!Number.isSafeInteger(file.size) || file.size < 0 || file.size > Number.MAX_SAFE_INTEGER) {
    alert("This file has an unsupported size.");
    return;
  }

  const channel = dataChannel;
  const generation = remoteSessionEpoch.current();
  const uid = currentUser?.uid;
  const deviceId = activeDevice;
  const transferState = {};
  activeUploadState = transferState;
  activeUpload = true;
  activeUploadSize = file.size;
  uploadBytesSent = 0;
  uploadAckBytes = 0;
  const isCurrent = () => activeUploadState === transferState
    && remoteSessionEpoch.isCurrent(generation)
    && dataChannel === channel && currentUser?.uid === uid && activeDevice === deviceId;

  try {
    showTransfer(file.name, "Preparing upload…");
    const ready = new Promise((resolve, reject) => { uploadReadyResolve = resolve; uploadReadyReject = reject; });
    const complete = new Promise((resolve, reject) => { uploadCompleteResolve = resolve; uploadCompleteReject = reject; });
    channel.send(JSON.stringify({
      type: "uploadStart",
      name: boundedText(file.name, 255, "upload"),
      size: file.size,
      mimeType: boundedText(file.type, 128, "application/octet-stream"),
      path: currentPath
    }));
    await withTimeout(ready, 30000, "The device did not prepare the upload in time.");
    if (!isCurrent()) return;

    const chunkSize = 32 * 1024;
    const ackWindow = 1024 * 1024;
    let sent = 0;
    let lastAckBoundary = 0;
    while (sent < file.size) {
      await waitForBuffer(channel);
      if (!isCurrent()) return;
      const chunk = await file.slice(sent, Math.min(file.size, sent + chunkSize)).arrayBuffer();
      if (!isCurrent()) return;
      if (!(chunk instanceof ArrayBuffer) || chunk.byteLength === 0 || chunk.byteLength > chunkSize) {
        throw new Error("The browser could not read a valid upload chunk.");
      }
      channel.send(chunk);
      sent += chunk.byteLength;
      uploadBytesSent = sent;
      updateTransfer(sent, file.size);
      if (sent - lastAckBoundary >= ackWindow) {
        await waitForUploadAck(sent);
        if (!isCurrent()) return;
        lastAckBoundary = sent;
      }
    }

    channel.send(JSON.stringify({ type: "uploadEnd" }));
    const result = await withTimeout(complete, 60000, "The device did not confirm that the upload was saved.");
    if (!isCurrent()) return;
    const confirmedSize = isRecord(result) ? Number(result.size) : Number.NaN;
    if (!Number.isSafeInteger(confirmedSize) || confirmedSize !== file.size) {
      throw new Error("The device did not verify the uploaded file size. Check the destination before retrying.");
    }
    $("transferName").textContent = boundedText(result.name, 255, file.name);
    $("transferDetail").textContent = "Uploaded and size-verified.";
    uploadCompleteReject = null;
    uploadCompleteResolve = null;
    transferHideTimer = setTimeout(() => {
      if (!isCurrent()) return;
      hideTransfer();
      requestList(currentPath);
    }, 2500);
  } catch (error) {
    if (isCurrent()) {
      rejectPendingTransfers(error);
      $("transferDetail").textContent = "Upload failed: " + boundedText(error?.message, 220, "transfer failed");
      try { if (channel.readyState === "open") channel.send(JSON.stringify({ type: "cancelTransfer" })); } catch { }
    }
  } finally {
    if (activeUploadState === transferState) {
      activeUploadState = null;
      activeUpload = false;
      activeUploadSize = 0;
      uploadBytesSent = 0;
      uploadAckBytes = 0;
      uploadReadyResolve = null;
      uploadReadyReject = null;
      uploadCompleteResolve = null;
      uploadCompleteReject = null;
    }
  }
});

$("upFolder").addEventListener("click", () => {
  if (!currentPath) return;
  const parts = currentPath.split("/"); parts.pop(); requestList(parts.join("/"));
});
$("refresh").addEventListener("click", () => requestList(currentPath));
async function returnToDevices() {
  await disconnectRemote();
  await loadDevices();
  show("devicePanel");
}

$("disconnect").addEventListener("click", returnToDevices);
$("cancelTransfer").addEventListener("click", async () => {
  // Closing the peer tears down the in-flight file stream on both ends and removes partial uploads.
  await returnToDevices();
  $("deviceInfo").textContent = "Transfer cancelled. Select the device again when you are ready to reconnect.";
});

async function teardownRemoteResources() {
  if (activeConnectAbort) {
    try { activeConnectAbort.abort(); } catch { }
    activeConnectAbort = null;
  }
  const endingCall = endVideoCall();
  for (const off of sessionUnsubscribers.splice(0)) { try { off(); } catch { } }
  rejectPendingTransfers(new Error("Disconnected."));

  const download = activeDownload;
  activeDownload = null;
  if (download) {
    clearTimeout(download.startTimer);
  }

  const channel = dataChannel;
  dataChannel = null;
  if (channel) { try { channel.close(); } catch { } }

  const connection = peer;
  peer = null;
  if (connection) { try { connection.close(); } catch { } }

  const sessionRef = activeSessionRef;
  activeSessionRef = null;
  activeDevice = null;
  activeUpload = false;
  activeUploadState = null;
  activeUploadSize = 0;
  uploadBytesSent = 0;
  uploadAckBytes = 0;
  currentPath = "";
  if (download) {
    try { await download.writer.abort(); } catch { }
  }
  if (sessionRef) { try { await remove(sessionRef); } catch { } }
  hideTransfer();
  await endingCall;
}

async function disconnectRemote() {
  remoteSessionEpoch.next();
  await teardownRemoteResources();
}

window.addEventListener("pagehide", () => {
  // onDisconnect() is registered for both signalling sessions; pagehide still
  // releases browser-owned resources synchronously without relying on network I/O.
  remoteSessionEpoch.next();
  callSessionEpoch.next();
  if (activeConnectAbort) { try { activeConnectAbort.abort(); } catch { } activeConnectAbort = null; }
  stopDeviceOverview();
  for (const off of sessionUnsubscribers.splice(0)) { try { off(); } catch { } }
  for (const off of callSessionUnsubscribers.splice(0)) { try { off(); } catch { } }
  const channel = dataChannel; dataChannel = null;
  if (channel) { try { channel.close(); } catch { } }
  const filePeer = peer; peer = null;
  if (filePeer) { try { filePeer.close(); } catch { } }
  const videoPeer = callPeer; callPeer = null;
  if (videoPeer) { try { videoPeer.close(); } catch { } }
  for (const stream of [callMicStream, $("remoteVideo").srcObject]) {
    if (stream) for (const track of stream.getTracks()) { try { track.stop(); } catch { } }
  }
  callMicStream = null;
  $("remoteVideo").srcObject = null;
  if (activeDownload) {
    const writer = activeDownload.writer;
    activeDownload = null;
    try { Promise.resolve(writer.abort()).catch(() => {}); } catch { }
  }
  rejectPendingTransfers(new Error("Page closed."));
});
