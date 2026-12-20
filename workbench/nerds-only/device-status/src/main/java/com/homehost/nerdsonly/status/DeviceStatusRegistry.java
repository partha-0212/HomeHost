package com.homehost.nerdsonly.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Process-wide read-only handoff from the app-owned status source to the selected
 * theme Activity. The application installs one authenticated source after sign-in;
 * skins only subscribe and render. Replacing/clearing the source rebinds observers,
 * so an Activity cannot remain attached to a closed account listener.
 */
public final class DeviceStatusRegistry {
    private static final Object LOCK = new Object();
    private static final List<Registration> REGISTRATIONS = new ArrayList<>();
    private static DeviceStatusSource source;

    private DeviceStatusRegistry() { }

    public static void install(DeviceStatusSource next) {
        if (next == null) throw new IllegalArgumentException("A live status source is required.");
        synchronized (LOCK) {
            if (next == source) return;
            DeviceStatusSource previous = source;
            source = next;
            if (previous != null) previous.close();
            for (Registration registration : new ArrayList<>(REGISTRATIONS)) {
                registration.bind(next);
            }
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            DeviceStatusSource previous = source;
            source = null;
            if (previous != null) previous.close();
            for (Registration registration : new ArrayList<>(REGISTRATIONS)) {
                registration.bind(null);
            }
        }
    }

    public static DeviceStatusSnapshot currentSnapshot() {
        synchronized (LOCK) {
            return source == null
                    ? DeviceStatusSnapshot.unavailable("",
                        "The app has not installed an authenticated live device-status source.")
                    : source.currentSnapshot();
        }
    }

    public static DeviceStatusSource.Subscription observe(
            Executor callbackExecutor, DeviceStatusSource.Observer observer) {
        if (callbackExecutor == null || observer == null) {
            throw new IllegalArgumentException("An executor and observer are required.");
        }
        synchronized (LOCK) {
            Registration registration = new Registration(callbackExecutor, observer);
            REGISTRATIONS.add(registration);
            registration.bind(source);
            return registration;
        }
    }

    private static final class Registration implements DeviceStatusSource.Subscription {
        final Executor executor;
        final DeviceStatusSource.Observer observer;
        DeviceStatusSource.Subscription delegate;
        boolean disposed;

        Registration(Executor executor, DeviceStatusSource.Observer observer) {
            this.executor = executor;
            this.observer = observer;
        }

        void bind(DeviceStatusSource next) {
            if (disposed) return;
            DeviceStatusSource.Subscription previous = delegate;
            delegate = null;
            if (previous != null) previous.close();
            if (next == null) {
                DeviceStatusSnapshot unavailable = DeviceStatusSnapshot.unavailable("",
                        "The authenticated device-status source is not installed.");
                executor.execute(() -> deliver(unavailable));
            } else {
                delegate = next.observe(executor, this::deliver);
            }
        }

        void deliver(DeviceStatusSnapshot snapshot) {
            if (!disposed) observer.onSnapshot(snapshot);
        }

        @Override public void close() {
            DeviceStatusSource.Subscription previous;
            synchronized (LOCK) {
                if (disposed) return;
                disposed = true;
                REGISTRATIONS.remove(this);
                previous = delegate;
                delegate = null;
            }
            if (previous != null) previous.close();
        }
    }
}
