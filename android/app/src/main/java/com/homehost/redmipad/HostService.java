package com.homehost.redmipad;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;

public class HostService extends Service {
    public static final String ACTION_START = "com.homehost.redmipad.START";
    public static final String ACTION_STOP = "com.homehost.redmipad.STOP";
    public static final String ACTION_ENABLE_CALLS = "com.homehost.redmipad.ENABLE_CALLS";
    public static final String ACTION_DISABLE_CALLS = "com.homehost.redmipad.DISABLE_CALLS";
    private static final String CHANNEL_ID = "homehost_service";
    private static final int NOTIFICATION_ID = 2107;

    private WebRtcHost host;
    private boolean foregroundStarted = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable standbyExpiry = () -> {
        FirebaseRuntime.setCallStandbyUntil(this, 0L);
        if (host != null) host.disableCalls();
        updateForegroundNotification();
    };

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (intent == null) {
            // A system restart is not an owner tap. Resume file hosting only; the owner must
            // visibly reopen HomeHost to re-enable camera/microphone standby.
            FirebaseRuntime.setCallStandbyUntil(this, 0L);
        }
        if (ACTION_STOP.equals(action)) {
            FirebaseRuntime.setHostEnabled(this, false);
            FirebaseRuntime.setCallStandbyUntil(this, 0L);
            stopHost();
            if (foregroundStarted) stopForeground(true);
            foregroundStarted = false;
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_DISABLE_CALLS.equals(action)) {
            FirebaseRuntime.setCallStandbyUntil(this, 0L);
            handler.removeCallbacks(standbyExpiry);
            if (host != null) host.disableCalls();
            if (foregroundStarted) updateForegroundNotification();
            else stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_ENABLE_CALLS.equals(action)) {
            boolean permissions = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
            if (!permissions || !FirebaseRuntime.isCallStandbyEnabled(this)) {
                FirebaseRuntime.setCallStandbyUntil(this, 0L);
                updateForegroundNotification();
                android.util.Log.w("HomeHost", "Call standby was not enabled because its runtime permissions are missing or expired.");
                stopSelfIfNoHost();
                return START_NOT_STICKY;
            }
        }

        if (!FirebaseRuntime.hostEnabled(this)) FirebaseRuntime.setHostEnabled(this, true);
        updateForegroundNotification();
        scheduleStandbyExpiry();

        try {
            if (host == null) {
                FirebaseAuth auth = FirebaseAuth.getInstance(FirebaseRuntime.getApp(this));
                if (auth.getCurrentUser() == null) throw new IllegalStateException("Sign in again in HomeHost.");
                if (!FileTreeAccess.hasAccess(this)) {
                    throw new SecurityException("Allow HomeHost to manage all files in Android Settings before starting hosting.");
                }
                host = new WebRtcHost(this, auth.getCurrentUser().getUid(), FirebaseRuntime.deviceId(this));
                host.start();
            } else if (ACTION_ENABLE_CALLS.equals(action)) {
                host.enableCalls();
            }
        } catch (Exception ex) {
            FirebaseRuntime.setHostEnabled(this, false);
            FirebaseRuntime.setCallStandbyUntil(this, 0L);
            stopHost();
            if (foregroundStarted) stopForeground(true);
            foregroundStarted = false;
            stopSelf();
            android.util.Log.e("HomeHost", "Could not start host", ex);
        }
        return START_STICKY;
    }

    private void stopSelfIfNoHost() {
        if (host == null) {
            if (foregroundStarted) stopForeground(true);
            foregroundStarted = false;
            stopSelf();
        }
    }

    private void scheduleStandbyExpiry() {
        handler.removeCallbacks(standbyExpiry);
        long until = FirebaseRuntime.callStandbyUntil(this);
        if (until > System.currentTimeMillis()) handler.postDelayed(standbyExpiry, until - System.currentTimeMillis());
    }

    private void updateForegroundNotification() {
        boolean callsEnabled = FirebaseRuntime.isCallStandbyEnabled(this)
                && checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (!callsEnabled && FirebaseRuntime.callStandbyUntil(this) != 0L) FirebaseRuntime.setCallStandbyUntil(this, 0L);

        String content = callsEnabled
                ? "Host is online · remote video calls enabled for a limited session"
                : "Host is online · notification and file access ready";
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_homehost_status)
                .setContentTitle("HomeHost is running")
                .setContentText(content)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            int types = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
            if (callsEnabled) {
                types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
                types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            startForeground(NOTIFICATION_ID, notification, types);
        } else startForeground(NOTIFICATION_ID, notification);
        foregroundStarted = true;
    }

    private void stopHost() {
        handler.removeCallbacks(standbyExpiry);
        if (host != null) {
            host.stop();
            host = null;
        }
    }

    @Override public void onDestroy() {
        stopHost();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "HomeHost background service", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows when your personal tablet host is active, and when call standby is enabled.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }
}
