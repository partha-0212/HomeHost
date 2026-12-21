package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Locks the core-side IPC names to the separately installed plugin's protocol v1. */
public class NerdsOnlyBridgeContractTest {
    @Test
    public void pluginPackageAndReadOnlyBridgeAuthorityAreStable() {
        assertEquals(1, NerdsOnlyBridgeContract.PROTOCOL_VERSION);
        assertEquals("com.homehost.nerdsonly.plugin", NerdsOnlyBridgeContract.PLUGIN_PACKAGE);
        assertEquals("com.homehost.redmipad", NerdsOnlyBridgeContract.HOST_PACKAGE);
        assertEquals("com.homehost.redmipad.nerdsonly.bridge",
                NerdsOnlyBridgeContract.HOST_PROVIDER_AUTHORITY);
        assertEquals("com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS",
                NerdsOnlyBridgeContract.HOST_READ_PERMISSION);
    }

    @Test
    public void endpointsAreVersionedAndReadOnly() {
        assertEquals("/v1/capabilities", NerdsOnlyBridgeContract.CAPABILITIES_PATH);
        assertEquals("/v1/status", NerdsOnlyBridgeContract.STATUS_PATH);
        assertEquals("/v1/notes", NerdsOnlyBridgeContract.NOTES_PATH);
    }
}
