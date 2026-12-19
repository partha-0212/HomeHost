package com.homehost.redmipad;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.app.KeyguardManager;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

/** Captures notification events only after the owner grants Android's Notification Access. */
public final class NotificationHistoryService extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;
        if (getPackageName().equals(sbn.getPackageName())) return;
        Notification notification = sbn.getNotification();
        if (notification.visibility == Notification.VISIBILITY_SECRET) return;
        Bundle extras = notification.extras;
        if (extras == null) return;

        try {
            JSONObject item = new JSONObject();
            item.put("packageName", safe(sbn.getPackageName()));
            item.put("appName", appName(sbn.getPackageName()));
            KeyguardManager keyguard = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            boolean redactWhileLocked = notification.visibility == Notification.VISIBILITY_PRIVATE
                    && keyguard != null && keyguard.isKeyguardLocked();
            // Respect Android's lock-screen privacy setting for private notifications.
            item.put("contentRedacted", redactWhileLocked);
            item.put("title", redactWhileLocked ? "" : clip(extras.getCharSequence(Notification.EXTRA_TITLE), 500));
            item.put("text", redactWhileLocked ? "" : clip(extras.getCharSequence(Notification.EXTRA_BIG_TEXT) != null
                    ? extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    : extras.getCharSequence(Notification.EXTRA_TEXT), 2500));
            item.put("subText", redactWhileLocked ? "" : clip(extras.getCharSequence(Notification.EXTRA_SUB_TEXT), 300));
            item.put("conversationTitle", redactWhileLocked ? "" : clip(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE), 300));
            item.put("category", safe(notification.category));
            item.put("postedAt", sbn.getPostTime());
            item.put("notificationKey", safe(sbn.getKey()));

            JSONArray messages = new JSONArray();
            Parcelable[] rawMessages = redactWhileLocked ? null : extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (rawMessages != null) {
                for (Parcelable parcelable : rawMessages) {
                    if (!(parcelable instanceof Bundle)) continue;
                    Bundle message = (Bundle) parcelable;
                    JSONObject entry = new JSONObject();
                    entry.put("sender", clip(message.getCharSequence("sender"), 200));
                    entry.put("text", clip(message.getCharSequence("text"), 1000));
                    entry.put("timestamp", message.getLong("time", sbn.getPostTime()));
                    if (entry.optString("text").length() > 0) messages.put(entry);
                    if (messages.length() >= 10) break;
                }
            }
            item.put("messages", messages);
            NotificationHistoryStore store = new NotificationHistoryStore(this);
            try { store.add(item); }
            finally { store.close(); }
        } catch (Exception error) {
            android.util.Log.w("HomeHost", "Could not store notification", error);
        }
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        // History is an event log: dismissal does not delete the notification record.
    }

    public static boolean hasAccess(Context context) {
        String enabled = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(enabled)) return false;
        ComponentName component = new ComponentName(context, NotificationHistoryService.class);
        for (String item : enabled.split(":")) {
            ComponentName parsed = ComponentName.unflattenFromString(item);
            if (component.equals(parsed)) return true;
        }
        return false;
    }

    private String appName(String packageName) {
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0));
            return label == null ? packageName : label.toString();
        } catch (Exception ignored) { return packageName; }
    }

    private static String clip(CharSequence value, int limit) {
        if (value == null) return "";
        String text = value.toString().trim();
        return text.length() <= limit ? text : text.substring(0, limit);
    }
    private static String safe(String value) { return value == null ? "" : value; }
}
