package com.homehost.redmipad;

/** Pure timing helpers for Mochi's token-by-token text reveal. */
final class MochiTypingTiming {
    static final long CHARACTER_DELAY_MS = 25L;

    private MochiTypingTiming() { }

    static long durationForCharacterCount(int characterCount) {
        if (characterCount < 0) {
            throw new IllegalArgumentException("Character count cannot be negative.");
        }
        return characterCount * CHARACTER_DELAY_MS;
    }

    static long durationForText(CharSequence text) {
        return durationForCharacterCount(text == null ? 0 : text.length());
    }
}
