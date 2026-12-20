package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class MochiTypingTimingTest {
    @Test
    public void eachCharacterGetsAConsistentTwentyFiveMillisecondBeat() {
        assertEquals(0L, MochiTypingTiming.durationForCharacterCount(0));
        assertEquals(25L, MochiTypingTiming.durationForCharacterCount(1));
        assertEquals(1375L, MochiTypingTiming.durationForCharacterCount(55));
        assertEquals(1750L, MochiTypingTiming.durationForCharacterCount(70));
    }

    @Test
    public void nullAndEmptyTextHaveNoTypingDelay() {
        assertEquals(0L, MochiTypingTiming.durationForText(null));
        assertEquals(0L, MochiTypingTiming.durationForText(""));
    }

    @Test
    public void negativeCharacterCountIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> MochiTypingTiming.durationForCharacterCount(-1));
    }
}
