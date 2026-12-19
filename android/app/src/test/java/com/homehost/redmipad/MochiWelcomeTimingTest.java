package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MochiWelcomeTimingTest {
    @Test
    public void blankLoadingPhaseLastsAtLeastOneAndAHalfSeconds() {
        assertTrue(MochiWelcomeTiming.BLANK_LOADING_MS >= 1500L);
        assertEquals(1500L, MochiWelcomeTiming.BLANK_LOADING_MS);
    }

    @Test
    public void winkHasAVisibleHoldBeforeMochiReturnsToOpenEyes() {
        assertTrue(MochiWelcomeTiming.WINK_HOLD_MS >= 1200L);
        assertEquals(1350L, MochiWelcomeTiming.WINK_HOLD_MS);
    }

    @Test
    public void greetingRemainsReadableBeforeTheExitTransition() {
        assertTrue(MochiWelcomeTiming.GREETING_HOLD_MS >= 3500L);
        assertEquals(3500L, MochiWelcomeTiming.GREETING_HOLD_MS);
        assertEquals(400L, MochiWelcomeTiming.EXIT_FADE_MS);
    }

    @Test
    public void bothMotionModesLastAtLeastFiveSecondsFromLaunchToHome() {
        assertTrue(MochiWelcomeTiming.animatedTotalMs()
                >= MochiWelcomeTiming.MINIMUM_TOTAL_MS);
        assertTrue(MochiWelcomeTiming.reducedMotionTotalMs()
                >= MochiWelcomeTiming.MINIMUM_TOTAL_MS);
        assertEquals(5400L, MochiWelcomeTiming.animatedTotalMs());
        assertEquals(5400L, MochiWelcomeTiming.reducedMotionTotalMs());
    }
}
