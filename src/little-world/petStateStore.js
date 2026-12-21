/**
 * Versioned, device-local persistence for Little World pet needs.
 *
 * The payload contains harmless game state only, not personal data,
 * transcripts or audio. Unsupported future versions and corrupt saves are
 * never silently overwritten; an explicit user reset is required.
 */
import {createAsyncStorage} from '@react-native-async-storage/async-storage';
import {createPetState, normalisePetState} from './petState';

const storage = createAsyncStorage('mochi_little_world');
const PET_STATE_KEY = 'pet-state';
const RECOVERY_KEY = 'pet-state-recovery';
export const PET_STATE_SCHEMA_VERSION = 1;

let writeQueue = Promise.resolve();

function serialiseWrite(operation) {
  const result = writeQueue.catch(() => undefined).then(operation);
  writeQueue = result.catch(() => undefined);
  return result;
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

function freshSnapshot(characterIds, now, status, canPersist, notice = '') {
  return {
    petStates: Object.fromEntries(
      characterIds.map(characterId => [characterId, createPetState()]),
    ),
    lastUpdatedAt: now,
    status,
    canPersist,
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

  // Very early experiments held a single pet at the record root. Preserve
  // that state as Mochi instead of dropping it during migration.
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

async function protectCorruptSave(raw) {
  await writeQueue.catch(() => undefined);
  const existingBackup = await storage.getItem(RECOVERY_KEY);
  if (!existingBackup) {
    await serialiseWrite(() => storage.setItem(RECOVERY_KEY, raw));
  }
}

export async function loadPetStateSnapshot(characterIds, now = Date.now()) {
  await writeQueue.catch(() => undefined);
  const raw = await storage.getItem(PET_STATE_KEY);
  if (raw === null) {
    return freshSnapshot(characterIds, now, 'new', true);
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
        'The saved pet data could not be read. It has been preserved; reset only to start a fresh save.',
      );
    } catch (_) {
      return freshSnapshot(
        characterIds,
        now,
        'recovery-failed',
        false,
        'The saved pet data is unreadable and could not be backed up. It has not been overwritten.',
      );
    }
  }

  if (!record || typeof record !== 'object' || Array.isArray(record)) {
    try {
      await protectCorruptSave(raw);
    } catch (_) {
      // Keep the malformed original untouched even when backup fails.
    }
    return freshSnapshot(
      characterIds,
      now,
      'recovered',
      false,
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
      'A newer Little World save was found. It is protected from overwrite; reset only if you want a fresh save.',
    );
  }

  if (version < 0) {
    return freshSnapshot(
      characterIds,
      now,
      'unsupported-version',
      false,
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
      notice: '',
    };
  }

  // Schema 0 (or the pre-versioned prototype) is migrated in memory. The
  // normal save effect writes schema 1 only after hydration succeeds.
  return {
    petStates: legacyPetStates(record, characterIds),
    lastUpdatedAt: isTimestamp(record.lastUpdatedAt)
      ? Math.min(record.lastUpdatedAt, now)
      : now,
    status: 'migrated',
    canPersist: true,
    notice: '',
  };
}

export function savePetStateSnapshot(petStates, lastUpdatedAt, characterIds) {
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

export async function resetPetStateSnapshot(characterIds, now = Date.now()) {
  const defaults = Object.fromEntries(
    characterIds.map(characterId => [characterId, createPetState()]),
  );
  await savePetStateSnapshot(defaults, now, characterIds);
  await serialiseWrite(() => storage.removeItem(RECOVERY_KEY));
  return defaults;
}
