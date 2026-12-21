package com.homehost.nerdsonly.plugin;

import android.app.Application;

import com.homehost.nerdsonly.status.DeviceStatusRegistry;
import com.homehost.nerdsonly.status.NotesAccessRegistry;

/** Installs the read-only host-provider adapters before either theme Activity starts. */
public final class NerdsOnlyPluginApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DeviceStatusRegistry.install(ProviderSnapshotSources.createDeviceStatus(this));
        NotesAccessRegistry.install(ProviderSnapshotSources.createNotes(this));
    }
}
