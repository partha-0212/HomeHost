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

function createStorageMock() {
  const values = new Map();
  const api = {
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
  return {
    values,
    packageMock: {createAsyncStorage: () => api},
  };
}

async function main() {
  const pet = loadTranspiled('src/little-world/petState.js');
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

  // Version-1 persistence, per-character hydration and timestamp round-trip.
  const v1Storage = createStorageMock();
  const store = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    '@react-native-async-storage/async-storage': v1Storage.packageMock,
  });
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

  // Legacy schema-0 migration preserves the original single-pet prototype.
  const legacyStorage = createStorageMock();
  legacyStorage.values.set(STORAGE_KEY, JSON.stringify({
    hunger: 81, energy: 47, comfort: 63, playfulness: 28,
  }));
  const legacyStore = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    '@react-native-async-storage/async-storage': legacyStorage.packageMock,
  });
  const migrated = await legacyStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(migrated.status, 'migrated');
  assert.equal(migrated.petStates.mochi.hunger, 81);
  assert.equal(migrated.petStates.pip.hunger, pet.createPetState().hunger);

  // Corrupt and future-version records are protected from silent overwrite.
  const corruptStorage = createStorageMock();
  corruptStorage.values.set(STORAGE_KEY, '{broken');
  const corruptStore = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    '@react-native-async-storage/async-storage': corruptStorage.packageMock,
  });
  const corrupt = await corruptStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(corrupt.canPersist, false);
  assert.equal(corruptStorage.values.get(STORAGE_KEY), '{broken');
  assert.equal(corruptStorage.values.get(RECOVERY_KEY), '{broken');
  await corruptStore.resetPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(JSON.parse(corruptStorage.values.get(STORAGE_KEY)).schemaVersion, 1);
  assert.equal(corruptStorage.values.has(RECOVERY_KEY), false);

  const futureStorage = createStorageMock();
  const futureRaw = JSON.stringify({schemaVersion: 99, pets: {mochi: initial}});
  futureStorage.values.set(STORAGE_KEY, futureRaw);
  const futureStore = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    '@react-native-async-storage/async-storage': futureStorage.packageMock,
  });
  const future = await futureStore.loadPetStateSnapshot(CHARACTER_IDS, 1_800_000_000_000);
  assert.equal(future.status, 'future-version');
  assert.equal(future.canPersist, false);
  assert.equal(futureStorage.values.get(STORAGE_KEY), futureRaw);

  const malformedVersionStorage = createStorageMock();
  const malformedVersionRaw = JSON.stringify({schemaVersion: '1', pets: {mochi: initial}});
  malformedVersionStorage.values.set(STORAGE_KEY, malformedVersionRaw);
  const malformedVersionStore = loadTranspiled('src/little-world/petStateStore.js', {
    './petState': pet,
    '@react-native-async-storage/async-storage': malformedVersionStorage.packageMock,
  });
  const malformedVersion = await malformedVersionStore.loadPetStateSnapshot(
    CHARACTER_IDS,
    1_800_000_000_000,
  );
  assert.equal(malformedVersion.canPersist, false);
  assert.equal(malformedVersionStorage.values.get(STORAGE_KEY), malformedVersionRaw);

  console.log('Little World pet-state tests passed: actions, mood, progression cap, schema migration, backup, reset and future-version safety.');
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
