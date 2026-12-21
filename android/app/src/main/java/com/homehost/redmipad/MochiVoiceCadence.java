package com.homehost.redmipad;

/**
 * Keeps ordinary in-game companion comments conversational rather than constant.
 * Two of every five lines are spoken by default, with no consecutive spoken
 * comments and no more than two silent thoughts in a row.
 */
final class MochiVoiceCadence {
    private static final boolean[] SPOKEN_SLOTS = {true, false, true, false, false};

    private int slot;
    private boolean previousWasSpoken;
    private int silentThoughts;

    boolean nextOrdinaryLineIsSpoken() {
        boolean speak = SPOKEN_SLOTS[slot];
        slot = (slot + 1) % SPOKEN_SLOTS.length;

        if (previousWasSpoken) speak = false;
        if (!speak && silentThoughts >= 2) speak = true;

        if (speak) {
            silentThoughts = 0;
        } else {
            silentThoughts++;
        }
        previousWasSpoken = speak;
        return speak;
    }
}
