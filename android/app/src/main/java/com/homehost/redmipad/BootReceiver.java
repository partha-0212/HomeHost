package com.homehost.redmipad;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.google.firebase.auth.FirebaseAuth;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        // Android 14+ does not allow a boot receiver to silently start camera/microphone FGS access.
        // Remote-call standby must be enabled again while the user has HomeHost visibly open.
        FirebaseRuntime.setCallStandbyUntil(context, 0L);
        if (!FirebaseRuntime.hostEnabled(context)) return;
        try {
            FirebaseAuth auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(context));
            if (auth.getCurrentUser() == null || !FileTreeAccess.hasAccess(context)) return;
            Intent start = new Intent(context, HostService.class).setAction(HostService.ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(start); else context.startService(start);
        } catch (Exception ex) {
            android.util.Log.w("HomeHost", "Boot start deferred; open HomeHost once to recover.", ex);
        }
    }
}
