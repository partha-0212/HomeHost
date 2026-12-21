import { initializeApp } from "https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js";
import {
  getAuth, onAuthStateChanged, signInWithEmailAndPassword,
  createUserWithEmailAndPassword, signOut, setPersistence, browserSessionPersistence
} from "https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js";
import {
  getDatabase, ref, get, set, push, onValue, onChildAdded, remove, onDisconnect
} from "https://www.gstatic.com/firebasejs/13.5.1/firebase-database.js";
import { resolveDeviceState, capabilityLabel, callReadinessLabel } from "./device-status.mjs";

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
  const list = Array.isArray(value) ? value : (value && typeof value === "object" ? Object.values(value) : []);
  const servers = list.filter(server => server && (typeof server.urls === "string" || Array.isArray(server.urls)));
  return servers.length ? servers : [{ urls: "stun:stun.cloudflare.com:3478" }];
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
  $("transferPanel").classList.remove("hidden");
  $("transferName").textContent = name;
  $("transferPercent").textContent = "0%";
  $("progressFill").style.width = "0%";
  $("transferDetail").textContent = detail;
}
function updateTransfer(done, total) {
  const pct = total > 0 ? Math.min(100, done / total * 100) : 0;
  $("transferPercent").textContent = `${pct.toFixed(1)}%`;
  $("progressFill").style.width = `${pct}%`;
  $("transferDetail").textContent = `${niceSize(done)} of ${niceSize(total)}`;
}
function hideTransfer() { $("transferPanel").classList.add("hidden"); }
function safeText(value) { return String(value ?? ""); }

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

if (auth) onAuthStateChanged(auth, async (user) => {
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
    ref(db, `users/${uid}/devices`),
    snapshot => {
      if (currentUser?.uid !== uid) return;
      deviceInventory = snapshot.exists() && snapshot.val() && typeof snapshot.val() === "object"
        ? snapshot.val() : {};
      inventoryLoaded = true;
      renderDevices();
    },
    error => {
      if (currentUser?.uid !== uid) return;
      inventoryLoaded = true;
      inventoryError = error?.message || "Device inventory could not be read.";
      renderDevices();
    }
  ));
  deviceOverviewUnsubscribers.push(onValue(
    ref(db, `users/${uid}/deviceStatus`),
    snapshot => {
      if (currentUser?.uid !== uid) return;
      deviceTelemetry = snapshot.exists() && snapshot.val() && typeof snapshot.val() === "object"
        ? snapshot.val() : {};
      telemetryLoaded = true;
      telemetryError = "";
      renderDevices();
    },
    error => {
      if (currentUser?.uid !== uid) return;
      telemetryLoaded = true;
      deviceTelemetry = {};
      telemetryError = error?.message || "Live status could not be read.";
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

  const ids = new Set([
    ...Object.keys(deviceInventory || {}),
    ...Object.keys(deviceTelemetry || {})
  ]);
  const entries = [...ids]
    .map(deviceId => [deviceId, deviceInventory[deviceId] || {}, deviceTelemetry[deviceId] || null])
    .filter(([deviceId, metadata, telemetry]) =>
      Boolean(deviceId) && (Boolean(metadata && typeof metadata === "object") ||
      Boolean(telemetry && typeof telemetry === "object")));

  if (!entries.length) {
    $("deviceInfo").textContent = inventoryError
      ? `Device inventory unavailable: ${inventoryError}`
      : "No HomeHost devices are registered yet. Open HomeHost on each Android phone and complete account setup.";
    if (telemetryError) $("deviceInfo").textContent += ` Live status unavailable: ${telemetryError}`;
    return;
  }

  const now = Date.now();
  for (const [deviceId, metadata, telemetry] of entries) {
    const health = resolveDeviceState(telemetry, now);
    const metadataName = typeof metadata.name === "string" ? metadata.name.trim() : "";
    const telemetryName = typeof telemetry?.name === "string" ? telemetry.name.trim() : "";
    const modelName = [telemetry?.manufacturer, telemetry?.model]
      .filter(value => typeof value === "string" && value.trim())
      .join(" ").trim();
    const deviceName = metadataName || telemetryName || modelName || "Android device";

    const button = document.createElement("button");
    button.className = "device-card";
    button.disabled = health.state !== "ONLINE";
    button.title = health.detail;
    button.setAttribute("aria-label", `${deviceName}, ${health.state}`);

    const left = document.createElement("div");
    left.className = "device-card-main";
    const name = document.createElement("div");
    name.className = "device-name";
    name.textContent = deviceName;

    const details = document.createElement("div");
    details.className = "device-sub";
    details.textContent = health.lastSeen
      ? `Last heartbeat ${new Date(health.lastSeen).toLocaleString()}`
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
      chip.textContent = `${label}: ${value}`;
      capabilityRow.append(chip);
    }
    left.append(name, details, capabilityRow);

    const status = document.createElement("span");
    status.className = `device-status ${health.state.toLowerCase()}`;
    status.textContent = health.state === "ONLINE" ? "ONLINE · SELECT" : health.state;
    button.append(left, status);
    button.addEventListener("click", () => connectDevice(deviceId, deviceName));
    list.append(button);
  }

  const count = entries.length;
  $("deviceInfo").textContent = `${count} enrolled device${count === 1 ? "" : "s"} · only a recent measured host heartbeat is selectable. Switching targets closes the previous session first.`;
  if (inventoryError) $("deviceInfo").textContent += ` Inventory warning: ${inventoryError}`;
  if (telemetryError) $("deviceInfo").textContent += ` Live status unavailable: ${telemetryError}; all devices are shown as UNKNOWN until a measured status arrives.`;
}

async function readDeviceIceServers(deviceId) {
  const snapshot = await get(ref(db, `users/${currentUser.uid}/devices/${deviceId}/iceServers`));
  return normaliseIceServers(snapshot.exists() ? snapshot.val() : null);
}

async function waitForTurnCheck(deviceId, timeoutMs = 65000) {
  // The host first publishes a temporary STUN-only state while it checks Cloudflare.
  // Wait for the final check (or timeout) before creating a peer connection.
  const statusRef = ref(db, `users/${currentUser.uid}/devices/${deviceId}/turnStatus`);
  return new Promise(resolve => {
    let finished = false;
    let off = () => {};
    const finish = async () => {
      if (finished) return;
      finished = true;
      clearTimeout(timer);
      off();
      try { resolve(await readDeviceIceServers(deviceId)); }
      catch { resolve([{ urls: "stun:stun.cloudflare.com:3478" }]); }
    };
    const timer = setTimeout(finish, timeoutMs);
    const stopListening = onValue(statusRef, snapshot => {
      if (!snapshot.exists()) return;
      const status = String(snapshot.child("status").val() || "").toLowerCase();
      if (status && !status.includes("being checked")) finish();
    }, () => finish());
    off = stopListening;
    if (finished) off();
  });
}

async function connectDevice(deviceId, name) {
  await disconnectRemote();
  activeDevice = deviceId;
  currentPath = "";
  $("deviceTitle").textContent = name;
  show("remotePanel");
  setConnection("Negotiating a secure peer-to-peer connection…", false, "ICE checking");
  try {
    activeIceServers = await waitForTurnCheck(deviceId);
    const deviceRoot = ref(db, `users/${currentUser.uid}/devices/${deviceId}`);
    sessionUnsubscribers.push(onValue(ref(db, `users/${currentUser.uid}/devices/${deviceId}/iceServers`), snapshot => {
      activeIceServers = normaliseIceServers(snapshot.exists() ? snapshot.val() : null);
      const configuration = { iceServers: activeIceServers, iceTransportPolicy: "all" };
      try { if (peer) peer.setConfiguration(configuration); } catch (error) { console.warn("Could not update file connection ICE servers", error); }
      try { if (callPeer) callPeer.setConfiguration(configuration); } catch (error) { console.warn("Could not update call ICE servers", error); }
    }));
    sessionUnsubscribers.push(onValue(ref(db, `users/${currentUser.uid}/devices/${deviceId}/turnStatus`), snapshot => {
      const status = snapshot.val();
      const line = $("relayBudget");
      if (!status) { line.textContent = "TURN relay budget: no report yet."; return; }
      const used = Number(status.monthEgressBytes);
      const cap = Number(status.capBytes || 250000000000);
      const usageText = Number.isFinite(used) && used >= 0 ? `${(used / 1e9).toFixed(2)} / ${(cap / 1e9).toFixed(0)} GB this UTC month` : "usage not verified";
      line.textContent = `${status.enabled ? "TURN fallback enabled" : "TURN fallback disabled"} · ${usageText} · ${status.status || ""}`;
    }));
    sessionUnsubscribers.push(onValue(ref(db, `users/${currentUser.uid}/devices/${deviceId}/callStandbyEnabled`), (standbySnapshot) => {
      const ready = standbySnapshot.val() === true;
      $("callIndicator").textContent = ready ? "CALLS READY" : "CALL STANDBY OFF";
      $("callIndicator").classList.toggle("offline", !ready);
      if (!callPeer) {
        $("callStatus").textContent = ready
          ? "device call standby is enabled. You can start a call."
          : "Open HomeHost on the device and enable remote camera/call standby before leaving home.";
      }
    }));
    const base = `users/${currentUser.uid}/devices/${deviceId}/sessions`;
    const sessionId = crypto.randomUUID().replaceAll("-", "");
    activeSessionRef = ref(db, `${base}/${sessionId}`);
    await onDisconnect(activeSessionRef).remove();

    peer = new RTCPeerConnection({
      iceServers: activeIceServers,
      iceTransportPolicy: "all"
    });
    dataChannel = peer.createDataChannel("homehost-file-v1", { ordered: true });
    dataChannel.binaryType = "arraybuffer";
    dataChannel.bufferedAmountLowThreshold = 256 * 1024;
    dataChannel.onopen = () => {
      setConnection("Connected securely", true, "WebRTC · direct if available");
      requestList("");
      loadNotes();
    };
    dataChannel.onclose = () => {
      setConnection("Connection closed", false, "Disconnected");
      rejectPendingTransfers(new Error("The device connection closed."));
    };
    dataChannel.onerror = () => setConnection("Data channel error", false, "Connection issue");
    dataChannel.onmessage = handleDataMessage;
    peer.oniceconnectionstatechange = () => {
      const state = peer ? peer.iceConnectionState : "closed";
      if (state === "connected" || state === "completed") {
        describeIceRoute(peer).then(route => { if (peer) setConnection("Connected securely", true, route); });
      } else if (state === "failed" || state === "disconnected") setConnection(`Connection ${state}`, false, "No working ICE route");
    };

    const hostCandidatesRef = ref(db, `${base}/${sessionId}/hostCandidates`);
    const answerRef = ref(db, `${base}/${sessionId}/answer`);
    const pendingHostCandidates = [];
    sessionUnsubscribers.push(onChildAdded(hostCandidatesRef, async (candidateSnap) => {
      if (!peer || !candidateSnap.exists()) return;
      const candidate = new RTCIceCandidate(candidateSnap.val());
      if (!peer.remoteDescription) { pendingHostCandidates.push(candidate); return; }
      try { await peer.addIceCandidate(candidate); } catch (e) { console.warn("ICE candidate rejected", e); }
    }));
    sessionUnsubscribers.push(onValue(answerRef, async (answerSnap) => {
      if (!peer || !answerSnap.exists() || peer.currentRemoteDescription) return;
      try {
        await peer.setRemoteDescription(new RTCSessionDescription(answerSnap.val()));
        for (const candidate of pendingHostCandidates.splice(0)) await peer.addIceCandidate(candidate);
      } catch (e) { setConnection("Could not accept device answer", false, "Signalling error"); }
    }));

    let sessionReady = false;
    const pendingCandidates = [];
    peer.onicecandidate = async (event) => {
      if (!event.candidate) return;
      if (!sessionReady) { pendingCandidates.push(event.candidate.toJSON()); return; }
      await push(ref(db, `${base}/${sessionId}/browserCandidates`), event.candidate.toJSON());
    };
    const offer = await peer.createOffer();
    await peer.setLocalDescription(offer);
    await set(activeSessionRef, {
      createdAt: Date.now(),
      status: "waiting",
      clientInfo: await collectClientInfo(),
      offer: { type: peer.localDescription.type, sdp: peer.localDescription.sdp }
    });
    sessionReady = true;
    for (const candidate of pendingCandidates) await push(ref(db, `${base}/${sessionId}/browserCandidates`), candidate);
  } catch (e) {
    setConnection("Could not connect: " + e.message, false, "Failed");
  }
}

function requestList(path) {
  currentPath = path || "";
  if (!dataChannel || dataChannel.readyState !== "open") return;
  dataChannel.send(JSON.stringify({ type: "list", path: currentPath }));
  $("fileList").innerHTML = '<p class="muted">Loading folder…</p>';
  $("breadcrumb").textContent = "/" + currentPath;
}

async function handleDataMessage(event) {
  if (typeof event.data !== "string") {
    if (!activeDownload) return;
    const chunk = event.data instanceof Blob ? await event.data.arrayBuffer() : event.data;
    const download = activeDownload;
    download.queue = download.queue.then(async () => {
      await download.writer.write(new Uint8Array(chunk));
      download.written += chunk.byteLength;
      updateTransfer(download.written, download.expected);
      if (download.written - download.lastAck >= 1024 * 1024 && dataChannel && dataChannel.readyState === "open") {
        dataChannel.send(JSON.stringify({ type: "downloadAck", bytes: download.written }));
        download.lastAck = download.written;
      }
    }).catch((error) => {
      download.failure = error;
      if (dataChannel && dataChannel.readyState === "open") dataChannel.send(JSON.stringify({ type: "cancelTransfer" }));
    });
    return;
  }
  let msg;
  try { msg = JSON.parse(event.data); } catch { return; }
  if (msg.type === "listResult") renderFiles(msg.items || [], msg.path || "");
  else if (msg.type === "fileStart") {
    if (!activeDownload) return;
    clearTimeout(activeDownload.startTimer);
    activeDownload.expected = Math.max(0, Number(msg.size) - Number(msg.offset || 0));
    activeDownload.lastAck = 0;
    showTransfer(msg.name || "Download", "Receiving file directly from your device…");
    updateTransfer(0, activeDownload.expected);
  } else if (msg.type === "fileEnd") {
    if (!activeDownload) return;
    const download = activeDownload;
    try {
      await download.queue;
      if (download.failure) throw download.failure;
      if (download.written !== download.expected) throw new Error(`Size mismatch: received ${download.written} bytes, expected ${download.expected}.`);
      await download.writer.close();
      activeDownload = null;
      updateTransfer(download.written, download.expected);
      $("transferDetail").textContent = "Saved and size-verified.";
      setTimeout(hideTransfer, 3500);
    } catch (e) {
      try { await download.writer.abort(); } catch { }
      activeDownload = null;
      $("transferDetail").textContent = "Transfer failed: " + e.message;
    }
  } else if (msg.type === "uploadReady") {
    if (uploadReadyResolve) { uploadReadyResolve(msg); uploadReadyResolve = null; uploadReadyReject = null; }
  } else if (msg.type === "uploadComplete") {
    if (uploadCompleteResolve) { uploadCompleteResolve(msg); uploadCompleteResolve = null; uploadCompleteReject = null; }
  } else if (msg.type === "notificationHistoryResult") {
    renderNotifications(msg.items || []);
    $("notificationInfo").textContent = msg.available
      ? `Showing ${Number((msg.items || []).length)} recent stored notification events. History is retained locally on the device for up to 30 days.`
      : "Notification Access is not enabled on the device. Enable it in HomeHost settings first.";
  } else if (msg.type === "notesListResult") {
    renderNotes(msg);
  } else if (msg.type === "noteReadResult") {
    $("noteReaderTitle").textContent = safeText(msg.title || "Note");
    $("noteReaderMeta").textContent = [msg.mimeType, msg.source,
      msg.modifiedAt ? new Date(Number(msg.modifiedAt)).toLocaleString() : ""].filter(Boolean).join(" · ");
    $("noteContent").textContent = safeText(msg.text || "");
    $("noteReader").classList.remove("hidden");
    $("notesInfo").textContent = "Opened read-only. The original note remains unchanged on the host.";
  } else if (msg.type === "notesError") {
    $("notesInfo").textContent = "Notes request failed: " + safeText(msg.message || "Unknown error");
  } else if (msg.type === "uploadAck") {
    uploadAckBytes = Math.max(uploadAckBytes, Number(msg.bytes) || 0);
    const pending = uploadAckWaiters.splice(0);
    for (const waiter of pending) {
      if (uploadAckBytes >= waiter.target) { clearTimeout(waiter.timer); waiter.resolve(); }
      else uploadAckWaiters.push(waiter);
    }
  } else if (msg.type === "error") {
    const error = new Error(msg.message);
    if (uploadReadyReject) { uploadReadyReject(error); uploadReadyReject = null; uploadReadyResolve = null; }
    if (uploadCompleteReject) { uploadCompleteReject(error); uploadCompleteReject = null; uploadCompleteResolve = null; }
    if (activeDownload) {
      clearTimeout(activeDownload.startTimer);
      try { await activeDownload.writer.abort(); } catch { }
      activeDownload = null;
    }
    $("transferDetail").textContent = "Error: " + msg.message;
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
  const list = $("notesList");
  list.replaceChildren();
  const items = Array.isArray(response.items) ? response.items : [];
  const status = String(response.availability || "UNKNOWN").toUpperCase();
  const detail = safeText(response.detail || "");
  const count = response.sourceCount == null ? "unknown number of" : String(response.sourceCount);
  $("notesInfo").textContent = status === "CURRENT"
    ? `${items.length} readable text note(s) indexed from ${count} selected folder(s). Read-only access.`
    : detail || `Notes index: ${status.toLowerCase()}.`;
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
    title.textContent = safeText(note.title || "Untitled note");
    const sub = document.createElement("div");
    sub.className = "tiny muted";
    const size = Number(note.sizeBytes);
    const sizeText = size >= 0 ? `${(size / 1024).toFixed(size < 10240 ? 1 : 0)} KB` : "Size unknown";
    const modified = Number(note.modifiedAt) > 0
      ? new Date(Number(note.modifiedAt)).toLocaleString() : "Modified time unknown";
    sub.textContent = [safeText(note.source || "Selected folder"), safeText(note.mimeType || "text"),
      sizeText, modified].join(" · ");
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
  if (!dataChannel || dataChannel.readyState !== "open") {
    $("notesInfo").textContent = "Connect to the host first.";
    return;
  }
  $("notesInfo").textContent = "Opening note over the encrypted WebRTC channel…";
  $("noteReader").classList.add("hidden");
  dataChannel.send(JSON.stringify({ type: "notesRead", id: String(id || "") }));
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
  const list = $("notificationList");
  list.replaceChildren();
  if (!items.length) {
    const empty = document.createElement("p"); empty.className = "muted";
    empty.textContent = "No notification events have been stored yet."; list.append(empty); return;
  }
  for (const item of items) {
    const card = document.createElement("article"); card.className = "notification-item";
    const top = document.createElement("div"); top.className = "notification-top";
    const app = document.createElement("span"); app.textContent = safeText(item.appName || item.packageName || "Application");
    const time = document.createElement("time");
    time.textContent = item.postedAt ? new Date(Number(item.postedAt)).toLocaleString() : "Time unknown";
    top.append(app, time);
    const title = document.createElement("div"); title.className = "notification-title"; title.textContent = safeText(item.conversationTitle || item.title || "Notification");
    const body = document.createElement("div"); body.className = "notification-body";
    const messageLines = Array.isArray(item.messages) ? item.messages.map(m => [m.sender, m.text].filter(Boolean).join(": ")).filter(Boolean) : [];
    body.textContent = safeText(item.text || messageLines.join("\n") || item.subText || "");
    card.append(top, title, body);
    if (item.subText) {
      const sub = document.createElement("div"); sub.className = "tiny muted"; sub.textContent = safeText(item.subText); card.append(sub);
    }
    list.append(card);
  }
}

async function startVideoCall() {
  if (!activeDevice || !currentUser) return;
  if (callPeer) { $("callStatus").textContent = "A call is already active."; return; }
  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
    $("callStatus").textContent = "This browser does not support microphone access. Use a current browser over HTTPS."; return;
  }
  try {
    $("startCall").disabled = true;
    $("callStatus").textContent = "Requesting microphone permission…";
    callMicStream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true }, video: false });
    const base = `users/${currentUser.uid}/devices/${activeDevice}/sessions`;
    const sessionId = crypto.randomUUID().replaceAll("-", "");
    callSessionRef = ref(db, `${base}/${sessionId}`);
    await onDisconnect(callSessionRef).remove();
    callPeer = new RTCPeerConnection({ iceServers: activeIceServers, iceTransportPolicy: "all" });
    callPeer.addTransceiver("video", { direction: "recvonly" });
    for (const track of callMicStream.getAudioTracks()) callPeer.addTrack(track, callMicStream);
    callPeer.ontrack = async (event) => {
      const stream = event.streams && event.streams[0] ? event.streams[0] : new MediaStream([event.track]);
      $("remoteVideo").srcObject = stream;
      $("remoteVideo").classList.remove("hidden");
      try { await $("remoteVideo").play(); } catch (e) { $("callStatus").textContent = "Tap the video to allow playback: " + e.message; }
    };
    callPeer.onconnectionstatechange = () => {
      if (!callPeer) return;
      const state = callPeer.connectionState;
      if (state === "connected") {
        describeIceRoute(callPeer).then(route => { if (callPeer) $("callStatus").textContent = `Connected · device camera + two-way audio · ${route}`; });
      } else $("callStatus").textContent = `Call connection: ${state}`;
      if (state === "failed") {
        endVideoCall().then(() => { $("callStatus").textContent = "Call failed. Check relay status and device standby, then try again."; });
      }
    };

    const hostCandidatesRef = ref(db, `${base}/${sessionId}/hostCandidates`);
    const answerRef = ref(db, `${base}/${sessionId}/answer`);
    const errorRef = ref(db, `${base}/${sessionId}/error`);
    const pendingHostCandidates = [];
    callSessionUnsubscribers.push(onChildAdded(hostCandidatesRef, async (candidateSnap) => {
      if (!callPeer || !candidateSnap.exists()) return;
      const candidate = new RTCIceCandidate(candidateSnap.val());
      if (!callPeer.remoteDescription) { pendingHostCandidates.push(candidate); return; }
      try { await callPeer.addIceCandidate(candidate); } catch (e) { console.warn("Call ICE candidate rejected", e); }
    }));
    callSessionUnsubscribers.push(onValue(answerRef, async (answerSnap) => {
      if (!callPeer || !answerSnap.exists() || callPeer.currentRemoteDescription) return;
      try {
        await callPeer.setRemoteDescription(new RTCSessionDescription(answerSnap.val()));
        for (const candidate of pendingHostCandidates.splice(0)) await callPeer.addIceCandidate(candidate);
      } catch (e) { $("callStatus").textContent = "Could not accept device call answer: " + e.message; }
    }));
    callSessionUnsubscribers.push(onValue(errorRef, async (errorSnap) => {
      if (!errorSnap.exists()) return;
      const message = String(errorSnap.val() || "The device rejected the call.");
      await endVideoCall();
      $("callStatus").textContent = message;
    }));

    let sessionReady = false;
    const pendingCandidates = [];
    callPeer.onicecandidate = async (event) => {
      if (!event.candidate) return;
      if (!sessionReady) { pendingCandidates.push(event.candidate.toJSON()); return; }
      await push(ref(db, `${base}/${sessionId}/browserCandidates`), event.candidate.toJSON());
    };
    const offer = await callPeer.createOffer();
    await callPeer.setLocalDescription(offer);
    await set(callSessionRef, {
      kind: "call", createdAt: Date.now(), status: "waiting",
      clientInfo: await collectClientInfo(),
      offer: { type: callPeer.localDescription.type, sdp: callPeer.localDescription.sdp }
    });
    sessionReady = true;
    for (const candidate of pendingCandidates) await push(ref(db, `${base}/${sessionId}/browserCandidates`), candidate);
    $("endCall").disabled = false;
    $("callStatus").textContent = "Calling device…";
  } catch (error) {
    const message = "Could not start call: " + error.message;
    await endVideoCall();
    $("callStatus").textContent = message;
  } finally {
    $("startCall").disabled = false;
  }
}

async function endVideoCall() {
  for (const off of callSessionUnsubscribers.splice(0)) { try { off(); } catch { } }
  if (callPeer) { try { callPeer.close(); } catch { } callPeer = null; }
  if (callMicStream) { for (const track of callMicStream.getTracks()) track.stop(); callMicStream = null; }
  if (callSessionRef) { try { await remove(callSessionRef); } catch { } callSessionRef = null; }
  const video = $("remoteVideo");
  if (video.srcObject) { for (const track of video.srcObject.getTracks()) track.stop(); video.srcObject = null; }
  video.classList.add("hidden");
  $("endCall").disabled = true;
  if ($("callStatus")) $("callStatus").textContent = "No active call.";
}

$("loadNotifications").addEventListener("click", loadNotificationHistory);
$("loadNotes").addEventListener("click", loadNotes);
$("closeNoteReader").addEventListener("click", () => $("noteReader").classList.add("hidden"));
$("startCall").addEventListener("click", startVideoCall);
$("endCall").addEventListener("click", endVideoCall);

function renderFiles(items, path) {
  currentPath = path;
  $("breadcrumb").textContent = "/" + path;
  const list = $("fileList");
  list.replaceChildren();
  if (!items.length) { const p = document.createElement("p"); p.className = "muted"; p.textContent = "This folder is empty."; list.append(p); return; }
  for (const item of items) {
    const row = document.createElement("div"); row.className = "file-row";
    const icon = document.createElement("div"); icon.className = "file-icon"; icon.textContent = item.directory ? "📁" : iconFor(item.mimeType, item.name);
    const meta = document.createElement("div"); meta.className = "file-meta";
    const name = document.createElement("div"); name.className = "file-name"; name.textContent = item.name;
    const detail = document.createElement("div"); detail.className = "file-detail"; detail.textContent = item.directory ? "Folder" : `${niceSize(Number(item.size))} · ${item.mimeType || "file"}`;
    meta.append(name, detail);
    row.append(icon, meta);
    if (item.directory) {
      const open = document.createElement("button"); open.className = "secondary file-action"; open.textContent = "Open";
      open.addEventListener("click", () => requestList(item.path)); row.append(open);
    } else {
      const download = document.createElement("button"); download.className = "primary file-action"; download.textContent = "Download";
      download.disabled = !supportsLargeSave;
      download.title = supportsLargeSave ? "Stream to a file on this phone" : "Use a compatible Chrome browser to download large files safely";
      download.addEventListener("click", () => downloadFile(item)); row.append(download);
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
  try {
    const handle = await window.showSaveFilePicker({ suggestedName: item.name });
    const writer = await handle.createWritable();
    activeDownload = { writer, written: 0, expected: Number(item.size), queue: Promise.resolve() };
    showTransfer(item.name, "Waiting for device…");
    dataChannel.send(JSON.stringify({ type: "download", path: item.path, offset: 0 }));
    activeDownload.startTimer = setTimeout(async () => {
      if (!activeDownload) return;
      try { await activeDownload.writer.abort(); } catch { }
      activeDownload = null;
      $("transferDetail").textContent = "The device did not start the download. Check the connection and try again.";
    }, 60000);
  } catch (e) {
    if (e.name !== "AbortError") alert("Could not start download: " + e.message);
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

$("uploadInput").addEventListener("change", async (event) => {
  const file = event.target.files && event.target.files[0];
  event.target.value = "";
  if (!file || !dataChannel || dataChannel.readyState !== "open") return;
  if (activeDownload || activeUpload) { alert("Only one transfer can run at a time. Finish or cancel the current transfer first."); return; }
  activeUpload = true;
  try {
    showTransfer(file.name, "Preparing upload…");
    uploadAckBytes = 0;
    const ready = new Promise((resolve, reject) => { uploadReadyResolve = resolve; uploadReadyReject = reject; });
    const complete = new Promise((resolve, reject) => { uploadCompleteResolve = resolve; uploadCompleteReject = reject; });
    dataChannel.send(JSON.stringify({ type: "uploadStart", name: file.name, size: file.size, mimeType: file.type || "application/octet-stream", path: currentPath }));
    await withTimeout(ready, 30000, "The device did not prepare the upload in time.");
    const chunkSize = 32 * 1024;
    const ackWindow = 1024 * 1024;
    let sent = 0;
    let lastAckBoundary = 0;
    while (sent < file.size) {
      await waitForBuffer(dataChannel);
      const chunk = await file.slice(sent, Math.min(file.size, sent + chunkSize)).arrayBuffer();
      dataChannel.send(chunk);
      sent += chunk.byteLength;
      updateTransfer(sent, file.size);
      if (sent - lastAckBoundary >= ackWindow) {
        await waitForUploadAck(sent);
        lastAckBoundary = sent;
      }
    }
    dataChannel.send(JSON.stringify({ type: "uploadEnd" }));
    const result = await withTimeout(complete, 60000, "The device did not confirm that the upload was saved.");
    if (Number(result.size) !== file.size) throw new Error("The device confirmed a different file size. Do not rely on this upload; check the destination folder.");
    uploadCompleteReject = null;
    $("transferName").textContent = result.name || file.name;
    $("transferDetail").textContent = "Uploaded and size-verified.";
    setTimeout(() => { hideTransfer(); requestList(currentPath); }, 2500);
  } catch (e) {
    rejectPendingTransfers(e);
    $("transferDetail").textContent = "Upload failed: " + e.message;
    if (dataChannel && dataChannel.readyState === "open") dataChannel.send(JSON.stringify({ type: "cancelTransfer" }));
  } finally {
    activeUpload = false;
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

async function disconnectRemote() {
  await endVideoCall();
  for (const off of sessionUnsubscribers.splice(0)) { try { off(); } catch { } }
  rejectPendingTransfers(new Error("Disconnected."));
  if (activeDownload) { clearTimeout(activeDownload.startTimer); try { await activeDownload.writer.abort(); } catch { } activeDownload = null; }
  if (dataChannel) { try { dataChannel.close(); } catch { } dataChannel = null; }
  if (peer) { try { peer.close(); } catch { } peer = null; }
  if (activeSessionRef) { try { await remove(activeSessionRef); } catch { } activeSessionRef = null; }
  activeDevice = null;
  hideTransfer();
}
