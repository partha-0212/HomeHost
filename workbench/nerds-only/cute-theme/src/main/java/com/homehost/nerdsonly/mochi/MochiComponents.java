package com.homehost.nerdsonly.mochi;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared building blocks for every future screen wearing the Mochi skin. */
public final class MochiComponents {
    private MochiComponents() { }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static Typeface displayTypeface(Context context) {
        return context.getResources().getFont(R.font.fredoka_variable);
    }

    public static Typeface bodyTypeface(Context context) {
        return context.getResources().getFont(R.font.nunito_variable);
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static GradientDrawable surface(Context context, int fill, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        drawable.setStroke(dp(context, 1), MochiPalette.OUTLINE);
        return drawable;
    }

    public static GradientDrawable gradient(Context context, int start, int end, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static LinearLayout card(Context context, int fill, int radiusDp, int paddingDp) {
        LinearLayout card = column(context);
        card.setPadding(dp(context, paddingDp), dp(context, paddingDp),
                dp(context, paddingDp), dp(context, paddingDp));
        card.setBackground(surface(context, fill, radiusDp));
        card.setElevation(dp(context, 1.5f));
        return card;
    }

    public static TextView displayText(Context context, String value, float sizeSp, int color) {
        TextView text = baseText(context, value, sizeSp, color);
        text.setTypeface(displayTypeface(context));
        return text;
    }

    public static TextView bodyText(Context context, String value, float sizeSp, int color) {
        TextView text = baseText(context, value, sizeSp, color);
        text.setTypeface(bodyTypeface(context));
        return text;
    }

    public static TextView label(Context context, String value, float sizeSp, int color) {
        TextView text = bodyText(context, value, sizeSp, color);
        text.setTypeface(Typeface.create(bodyTypeface(context), Typeface.BOLD));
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

    public static TextView chip(Context context, String value, int fill, int textColor) {
        TextView chip = label(context, value, 10, textColor);
        chip.setGravity(Gravity.CENTER);
        chip.setLetterSpacing(0.035f);
        chip.setPadding(dp(context, 11), dp(context, 7), dp(context, 11), dp(context, 7));
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(context, 30));
        chip.setBackground(background);
        return chip;
    }

    /** A visual component sample; callers attach real actions when functionality is added. */
    public static TextView button(Context context, String value, boolean primary) {
        TextView button = label(context, value, 14,
                primary ? Color.WHITE : MochiPalette.ROSE_DARK);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(context, 48));
        button.setPadding(dp(context, 20), dp(context, 12), dp(context, 20), dp(context, 12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(primary ? MochiPalette.ROSE_DARK : MochiPalette.SURFACE_ROSE);
        background.setCornerRadius(dp(context, 16));
        button.setBackground(background);
        button.setClickable(false);
        button.setFocusable(false);
        return button;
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
