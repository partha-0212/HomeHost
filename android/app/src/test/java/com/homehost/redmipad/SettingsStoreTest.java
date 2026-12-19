package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SettingsStoreTest {
    @Test
    public void volumeIsClampedToItsDefinedRange() {
        assertEquals(0, SettingsStore.clampVolume(-40));
        assertEquals(0, SettingsStore.clampVolume(0));
        assertEquals(47, SettingsStore.clampVolume(47));
        assertEquals(100, SettingsStore.clampVolume(100));
        assertEquals(100, SettingsStore.clampVolume(160));
    }

    @Test
    public void textSizeHasOnlySupportedValues() {
        assertEquals("standard", SettingsStore.normalizeTextSize(null));
        assertEquals("standard", SettingsStore.normalizeTextSize("tiny"));
        assertEquals("standard", SettingsStore.normalizeTextSize("standard"));
        assertEquals("large", SettingsStore.normalizeTextSize("large"));
    }

    @Test
    public void invalidPersistedChoiceFallsBackToAnAvailableOption() {
        String[] allowed = {"Relaxed", "Classic", "Challenge"};
        assertEquals("Classic", SettingsStore.normalizeChoice(allowed, "unknown", "Classic"));
        assertEquals("Challenge", SettingsStore.normalizeChoice(allowed, "Challenge", "Classic"));
        assertEquals("Relaxed", SettingsStore.normalizeChoice(allowed, null, "missing"));
        assertEquals("fallback", SettingsStore.normalizeChoice(null, "bad", "fallback"));
    }
}
