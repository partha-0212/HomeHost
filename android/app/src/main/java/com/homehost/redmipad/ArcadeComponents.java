package com.homehost.redmipad;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Shared, token-driven UI building blocks for the arcade and ordinary Settings.
 *
 * Screen Activities own layout and navigation; reusable visual primitives live
 * here so later Settings pages and game screens do not fork card/action styling.
 */
public final class ArcadeComponents {
    private ArcadeComponents() { }

    public static TextView text(
            Context context, CharSequence value, float sizeSp, int colour, Typeface typeface) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(colour);
        if (typeface != null) view.setTypeface(typeface);
        return view;
    }

    public static GradientDrawable roundedSurface(
            Context context, int fill, int stroke, int radiusDp, int strokeWidthDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(context, radiusDp));
        shape.setStroke(dp(context, strokeWidthDp), stroke);
        return shape;
    }

    public static RippleDrawable ripple(Context context, ColorStateList tint, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(context, radiusDp));
        return new RippleDrawable(tint, null, mask);
    }

    public static FrameLayout iconAction(
            Context context,
            int iconResource,
            String description,
            int background,
            int outline,
            int focusRing,
            int rippleColour,
            int radiusDp,
            int iconSizeDp,
            View.OnClickListener listener) {
        FrameLayout action = new FrameLayout(context);
        action.setBackground(roundedSurface(context, background, outline, radiusDp, 1));
        action.setForeground(ripple(context, ColorStateList.valueOf(rippleColour), radiusDp));
        action.setClickable(true);
        action.setFocusable(true);
        action.setDefaultFocusHighlightEnabled(false);
        action.setContentDescription(description);
        action.setOnFocusChangeListener((view, focused) -> view.setBackground(
                roundedSurface(context, background, focused ? focusRing : outline,
                        radiusDp, focused ? 2 : 1)));
        installPressMotion(action, context);
        action.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            listener.onClick(view);
        });

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconResource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(context, iconSizeDp), dp(context, iconSizeDp), Gravity.CENTER);
        action.addView(icon, iconParams);
        return action;
    }

    public static FrameLayout gameTile(
            Context context,
            String title,
            int artworkResource,
            int background,
            int foreground,
            int outline,
            int focusRing,
            int artworkSizeDp,
            int labelSizeSp,
            View.OnClickListener listener) {
        final int radiusDp = 20;
        FrameLayout tile = new FrameLayout(context);
        tile.setBackground(roundedSurface(context,
                context.getColor(R.color.arcade_surface), outline, radiusDp, 1));
        tile.setForeground(ripple(context, ColorStateList.valueOf(0x22684A91), radiusDp));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setDefaultFocusHighlightEnabled(false);
        tile.setContentDescription("Open " + title);
        tile.setElevation(dp(context, 1));
        tile.setOnFocusChangeListener((view, focused) -> {
            view.setBackground(roundedSurface(context,
                    context.getColor(R.color.arcade_surface),
                    focused ? focusRing : outline, radiusDp, focused ? 2 : 1));
            view.setElevation(dp(context, focused ? 3 : 1));
        });
        installPressMotion(tile, context);
        tile.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            listener.onClick(view);
        });

        // Every game uses the same white card; its own pastel colour lives in
        // one contained artwork well, keeping the six tiles visually related.
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8));
        tile.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int wellSizeDp = artworkSizeDp + 18;
        FrameLayout artWell = new FrameLayout(context);
        GradientDrawable wellBackground = new GradientDrawable();
        wellBackground.setColor(background);
        wellBackground.setCornerRadius(dp(context, 20));
        artWell.setBackground(wellBackground);
        artWell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams wellParams = new LinearLayout.LayoutParams(
                dp(context, wellSizeDp), dp(context, wellSizeDp));
        wellParams.bottomMargin = dp(context, 8);
        content.addView(artWell, wellParams);

        ImageView artwork = new ImageView(context);
        artwork.setImageResource(artworkResource);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        artWell.addView(artwork, new FrameLayout.LayoutParams(
                dp(context, artworkSizeDp), dp(context, artworkSizeDp), Gravity.CENTER));

        TextView label = text(context, title, labelSizeSp, foreground,
                Typeface.create("sans-serif-rounded", Typeface.BOLD));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setIncludeFontPadding(false);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        content.addView(label, labelParams);
        return tile;
    }

    /** Applies a restrained press-in / glide-out response without moving the hit target. */
    public static void installPressMotion(View view, Context context) {
        PathInterpolator motion = new PathInterpolator(0.2f, 0f, 0f, 1f);
        view.setOnTouchListener((target, event) -> {
            // Respect the app-level accessibility preference even when this listener
            // was installed before the user changed the setting.
            if (SettingsStore.reducedMotion(context)) {
                target.animate().cancel();
                target.setScaleX(1f);
                target.setScaleY(1f);
                target.setTranslationY(0f);
                return false;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    target.animate().cancel();
                    target.animate().scaleX(0.975f).scaleY(0.975f)
                            .translationY(dp(context, 1))
                            .setDuration(90L).setInterpolator(motion).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    target.animate().cancel();
                    target.animate().scaleX(1f).scaleY(1f).translationY(0f)
                            .setDuration(210L).setInterpolator(motion).start();
                    break;
                default:
                    break;
            }
            // Preserve the normal click/ripple/accessibility event pipeline.
            return false;
        });
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
