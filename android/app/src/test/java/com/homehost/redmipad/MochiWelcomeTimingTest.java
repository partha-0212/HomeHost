package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MochiWelcomeTimingTest {
    @Test
    public void openEyedPreparationFinishesBeforeTheGreetingAppears() {
        assertEquals(3200L, MochiWelcomeTiming.PREPARATION_MS);
    }

    @Test
    public void greetingGetsAFullReadingWindowBeforeTheLookPause() {
        assertTrue(MochiWelcomeTiming.GREETING_HOLD_MS >= 4500L);
        assertEquals(4800L, MochiWelcomeTiming.GREETING_HOLD_MS);
        assertEquals(800L, MochiWelcomeTiming.LOOK_PAUSE_MS);
    }

    @Test
    public void winkIsTheLastCharacterBeatBeforeTheHomeTransition() {
        assertEquals(8800L, MochiWelcomeTiming.winkStartMs());
        assertEquals(9700L, MochiWelcomeTiming.fadeStartMs());
        assertEquals(900L, MochiWelcomeTiming.WINK_HOLD_MS);
        assertEquals(600L, MochiWelcomeTiming.EXIT_FADE_MS);
    }

    @Test
    public void typedGreetingAddsItsOwnTimeBeforeTheFullReadingWindow() {
        assertEquals(1375L, MochiWelcomeTiming.typingMs(55));
        assertEquals(4575L, MochiWelcomeTiming.greetingCompleteMs(55));
        assertEquals(10_175L, MochiWelcomeTiming.winkStartMs(55));
        assertEquals(11_675L, MochiWelcomeTiming.animatedTotalMs(55));
        assertEquals(MochiWelcomeTiming.animatedTotalMs(55),
                MochiWelcomeTiming.reducedMotionTotalMs(55));
    }

    @Test
    public void allWelcomeLinesRemainWithinTheDocumentedElevenToTwelveSecondWindow() {
        assertEquals(11_300L, MochiWelcomeTiming.animatedTotalMs(40));
        assertEquals(12_050L, MochiWelcomeTiming.animatedTotalMs(70));
        assertTrue(MochiWelcomeTiming.animatedTotalMs(40)
                > MochiWelcomeTiming.MINIMUM_TOTAL_MS);
    }

    @Test
    public void bothMotionModesKeepTheTenSecondSequenceDuration() {
        assertEquals(10_300L, MochiWelcomeTiming.MINIMUM_TOTAL_MS);
        assertEquals(10_300L, MochiWelcomeTiming.animatedTotalMs());
        assertEquals(10_300L, MochiWelcomeTiming.reducedMotionTotalMs());
        assertTrue(MochiWelcomeTiming.reducedMotionTotalMs()
                >= MochiWelcomeTiming.MINIMUM_TOTAL_MS);
    }
}
