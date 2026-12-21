package com.homehost.remotelab;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class RemoteLabDeviceAvailabilityTest {
    @Test public void offlineNeverAppearsControllable() {
        assertEquals(RemoteLabDeviceAvailability.State.OFFLINE,
                RemoteLabDeviceAvailability.from(false, true));
        assertFalse(RemoteLabDeviceAvailability.canControl(false, true));
    }

    @Test public void onlineWithoutHostModeIsVisibleButNotControllable() {
        assertEquals(RemoteLabDeviceAvailability.State.ONLINE_HOST_DISABLED,
                RemoteLabDeviceAvailability.from(true, false));
        assertFalse(RemoteLabDeviceAvailability.canControl(true, false));
    }

    @Test public void missingHostAvailabilityDefaultsToDisabled() {
        assertEquals(RemoteLabDeviceAvailability.State.ONLINE_HOST_DISABLED,
                RemoteLabDeviceAvailability.from(true, null));
        assertFalse(RemoteLabDeviceAvailability.canControl(true, null));
    }

    @Test public void onlyOnlineAndHostAvailableCanBeControlled() {
        assertEquals(RemoteLabDeviceAvailability.State.AVAILABLE,
                RemoteLabDeviceAvailability.from(true, true));
        assertTrue(RemoteLabDeviceAvailability.canControl(true, true));
    }

    @Test public void missingOnlineStatusDefaultsToOffline() {
        assertEquals(RemoteLabDeviceAvailability.State.OFFLINE,
                RemoteLabDeviceAvailability.from(null, true));
        assertFalse(RemoteLabDeviceAvailability.canControl(null, true));
    }
}
