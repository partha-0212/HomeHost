package com.homehost.remotelab;

/** Truthful controller-facing availability classification for another lab device. */
public final class RemoteLabDeviceAvailability {
    public enum State {
        OFFLINE,
        ONLINE_HOST_DISABLED,
        AVAILABLE
    }

    private RemoteLabDeviceAvailability() { }

    public static State from(Boolean online, Boolean hostAvailable) {
        if (!Boolean.TRUE.equals(online)) return State.OFFLINE;
        return Boolean.TRUE.equals(hostAvailable) ? State.AVAILABLE : State.ONLINE_HOST_DISABLED;
    }

    public static boolean canControl(Boolean online, Boolean hostAvailable) {
        return from(online, hostAvailable) == State.AVAILABLE;
    }
}
