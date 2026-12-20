package com.homehost.redmipad;

import android.view.View;
import android.widget.TextView;

/**
 * Reveals a locally selected Mochi line one character at a time.
 * Accessibility services receive the completed sentence once, never one event per character.
 */
final class MochiTypewriter {
    private TextView target;
    private Runnable pending;

    void reveal(TextView view, String phrase, boolean animate, Runnable onComplete) {
        cancel();
        target = view;
        String safePhrase = phrase == null ? "" : phrase;
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        view.setContentDescription("Mochi is composing a line");

        if (!animate || safePhrase.isEmpty()) {
            view.setText(safePhrase);
            finish(view, safePhrase, null);
            long delay = MochiTypingTiming.durationForText(safePhrase);
            if (onComplete == null) {
                target = null;
            } else if (delay == 0L) {
                target = null;
                onComplete.run();
            } else {
                pending = () -> {
                    if (target != view) return;
                    pending = null;
                    target = null;
                    onComplete.run();
                };
                view.postDelayed(pending, delay);
            }
            return;
        }

        final int[] shown = {0};
        final Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            if (target != view) return;
            shown[0] = Math.min(safePhrase.length(), shown[0] + 1);
            boolean complete = shown[0] >= safePhrase.length();
            String visible = safePhrase.substring(0, shown[0]);
            view.setText(complete ? visible : visible + "▏");
            if (complete) {
                pending = null;
                finish(view, safePhrase, onComplete);
                target = null;
            } else {
                pending = tick[0];
                view.postDelayed(pending, MochiTypingTiming.CHARACTER_DELAY_MS);
            }
        };
        pending = tick[0];
        view.postDelayed(pending, MochiTypingTiming.CHARACTER_DELAY_MS);
    }

    void cancel() {
        if (target != null && pending != null) {
            target.removeCallbacks(pending);
        }
        pending = null;
        target = null;
    }

    private void finish(TextView view, String phrase, Runnable onComplete) {
        view.setText(phrase);
        view.setContentDescription("Mochi says: " + phrase);
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        view.announceForAccessibility("Mochi says: " + phrase);
        if (onComplete != null) onComplete.run();
    }
}
