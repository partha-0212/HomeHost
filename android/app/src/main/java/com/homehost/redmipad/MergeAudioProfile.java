package com.homehost.redmipad;

/**
 * Converts the greatest tile created by one 4096 move into a smooth, bounded
 * playback voice. Each power-of-two doubling step gets a distinct pitch and gain.
 */
final class MergeAudioProfile {
    private static final long FIRST_MERGE_VALUE = 4L;
    private static final long LARGE_SAMPLE_FROM = 256L;
    private static final float BASE_RATE = 0.82f;
    private static final float RATE_PER_DOUBLING = 0.075f;
    private static final float MAX_RATE = 1.65f;
    private static final float BASE_INTENSITY = 0.70f;
    private static final float INTENSITY_PER_DOUBLING = 0.030f;
    private final long mergedValue;
    private final int doublingSteps;
    private final float playbackRate;
    private final float intensityMultiplier;
    private MergeAudioProfile(long value, int steps, float rate, float intensity) {
        mergedValue=value; doublingSteps=steps; playbackRate=rate; intensityMultiplier=intensity;
    }
    static MergeAudioProfile forHighestMergedValue(long value) {
        if (value < FIRST_MERGE_VALUE || (value & (value - 1L)) != 0L) return null;
        int exponent = Long.numberOfTrailingZeros(value);
        int steps = Math.max(0, exponent - 2);
        float rate = Math.min(MAX_RATE, BASE_RATE + RATE_PER_DOUBLING * steps);
        float intensity = Math.min(1f, BASE_INTENSITY + INTENSITY_PER_DOUBLING * steps);
        return new MergeAudioProfile(value, steps, rate, intensity);
    }
    long mergedValue() { return mergedValue; }
    int doublingSteps() { return doublingSteps; }
    float playbackRate() { return playbackRate; }
    float intensityMultiplier() { return intensityMultiplier; }
    boolean usesLargeSample() { return mergedValue >= LARGE_SAMPLE_FROM; }
}
