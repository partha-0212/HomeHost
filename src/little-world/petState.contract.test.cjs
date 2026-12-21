#!/usr/bin/env node
'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const {transformSync} = require('@babel/core');

const ROOT = path.resolve(__dirname, '../../');
const CHARACTER_IDS = ['mochi', 'pip', 'nori', 'sunny', 'miso', 'berry', 'matcha'];
const STORAGE_KEY = 'pet-state';
const RECOVERY_KEY = 'pet-state-recovery';

function loadTranspiled(relativePath, mocks = {}) {
  const filename = path.join(ROOT, relativePath);
  const source = fs.readFileSync(filename, 'utf8');
  const transformed = transformSync(source, {
    filename,
    babelrc: false,
    configFile: false,
    sourceType: 'module',
    presets: [[require.resolve('@babel/preset-env'), {targets: {node: 'current'}}]],
  });
  const module = {exports: {}};
  const localRequire = name => (
    Object.prototype.hasOwnProperty.call(mocks, name) ? mocks[name] : require(name)
  );
  vm.runInNewContext(transformed.code, {
    module,
    exports: module.exports,
    require: localRequire,
    console,
    setTimeout,
    clearTimeout,
  }, {filename});
  return module.exports;
}

function createStorageMock(initialValues = {}) {
  const values = new Map(Object.entries(initialValues));
  const adapter = {
    isPersistent: true,
    async getItem(key) {
      return values.has(key) ? values.get(key) : null;
    },
    async setItem(key, value) {
      values.set(key, String(value));
    },
    async removeItem(key) {
      values.delete(key);
    },
  };
  return {values, adapter};
}

async function main() {
  const pet = loadTranspiled('src/little-world/petState.js');
  // Simulate a build that does not yet contain Agent 2's native host module.
  const storageModule = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    'react-native': {NativeModules: {}},
  });
  const initial = pet.createPetState();

  assert.equal(pet.getPetMood(initial), 'curious');
  const fed = pet.applyPetAction(initial, 'feed', 'Pip');
  assert.equal(fed.accepted, true);
  assert.equal(fed.state.hunger, 4);
  const rubbed = pet.applyPetAction(initial, 'rub', 'Nori');
  assert.equal(rubbed.state.comfort, 88);
  assert.match(rubbed.message, /Nori/);
  const played = pet.applyPetAction(initial, 'play', 'Berry');
  assert.equal(played.state.energy, 58);
  assert.equal(played.state.playfulness, 78);
  assert.equal(pet.getPetMood(played.state), 'playful');

  // Progression is deterministic, gentle and independent of wall-clock timers.
  const oneHour = pet.advancePetState(initial, 60 * 60 * 1000);
  assert.equal(oneHour.hunger, 39.5);
  assert.equal(oneHour.energy, 75);
  assert.equal(oneHour.playfulness, 52.75);
  assert.equal(oneHour.comfort, initial.comfort);
  assert.equal(oneHour.interactions, initial.interactions);

  const longAbsence = pet.advancePetState(initial, 72 * 60 * 60 * 1000);
  const cappedAbsence = pet.advancePetState(initial, 8 * 60 * 60 * 1000);
  assert.deepEqual(
    [longAbsence.hunger, longAbsence.energy, longAbsence.playfulness],
    [cappedAbsence.hunger, cappedAbsence.energy, cappedAbsence.playfulness],
  );
  assert.equal(longAbsence.comfort, initial.comfort);
  const backwardsClock = pet.advancePetState(initial, -60_000);
  assert.deepEqual(
    [backwardsClock.hunger, backwardsClock.energy, backwardsClock.comfort, backwardsClock.playfulness],
    [initial.hunger, initial.energy, initial.comfort, initial.playfulness],
  );
  const clamped = pet.advancePetState(
    {...initial, hunger: 99.9, energy: 0.1, playfulness: 0.1},
    10 * 60 * 60 * 1000,
  );
  assert.equal(clamped.hunger, 100);
  assert.equal(clamped.energy, 0);
  assert.equal(clamped.playfulness, 0);

  // The default adapter is truthfully memory-only; it does not pretend to be durable.
  const memoryAdapter = storageModule.createMemoryPetStateAdapter();
  const memoryStore = storageModule.createPetStateStore(memoryAdapter);
  assert.equal(memoryStore.durable, false);
  const memoryFresh = await memoryStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(memoryFresh.status, 'new');
  assert.equal(memoryFresh.canPersist, true);
  assert.equal(memoryFresh.durable, false);
  memoryFresh.petStates.mochi = {...memoryFresh.petStates.mochi, hunger: 22};
  await memoryStore.savePetStateSnapshot(
    memoryFresh.petStates,
    1_800_000_000_000,
    CHARACTER_IDS,
  );
  const memoryReloaded = await memoryStore.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(memoryReloaded.petStates.mochi.hunger, 22);
  assert.equal(memoryReloaded.durable, false);
  const implicitMemory = await storageModule.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(implicitMemory.durable, false);
  assert.match(implicitMemory.notice, /Temporary memory only/);

  // A native bridge adapter can implement this contract without changing
  // the schema or tests; this fake declares persistence only for contract tests.
  const v1Storage = createStorageMock();
  const store = storageModule.createPetStateStore(v1Storage.adapter);
  assert.equal(store.durable, true);
  const fresh = await store.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(fresh.status, 'new');
  assert.equal(fresh.canPersist, true);
  fresh.petStates.mochi = {...fresh.petStates.mochi, hunger: 12, interactions: 3};
  await store.savePetStateSnapshot(fresh.petStates, 1_800_000_000_000, CHARACTER_IDS);
  const savedRecord = JSON.parse(v1Storage.values.get(STORAGE_KEY));
  assert.equal(savedRecord.schemaVersion, 1);
  assert.equal(savedRecord.pets.mochi.hunger, 12);
  assert.equal(savedRecord.pets.mochi.interactions, 3);
  const reloaded = await store.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(reloaded.status, 'loaded');
  assert.equal(reloaded.petStates.mochi.hunger, 12);
  assert.equal(reloaded.petStates.pip.hunger, pet.createPetState().hunger);

  // The default exported store automatically selects Agent 2's exact bridge
  // contract when the RN host registers HomeHostPetStorage.
  const nativeBridgeStorage = createStorageMock();
  const nativeStoreModule = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    'react-native': {
      NativeModules: {HomeHostPetStorage: nativeBridgeStorage.adapter},
    },
  });
  const nativeFresh = await nativeStoreModule.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(nativeFresh.durable, true);
  assert.equal(nativeFresh.canPersist, true);
  nativeFresh.petStates.mochi = {...nativeFresh.petStates.mochi, hunger: 17};
  await nativeStoreModule.savePetStateSnapshot(
    nativeFresh.petStates,
    1_800_000_000_000,
    CHARACTER_IDS,
  );
  const nativeReloaded = await nativeStoreModule.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(nativeReloaded.status, 'loaded');
  assert.equal(nativeReloaded.durable, true);
  assert.equal(nativeReloaded.petStates.mochi.hunger, 17);
  assert.equal(JSON.parse(nativeBridgeStorage.values.get(STORAGE_KEY)).schemaVersion, 1);

  const rejectedNative = {
    isPersistent: true,
    getItem: async () => null,
    setItem: async () => undefined,
  };
  const rejectedModule = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    'react-native': {NativeModules: {HomeHostPetStorage: rejectedNative}},
  });
  const rejectedFallback = await rejectedModule.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(rejectedFallback.durable, false);

  // Legacy schema-0 migration preserves the original single-pet prototype.
  const legacyStorage = createStorageMock({
    [STORAGE_KEY]: JSON.stringify({
      hunger: 81, energy: 47, comfort: 63, playfulness: 28,
    }),
  });
  const legacyStore = storageModule.createPetStateStore(legacyStorage.adapter);
  const migrated = await legacyStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(migrated.status, 'migrated');
  assert.equal(migrated.petStates.mochi.hunger, 81);
  assert.equal(migrated.petStates.pip.hunger, pet.createPetState().hunger);

  // Corrupt and future-version records are protected from silent overwrite.
  const corruptStorage = createStorageMock({[STORAGE_KEY]: '{broken'});
  const corruptStore = storageModule.createPetStateStore(corruptStorage.adapter);
  const corrupt = await corruptStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(corrupt.canPersist, false);
  assert.equal(corruptStorage.values.get(STORAGE_KEY), '{broken');
  assert.equal(corruptStorage.values.get(RECOVERY_KEY), '{broken');
  await corruptStore.resetPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(JSON.parse(corruptStorage.values.get(STORAGE_KEY)).schemaVersion, 1);
  assert.equal(corruptStorage.values.has(RECOVERY_KEY), false);

  const futureRaw = JSON.stringify({schemaVersion: 99, pets: {mochi: initial}});
  const futureStorage = createStorageMock({[STORAGE_KEY]: futureRaw});
  const futureStore = storageModule.createPetStateStore(futureStorage.adapter);
  const future = await futureStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(future.status, 'future-version');
  assert.equal(future.canPersist, false);
  assert.equal(futureStorage.values.get(STORAGE_KEY), futureRaw);

  const malformedVersionRaw = JSON.stringify({schemaVersion: '1', pets: {mochi: initial}});
  const malformedVersionStorage = createStorageMock({[STORAGE_KEY]: malformedVersionRaw});
  const malformedVersionStore = storageModule.createPetStateStore(malformedVersionStorage.adapter);
  const malformedVersion = await malformedVersionStore.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(malformedVersion.canPersist, false);
  assert.equal(malformedVersionStorage.values.get(STORAGE_KEY), malformedVersionRaw);

  console.log('Little World pet-state tests passed: actions, mood, progression cap, native-bridge selection, memory fallback, schema migration, backup, reset and future-version safety.');
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
