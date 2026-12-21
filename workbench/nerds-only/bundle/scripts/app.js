/* HomeHost Nerds Only plugin bundle.
 * This UI does not implement its own privileged access. All safety-key checks
 * and device capabilities are requested from the verified HomeHost host runtime.
 */
(function () {
  "use strict";

  const WORKSPACES = ["CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"];
  const TITLES = {
    CORE: ["Command overview", "Your private control room, based on host-reported state."],
    NODES: ["Device nodes", "Identity, reachability and permissions reported by HomeHost."],
    DATA: ["Storage & transfers", "Measured storage and real transfer activity. No assumed values."],
    NOTES: ["Shared Notes", "Read-only notes from folders explicitly approved in HomeHost."],
    COMMS: ["Communications", "Session readiness and communication capability boundaries."],
    SYSTEMS: ["Systems & privacy", "Host capability status, diagnostics and privacy controls."]
  };

  const state = { unlocked: false, theme: "jarvis", page: "CORE", snapshot: null, notes: null, capabilities: null };
  const pending = new Map();
  const METHOD_ALLOWLIST = Object.freeze([
    "security.unlock",
    "security.lock",
    "deviceStatus.getSnapshot",
    "notes.list",
    "notes.read",
    "capabilities.get"
  ]);
  const METHOD_SET = new Set(METHOD_ALLOWLIST);
  const AVAILABILITIES = new Set([
    "CURRENT", "STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"
  ]);
  const MAX_REQUEST_CHARS = 16384;
  const MAX_RESPONSE_CHARS = 65536;
  const MAX_PENDING_REQUESTS = 16;
  const MAX_REQUEST_ID_CHARS = 64;
  const MAX_NOTE_ID_CHARS = 256;
  const REQUEST_TIMEOUT_MS = 12000;
  let requestSequence = 0;
  let sessionGeneration = 0;

  const $ = (id) => document.getElementById(id);
  const text = (value) => String(value == null ? "" : value);
  function escapeHtml(value) {
    return text(value).replace(/[&<>"']/g, character => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[character]);
  }

  function isPlainObject(value) {
    if (value === null || typeof value !== "object" || Array.isArray(value)) return false;
    const prototype = Object.getPrototypeOf(value);
    return prototype === Object.prototype || prototype === null;
  }

  function hasExactKeys(value, keys) {
    if (!isPlainObject(value)) return false;
    const actual = Object.keys(value).sort();
    const expected = keys.slice().sort();
    return actual.length === expected.length &&
      actual.every((key, index) => key === expected[index]);
  }

  function validatePayload(method, payload) {
    if (!METHOD_SET.has(method) || !isPlainObject(payload)) return false;
    if (method === "security.unlock") {
      return hasExactKeys(payload, ["safetyKey"]) &&
        typeof payload.safetyKey === "string" &&
        payload.safetyKey.trim().length > 0 &&
        payload.safetyKey.length <= 1024;
    }
    if (method === "notes.read") {
      return hasExactKeys(payload, ["noteId"]) &&
        typeof payload.noteId === "string" &&
        payload.noteId.trim().length > 0 &&
        payload.noteId.length <= MAX_NOTE_ID_CHARS;
    }
    return hasExactKeys(payload, []);
  }

  function validReport(report, expectedValueType) {
    if (!isPlainObject(report) || !AVAILABILITIES.has(report.availability) ||
        typeof report.source !== "string" || report.source.length > 128) return false;
    const hasValue = Object.prototype.hasOwnProperty.call(report, "value");
    if (report.availability === "CURRENT" || report.availability === "STALE") {
      if (!hasValue || !Number.isFinite(report.observed_at_ms)) return false;
      if (expectedValueType === "array" && !Array.isArray(report.value)) return false;
      if (expectedValueType === "number" &&
          (typeof report.value !== "number" || !Number.isFinite(report.value))) return false;
    } else if (hasValue) {
      return false;
    }
    return true;
  }

  function validateMethodResult(method, data, noteId) {
    if (!isPlainObject(data)) return false;
    if (method === "security.unlock") {
      return hasExactKeys(data, ["unlocked"]) && data.unlocked === true;
    }
    if (method === "security.lock") {
      return hasExactKeys(data, ["locked"]) && data.locked === true;
    }
    if (method === "deviceStatus.getSnapshot") {
      return AVAILABILITIES.has(data.availability) &&
        validReport(data.devices, "array");
    }
    if (method === "notes.list") {
      return hasExactKeys(data, ["notes", "selected_source_count"]) &&
        validReport(data.notes, "array") &&
        validReport(data.selected_source_count, "number");
    }
    if (method === "notes.read") {
      if (data.noteId !== noteId || !AVAILABILITIES.has(data.availability)) return false;
      if (data.availability === "CURRENT") return typeof data.text === "string";
      return !Object.prototype.hasOwnProperty.call(data, "text");
    }
    if (method === "capabilities.get") {
      return hasExactKeys(data, ["capabilities"]) &&
        Array.isArray(data.capabilities) &&
        data.capabilities.every(item =>
          isPlainObject(item) &&
          typeof item.id === "string" &&
          typeof item.label === "string" &&
          typeof item.source === "string" &&
          AVAILABILITIES.has(item.availability)
        );
    }
    return false;
  }

  function settlePending(id, callback) {
    const item = pending.get(id);
    if (!item) return false;
    pending.delete(id);
    window.clearTimeout(item.timer);
    callback(item);
    return true;
  }

  function clearPendingRequests(reason, shouldClear) {
    for (const [id, item] of pending.entries()) {
      if (shouldClear && !shouldClear(item)) continue;
      pending.delete(id);
      window.clearTimeout(item.timer);
      item.reject(new Error(reason));
    }
  }

  function hostAvailable() {
    return !!(window.HomeHostPlugin &&
      typeof window.HomeHostPlugin.postMessage === "function");
  }

  function request(method, payload) {
    return new Promise((resolve, reject) => {
      if (!METHOD_SET.has(method) || !validatePayload(method, payload)) {
        reject(new Error("HomeHost request is not part of the supported SDK v1 contract."));
        return;
      }
      if (method !== "security.unlock" && method !== "security.lock" && !state.unlocked) {
        reject(new Error("Unlock Nerds Only before requesting host data."));
        return;
      }
      if (!hostAvailable()) {
        reject(new Error("HomeHost plugin runtime is unavailable in this preview."));
        return;
      }
      if (pending.size >= MAX_PENDING_REQUESTS) {
        reject(new Error("HomeHost request limit reached. Try again."));
        return;
      }

      const id = "nerds-" + (++requestSequence);
      if (id.length > MAX_REQUEST_ID_CHARS) {
        reject(new Error("HomeHost request ID limit reached."));
        return;
      }
      const message = JSON.stringify({
        apiVersion: 1, requestId: id, method: method, payload: payload
      });
      if (message.length > MAX_REQUEST_CHARS) {
        reject(new Error("HomeHost request exceeds the SDK v1 message limit."));
        return;
      }

      const generation = sessionGeneration;
      const expectedNoteId = method === "notes.read" ? payload.noteId : null;
      const timer = window.setTimeout(() => {
        settlePending(id, item => item.reject(new Error("HomeHost did not respond to this request.")));
      }, REQUEST_TIMEOUT_MS);
      pending.set(id, { resolve, reject, timer, generation, method, expectedNoteId });
      try {
        window.HomeHostPlugin.postMessage(message);
      } catch (_) {
        settlePending(id, item => item.reject(new Error("HomeHost could not receive this request.")));
      }
    });
  }

  if (window.HomeHostPlugin) {
    window.HomeHostPlugin.onmessage = function (event) {
      const serialized = event && event.data;
      if (typeof serialized !== "string" || serialized.length > MAX_RESPONSE_CHARS) return;
      let response;
      try { response = JSON.parse(serialized); }
      catch (_) { return; }
      if (!isPlainObject(response) ||
          typeof response.requestId !== "string" ||
          response.requestId.length === 0 ||
          response.requestId.length > MAX_REQUEST_ID_CHARS) return;

      const item = pending.get(response.requestId);
      if (!item) return;
      if (item.generation !== sessionGeneration) {
        settlePending(response.requestId, pendingItem =>
          pendingItem.reject(new Error("Workspace session changed before the response arrived.")));
        return;
      }

      if (response.ok === true) {
        if (!hasExactKeys(response, ["requestId", "ok", "data"]) ||
            !validateMethodResult(item.method, response.data, item.expectedNoteId)) {
          settlePending(response.requestId, pendingItem =>
            pendingItem.reject(new Error("HomeHost returned an invalid SDK v1 response.")));
          return;
        }
        settlePending(response.requestId, pendingItem => pendingItem.resolve(response.data));
        return;
      }

      if (response.ok === false &&
          hasExactKeys(response, ["requestId", "ok", "code", "message"]) &&
          typeof response.code === "string" &&
          /^[A-Z0-9_]{1,64}$/.test(response.code) &&
          typeof response.message === "string" &&
          response.message.length > 0 &&
          response.message.length <= 512) {
        settlePending(response.requestId, pendingItem =>
          pendingItem.reject(new Error(response.message)));
        return;
      }

      settlePending(response.requestId, pendingItem =>
        pendingItem.reject(new Error("HomeHost returned an invalid SDK v1 response.")));
    };
  }

  function setMessage(message, kind) {
    const node = $("lock-message");
    node.textContent = message;
    node.className = "inline-message" + (kind ? " " + kind : "");
  }

  async function unlock(event) {
    event.preventDefault();
    const input = $("safety-key");
    let key = input.value;
    if (!key.trim()) {
      setMessage("Enter the safety key to continue.", "error");
      return;
    }
    input.value = "";
    setMessage("Verifying safety key with HomeHost…");
    const generation = sessionGeneration;
    try {
      const verification = request("security.unlock", { safetyKey: key });
      key = "";
      const result = await verification;
      if (generation !== sessionGeneration) return;
      if (result.unlocked !== true) throw new Error("The safety key was not accepted.");
      state.unlocked = true;
      $("lock-screen").classList.add("hidden");
      $("workspace").classList.remove("hidden");
      await loadHostData(generation);
      if (generation === sessionGeneration && state.unlocked) render();
    } catch (error) {
      if (generation === sessionGeneration) {
        setMessage(error.message || "Could not verify the safety key.", "error");
      }
    }
  }

  function lock() {
    // Invalidate in-flight responses and clear the UI before asking the host to lock.
    sessionGeneration += 1;
    state.unlocked = false;
    state.snapshot = null;
    state.notes = null;
    state.capabilities = null;
    clearPendingRequests("Workspace locked.");
    request("security.lock", {}).catch(() => {});
    if ($("note-dialog").open) $("note-dialog").close();
    $("note-dialog-title").textContent = "";
    $("note-dialog-body").textContent = "";
    $("workspace").classList.add("hidden");
    $("lock-screen").classList.remove("hidden");
    $("safety-key").value = "";
    setMessage("Workspace locked. The next entry requires the safety key.", "");
  }

  async function loadHostData(generation) {
    const isActive = () => generation === sessionGeneration && state.unlocked;
    try {
      const snapshot = await request("deviceStatus.getSnapshot", {});
      if (!isActive()) return;
      state.snapshot = snapshot;
    } catch (error) {
      if (!isActive()) return;
      state.snapshot = {
        availability: "UNAVAILABLE",
        devices: { availability: "UNAVAILABLE", source: "host", detail: error.message },
        detail: error.message
      };
    }
    if (!isActive()) return;
    try {
      const notes = await request("notes.list", {});
      if (!isActive()) return;
      state.notes = notes;
    } catch (error) {
      if (!isActive()) return;
      state.notes = {
        notes: { availability: "UNAVAILABLE", source: "host", detail: error.message },
        selected_source_count: { availability: "UNAVAILABLE", source: "host", detail: error.message }
      };
    }
    if (!isActive()) return;
    try {
      const capabilities = await request("capabilities.get", {});
      if (!isActive()) return;
      state.capabilities = capabilities;
    } catch (error) {
      if (!isActive()) return;
      state.capabilities = { availability: "UNAVAILABLE", detail: error.message, capabilities: [] };
    }
    if (!isActive()) return;
    const available = state.snapshot && state.snapshot.availability === "CURRENT";
    $("host-state").textContent = available ? "HOST REPORTS CURRENT" : "HOST DATA UNAVAILABLE";
    $("host-dot").style.background = available ? "var(--success)" : "var(--accent-2)";
    $("footer-state").textContent = available ? "HOST REPORTS RECEIVED" : "WAITING FOR HOST REPORTS";
  }

  function reportValue(report, formatter) {
    if (!report || !report.availability) return "UNKNOWN";
    if (report.availability === "CURRENT") return formatter ? formatter(report.value) : text(report.value);
    if (report.availability === "STALE") return "STALE";
    return report.availability.replaceAll("_", " ");
  }

  function reportDetail(report) {
    if (!report) return "No report was supplied by HomeHost.";
    if (report.detail) return report.detail;
    if (report.source) return "Source: " + report.source;
    return "No additional host detail.";
  }

  function notesAvailability(noteListResult) {
    const notesReport = noteListResult && noteListResult.notes;
    return notesReport && notesReport.availability || "UNKNOWN";
  }

  function panel(label, value, note, extraClass) {
    return '<article class="panel ' + (extraClass || '') + '">' +
      '<p class="panel-label">' + escapeHtml(label) + '</p>' +
      '<p class="panel-value">' + escapeHtml(value) + '</p>' +
      '<p class="panel-note">' + escapeHtml(note) + '</p></article>';
  }

  function row(label, value, note) {
    return '<div class="list-row"><div><b>' + escapeHtml(label) +
      '</b><small>' + escapeHtml(note || "") + '</small></div><span class="state-chip">' +
      escapeHtml(value) + '</span></div>';
  }

  function empty(note) {
    return '<div class="empty-state">' + escapeHtml(note) + '</div>';
  }

  function pageHeader(name, tag) {
    const title = TITLES[name];
    return '<div class="page-head"><div><h3>' + escapeHtml(title[0]) +
      '</h3><p>' + escapeHtml(title[1]) +
      '</p></div><span class="page-tag">' + escapeHtml(tag || "READ ONLY") +
      '</span></div>';
  }

  function deviceList() {
    const report = state.snapshot && state.snapshot.devices;
    if (!report || report.availability !== "CURRENT") {
      return empty(reportDetail(report) + " Device records are not available yet.");
    }
    const devices = Array.isArray(report.value) ? report.value : [];
    if (!devices.length) return empty("HomeHost has not reported any devices. This is not a statement that no devices exist.");
    return devices.map(device =>
      row(device.name || device.model || "Unidentified device",
        reportValue(device.connection),
        [device.manufacturer, device.model, device.os_version].filter(Boolean).join(" · ") || "Identity details unavailable")
    ).join("");
  }

  function renderCore() {
    const devicesReport = state.snapshot && state.snapshot.devices;
    const count = devicesReport && devicesReport.availability === "CURRENT"
      ? String(Array.isArray(devicesReport.value) ? devicesReport.value.length : "—") : "UNKNOWN";
    const status = state.snapshot ? state.snapshot.availability || "UNKNOWN" : "UNKNOWN";
    return pageHeader("CORE", "OVERVIEW") +
      '<div class="card-grid">' +
      panel("HOST FEED", status, state.snapshot && state.snapshot.detail || "The host is the source of truth.") +
      panel("REGISTERED NODES", count, "Only current host reports are counted.") +
      panel("PLUGIN ACCESS", "UNLOCKED", "Safety key accepted for this session.") +
      '<article class="panel wide"><p class="panel-label">DEVICE NETWORK</p>' +
      (devicesReport && devicesReport.availability === "CURRENT" ? deviceList() : empty(reportDetail(devicesReport))) +
      '</article><article class="panel"><p class="panel-label">BOUNDARY</p><p class="panel-value">HOST-LED</p>' +
      '<p class="panel-note">The plugin cannot grant permissions or claim an operation succeeded without a host response.</p></article></div>';
  }

  function renderNodes() {
    return pageHeader("NODES", "DEVICE INVENTORY") +
      '<div class="card-grid"><article class="panel full">' +
      '<p class="panel-label">REGISTERED DEVICES</p>' + deviceList() +
      '</article>' +
      panel("PAIRING", "NOT EXPOSED", "Pairing and revocation are controlled by HomeHost and remain a separate unfinished milestone.") +
      panel("DEVICE TRUST", "HOST-OWNED", "The plugin cannot enrol or approve a device by itself.") +
      panel("PERMISSIONS", "LOCAL ONLY", "Each Android device must grant its own permissions.") + '</div>';
  }

  function renderData() {
    const report = state.snapshot && state.snapshot.devices;
    const devices = report && report.availability === "CURRENT" && Array.isArray(report.value) ? report.value : [];
    const storage = devices.map(d => d.storage && d.storage.availability === "CURRENT" ? d.storage.value : null).filter(Boolean);
    const storageText = storage.length ? storage.length + " REPORTS" : "UNKNOWN";
    return pageHeader("DATA", "STORAGE & TRANSFERS") +
      '<div class="card-grid">' +
      panel("STORAGE REPORTS", storageText, "Measured host reports only; no guessed free-space values.") +
      panel("ACTIVE TRANSFERS", "NOT REPORTED", "Transfer controls and resumable transfer remain host capabilities to implement and test.") +
      panel("ACCESS MODEL", "OWNER GRANT", "The host owns storage permissions and selected-folder access.") +
      '<article class="panel full"><p class="panel-label">TRANSFER ACTIVITY</p>' +
      empty("No current transfer feed has been supplied by HomeHost.") + '</article></div>';
  }

  function renderNotes() {
    const notesReport = state.notes && state.notes.notes;
    let content = "";
    if (notesReport && notesReport.availability === "CURRENT" && Array.isArray(notesReport.value)) {
      content = notesReport.value.length
        ? notesReport.value.map(n =>
            '<div class="list-row"><div><b>' + escapeHtml(n.title || "Untitled note") +
            '</b><small>' + escapeHtml(n.source_label || n.mime_type || "Host-approved note") +
            '</small></div><button type="button" class="action-button" data-note-read="' +
            escapeHtml(n.id) + '">READ</button></div>'
          ).join("")
        : empty("No note entries have been reported from the folders selected in HomeHost.");
    } else {
      content = empty(reportDetail(notesReport) + " Select and grant folders in HomeHost first.");
    }
    return pageHeader("NOTES", "OWNER-APPROVED CONTENT") +
      '<div class="card-grid"><article class="panel full"><p class="panel-label">SHARED NOTES</p>' +
      content + '</article><article class="panel full"><p class="panel-label">PRIVACY</p>' +
      '<p class="panel-note">The plugin does not browse other apps’ private databases, decrypt protected stores or change notes. The host exposes only folders and note IDs the owner has authorised.</p></article></div>';
  }

  async function openNote(noteId) {
    if (!noteId) return;
    const dialog = $("note-dialog");
    $("note-dialog-title").textContent = "Loading note…";
    $("note-dialog-body").textContent = "HomeHost is checking the selected note permission.";
    if (!dialog.open) dialog.showModal();
    try {
      const result = await request("notes.read", { noteId: noteId });
      if (!state.unlocked || state.page !== "NOTES") return;
      if (result.noteId !== noteId) {
        throw new Error("HomeHost returned a different note identifier.");
      }
      $("note-dialog-title").textContent = result.title || "Shared note";
      if (result.availability !== "CURRENT") {
        $("note-dialog-body").textContent = result.detail ||
          ("Note state: " + (result.availability || "UNKNOWN").replaceAll("_", " "));
        return;
      }
      if (typeof result.text !== "string") {
        $("note-dialog-title").textContent = "Note unavailable";
        $("note-dialog-body").textContent = "HomeHost returned no readable note content.";
        return;
      }
      $("note-dialog-body").textContent = result.text;
    } catch (error) {
      if (!state.unlocked || state.page !== "NOTES") return;
      $("note-dialog-title").textContent = "Note unavailable";
      $("note-dialog-body").textContent = error.message || "HomeHost could not read this note.";
    }
  }

  function renderComms() {
    return pageHeader("COMMS", "COMMUNICATIONS") +
      '<div class="card-grid">' +
      panel("DURABLE MESSAGING", "NOT COMPLETE", "The full messaging and sync path remains part of the project roadmap.") +
      panel("CALL READINESS", "HOST CONTROLLED", "Calls require explicit permissions, a live host session and end-to-end testing.") +
      panel("REMOTE SESSION", "NOT EXPOSED", "The plugin cannot create a privileged remote session by itself.") +
      '<article class="panel full"><p class="panel-label">COMMUNICATION BOUNDARY</p>' +
      empty("Messaging, calls and remote sessions will appear here as their host-side capabilities are completed. No success state is simulated.") +
      '</article></div>';
  }

  function renderSystems() {
    const available = state.snapshot && state.snapshot.availability || "UNKNOWN";
    const notes = notesAvailability(state.notes);
    const capabilityItems = state.capabilities && Array.isArray(state.capabilities.capabilities)
      ? state.capabilities.capabilities : [];
    const capabilityRows = capabilityItems.length
      ? capabilityItems.map(item => row(item.label || item.id || "Host capability",
          item.availability || item.state || "UNKNOWN",
          item.detail || "Reported by HomeHost")).join("")
      : empty(state.capabilities && state.capabilities.detail
          ? state.capabilities.detail : "No capability matrix has been supplied by HomeHost.");
    return pageHeader("SYSTEMS", "PRIVACY & DIAGNOSTICS") +
      '<div class="card-grid">' +
      panel("DEVICE STATUS FEED", available, "Read-only response from the HomeHost host API.") +
      panel("NOTES FEED", notes, "Read-only response from host-approved document grants.") +
      panel("SAFETY KEY", "SESSION LOCK", "Locking this workspace clears the in-memory unlock state.") +
      '<article class="panel full"><p class="panel-label">HOST CAPABILITY MATRIX</p>' +
      capabilityRows + '</article>' +
      '<article class="panel full"><p class="panel-label">PLATFORM GUARANTEES</p>' +
      row("Android permissions", "HOST-OWNED", "The plugin cannot grant itself camera, microphone, storage or notification access.") +
      row("Data freshness", "EXPLICIT", "Current, stale, unavailable, not-authorised, unknown and error remain distinct.") +
      row("Plugin content", "VERIFIED", "HomeHost must verify the bundle before loading any local UI.") +
      row("External content", "BLOCKED", "This plugin requires local assets and does not fetch scripts or frames from the network.") +
      '</article></div>';
  }

  function render() {
    if (!state.unlocked) return;
    document.body.dataset.theme = state.theme;
    document.querySelectorAll("[data-theme-choice]").forEach(button => {
      button.setAttribute("aria-pressed", String(button.dataset.themeChoice === state.theme));
    });
    document.querySelectorAll("[data-page]").forEach(button => {
      const isCurrentPage = button.dataset.page === state.page;
      button.classList.toggle("active", isCurrentPage);
      button.setAttribute("aria-current", isCurrentPage ? "page" : "false");
    });
    const renderers = {
      CORE: renderCore, NODES: renderNodes, DATA: renderData,
      NOTES: renderNotes, COMMS: renderComms, SYSTEMS: renderSystems
    };
    $("page-content").innerHTML = renderers[state.page]();
    document.querySelectorAll("[data-note-read]").forEach(button => {
      button.addEventListener("click", () => openNote(button.dataset.noteRead));
    });
    $("welcome-kicker").textContent = state.theme === "jarvis"
      ? "SYSTEMS / LIVE HOST REPORTS / READ ONLY"
      : "MOCHI MODE / YOUR DEVICES / READ ONLY";
    $("welcome-title").textContent = state.theme === "jarvis"
      ? "Good to see you."
      : "Welcome back, friend.";
    $("welcome-copy").textContent = state.theme === "jarvis"
      ? "A precise view of what HomeHost has actually reported."
      : "A softer view of the same real host data. Nothing is guessed.";
  }

  function bindEvents() {
    $("safety-form").addEventListener("submit", unlock);
    $("toggle-key").addEventListener("click", () => {
      const input = $("safety-key");
      const visible = input.type === "text";
      input.type = visible ? "password" : "text";
      $("toggle-key").textContent = visible ? "SHOW" : "HIDE";
      $("toggle-key").setAttribute("aria-label", visible ? "Show safety key" : "Hide safety key");
    });
    $("lock-now").addEventListener("click", lock);
    $("note-dialog-close").addEventListener("click", () => $("note-dialog").close());
    $("note-dialog").addEventListener("click", event => {
      if (event.target === $("note-dialog")) $("note-dialog").close();
    });
    document.querySelectorAll("[data-theme-choice]").forEach(button => {
      button.addEventListener("click", () => {
        state.theme = button.dataset.themeChoice;
        render();
      });
    });
    document.querySelectorAll("[data-page]").forEach(button => {
      button.addEventListener("click", () => {
        const nextPage = button.dataset.page;
        if (nextPage !== state.page) {
          clearPendingRequests("Workspace view changed.", item => item.method === "notes.read");
          if ($("note-dialog").open) $("note-dialog").close();
          $("note-dialog-title").textContent = "";
          $("note-dialog-body").textContent = "";
        }
        state.page = nextPage;
        render();
      });
    });
  }

  bindEvents();
  if (!hostAvailable()) setMessage("HomeHost host runtime is not connected. This bundle preview cannot unlock or show private data.", "error");
  else setMessage("Safety key verification is handled by HomeHost.", "");
})();
