package com.homehost.redmipad;

/**
 * One source of truth for the Mochi cold-start sequence.
 * Values are intentionally generous so the greeting remains readable.
 */
final class MochiWelcomeTiming {
    static final long BLANK_LOADING_MS = 1500L;
    static final long GREETING_HOLD_MS = 3500L;
    static final long WINK_HOLD_MS = 1350L;
    static final long EXIT_FADE_MS = 400L;
    static final long MINIMUM_TOTAL_MS = 5000L;

    private MochiWelcomeTiming() { }

    static long animatedTotalMs() {
        return BLANK_LOADING_MS + GREETING_HOLD_MS + EXIT_FADE_MS;
    }

    static long reducedMotionTotalMs() {
        // Reduced motion skips the fade animation but preserves its time slot.
        return BLANK_LOADING_MS + GREETING_HOLD_MS + EXIT_FADE_MS;
    }
}
