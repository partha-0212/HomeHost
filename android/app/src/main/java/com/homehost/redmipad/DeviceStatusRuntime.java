package com.homehost.redmipad;

import android.content.Context;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.homehost.nerdsonly.status.DeviceStatusRegistry;
import com.homehost.nerdsonly.status.NotesAccessRegistry;

/**
 * Owns the authenticated device-status source for the running app process.
 * A Firebase AuthStateListener ensures account changes immediately replace the
 * account-scoped feed and sign-out clears it without waiting for an Activity resume.
 */
public final class DeviceStatusRuntime {
    private static FirebaseAuth observedAuth;
    private static FirebaseAuth.AuthStateListener authStateListener;
    private static FirebaseDeviceStatusSource source;
    private static String uid;

    private DeviceStatusRuntime() { }

    public static synchronized void startIfAuthenticated(Context context) {
        Context appContext = context.getApplicationContext();
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(appContext));
            if (observedAuth != auth) {
                if (observedAuth != null && authStateListener != null) {
                    observedAuth.removeAuthStateListener(authStateListener);
                }
                observedAuth = auth;
                authStateListener = changedAuth -> refreshFromAuth(changedAuth, appContext);
                observedAuth.addAuthStateListener(authStateListener);
            }
            refreshFromAuth(observedAuth, appContext);
        } catch (Exception unavailable) {
            clearSource();
        }
    }

    private static synchronized void refreshFromAuth(FirebaseAuth auth, Context appContext) {
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            clearSource();
            return;
        }

        String authenticatedUid = user.getUid();
        if (source != null && authenticatedUid.equals(uid)) return;

        clearSource();
        source = new FirebaseDeviceStatusSource(appContext);
        uid = authenticatedUid;
        DeviceStatusRegistry.install(source);
        NotesAccessRuntime.start(appContext);
    }

    /** Clears the current feed; the AuthStateListener remains active for a later sign-in. */
    public static synchronized void clear() {
        clearSource();
    }

    /** Call only when permanently shutting down the app process owner. */
    public static synchronized void shutdown() {
        if (observedAuth != null && authStateListener != null) {
            observedAuth.removeAuthStateListener(authStateListener);
        }
        observedAuth = null;
        authStateListener = null;
        clearSource();
    }

    private static void clearSource() {
        DeviceStatusRegistry.clear();
        NotesAccessRegistry.clear();
        NotesAccessRuntime.shutdown();
        source = null;
        uid = null;
    }
}
