import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment
} from "@firebase/rules-unit-testing";
import { get, ref, set } from "firebase/database";

const PROJECT_ID = "demo-homehost-rules";
const DATABASE_URL = "http://127.0.0.1:9000?ns=" + PROJECT_ID;

let testEnvironment;

test.before(async () => {
  const rules = await readFile(
    new URL("../../database.rules.json", import.meta.url),
    "utf8"
  );

  testEnvironment = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    database: {
      host: "127.0.0.1",
      port: 9000,
      rules
    }
  });
});

test.beforeEach(async () => {
  await testEnvironment.clearDatabase();
});

test.after(async () => {
  await testEnvironment?.cleanup();
});

test("an authenticated account can read and write its own enrolled-device subtree", async () => {
  const alice = testEnvironment.authenticatedContext("alice").database(DATABASE_URL);
  const device = ref(alice, "users/alice/devices/phone_A");

  await assertSucceeds(set(device, {
    name: "Main phone",
    enabled: true
  }));

  const snapshot = await assertSucceeds(get(device));
  assert.deepEqual(snapshot.val(), {
    name: "Main phone",
    enabled: true
  });
});

test("a signed-in account cannot read or write another UID subtree", async () => {
  const alice = testEnvironment.authenticatedContext("alice").database(DATABASE_URL);
  const bobDevice = ref(alice, "users/bob/devices/phone_B");

  await assertFails(get(bobDevice));
  await assertFails(set(bobDevice, { name: "Bob's phone" }));
});

test("an unauthenticated client cannot read or write a user's device data", async () => {
  const anonymous = testEnvironment.unauthenticatedContext().database(DATABASE_URL);
  const device = ref(anonymous, "users/alice/devices/phone_A");

  await assertFails(get(device));
  await assertFails(set(device, { name: "Injected device" }));
});

test("the database root remains unreadable and unwritable even for an authenticated owner", async () => {
  const alice = testEnvironment.authenticatedContext("alice").database(DATABASE_URL);
  const root = ref(alice);

  await assertFails(get(root));
  await assertFails(set(root, { users: {} }));
});

test("a same-account client can use current session and presence paths under its own UID", async () => {
  const alice = testEnvironment.authenticatedContext("alice").database(DATABASE_URL);
  const session = ref(alice, "users/alice/devices/phone_A/sessions/session_1");
  const presence = ref(alice, "users/alice/deviceStatus/phone_A");

  await assertSucceeds(set(session, {
    status: "waiting",
    createdAt: 1800000000000
  }));
  await assertSucceeds(set(presence, {
    status: "online",
    lastSeen: 1800000000000
  }));
});

test("the current UID rule grants the whole owner subtree; it does not validate child schemas", async () => {
  const alice = testEnvironment.authenticatedContext("alice").database(DATABASE_URL);
  const malformedDevice = ref(alice, "users/alice/devices/phone_A");

  // This is a deliberate compatibility/limitation assertion, not a desired policy:
  // the present $uid-level write grant accepts arbitrary owner-owned child values.
  // Do not tighten this until Agent 2's actual host write schemas are verified.
  await assertSucceeds(set(malformedDevice, {
    name: { unexpected: "object instead of a string" },
    unknownField: true,
    schemaVersion: -900
  }));

  const stored = await assertSucceeds(get(malformedDevice));
  assert.equal(stored.child("unknownField").val(), true);
  assert.equal(stored.child("schemaVersion").val(), -900);
});
