const INVALID_KEY_CHARACTER = /[.#$\[\]\/\u0000-\u001f\u007f]/u;
const encoder = new TextEncoder();

/**
 * Build a path below the authenticated user's Realtime Database namespace.
 * Firebase keys are validated before they are interpolated into a path.
 */
export function firebaseUserPath(uid, ...segments) {
  const parts = [validateKey(uid, "Firebase UID"), ...segments.map((part, index) =>
    validateKey(part, `Firebase path segment ${index + 1}`))];
  return ["users", ...parts].join("/");
}

export function validateKey(value, label = "Firebase key") {
  if (typeof value !== "string" || value.length === 0 || value.trim() !== value
      || INVALID_KEY_CHARACTER.test(value) || encoder.encode(value).byteLength > 768) {
    throw new TypeError(`${label} is not a valid Realtime Database key.`);
  }
  return value;
}
