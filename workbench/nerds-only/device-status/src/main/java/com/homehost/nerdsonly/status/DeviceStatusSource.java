package com.homehost.nerdsonly.status;

import java.util.concurrent.Executor;

/**
 * Read-only boundary between HomeHost services and either visual skin.
 * Implementations own subscription lifecycle; skins receive snapshots and cannot
 * initiate pairing, transfers, camera access, calls, or permission changes here.
 */
public interface DeviceStatusSource extends AutoCloseable {
    interface Observer {
        void onSnapshot(DeviceStatusSnapshot snapshot);
    }

    interface Subscription extends AutoCloseable {
        @Override void close();
    }

    DeviceStatusSnapshot currentSnapshot();

    Subscription observe(Executor callbackExecutor, Observer observer);

    @Override void close();
}
