package com.homehost.nerdsonly.plugin;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PluginContractTest {
    @Test
    public void pluginHasItsOwnInstallIdentity() {
        assertEquals("com.homehost.nerdsonly.plugin", PluginContract.PLUGIN_PACKAGE);
        assertEquals("com.homehost.nerdsonly.plugin", "com.homehost.nerdsonly.plugin");
        assertTrue(!PluginContract.HOST_PACKAGE.equals(PluginContract.PLUGIN_PACKAGE));
    }

    @Test
    public void bridgeIsReadOnlyAndVersioned() {
        assertEquals(1, PluginContract.PROTOCOL_VERSION);
        assertEquals("com.homehost.redmipad", PluginContract.HOST_PACKAGE);
        assertEquals("com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS",
                PluginContract.HOST_READ_PERMISSION);
        assertEquals("com.homehost.redmipad.nerdsonly.bridge",
                PluginContract.HOST_PROVIDER_AUTHORITY);
        assertEquals("/v1/capabilities", PluginContract.CAPABILITIES_URI.getPath());
        assertEquals("/v1/status", PluginContract.STATUS_URI.getPath());
        assertEquals("/v1/notes", PluginContract.NOTES_URI.getPath());
    }
}
