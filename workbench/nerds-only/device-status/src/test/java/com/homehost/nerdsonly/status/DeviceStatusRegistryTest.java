package com.homehost.nerdsonly.status;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.Assert.*;

public class DeviceStatusRegistryTest {
    @After public void resetRegistry() {
        DeviceStatusRegistry.clear();
    }

    @Test public void observersRebindWhenAuthenticatedSourceChanges() {
        List<DeviceStatusSnapshot> received = new ArrayList<>();
        DeviceStatusSource.Subscription subscription =
                DeviceStatusRegistry.observe(Runnable::run, received::add);

        assertEquals(DeviceStatusSnapshot.Availability.UNAVAILABLE,
                received.get(received.size() - 1).getDevices().getAvailability());

        TestSource first = new TestSource("first");
        DeviceStatusRegistry.install(first);
        first.publish("first-device");
        assertEquals("first-device", received.get(received.size() - 1).getLocalDeviceId());

        TestSource second = new TestSource("second");
        DeviceStatusRegistry.install(second);
        assertTrue(first.closed);
        second.publish("second-device");
        assertEquals("second-device", received.get(received.size() - 1).getLocalDeviceId());

        DeviceStatusRegistry.clear();
        assertTrue(second.closed);
        assertEquals(DeviceStatusSnapshot.Availability.UNAVAILABLE,
                received.get(received.size() - 1).getDevices().getAvailability());
        subscription.close();
    }

    private static final class TestSource implements DeviceStatusSource {
        private final List<Registration> registrations = new ArrayList<>();
        private DeviceStatusSnapshot current;
        boolean closed;

        TestSource(String name) {
            current = DeviceStatusSnapshot.unavailable(name, "waiting");
        }

        void publish(String id) {
            current = DeviceStatusSnapshot.unavailable(id, "test update");
            for (Registration registration : new ArrayList<>(registrations)) {
                if (!registration.closed) {
                    registration.executor.execute(() -> registration.observer.onSnapshot(current));
                }
            }
        }

        @Override public DeviceStatusSnapshot currentSnapshot() {
            return current;
        }

        @Override public Subscription observe(Executor executor, Observer observer) {
            Registration registration = new Registration(executor, observer);
            registrations.add(registration);
            executor.execute(() -> observer.onSnapshot(current));
            return registration;
        }

        @Override public void close() {
            closed = true;
            for (Registration registration : new ArrayList<>(registrations)) registration.close();
        }

        private final class Registration implements Subscription {
            final Executor executor;
            final Observer observer;
            boolean closed;

            Registration(Executor executor, Observer observer) {
                this.executor = executor;
                this.observer = observer;
            }

            @Override public void close() {
                closed = true;
                registrations.remove(this);
            }
        }
    }
}
