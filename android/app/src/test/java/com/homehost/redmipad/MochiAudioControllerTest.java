package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class MochiAudioControllerTest {
    @Test
    public void effectiveVolumeCombinesGlobalAndPerGameLevels() {
        assertEquals(56, MochiAudioController.effectivePercent(false, 75, 75));
        assertEquals(55, MochiAudioController.effectivePercent(false, 55, 100));
        assertEquals(0, MochiAudioController.effectivePercent(false, 0, 100));
        assertEquals(0, MochiAudioController.effectivePercent(true, 100, 100));
    }

    @Test
    public void effectiveVolumeClampsOutOfRangePreferences() {
        assertEquals(0, MochiAudioController.effectivePercent(false, -20, 100));
        assertEquals(100, MochiAudioController.effectivePercent(false, 180, 130));
        assertEquals(25, MochiAudioController.effectivePercent(false, 50, 50));
    }
}
