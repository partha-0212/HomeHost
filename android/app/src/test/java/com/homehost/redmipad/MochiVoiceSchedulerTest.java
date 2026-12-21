package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.*;

public class MochiVoiceSchedulerTest {
    @Test
    public void mutedDisabledOrIneligibleLinesStayThoughtOnly() {
        assertFalse(MochiVoiceScheduler.decide(false, false, true, false, false, 0, false, 0));
        assertFalse(MochiVoiceScheduler.decide(true, true, true, false, false, 0, false, 0));
        assertFalse(MochiVoiceScheduler.decide(true, false, false, false, false, 0, false, 0));
    }

    @Test
    public void ordinaryCadenceTargetsFortyPercentAndCapsConsecutiveSpeech() {
        assertTrue(MochiVoiceScheduler.decide(true, false, true, false, false, 0, false, 39));
        assertFalse(MochiVoiceScheduler.decide(true, false, true, false, false, 0, false, 40));
        assertFalse(MochiVoiceScheduler.decide(true, false, true, false, true, 4, false, 0));
        assertTrue(MochiVoiceScheduler.decide(true, false, true, false, false, 2, false, 99));
    }

    @Test
    public void cooldownIsNeverBypassedAndPriorityDoesNotQueueSpeech() {
        assertFalse(MochiVoiceScheduler.decide(true, false, true, true, false, 5, true, 0));
        assertTrue(MochiVoiceScheduler.decide(true, false, true, true, true, 0, false, 99));
    }
}
