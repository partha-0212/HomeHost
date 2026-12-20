package com.homehost.nerdsonly;

import android.content.Context;
import android.content.SharedPreferences;

/** Small local throttle for repeated mistyped access codes. */
final class PinAttemptLimiter {
    private static final String FILE = "nerds_only_access_gate";
    private static final String KEY_FAILURES = "failures";
    private static final String KEY_LOCKED_UNTIL = "locked_until";
    private static final int MAX_FAILURES = 5;
    private static final long COOLDOWN_MS = 30_000L;

    private final SharedPreferences preferences;

    PinAttemptLimiter(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    long remainingMs() {
        long remaining = preferences.getLong(KEY_LOCKED_UNTIL, 0L)
                - System.currentTimeMillis();
        return Math.max(0L, remaining);
    }

    void recordFailure() {
        int failures = preferences.getInt(KEY_FAILURES, 0) + 1;
        SharedPreferences.Editor editor = preferences.edit().putInt(KEY_FAILURES, failures);
        if (failures >= MAX_FAILURES) {
            editor.putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + COOLDOWN_MS);
            editor.putInt(KEY_FAILURES, 0);
        }
        editor.apply();
    }

    void clear() {
        preferences.edit().remove(KEY_FAILURES).remove(KEY_LOCKED_UNTIL).apply();
    }
}
