package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MochiVoiceCadenceTest {
    @Test public void ordinaryCommentsKeepFortyPercentSpeechCadence() {
        MochiVoiceCadence cadence = new MochiVoiceCadence();
        int spoken = 0;
        for (int index = 0; index < 20; index++) {
            if (cadence.nextOrdinaryLineIsSpoken()) spoken++;
        }
        assertEquals(8, spoken);
    }

    @Test public void ordinarySpokenCommentsAreNeverAdjacent() {
        MochiVoiceCadence cadence = new MochiVoiceCadence();
        boolean previousWasSpoken = false;
        for (int index = 0; index < 100; index++) {
            boolean spoken = cadence.nextOrdinaryLineIsSpoken();
            assertFalse("Two ordinary spoken lines must not be adjacent",
                    previousWasSpoken && spoken);
            previousWasSpoken = spoken;
        }
    }

    @Test public void noMoreThanTwoOrdinaryThoughtsOccurInSuccession() {
        MochiVoiceCadence cadence = new MochiVoiceCadence();
        int silentRun = 0;
        for (int index = 0; index < 100; index++) {
            if (cadence.nextOrdinaryLineIsSpoken()) {
                assertTrue("A voice line should follow at most two thoughts", silentRun <= 2);
                silentRun = 0;
            } else {
                silentRun++;
                assertTrue("No more than two thoughts in succession", silentRun <= 2);
            }
        }
    }
}
