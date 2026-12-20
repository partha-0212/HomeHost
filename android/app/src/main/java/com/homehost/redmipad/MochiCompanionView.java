package com.homehost.redmipad;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import java.util.Random;

/** A small, floating Mochi sidekick that never overlaps the board's active touch area. */
final class MochiCompanionView extends FrameLayout {
    enum Placement { LOWER_DOCK, SIDE_RAIL }

    private static final long ENTRY_DELAY_MS = 1000L;
    private static final long MESSAGE_COOLDOWN_MS = 1900L;
    private static final long WINK_HOLD_MS = 720L;

    private final MochiCompanionBrain.Game game;
    private final boolean animationsEnabled;
    private final int avatarSizeDp;
    private final MochiTypewriter typewriter = new MochiTypewriter();
    private final Random random = new Random();
    private final TextView speech;
    private final ImageView mascot;
    private final FrameLayout mascotDisc;

    private boolean entryScheduled;
    private boolean entered;
    private boolean typing;
    private long nextAllowedAt;
    private String previousLine = "";
    private MochiCompanionBrain.Event pendingEvent;
    private long pendingValue;
    private Runnable restoreEyes;

    MochiCompanionView(Context context, MochiCompanionBrain.Game game,
                       int boardShortSideDp, Placement placement, boolean animationsEnabled) {
        super(context);
        this.game = game;
        this.animationsEnabled = animationsEnabled;
        this.avatarSizeDp = MochiCompanionSizing.avatarSizeDp(boardShortSideDp);
        setClipChildren(false);
        setClipToPadding(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        setVisibility(View.INVISIBLE);
        setAlpha(0f);

        speech = createSpeech(context);
        mascotDisc = new FrameLayout(context);
        mascotDisc.setBackground(surface(context, R.color.arcade_surface_selected,
                R.color.arcade_outline, avatarSizeDp / 2, 1));
        mascotDisc.setElevation(dp(context, 2));

        mascot = new ImageView(context);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription("Mochi, your game companion");

        ImageView sparkle = new ImageView(context);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int sparkleSize = Math.max(18, avatarSizeDp / 4);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(context, sparkleSize), dp(context, sparkleSize), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(context, 1);
        sparkleParams.topMargin = dp(context, 1);
        mascotDisc.addView(sparkle, sparkleParams);

        if (placement == Placement.SIDE_RAIL) {
            buildSideRail(context);
        } else {
            buildLowerDock(context);
        }
        setContentDescription("Mochi game companion");
    }

    int avatarSizeDp() {
        return avatarSizeDp;
    }

    void start(MochiCompanionBrain.Event openingEvent) {
        if (entryScheduled || entered) return;
        entryScheduled = true;
        postDelayed(() -> {
            if (!isAttachedToWindow()) return;
            entered = true;
            setVisibility(View.VISIBLE);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            if (animationsEnabled) {
                setAlpha(0f);
                setTranslationX(dp(getContext(), 26));
                setTranslationY(dp(getContext(), 5));
                animate().alpha(1f).translationX(0f).translationY(0f)
                        .setDuration(420)
                        .setInterpolator(new DecelerateInterpolator()).start();
                mascotDisc.setScaleX(0.92f);
                mascotDisc.setScaleY(0.92f);
                mascotDisc.animate().scaleX(1f).scaleY(1f).setDuration(440)
                        .setInterpolator(new OvershootInterpolator(0.7f)).start();
            } else {
                setAlpha(1f);
            }

            MochiCompanionBrain.Event first = pendingEvent == null ? openingEvent : pendingEvent;
            long value = pendingEvent == null ? 0L : pendingValue;
            pendingEvent = null;
            speak(first, value, true);
        }, ENTRY_DELAY_MS);
    }

    void say(MochiCompanionBrain.Event event, long value) {
        if (event == null) return;
        if (!entered) {
            pendingEvent = event;
            pendingValue = value;
            return;
        }
        speak(event, value, MochiCompanionBrain.isHighPriority(event));
    }

    private void speak(MochiCompanionBrain.Event event, long value, boolean priority) {
        long now = SystemClock.uptimeMillis();
        if (typing && !priority) return;
        if (!priority && now < nextAllowedAt) return;
        if (typing) typewriter.cancel();

        String line = MochiCompanionBrain.chooseLine(game, event, value, random, previousLine);
        previousLine = line;
        typing = true;
        nextAllowedAt = now + MESSAGE_COOLDOWN_MS;
        if (restoreEyes != null) mascot.removeCallbacks(restoreEyes);

        typewriter.reveal(speech, line, animationsEnabled, () -> {
            typing = false;
            if (MochiCompanionBrain.isHighPriority(event) && animationsEnabled) {
                mascot.setImageResource(R.drawable.ic_mochi_wink);
                restoreEyes = () -> mascot.setImageResource(R.drawable.ic_mochi_mascot);
                mascot.postDelayed(restoreEyes, WINK_HOLD_MS);
            }
        });
    }

    private void buildLowerDock(Context context) {
        // On phones there is no safe side rail. Dock Mochi below the board,
        // aligned to the far edge, with the speech blob visibly above its head.
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);

        speech.setGravity(Gravity.CENTER);
        speech.setMaxLines(3);
        int bubbleWidth = Math.max(dp(context, 156), Math.min(dp(context, 236),
                dp(context, avatarSizeDp * 2)));
        column.addView(speech, new LinearLayout.LayoutParams(
                bubbleWidth, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView tail = createTail(context);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(
                dp(context, 17), dp(context, 11));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(context, -1);
        column.addView(tail, tailParams);

        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(context, avatarSizeDp - 10), dp(context, avatarSizeDp - 10), Gravity.CENTER));
        LinearLayout.LayoutParams mascotParams = new LinearLayout.LayoutParams(
                dp(context, avatarSizeDp), dp(context, avatarSizeDp));
        mascotParams.topMargin = dp(context, 1);
        column.addView(mascotDisc, mascotParams);

        FrameLayout.LayoutParams columnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        addView(column, columnParams);
    }

    private void buildSideRail(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(dp(context, 4), dp(context, 10), dp(context, 4), dp(context, 10));
        speech.setGravity(Gravity.CENTER);
        speech.setMaxLines(5);
        column.addView(speech, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView tail = createTail(context);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(
                dp(context, 16), dp(context, 10));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(context, -1);
        column.addView(tail, tailParams);

        Space spacer = new Space(context);
        column.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(context, avatarSizeDp - 10), dp(context, avatarSizeDp - 10), Gravity.CENTER));
        column.addView(mascotDisc, new LinearLayout.LayoutParams(
                dp(context, avatarSizeDp), dp(context, avatarSizeDp)));
        addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private TextView createSpeech(Context context) {
        TextView bubble = new TextView(context);
        bubble.setText("");
        bubble.setTextSize(12f * SettingsStore.textScale(context));
        bubble.setTextColor(context.getColor(R.color.arcade_ink));
        bubble.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        bubble.setIncludeFontPadding(false);
        bubble.setLineSpacing(dp(context, 2), 1f);
        bubble.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        bubble.setMinHeight(dp(context, 42));
        bubble.setBackground(surface(context, R.color.arcade_surface,
                R.color.arcade_outline, 18, 1));
        bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        bubble.setContentDescription("Mochi is ready to cheer you on.");
        return bubble;
    }

    private ImageView createTail(Context context) {
        ImageView tail = new ImageView(context);
        tail.setImageResource(R.drawable.ic_mochi_speech_tail);
        tail.setScaleType(ImageView.ScaleType.FIT_CENTER);
        tail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return tail;
    }

    private static GradientDrawable surface(Context context, int fill, int stroke,
                                            int radiusDp, int strokeWidthDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(context.getColor(fill));
        drawable.setCornerRadius(dp(context, radiusDp));
        drawable.setStroke(dp(context, strokeWidthDp), context.getColor(stroke));
        return drawable;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDetachedFromWindow() {
        typewriter.cancel();
        if (restoreEyes != null) mascot.removeCallbacks(restoreEyes);
        super.onDetachedFromWindow();
    }
}
