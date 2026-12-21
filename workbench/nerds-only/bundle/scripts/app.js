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
  let requestSequence = 0;

  const $ = (id) => document.getElementById(id);
  const text = (value) => String(value == null ? "" : value);
  function escapeHtml(value) {
    return text(value).replace(/[&<>"']/g, character => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[character]);
  }

  function hostAvailable() {
    return !!(window.HomeHostPlugin &&
      typeof window.HomeHostPlugin.postMessage === "function");
  }

  function request(method, payload) {
    return new Promise((resolve, reject) => {
      if (!hostAvailable()) {
        reject(new Error("HomeHost plugin runtime is unavailable in this preview."));
        return;
      }
      const id = "nerds-" + (++requestSequence);
      pending.set(id, { resolve, reject });
      try {
        window.HomeHostPlugin.postMessage(JSON.stringify({
          apiVersion: 1, requestId: id, method: method, payload: payload || {}
        }));
      } catch (error) {
        pending.delete(id);
        reject(error);
      }
      window.setTimeout(() => {
        if (pending.has(id)) {
          pending.delete(id);
          reject(new Error("HomeHost did not respond to this request."));
        }
      }, 12000);
    });
  }

  if (window.HomeHostPlugin) {
    window.HomeHostPlugin.onmessage = function (event) {
      let response = event && event.data;
      if (typeof response === "string") {
        try { response = JSON.parse(response); }
        catch (_) { return; }
      }
      if (!response || !response.requestId) return;
      const item = pending.get(response.requestId);
      if (!item) return;
      pending.delete(response.requestId);
      if (response.ok) item.resolve(response.data || {});
      else item.reject(new Error(response.message || "HomeHost rejected the request."));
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
    try {
      const verification = request("security.unlock", { safetyKey: key });
      key = "";
      const result = await verification;
      if (result.unlocked !== true) throw new Error("The safety key was not accepted.");
      state.unlocked = true;
      input.value = "";
      $("lock-screen").classList.add("hidden");
      $("workspace").classList.remove("hidden");
      await loadHostData();
      render();
    } catch (error) {
      setMessage(error.message || "Could not verify the safety key.", "error");
    }
  }

  function lock() {
    // Lock the UI immediately; ask the host to clear its session asynchronously.
    request("security.lock", {}).catch(() => {});
    state.unlocked = false;
    state.snapshot = null;
    state.notes = null;
    state.capabilities = null;
    if ($("note-dialog").open) $("note-dialog").close();
    $("workspace").classList.add("hidden");
    $("lock-screen").classList.remove("hidden");
    $("safety-key").value = "";
    setMessage("Workspace locked. The next entry requires the safety key.", "");
  }

  async function loadHostData() {
    try {
      state.snapshot = await request("deviceStatus.getSnapshot", {});
    } catch (error) {
      state.snapshot = { availability: "UNAVAILABLE", detail: error.message, devices: [] };
    }
    try {
      state.notes = await request("notes.list", {});
    } catch (error) {
      state.notes = {
        notes: { availability: "UNAVAILABLE", detail: error.message },
        selected_source_count: { availability: "UNAVAILABLE", detail: error.message }
      };
    }
    try {
      state.capabilities = await request("capabilities.get", {});
    } catch (error) {
      state.capabilities = { availability: "UNAVAILABLE", detail: error.message, capabilities: [] };
    }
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
      if (!state.unlocked) return;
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
      button.classList.toggle("active", button.dataset.page === state.page);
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
        state.page = button.dataset.page;
        render();
      });
    });
  }

  bindEvents();
  if (!hostAvailable()) setMessage("HomeHost host runtime is not connected. This bundle preview cannot unlock or show private data.", "error");
  else setMessage("Safety key verification is handled by HomeHost.", "");
})();
