package com.homehost.nerdsonly;

import android.app.Activity;
import android.media.AudioManager;
import android.view.View;

/** Entry point for binding Nerds Only access to an ordinary Settings row. */
public final class NerdsOnlyAccess {
    public interface OnThemeSelectedListener {
        void onThemeSelected(NerdsOnlyTheme theme);
    }

    private NerdsOnlyAccess() { }

    /**
     * First use creates and confirms a local six-digit passcode.
     * Later uses ask for that same passcode.
     */
    public static void bindToSettingsRow(
            Activity activity,
            View settingsRow,
            boolean reducedMotion,
            OnThemeSelectedListener listener) {
        bindToSettingsRow(activity, settingsRow, reducedMotion, listener, null);
    }

    /** Optional local UI feedback is invoked only after the row is safely activated. */
    public static void bindToSettingsRow(
            Activity activity,
            View settingsRow,
            boolean reducedMotion,
            OnThemeSelectedListener listener,
            Runnable beforeOpen) {
        if (activity == null || settingsRow == null) {
            throw new IllegalArgumentException("Activity and Settings row are required.");
        }

        PasscodeStore passcodeStore = new PasscodeStore(activity);
        PinAttemptLimiter limiter = new PinAttemptLimiter(activity);
        settingsRow.setOnClickListener(view -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            // Theme UI audio uses the media/game stream; hardware volume keys should control it.
            activity.setVolumeControlStream(AudioManager.STREAM_MUSIC);
            if (beforeOpen != null) beforeOpen.run();
            AccessCodeDialog gate = new AccessCodeDialog(
                    activity,
                    passcodeStore,
                    limiter,
                    () -> openThemeSelection(activity, reducedMotion, listener));
            gate.show();
        });
    }

    private static void openThemeSelection(
            Activity activity,
            boolean reducedMotion,
            OnThemeSelectedListener listener) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        ThemeChoiceDialog chooser = new ThemeChoiceDialog(activity, theme -> {
            if (activity.isFinishing() || activity.isDestroyed() || theme == null) return;
            ThemePreferenceStore.saveSelectedTheme(activity, theme);
            Runnable enterTheme = () -> {
                if (listener != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    listener.onThemeSelected(theme);
                }
            };
            if (theme == NerdsOnlyTheme.JARVIS) {
                new WarpDriveDialog(activity, reducedMotion, enterTheme).show();
            } else {
                new MochiEntryDialog(activity, reducedMotion, enterTheme).show();
            }
        });
        chooser.show();
    }

    public static String selectedThemeLabel(Activity activity) {
        NerdsOnlyTheme theme = ThemePreferenceStore.getSelectedTheme(activity);
        return theme == null ? "Not selected" : theme.displayName();
    }
}
