/** A tiny monotonic guard for rejecting callbacks from a previous remote session. */
export function createSessionEpoch() {
  let value = 0;
  return Object.freeze({
    next() {
      value += 1;
      return value;
    },
    current() {
      return value;
    },
    isCurrent(candidate) {
      return Number.isSafeInteger(candidate) && candidate === value;
    }
  });
}
