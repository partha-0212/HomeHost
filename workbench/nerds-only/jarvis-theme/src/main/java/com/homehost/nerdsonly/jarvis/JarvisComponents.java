package com.homehost.nerdsonly.jarvis;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Reusable presentation primitives; never owns device/service state. */
public final class JarvisComponents {
    private JarvisComponents() { }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static Typeface displayTypeface(Context context) {
        return context.getResources().getFont(R.font.orbitron_variable);
    }

    public static Typeface bodyTypeface() {
        return Typeface.create("sans-serif", Typeface.NORMAL);
    }

    public static Typeface monoTypeface() {
        return Typeface.create("monospace", Typeface.NORMAL);
    }

    public static LinearLayout column(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    public static LinearLayout row(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.HORIZONTAL);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    public static HudPanel panel(Context context, int fill) {
        return new HudPanel(context, fill);
    }

    public static TextView displayText(Context context, String value, float sizeSp, int color) {
        TextView text = baseText(context, value, sizeSp, color);
        text.setTypeface(displayTypeface(context));
        text.setLetterSpacing(0.035f);
        return text;
    }

    public static TextView bodyText(Context context, String value, float sizeSp, int color) {
        TextView text = baseText(context, value, Math.max(sizeSp, 12f), color);
        text.setTypeface(bodyTypeface());
        return text;
    }

    public static TextView monoText(Context context, String value, float sizeSp, int color) {
        TextView text = baseText(context, value, sizeSp, color);
        text.setTypeface(monoTypeface());
        text.setLetterSpacing(0.015f);
        return text;
    }

    public static TextView label(Context context, String value) {
        TextView text = monoText(context, value.toUpperCase(java.util.Locale.ROOT), 9,
                JarvisPalette.MUTED);
        text.setLetterSpacing(0.11f);
        return text;
    }

    private static TextView baseText(Context context, String value, float sizeSp, int color) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(color);
        text.setIncludeFontPadding(false);
        text.setGravity(Gravity.CENTER_VERTICAL);
        return text;
    }

    public static TextView chip(Context context, String value, int accent) {
        TextView chip = monoText(context, value.toUpperCase(java.util.Locale.ROOT), 9, accent);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(context, 10), dp(context, 7), dp(context, 10), dp(context, 7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x2229D4EF);
        bg.setCornerRadius(dp(context, 4));
        bg.setStroke(dp(context, 1), 0x6645CBE4);
        chip.setBackground(bg);
        return chip;
    }

    public static TextView action(Context context, String value, boolean primary) {
        TextView button = bodyText(context, value.toUpperCase(java.util.Locale.ROOT), 11,
                primary ? JarvisPalette.CANVAS : JarvisPalette.CYAN_BRIGHT);
        button.setTypeface(Typeface.create(monoTypeface(), Typeface.BOLD));
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(context, 48));
        button.setPadding(dp(context, 16), dp(context, 10),
                dp(context, 16), dp(context, 10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? JarvisPalette.CYAN : 0x1A35DDF4);
        bg.setCornerRadius(dp(context, 4));
        bg.setStroke(dp(context, 1), primary
                ? JarvisPalette.CYAN : JarvisPalette.OUTLINE_BRIGHT);
        button.setBackground(bg);
        button.setClickable(false);
        button.setFocusable(false);
        return button;
    }

    public static ImageView icon(Context context, int drawable, int tint) {
        ImageView image = new ImageView(context);
        image.setImageResource(drawable);
        image.setImageTintList(ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    public static FrameLayout iconTile(Context context, int drawable, int tint,
                                       int fill, int sizeDp) {
        FrameLayout tile = new FrameLayout(context);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(context, 5));
        bg.setStroke(dp(context, 1), JarvisPalette.OUTLINE);
        tile.setBackground(bg);
        ImageView image = icon(context, drawable, tint);
        tile.addView(image, new FrameLayout.LayoutParams(dp(context, sizeDp),
                dp(context, sizeDp), Gravity.CENTER));
        return tile;
    }

    public static View divider(Context context) {
        View divider = new View(context);
        divider.setBackgroundColor(JarvisPalette.OUTLINE);
        return divider;
    }

    public static View gap(Context context, int heightDp) {
        View gap = new View(context);
        gap.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
        return gap;
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
