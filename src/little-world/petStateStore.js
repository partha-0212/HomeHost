/**
 * Versioned pet-state repository with an injectable string key/value adapter.
 *
 * The approved Android host exposes a narrow app-private NativeModule. When
 * that module is present, the default store uses it for durable persistence.
 * Draft builds that do not yet include the host bridge deliberately fall back
 * to memory-only storage and disclose that limitation in the UI.
 *
 * Adapter contract:
 *   getItem(key: string): Promise<string|null>
 *   setItem(key: string, value: string): Promise<void>
 *   removeItem(key: string): Promise<void>
 *   isPersistent?: boolean
 */
import {NativeModules} from 'react-native';
import {createPetState, normalisePetState} from './petState';

export const PET_STATE_SCHEMA_VERSION = 1;
export const PET_STATE_KEY = 'pet-state';
export const PET_STATE_RECOVERY_KEY = 'pet-state-recovery';

export function createMemoryPetStateAdapter(initialValues = {}) {
  const values = new Map(Object.entries(initialValues));
  return {
    isPersistent: false,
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
}

function isStorageAdapter(value) {
  return value
    && typeof value.getItem === 'function'
    && typeof value.setItem === 'function'
    && typeof value.removeItem === 'function';
}

export function createNativePetStateAdapter(nativeModule) {
  if (!nativeModule
    || nativeModule.isPersistent !== true
    || typeof nativeModule.getItem !== 'function'
    || typeof nativeModule.setItem !== 'function'
    || typeof nativeModule.removeItem !== 'function') {
    return null;
  }

  // Keep calls on the native module object so React Native's exported
  // method wrappers retain their receiver. Promise rejections intentionally
  // propagate to the store/UI rather than being mistaken for successful saves.
  return Object.freeze({
    isPersistent: true,
    getItem(key) {
      return nativeModule.getItem(key);
    },
    setItem(key, value) {
      return nativeModule.setItem(key, value);
    },
    removeItem(key) {
      return nativeModule.removeItem(key);
    },
  });
}

function normalisePetStates(value, characterIds) {
  const source = value && typeof value === 'object' && !Array.isArray(value)
    ? value
    : {};
  return Object.fromEntries(
    characterIds.map(characterId => [
      characterId,
      normalisePetState(source[characterId]),
    ]),
  );
}

function freshSnapshot(characterIds, now, status, canPersist, durable, notice = '') {
  return {
    petStates: Object.fromEntries(
      characterIds.map(characterId => [characterId, createPetState()]),
    ),
    lastUpdatedAt: now,
    status,
    canPersist,
    durable,
    notice,
  };
}

function isTimestamp(value) {
  return Number.isFinite(value) && value > 0;
}

function legacyPetStates(record, characterIds) {
  const candidate = record.petStates || record.pets;
  if (candidate && typeof candidate === 'object' && !Array.isArray(candidate)) {
    return normalisePetStates(candidate, characterIds);
  }

  // Very early experiments held one pet at the record root. Preserve that
  // state as Mochi rather than dropping it during schema migration.
  const looksLikeSinglePet = ['hunger', 'energy', 'comfort', 'playfulness']
    .some(key => Object.prototype.hasOwnProperty.call(record, key));
  if (looksLikeSinglePet && characterIds.length > 0) {
    return {
      ...Object.fromEntries(
        characterIds.map(characterId => [characterId, createPetState()]),
      ),
      [characterIds[0]]: normalisePetState(record),
    };
  }
  return normalisePetStates({}, characterIds);
}

export function createPetStateStore(adapter) {
  const storage = isStorageAdapter(adapter) ? adapter : createMemoryPetStateAdapter();
  const durable = storage.isPersistent === true;
  let writeQueue = Promise.resolve();

  function serialiseWrite(operation) {
    const result = writeQueue.catch(() => undefined).then(operation);
    writeQueue = result.catch(() => undefined);
    return result;
  }

  async function protectCorruptSave(raw) {
    await writeQueue.catch(() => undefined);
    const existingBackup = await storage.getItem(PET_STATE_RECOVERY_KEY);
    if (!existingBackup) {
      await serialiseWrite(() => storage.setItem(PET_STATE_RECOVERY_KEY, raw));
    }
  }

  async function loadPetStateSnapshot(characterIds, now = Date.now()) {
    await writeQueue.catch(() => undefined);
    const raw = await storage.getItem(PET_STATE_KEY);
    if (raw === null) {
      return freshSnapshot(
        characterIds,
        now,
        'new',
        true,
        durable,
        durable
          ? ''
          : 'Temporary memory only: durable app-private storage is waiting for the approved Android bridge.',
      );
    }

    let record;
    try {
      record = JSON.parse(raw);
    } catch (_) {
      try {
        await protectCorruptSave(raw);
        return freshSnapshot(
          characterIds,
          now,
          'recovered',
          false,
          durable,
          'The saved pet data could not be read. It has been preserved; reset only to start a fresh save.',
        );
      } catch (_) {
        return freshSnapshot(
          characterIds,
          now,
          'recovery-failed',
          false,
          durable,
          'The saved pet data is unreadable and could not be backed up. It has not been overwritten.',
        );
      }
    }

    if (!record || typeof record !== 'object' || Array.isArray(record)) {
      try {
        await protectCorruptSave(raw);
      } catch (_) {
        // Preserve the malformed original when recovery storage is unavailable.
      }
      return freshSnapshot(
        characterIds,
        now,
        'recovered',
        false,
        durable,
        'The saved pet data has an invalid format. It has been preserved; reset only to start a fresh save.',
      );
    }

    const hasVersion = Object.prototype.hasOwnProperty.call(record, 'schemaVersion');
    if (hasVersion && !Number.isInteger(record.schemaVersion)) {
      return freshSnapshot(
        characterIds,
        now,
        'invalid-version',
        false,
        durable,
        'The Little World save has an invalid version marker. It has been preserved and will not be overwritten.',
      );
    }
    const version = hasVersion ? record.schemaVersion : 0;

    if (version > PET_STATE_SCHEMA_VERSION) {
      return freshSnapshot(
        characterIds,
        now,
        'future-version',
        false,
        durable,
        'A newer Little World save was found. It is protected from overwrite; reset only if you want a fresh save.',
      );
    }

    if (version < 0) {
      return freshSnapshot(
        characterIds,
        now,
        'unsupported-version',
        false,
        durable,
        'The Little World save version is invalid. It has been preserved and will not be overwritten.',
      );
    }

    if (version === PET_STATE_SCHEMA_VERSION) {
      if (!record.pets || typeof record.pets !== 'object' || Array.isArray(record.pets)) {
        try {
          await protectCorruptSave(raw);
        } catch (_) {
          // Preserve the original record when recovery storage is unavailable.
        }
        return freshSnapshot(
          characterIds,
          now,
          'recovered',
          false,
          durable,
          'The saved Little World pet list is invalid. It has been preserved; reset only to start a fresh save.',
        );
      }
      const storedTime = isTimestamp(record.lastUpdatedAt)
        ? Math.min(record.lastUpdatedAt, now)
        : now;
      return {
        petStates: normalisePetStates(record.pets, characterIds),
        lastUpdatedAt: storedTime,
        status: 'loaded',
        canPersist: true,
        durable,
        notice: durable
          ? ''
          : 'Temporary memory only: state is not written to device storage yet.',
      };
    }

    // Schema 0 (or the pre-versioned prototype) is migrated in memory. The
    // normal post-hydration save writes schema 1 through the configured
    // adapter. The original raw record is not deleted during migration.
    return {
      petStates: legacyPetStates(record, characterIds),
      lastUpdatedAt: isTimestamp(record.lastUpdatedAt)
        ? Math.min(record.lastUpdatedAt, now)
        : now,
      status: 'migrated',
      canPersist: true,
      durable,
      notice: durable
        ? ''
        : 'Temporary memory only: durable app-private storage is waiting for the approved Android bridge.',
    };
  }

  function savePetStateSnapshot(petStates, lastUpdatedAt, characterIds) {
    const now = Date.now();
    const snapshot = {
      schemaVersion: PET_STATE_SCHEMA_VERSION,
      lastUpdatedAt: isTimestamp(lastUpdatedAt) ? Math.min(lastUpdatedAt, now) : now,
      savedAt: now,
      pets: normalisePetStates(petStates, characterIds),
    };
    return serialiseWrite(() =>
      storage.setItem(PET_STATE_KEY, JSON.stringify(snapshot)),
    );
  }

  async function resetPetStateSnapshot(characterIds, now = Date.now()) {
    const defaults = Object.fromEntries(
      characterIds.map(characterId => [characterId, createPetState()]),
    );
    await savePetStateSnapshot(defaults, now, characterIds);
    await serialiseWrite(() => storage.removeItem(PET_STATE_RECOVERY_KEY));
    return defaults;
  }

  return Object.freeze({
    durable,
    loadPetStateSnapshot,
    savePetStateSnapshot,
    resetPetStateSnapshot,
  });
}

const nativePetStateAdapter = createNativePetStateAdapter(
  NativeModules && NativeModules.HomeHostPetStorage,
);
const defaultPetStateStore = createPetStateStore(
  nativePetStateAdapter || createMemoryPetStateAdapter(),
);

export const loadPetStateSnapshot = (...args) =>
  defaultPetStateStore.loadPetStateSnapshot(...args);
export const savePetStateSnapshot = (...args) =>
  defaultPetStateStore.savePetStateSnapshot(...args);
export const resetPetStateSnapshot = (...args) =>
  defaultPetStateStore.resetPetStateSnapshot(...args);
