import test from "node:test";
import assert from "node:assert/strict";
import { createSessionEpoch } from "./session-epoch.mjs";

test("the current token stays valid until a later session starts", () => {
  const epoch = createSessionEpoch();
  const first = epoch.next();
  assert.equal(epoch.isCurrent(first), true);
  assert.equal(epoch.current(), first);
});

test("starting a second session invalidates callbacks captured by the first", () => {
  const epoch = createSessionEpoch();
  const first = epoch.next();
  const second = epoch.next();
  assert.notEqual(first, second);
  assert.equal(epoch.isCurrent(first), false);
  assert.equal(epoch.isCurrent(second), true);
});

test("disconnect can invalidate pending callbacks without a replacement session", () => {
  const epoch = createSessionEpoch();
  const first = epoch.next();
  epoch.next();
  assert.equal(epoch.isCurrent(first), false);
});
