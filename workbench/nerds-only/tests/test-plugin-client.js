"use strict";

const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const appPath = path.join(__dirname, "..", "bundle", "scripts", "app.js");
const appSource = fs.readFileSync(appPath, "utf8");

function makeElement() {
  const listeners = new Map();
  const classes = new Set();
  return {
    value: "",
    type: "password",
    textContent: "",
    className: "",
    style: {},
    dataset: {},
    attributes: {},
    open: false,
    listeners,
    classList: {
      add(value) { classes.add(value); },
      remove(value) { classes.delete(value); },
      contains(value) { return classes.has(value); },
      toggle(value, force) {
        const enabled = force === undefined ? !classes.has(value) : !!force;
        if (enabled) classes.add(value);
        else classes.delete(value);
        return enabled;
      }
    },
    addEventListener(name, callback) {
      const group = listeners.get(name) || [];
      group.push(callback);
      listeners.set(name, group);
    },
    setAttribute(name, value) { this.attributes[name] = String(value); },
    getAttribute(name) { return this.attributes[name] || null; },
    showModal() { this.open = true; },
    close() { this.open = false; }
  };
}

function boot() {
  const ids = [
    "lock-message", "safety-key", "safety-form", "lock-screen", "workspace",
    "host-state", "host-dot", "footer-state", "note-dialog", "note-dialog-title",
    "note-dialog-body", "note-dialog-close", "toggle-key", "lock-now",
    "welcome-kicker", "welcome-title", "welcome-copy", "page-content"
  ];
  const elements = Object.fromEntries(ids.map(id => [id, makeElement()]));
  elements.workspace.classList.add("hidden");
  const requests = [];
  const requestHistory = [];
  const timers = new Map();
  const pageButtons = [makeElement(), makeElement()];
  pageButtons[0].dataset.page = "NOTES";
  pageButtons[1].dataset.page = "CORE";
  const noteButtons = [makeElement()];
  noteButtons[0].dataset.noteRead = "note-1";
  const themeButtons = [makeElement(), makeElement()];
  themeButtons[0].dataset.themeChoice = "mochi";
  themeButtons[1].dataset.themeChoice = "jarvis";
  let nextTimerId = 1;

  const bridge = {
    onmessage: null,
    postMessage(serialized) {
      assert.equal(typeof serialized, "string", "bridge requests must be JSON strings");
      assert.ok(serialized.length <= 16384, "request must be bounded");
      const request = JSON.parse(serialized);
      requests.push(request);
      requestHistory.push(request);
    }
  };
  const window = {
    HomeHostPlugin: bridge,
    setTimeout(callback, delay) {
      const id = nextTimerId++;
      timers.set(id, { callback, delay });
      return id;
    },
    clearTimeout(id) { timers.delete(id); }
  };
  const document = {
    body: { dataset: {} },
    getElementById(id) {
      assert.ok(elements[id], "unexpected element lookup: " + id);
      return elements[id];
    },
    querySelectorAll(selector) {
      if (selector === "[data-page]") return pageButtons;
      if (selector === "[data-note-read]") return noteButtons;
      if (selector === "[data-theme-choice]") return themeButtons;
      return [];
    }
  };
  const context = vm.createContext({ window, document });
  vm.runInContext(appSource, context, { filename: "app.js" });

  function fire(elementId, eventName, event) {
    const callbacks = elements[elementId].listeners.get(eventName) || [];
    assert.ok(callbacks.length, "no handler registered for " + elementId + ":" + eventName);
    return callbacks[0](event || {});
  }
  function fireButton(button, eventName, event) {
    const callbacks = button.listeners.get(eventName) || [];
    assert.ok(callbacks.length, "no handler registered for test button " + eventName);
    return callbacks[0](event || {});
  }
  function reply(request, data) {
    bridge.onmessage({
      data: JSON.stringify({ requestId: request.requestId, ok: true, data })
    });
  }
  function errorReply(request, code, message) {
    bridge.onmessage({
      data: JSON.stringify({ requestId: request.requestId, ok: false, code, message })
    });
  }
  function takeRequest(method) {
    const request = requests.shift();
    assert.ok(request, "expected bridge request: " + method);
    assert.equal(request.method, method);
    assert.equal(request.apiVersion, 1);
    assert.deepEqual(Object.keys(request).sort(), ["apiVersion", "method", "payload", "requestId"]);
    assert.equal(typeof request.requestId, "string");
    assert.ok(request.requestId.length > 0 && request.requestId.length <= 64);
    return request;
  }
  function runTimeout(id) {
    const timer = timers.get(id);
    assert.ok(timer, "expected pending timer " + id);
    timers.delete(id);
    timer.callback();
  }
  return {
    elements, requests, requestHistory, timers, pageButtons, noteButtons, themeButtons,
    document, bridge, fire, fireButton, reply, errorReply, takeRequest, runTimeout
  };
}

function currentDeviceSnapshot() {
  return {
    availability: "CURRENT",
    devices: {
      availability: "CURRENT",
      source: "device-status-test",
      observed_at_ms: 1797854400000,
      value: []
    }
  };
}

function currentNotesList(title = "Approved note") {
  return {
    notes: {
      availability: "CURRENT",
      source: "notes-test",
      observed_at_ms: 1797854400000,
      value: [{
        id: "note-1",
        title: title,
        mime_type: "text/plain",
        size_bytes: 12,
        modified_at_ms: 1797854300000,
        source_label: "Approved folder"
      }]
    },
    selected_source_count: {
      availability: "CURRENT",
      source: "notes-test",
      observed_at_ms: 1797854400000,
      value: 1
    }
  };
}

async function flushMicrotasks() {
  for (let index = 0; index < 8; index += 1) await Promise.resolve();
}

async function testStringResponseAndRequestCorrelation() {
  const app = boot();
  app.elements["safety-key"].value = "sensitive-test-key";
  const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
  const unlockRequest = app.takeRequest("security.unlock");
  assert.equal(unlockRequest.payload.safetyKey, "sensitive-test-key");
  assert.equal(app.elements["safety-key"].value, "", "key input must clear immediately");

  // WebMessageListener replies are serialized strings. Objects and malformed
  // strings are ignored; an unknown request ID cannot settle the real request.
  app.bridge.onmessage({ data: { requestId: unlockRequest.requestId, ok: true, data: { unlocked: true } } });
  app.bridge.onmessage({ data: "{not-json" });
  app.bridge.onmessage({
    data: JSON.stringify({ requestId: "unknown-id", ok: true, data: { unlocked: true } })
  });
  assert.ok(app.timers.size > 0, "unmatched/malformed responses must not consume the real request");
  app.reply(unlockRequest, { unlocked: true });
  await flushMicrotasks();

  const deviceRequest = app.takeRequest("deviceStatus.getSnapshot");
  app.reply(deviceRequest, currentDeviceSnapshot());
  await flushMicrotasks();

  const notesRequest = app.takeRequest("notes.list");
  app.reply(notesRequest, currentNotesList());
  await flushMicrotasks();

  const capabilitiesRequest = app.takeRequest("capabilities.get");
  app.reply(capabilitiesRequest, { capabilities: [] });
  await unlockPromise;

  assert.equal(app.elements.workspace.classList.contains("hidden"), false);
  assert.deepEqual(
    app.requestHistory.map(item => item.method),
    ["security.unlock", "deviceStatus.getSnapshot", "notes.list", "capabilities.get"]
  );
  assert.equal(typeof app.bridge.onmessage, "function");
  assert.equal(app.pageButtons[1].getAttribute("aria-current"), "page");
  assert.equal(app.pageButtons[0].getAttribute("aria-current"), "false");

  // A pending note read is cancelled when navigating away from NOTES. A late
  // reply for that request is ignored and cannot reopen or update the dialog.
  app.fireButton(app.pageButtons[0], "click");
  assert.equal(app.pageButtons[0].getAttribute("aria-current"), "page");
  assert.equal(app.pageButtons[1].getAttribute("aria-current"), "false");
  app.fireButton(app.noteButtons[0], "click");
  const noteRequest = app.takeRequest("notes.read");
  assert.equal(noteRequest.payload.noteId, "note-1");
  assert.equal(app.elements["note-dialog"].open, true);
  app.fireButton(app.pageButtons[1], "click");
  assert.equal(app.elements["note-dialog"].open, false);
  app.reply(noteRequest, {
    noteId: "note-1",
    title: "Approved note",
    availability: "CURRENT",
    text: "late result must not be shown"
  });
  await flushMicrotasks();
  assert.equal(app.elements["note-dialog"].open, false);
  assert.match(app.elements["page-content"].innerHTML, /Command overview/);
}

async function testNoteIdBindingHostileTextAndThemeSwitching() {
  const app = boot();
  const hostileTitle = "<img src=x onerror=alert(1)>";
  app.elements["safety-key"].value = "contract-test-key";
  const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
  const unlockRequest = app.takeRequest("security.unlock");
  app.reply(unlockRequest, { unlocked: true });
  await flushMicrotasks();

  const deviceRequest = app.takeRequest("deviceStatus.getSnapshot");
  app.reply(deviceRequest, currentDeviceSnapshot());
  await flushMicrotasks();

  const notesRequest = app.takeRequest("notes.list");
  app.reply(notesRequest, currentNotesList(hostileTitle));
  await flushMicrotasks();

  const capabilitiesRequest = app.takeRequest("capabilities.get");
  app.reply(capabilitiesRequest, { capabilities: [] });
  await unlockPromise;

  app.fireButton(app.pageButtons[0], "click");
  assert.match(app.elements["page-content"].innerHTML, /&lt;img src=x onerror=alert\(1\)&gt;/);
  assert.doesNotMatch(app.elements["page-content"].innerHTML, /<img src=x onerror=/);

  app.fireButton(app.noteButtons[0], "click");
  const noteRequest = app.takeRequest("notes.read");
  app.reply(noteRequest, {
    noteId: "different-host-note-id",
    title: hostileTitle,
    availability: "CURRENT",
    text: "host text must not be accepted for a mismatched ID"
  });
  await flushMicrotasks();
  assert.equal(app.elements["note-dialog-title"].textContent, "Note unavailable");
  assert.match(app.elements["note-dialog-body"].textContent, /invalid SDK v1 response/i);
  assert.doesNotMatch(app.elements["note-dialog-body"].textContent, /host text must not be accepted/);

  app.fireButton(app.themeButtons[0], "click");
  assert.equal(app.document.body.dataset.theme, "mochi");
  app.fireButton(app.themeButtons[1], "click");
  assert.equal(app.document.body.dataset.theme, "jarvis");
}

async function testSuccessfulNoteContentIsClearedOnLock() {
  const app = boot();
  app.elements["safety-key"].value = "note-clear-fixture-key";
  const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
  const unlockRequest = app.takeRequest("security.unlock");
  app.reply(unlockRequest, { unlocked: true });
  await flushMicrotasks();

  const deviceRequest = app.takeRequest("deviceStatus.getSnapshot");
  app.reply(deviceRequest, currentDeviceSnapshot());
  await flushMicrotasks();

  const notesRequest = app.takeRequest("notes.list");
  app.reply(notesRequest, currentNotesList());
  await flushMicrotasks();

  const capabilitiesRequest = app.takeRequest("capabilities.get");
  app.reply(capabilitiesRequest, { capabilities: [] });
  await unlockPromise;

  app.fireButton(app.pageButtons[0], "click");
  app.fireButton(app.noteButtons[0], "click");
  const noteRequest = app.takeRequest("notes.read");
  app.reply(noteRequest, {
    noteId: "note-1",
    title: "Private fixture note",
    availability: "CURRENT",
    text: "sensitive note content must be cleared"
  });
  await flushMicrotasks();
  assert.equal(
    app.elements["note-dialog-body"].textContent,
    "sensitive note content must be cleared"
  );
  assert.equal(app.elements["note-dialog"].open, true);

  app.fire("lock-now", "click");
  assert.equal(app.elements["note-dialog"].open, false);
  assert.equal(app.elements["note-dialog-title"].textContent, "");
  assert.equal(app.elements["note-dialog-body"].textContent, "");
  const lockRequest = app.takeRequest("security.lock");
  app.reply(lockRequest, { locked: true });
}

async function testLockCancelsPendingRequestsAndIgnoresLateReply() {
  const app = boot();
  app.elements["safety-key"].value = "key-for-lock-race";
  const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
  const unlockRequest = app.takeRequest("security.unlock");
  app.reply(unlockRequest, { unlocked: true });
  await flushMicrotasks();

  const deviceRequest = app.takeRequest("deviceStatus.getSnapshot");
  assert.ok(app.timers.size > 0, "device status request should be pending");
  app.fire("lock-now", "click");
  const lockRequest = app.takeRequest("security.lock");

  assert.equal(app.elements["safety-key"].value, "");
  assert.equal(app.elements.workspace.classList.contains("hidden"), true);
  assert.equal(app.elements["lock-screen"].classList.contains("hidden"), false);

  // The old response arrives after lock; it must not update or reopen the UI.
  app.reply(deviceRequest, currentDeviceSnapshot());
  app.reply(lockRequest, { locked: true });
  await unlockPromise;
  await flushMicrotasks();
  assert.equal(app.elements.workspace.classList.contains("hidden"), true);
  assert.equal(app.requests.length, 0);
}

async function testInvalidSuccessEnvelopeFailsClosed() {
  const app = boot();
  app.elements["safety-key"].value = "bad-envelope-key";
  const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
  const request = app.takeRequest("security.unlock");
  app.bridge.onmessage({
    data: JSON.stringify({
      requestId: request.requestId,
      ok: true,
      data: { unlocked: true, extra: "unexpected" }
    })
  });
  await unlockPromise;
  assert.equal(app.elements.workspace.classList.contains("hidden"), true);
  assert.match(app.elements["lock-message"].textContent, /invalid SDK v1 response/i);
  assert.equal(app.requests.length, 0);
}

async function testInvalidOkValuesFailClosedAndClearPending() {
  for (const invalidOk of ["true", 1, 0, null, "false"]) {
    const app = boot();
    app.elements["safety-key"].value = "invalid-ok-fixture-key";
    const unlockPromise = app.fire("safety-form", "submit", { preventDefault() {} });
    const request = app.takeRequest("security.unlock");
    app.bridge.onmessage({
      data: JSON.stringify({
        requestId: request.requestId,
        ok: invalidOk,
        data: { unlocked: true }
      })
    });
    await unlockPromise;
    assert.equal(app.elements.workspace.classList.contains("hidden"), true);
    assert.match(app.elements["lock-message"].textContent, /invalid SDK v1 response/i);
    assert.equal(app.timers.size, 0, "invalid ok must settle and clear its pending timer");
    assert.equal(app.requests.length, 0);
  }
}

async function testTimeoutAndHostErrorAreHandled() {
  const timed = boot();
  timed.elements["safety-key"].value = "timeout-key";
  const timeoutPromise = timed.fire("safety-form", "submit", { preventDefault() {} });
  timed.takeRequest("security.unlock");
  const [timerId] = timed.timers.keys();
  timed.runTimeout(timerId);
  await timeoutPromise;
  assert.match(timed.elements["lock-message"].textContent, /did not respond/i);
  assert.equal(timed.elements.workspace.classList.contains("hidden"), true);

  const rejected = boot();
  rejected.elements["safety-key"].value = "rejected-key";
  const rejectedPromise = rejected.fire("safety-form", "submit", { preventDefault() {} });
  const rejectedRequest = rejected.takeRequest("security.unlock");
  rejected.errorReply(rejectedRequest, "ACCESS_DENIED", "Access was not granted.");
  await rejectedPromise;
  assert.match(rejected.elements["lock-message"].textContent, /Access was not granted/);
  assert.equal(rejected.elements.workspace.classList.contains("hidden"), true);
}

async function main() {
  await testStringResponseAndRequestCorrelation();
  await testNoteIdBindingHostileTextAndThemeSwitching();
  await testSuccessfulNoteContentIsClearedOnLock();
  await testLockCancelsPendingRequestsAndIgnoresLateReply();
  await testInvalidSuccessEnvelopeFailsClosed();
  await testInvalidOkValuesFailClosedAndClearPending();
  await testTimeoutAndHostErrorAreHandled();
  process.stdout.write("JavaScript bridge tests passed: string parsing, request correlation, payload bounds, timeout, host errors, strict response shape and lock cancellation.\n");
}

main().catch(error => {
  process.stderr.write(String(error && error.stack || error) + "\n");
  process.exitCode = 1;
});
