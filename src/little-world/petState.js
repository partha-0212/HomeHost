/**
 * Deterministic, local Little World pet-state transitions.
 *
 * Needs are bounded play cues rather than punishments. Time progression takes
 * an explicit elapsed duration so it can be tested without real timers.
 * Persistence is handled separately by petStateStore.js.
 */
export const ACTIONS = [
  {id: 'feed', label: 'Feed', emoji: '🍓', caption: 'A little snack'},
  {id: 'rub', label: 'Rub', emoji: '♡', caption: 'A cosy head rub'},
  {id: 'tickle', label: 'Tickle', emoji: '✧', caption: 'A giggly wiggle'},
  {id: 'boop', label: 'Boop', emoji: '☝', caption: 'A tiny nose boop'},
  {id: 'play', label: 'Play', emoji: '🎾', caption: 'Chase a toy'},
  {id: 'rest', label: 'Rest', emoji: '☁', caption: 'Curl up and nap'},
];

const LIMIT = 100;

function clamp(value) {
  return Math.max(0, Math.min(LIMIT, value));
}

function numberOr(value, fallback) {
  return Number.isFinite(value) ? clamp(value) : fallback;
}

export function createPetState() {
  return {
    hunger: 38,
    energy: 76,
    comfort: 68,
    playfulness: 54,
    interactions: 0,
    lastAction: 'welcome',
  };
}

export function normalisePetState(value) {
  const initial = createPetState();
  const source = value && typeof value === 'object' ? value : {};
  return {
    hunger: numberOr(source.hunger, initial.hunger),
    energy: numberOr(source.energy, initial.energy),
    comfort: numberOr(source.comfort, initial.comfort),
    playfulness: numberOr(source.playfulness, initial.playfulness),
    interactions: Number.isInteger(source.interactions)
      ? Math.max(0, source.interactions)
      : 0,
    lastAction: typeof source.lastAction === 'string' ? source.lastAction : 'welcome',
  };
}

export function getPetMood(value) {
  const state = normalisePetState(value);
  if (state.hunger >= 76) return 'hungry';
  if (state.energy <= 25) return 'sleepy';
  if (state.comfort <= 28) return 'bashful';
  if (state.playfulness >= 78) return 'playful';
  if (state.comfort >= 82 && state.energy >= 55) return 'delighted';
  if (state.energy >= 72 && state.playfulness <= 35) return 'calm';
  return 'curious';
}


const HOUR_MS = 60 * 60 * 1000;

// Need progression is intentionally gentle. Comfort never decays because
// affection is not a reward for keeping the app open.
export const PET_PROGRESSION = Object.freeze({
  maxElapsedMs: 8 * HOUR_MS,
  hungerPerHour: 1.5,
  energyLossPerHour: 1,
  playfulnessLossPerHour: 1.25,
});

export function advancePetState(value, elapsedMs) {
  const state = normalisePetState(value);
  if (!Number.isFinite(elapsedMs) || elapsedMs <= 0) return state;

  // Cap catch-up after long absences and clock jumps. Missing a day must
  // never leave a pet in a punitive zeroed-out state.
  const hours = Math.min(elapsedMs, PET_PROGRESSION.maxElapsedMs) / HOUR_MS;
  return {
    ...state,
    hunger: clamp(state.hunger + PET_PROGRESSION.hungerPerHour * hours),
    energy: clamp(state.energy - PET_PROGRESSION.energyLossPerHour * hours),
    comfort: state.comfort,
    playfulness: clamp(
      state.playfulness - PET_PROGRESSION.playfulnessLossPerHour * hours,
    ),
  };
}

export function advancePetStates(value, elapsedMs) {
  const source = value && typeof value === 'object' ? value : {};
  return Object.fromEntries(
    Object.entries(source).map(([characterId, state]) => [
      characterId,
      advancePetState(state, elapsedMs),
    ]),
  );
}

const EFFECTS = {
  feed: {
    hunger: -34, energy: 4, comfort: 3, playfulness: 1,
    message: 'Mmm! A tiny snack makes everything better.',
    reaction: 'delighted',
  },
  rub: {
    hunger: 0, energy: 2, comfort: 20, playfulness: 2,
    message: name => `${name} leans into your hand and gives a happy little purr.`,
    reaction: 'bashful',
  },
  tickle: {
    hunger: 2, energy: -6, comfort: 4, playfulness: 19,
    message: name => `Eep! ${name} wiggles away, then comes back for another giggle.`,
    reaction: 'delighted',
  },
  boop: {
    hunger: 0, energy: -1, comfort: 2, playfulness: 7,
    message: name => `Boop! ${name} goes cross-eyed for one very serious second.`,
    reaction: 'curious',
  },
  play: {
    hunger: 10, energy: -18, comfort: 3, playfulness: 24,
    message: name => `The toy zooms away. ${name} pounces… and misses by a whisker.`,
    reaction: 'playful',
  },
  rest: {
    hunger: 5, energy: 30, comfort: 5, playfulness: -4,
    message: name => `${name} curls into a soft little loaf for a peaceful nap.`,
    reaction: 'sleepy',
  },
};

export function applyPetAction(value, actionId, characterName = 'Mochi') {
  const state = normalisePetState(value);
  const name = typeof characterName === 'string' && characterName.trim()
    ? characterName.trim()
    : 'Mochi';
  const effect = EFFECTS[actionId];
  if (!effect) {
    return {
      accepted: false,
      state,
      message: `${name} tilts her head. That action is not available yet.`,
      reaction: getPetMood(state),
      animation: 'curious',
    };
  }

  if (actionId === 'feed' && state.hunger <= 7) {
    return {
      accepted: false,
      state,
      message: `${name}'s tummy is happy and full. A cuddle sounds lovely, though.`,
      reaction: 'delighted',
      animation: 'full-belly',
    };
  }
  if (actionId === 'rest' && state.energy >= 96) {
    return {
      accepted: false,
      state,
      message: 'I am all rested up. Shall we play a little?',
      reaction: 'playful',
      animation: 'stretch',
    };
  }

  const next = {
    hunger: clamp(state.hunger + effect.hunger),
    energy: clamp(state.energy + effect.energy),
    comfort: clamp(state.comfort + effect.comfort),
    playfulness: clamp(state.playfulness + effect.playfulness),
    interactions: state.interactions + 1,
    lastAction: actionId,
  };

  return {
    accepted: true,
    state: next,
    message: typeof effect.message === 'function' ? effect.message(name) : effect.message,
    reaction: effect.reaction,
    animation: actionId,
  };
}
