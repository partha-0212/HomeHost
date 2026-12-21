import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { firebaseUserPath, validateKey } from "./firebase-paths.mjs";

const rules = JSON.parse(readFileSync(new URL("../database.rules.json", import.meta.url), "utf8")).rules;

test("Realtime Database denies access at the root", () => {
  assert.equal(rules[".read"], false);
  assert.equal(rules[".write"], false);
});

test("Realtime Database grants only the authenticated matching UID subtree", () => {
  assert.deepEqual(Object.keys(rules.users), ["$uid"]);
  assert.equal(rules.users.$uid[".read"], "auth != null && auth.uid === $uid");
  assert.equal(rules.users.$uid[".write"], "auth != null && auth.uid === $uid");
});

test("browser data paths remain under the current user's namespace", () => {
  assert.equal(firebaseUserPath("owner-123", "devices", "phone_A"), "users/owner-123/devices/phone_A");
  assert.equal(firebaseUserPath("owner-123", "deviceStatus"), "users/owner-123/deviceStatus");
  assert.equal(firebaseUserPath("owner-123", "devices", "phone_A", "sessions", "session_1"),
    "users/owner-123/devices/phone_A/sessions/session_1");
});

test("invalid or path-breaking Firebase keys are rejected before a ref is built", () => {
  for (const value of ["", " a", "a ", ".", "a.b", "a#b", "a$b", "a[b", "a]b", "a/b", "a\u0000b"]) {
    assert.throws(() => validateKey(value), TypeError, `rejects ${JSON.stringify(value)}`);
  }
  assert.throws(() => firebaseUserPath("uid", "devices", "../other"), TypeError);
  assert.throws(() => firebaseUserPath("uid", "devices", "x".repeat(769)), TypeError);
});

test("UID is mandatory; callers cannot accidentally build a root or anonymous path", () => {
  assert.throws(() => firebaseUserPath(""), TypeError);
  assert.throws(() => firebaseUserPath(null, "devices"), TypeError);
});

/*
 * Important current-policy limit: the root/$uid rules intentionally grant the
 * same authenticated owner access to the full own-UID subtree. They do not
 * validate individual child schemas or deny unknown child names. These tests
 * pin the existing privacy boundary; they are not Firebase Emulator tests and
 * do not claim field-level authorization or malformed-schema rejection.
 */
