package com.homehost.redmipad;

/**
 * One source of truth for the Mochi cold-start choreography.
 * The reading and reaction beats are deliberate; preparation work runs off the UI thread.
 */
final class MochiWelcomeTiming {
    static final long PREPARATION_MS = 3200L;
    static final long GREETING_HOLD_MS = 4800L;
    static final long LOOK_PAUSE_MS = 800L;
    static final long WINK_HOLD_MS = 900L;
    static final long EXIT_FADE_MS = 600L;
    static final long MINIMUM_TOTAL_MS = 10_300L;

    private MochiWelcomeTiming() { }

    static long typingMs(int phraseLength) {
        return MochiTypingTiming.durationForCharacterCount(phraseLength);
    }

    static long greetingCompleteMs(int phraseLength) {
        return PREPARATION_MS + typingMs(phraseLength);
    }

    static long winkStartMs() {
        return PREPARATION_MS + GREETING_HOLD_MS + LOOK_PAUSE_MS;
    }

    static long winkStartMs(int phraseLength) {
        return greetingCompleteMs(phraseLength) + GREETING_HOLD_MS + LOOK_PAUSE_MS;
    }

    static long fadeStartMs() {
        return winkStartMs() + WINK_HOLD_MS;
    }

    static long fadeStartMs(int phraseLength) {
        return winkStartMs(phraseLength) + WINK_HOLD_MS;
    }

    static long animatedTotalMs() {
        return fadeStartMs() + EXIT_FADE_MS;
    }

    static long animatedTotalMs(int phraseLength) {
        return fadeStartMs(phraseLength) + EXIT_FADE_MS;
    }

    static long reducedMotionTotalMs() {
        // State changes remain timed; only spatial/alpha motion is suppressed.
        return fadeStartMs() + EXIT_FADE_MS;
    }

    static long reducedMotionTotalMs(int phraseLength) {
        // Static text is shown immediately, but its reserved typing slot is preserved.
        return animatedTotalMs(phraseLength);
    }
}
