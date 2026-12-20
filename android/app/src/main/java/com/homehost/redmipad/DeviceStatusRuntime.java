package com.homehost.redmipad;

import android.content.Context;

import com.google.firebase.auth.FirebaseAuth;
import com.homehost.nerdsonly.status.DeviceStatusRegistry;

/**
 * Owns the authenticated device-status source for the running app process.
 * Call after Firebase configuration/sign-in and clear on sign-out.
 */
public final class DeviceStatusRuntime {
    private static FirebaseDeviceStatusSource source;
    private static String uid;

    private DeviceStatusRuntime() { }

    public static synchronized void startIfAuthenticated(Context context) {
        Context appContext = context.getApplicationContext();
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(appContext));
            if (auth.getCurrentUser() == null) {
                clear();
                return;
            }
            String authenticatedUid = auth.getCurrentUser().getUid();
            if (source != null && authenticatedUid.equals(uid)) return;
            clear();
            source = new FirebaseDeviceStatusSource(appContext);
            uid = authenticatedUid;
            DeviceStatusRegistry.install(source);
        } catch (Exception unavailable) {
            clear();
        }
    }

    public static synchronized void clear() {
        DeviceStatusRegistry.clear();
        source = null;
        uid = null;
    }
}
