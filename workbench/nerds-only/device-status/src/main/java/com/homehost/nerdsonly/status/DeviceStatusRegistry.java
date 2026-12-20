package com.homehost.nerdsonly.status;

import java.util.concurrent.Executor;

/**
 * Process-wide read-only handoff from the app-owned status source to the selected
 * theme Activity. The application installs one source after account setup; skins
 * only subscribe and render. The registry does not create a source or grant access.
 */
public final class DeviceStatusRegistry {
    private static volatile DeviceStatusSource source;

    private DeviceStatusRegistry() { }

    public static synchronized void install(DeviceStatusSource next) {
        if (next == source) return;
        DeviceStatusSource previous = source;
        source = next;
        if (previous != null) previous.close();
    }

    public static synchronized void clear() {
        DeviceStatusSource previous = source;
        source = null;
        if (previous != null) previous.close();
    }

    public static DeviceStatusSnapshot currentSnapshot() {
        DeviceStatusSource active = source;
        return active == null
                ? DeviceStatusSnapshot.unavailable("",
                    "The app has not installed an authenticated live device-status source.")
                : active.currentSnapshot();
    }

    public static DeviceStatusSource.Subscription observe(
            Executor callbackExecutor, DeviceStatusSource.Observer observer) {
        if (callbackExecutor == null || observer == null) {
            throw new IllegalArgumentException("An executor and observer are required.");
        }
        DeviceStatusSource active = source;
        if (active == null) {
            callbackExecutor.execute(() -> observer.onSnapshot(
                    DeviceStatusSnapshot.unavailable("",
                            "The app has not installed an authenticated live device-status source.")));
            return () -> { };
        }
        return active.observe(callbackExecutor, observer);
    }
}
