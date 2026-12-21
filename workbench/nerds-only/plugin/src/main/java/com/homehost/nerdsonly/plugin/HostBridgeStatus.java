package com.homehost.nerdsonly.plugin;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.PermissionInfo;
import android.database.Cursor;
import android.os.Build;

/** Detects the host-side bridge without assuming that installation means connectivity. */
public final class HostBridgeStatus {
    public enum State {
        HOST_NOT_INSTALLED,
        PROVIDER_NOT_AVAILABLE,
        PROVIDER_NOT_EXPORTED,
        PERMISSION_NOT_GRANTED,
        UNTRUSTED_PERMISSION,
        PROVIDER_UNREACHABLE,
        PROTOCOL_MISMATCH,
        AVAILABLE
    }

    public static final class Result {
        public final State state;
        public final String title;
        public final String detail;

        Result(State state, String title, String detail) {
            this.state = state;
            this.title = title;
            this.detail = detail;
        }

        public boolean isAvailable() {
            return state == State.AVAILABLE;
        }
    }

    private HostBridgeStatus() { }

    public static Result inspect(Context context) {
        PackageManager manager = context.getPackageManager();
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                manager.getPackageInfo(PluginContract.HOST_PACKAGE,
                        PackageManager.PackageInfoFlags.of(0));
            } else {
                //noinspection deprecation
                manager.getPackageInfo(PluginContract.HOST_PACKAGE, 0);
            }
        } catch (PackageManager.NameNotFoundException missing) {
            return new Result(State.HOST_NOT_INSTALLED,
                    "HomeHost isn't installed",
                    "Install the HomeHost games app first. This plugin remains usable as a local visual shell, but it cannot receive host status until HomeHost is installed.");
        }

        ProviderInfo provider = manager.resolveContentProvider(
                PluginContract.HOST_PROVIDER_AUTHORITY, 0);
        if (provider == null || !PluginContract.HOST_PACKAGE.equals(provider.packageName)) {
            return new Result(State.PROVIDER_NOT_AVAILABLE,
                    "HomeHost bridge not available",
                    "HomeHost is installed, but this build does not expose the Nerds Only read-only bridge yet. Device, transfer and Notes data will remain unavailable rather than being guessed.");
        }
        if (!provider.exported) {
            return new Result(State.PROVIDER_NOT_EXPORTED,
                    "HomeHost bridge is not exported",
                    "The installed host does not expose the documented read-only plugin endpoint.");
        }
        if (!PluginContract.HOST_READ_PERMISSION.equals(provider.readPermission)) {
            return new Result(State.PROVIDER_NOT_AVAILABLE,
                    "HomeHost bridge contract mismatch",
                    "The installed host provider does not require the expected signature permission.");
        }
        try {
            @SuppressWarnings("deprecation")
            PermissionInfo permission = manager.getPermissionInfo(
                    PluginContract.HOST_READ_PERMISSION, 0);
            int baseProtection = permission.protectionLevel & PermissionInfo.PROTECTION_MASK_BASE;
            if (baseProtection != PermissionInfo.PROTECTION_SIGNATURE) {
                return new Result(State.UNTRUSTED_PERMISSION,
                        "HomeHost bridge permission is not signature protected",
                        "The provider permission must use protectionLevel=signature. The plugin will not accept a weaker cross-app permission.");
            }
        } catch (PackageManager.NameNotFoundException missingPermission) {
            return new Result(State.PROVIDER_NOT_AVAILABLE,
                    "HomeHost bridge permission is missing",
                    "The host has not declared the expected signature permission.");
        }

        if (context.checkPermission(PluginContract.HOST_READ_PERMISSION,
                android.os.Process.myPid(), android.os.Process.myUid())
                != PackageManager.PERMISSION_GRANTED) {
            return new Result(State.PERMISSION_NOT_GRANTED,
                    "Plugin signing key mismatch",
                    "The plugin and HomeHost must be signed with the same trusted release certificate before they can exchange private status data.");
        }

        try (Cursor cursor = context.getContentResolver().query(
                PluginContract.CAPABILITIES_URI,
                new String[]{PluginContract.COLUMN_PROTOCOL_VERSION},
                null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return new Result(State.PROVIDER_UNREACHABLE,
                        "HomeHost bridge did not respond",
                        "The provider exists but returned no capability record. No device data has been loaded.");
            }
            int column = cursor.getColumnIndex(PluginContract.COLUMN_PROTOCOL_VERSION);
            if (column < 0 || cursor.getInt(column) != PluginContract.PROTOCOL_VERSION) {
                return new Result(State.PROTOCOL_MISMATCH,
                        "Plugin protocol mismatch",
                        "The HomeHost app and this plugin use different bridge protocol versions. Update both apps before connecting.");
            }
        } catch (SecurityException denied) {
            return new Result(State.PERMISSION_NOT_GRANTED,
                    "HomeHost access was denied",
                    "Android denied the signature-protected status query. No fallback or elevated permission is attempted.");
        } catch (RuntimeException unavailable) {
            return new Result(State.PROVIDER_UNREACHABLE,
                    "HomeHost bridge unavailable",
                    "The read-only status provider could not be queried. Device data remains unavailable.");
        }

        return new Result(State.AVAILABLE,
                "HomeHost bridge detected",
                "The host advertises the matching read-only protocol. The plugin will display only reports returned by the provider; missing account feeds remain unavailable or not authorised.");
    }
}
