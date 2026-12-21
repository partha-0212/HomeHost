package com.homehost.remotelab;

import org.junit.Test;

import static org.junit.Assert.*;

public final class RemoteLabProbeProtocolTest {
    @Test public void dataOnlyModeIsMatchedWithoutCaseSensitivity() {
        assertTrue(RemoteLabProbeProtocol.isDataOnlyMode("data_probe_v1"));
        assertTrue(RemoteLabProbeProtocol.isDataOnlyMode("DATA_PROBE_V1"));
        assertFalse(RemoteLabProbeProtocol.isDataOnlyMode("remote_control_v1"));
        assertFalse(RemoteLabProbeProtocol.isDataOnlyMode(null));
    }

    @Test public void terminalAndInFlightStatesAreSeparated() {
        assertTrue(RemoteLabProbeProtocol.isTerminalState("busy"));
        assertTrue(RemoteLabProbeProtocol.isTerminalState("timeout"));
        assertTrue(RemoteLabProbeProtocol.isTerminalState("closed"));
        assertTrue(RemoteLabProbeProtocol.isTerminalState("host_unavailable"));
        assertFalse(RemoteLabProbeProtocol.isTerminalState("requested"));
        assertFalse(RemoteLabProbeProtocol.isTerminalState("approved"));
        assertFalse(RemoteLabProbeProtocol.isTerminalState("offer_created"));
        assertFalse(RemoteLabProbeProtocol.isTerminalState("connected"));
    }

    @Test public void pingAndPongIdsRoundTrip() {
        assertEquals(Long.valueOf(123456L),
                RemoteLabProbeProtocol.readPingId(RemoteLabProbeProtocol.ping(123456L), "PING:"));
        assertEquals(Long.valueOf(123456L),
                RemoteLabProbeProtocol.readPingId(RemoteLabProbeProtocol.pong(123456L), "PONG:"));
        assertNull(RemoteLabProbeProtocol.readPingId("PONG:not-a-number", "PONG:"));
        assertNull(RemoteLabProbeProtocol.readPingId("PING:8", "PONG:"));
    }

    @Test public void timeoutsAreBoundedAndApprovalWindowExceedsConnectWindow() {
        assertTrue(RemoteLabProbeProtocol.CONNECTION_TIMEOUT_MS > 0);
        assertTrue(RemoteLabProbeProtocol.APPROVAL_TIMEOUT_MS >
                RemoteLabProbeProtocol.CONNECTION_TIMEOUT_MS);
        assertTrue(RemoteLabProbeProtocol.PING_INTERVAL_MS > 0);
    }
}
