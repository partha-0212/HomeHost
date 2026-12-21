package com.homehost.remotelab;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

/** Gesture-only accessibility bridge. It deliberately does not inspect window content. */
public final class RemoteInputAccessibilityService extends AccessibilityService {
    private static volatile RemoteInputAccessibilityService instance;

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public static boolean isEnabled() { return instance != null; }

    public static boolean pressBack() {
        RemoteInputAccessibilityService service = instance;
        if (service == null) return false;
        new Handler(Looper.getMainLooper()).post(() ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK));
        return true;
    }

    public static boolean tap(float x, float y, int width, int height) {
        return dispatch(x, y, x + 1f / Math.max(1, width),
                y + 1f / Math.max(1, height), width, height, 75L);
    }

    public static boolean longPress(float x, float y, int width, int height) {
        return dispatch(x, y, x + 1f / Math.max(1, width),
                y + 1f / Math.max(1, height), width, height, 700L);
    }

    public static boolean swipe(float x1, float y1, float x2, float y2,
                                int width, int height) {
        return dispatch(x1, y1, x2, y2, width, height, 260L);
    }

    private static boolean dispatch(float nx1, float ny1, float nx2, float ny2,
                                    int width, int height, long duration) {
        RemoteInputAccessibilityService service = instance;
        if (service == null || width <= 0 || height <= 0) return false;
        float x1 = clamp(nx1) * Math.max(1, width - 1);
        float y1 = clamp(ny1) * Math.max(1, height - 1);
        float x2 = clamp(nx2) * Math.max(1, width - 1);
        float y2 = clamp(ny2) * Math.max(1, height - 1);
        new Handler(Looper.getMainLooper()).post(() -> {
            Path path = new Path();
            path.moveTo(x1, y1);
            path.lineTo(x2, y2);
            GestureDescription gesture = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(path, 0L, duration))
                    .build();
            service.dispatchGesture(gesture, null, null);
        });
        return true;
    }

    private static float clamp(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return .5f;
        return Math.max(0f, Math.min(1f, value));
    }
}
