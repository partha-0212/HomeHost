package com.homehost.nerdsonly.status;

import org.junit.Test;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import static org.junit.Assert.*;

public class DeviceStatusSnapshotTest {
    @Test public void unavailableIsNotAnEmptyDeviceList() {
        DeviceStatusSnapshot snapshot = DeviceStatusSnapshot.unavailable("local", "No provider.");
        assertEquals(DeviceStatusSnapshot.Availability.UNAVAILABLE,
                snapshot.getDevices().getAvailability());
        assertFalse(snapshot.getDevices().hasValue());
    }

    @Test public void currentEmptyListMeansProviderConfirmedNoDevices() {
        DeviceStatusSnapshot.Report<java.util.List<DeviceStatusSnapshot.Device>> report =
                DeviceStatusSnapshot.Report.current(Collections.emptyList(),
                        System.currentTimeMillis(), "unit test");
        assertTrue(report.hasValue());
        assertTrue(report.getValue().isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void valuedReportRequiresTimestamp() {
        DeviceStatusSnapshot.Report.current("online", 0L, "unit test");
    }

    @Test public void storagePercentUsesActualCapacity() {
        DeviceStatusSnapshot.Storage storage = new DeviceStatusSnapshot.Storage(1000L, 250L);
        assertEquals(750L, storage.getUsedBytes());
        assertEquals(75, storage.getUsedPercent().getAsInt());
    }

    @Test public void transferWithoutKnownTotalHasNoPercentage() {
        DeviceStatusSnapshot.Transfer transfer = new DeviceStatusSnapshot.Transfer(
                "t1", "d1", "file.bin", DeviceStatusSnapshot.TransferDirection.UPLOAD,
                DeviceStatusSnapshot.TransferState.ACTIVE, 512L, 0L,
                System.currentTimeMillis(), System.currentTimeMillis());
        assertEquals(OptionalInt.empty(), transfer.getProgressPercent());
    }

    @Test(expected = IllegalArgumentException.class)
    public void transferCannotReportMoreBytesThanTotal() {
        new DeviceStatusSnapshot.Transfer("t1", "d1", "file.bin",
                DeviceStatusSnapshot.TransferDirection.UPLOAD,
                DeviceStatusSnapshot.TransferState.ACTIVE, 101L, 100L,
                System.currentTimeMillis(), System.currentTimeMillis());
    }

    @Test public void staleReportRetainsValueButIsNotCurrent() {
        DeviceStatusSnapshot.Report<Integer> report = DeviceStatusSnapshot.Report.stale(
                82, System.currentTimeMillis() - 120_000L, "heartbeat", "Heartbeat expired.");
        assertTrue(report.hasValue());
        assertTrue(report.isStale());
        assertFalse(report.isCurrent());
        assertEquals(Integer.valueOf(82), report.getValue());
    }

    @Test public void deviceCopiesAndFreezesActiveBrowserSessions() {
        long now = System.currentTimeMillis();
        List<DeviceStatusSnapshot.ActiveSession> mutable = new ArrayList<>();
        mutable.add(new DeviceStatusSnapshot.ActiveSession(
                "session-1", "FILE", "Android", "", "browser", "CONNECTED", now, now));
        DeviceStatusSnapshot.Device device = new DeviceStatusSnapshot.Device(
                "device-1", "Tablet", "Maker", "Model", "Android", "14", "2.0",
                DeviceStatusSnapshot.Report.current(DeviceStatusSnapshot.ConnectionState.ONLINE, now, "test"),
                DeviceStatusSnapshot.Report.current(now, now, "test"),
                DeviceStatusSnapshot.Report.current(80, now, "test"),
                DeviceStatusSnapshot.Report.current(false, now, "test"),
                DeviceStatusSnapshot.Report.current(new DeviceStatusSnapshot.Storage(1000L, 400L), now, "test"),
                DeviceStatusSnapshot.Report.current(true, now, "test"),
                DeviceStatusSnapshot.Report.current(false, now, "test"),
                DeviceStatusSnapshot.Report.current(1, now, "test"),
                DeviceStatusSnapshot.Report.current(mutable, now, "test"),
                DeviceStatusSnapshot.Report.current(Collections.emptyList(), now, "test"),
                DeviceStatusSnapshot.Report.unknown("No transfer", "test"),
                DeviceStatusSnapshot.Report.current(true, now, "test"),
                DeviceStatusSnapshot.Report.current(true, now, "test"),
                DeviceStatusSnapshot.Report.current(true, now, "test"),
                DeviceStatusSnapshot.Report.current(true, now, "test"),
                DeviceStatusSnapshot.Report.unknown("No TURN report", "test"));
        mutable.clear();
        assertEquals(1, device.getActiveSessions().getValue().size());
        try {
            device.getActiveSessions().getValue().clear();
            fail("Session list must be immutable.");
        } catch (UnsupportedOperationException expected) {
            // Expected.
        }
    }
}
