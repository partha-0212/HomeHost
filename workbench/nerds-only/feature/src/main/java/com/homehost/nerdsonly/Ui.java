package com.homehost.nerdsonly;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int INK = Color.rgb(48, 41, 54);
    static final int MUTED = Color.rgb(99, 91, 103);
    static final int CANVAS = Color.rgb(250, 246, 243);
    static final int WHITE = Color.WHITE;
    static final int PLUM = Color.rgb(104, 74, 145);
    static final int OUTLINE = Color.rgb(224, 213, 224);
    static final int CYAN = Color.rgb(91, 220, 255);
    static final int JARVIS_BG = Color.rgb(9, 18, 32);
    static final int MOCHI_PINK = Color.rgb(238, 170, 192);

    private Ui() { }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable rounded(int fill, int stroke, float radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (stroke != Color.TRANSPARENT) {
            drawable.setStroke(dp(context, 1), stroke);
        }
        return drawable;
    }

    static GradientDrawable gradient(int[] colors, int stroke, float radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, colors);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(context, 1), stroke);
        return drawable;
    }

    static LinearLayout column(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    static LinearLayout row(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.HORIZONTAL);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    static TextView text(Context context, String value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        view.setIncludeFontPadding(true);
        return view;
    }

    static TextView button(Context context, String value, int fill, int textColor) {
        TextView view = text(context, value, 15, textColor, true);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(context, 50));
        view.setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 12));
        view.setBackground(rounded(fill, Color.TRANSPARENT, 14, context));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    static void addGap(LinearLayout parent, Context context, int heightDp) {
        View gap = new View(context);
        parent.addView(gap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
    }

    static void addTopGap(LinearLayout parent, Context context, int heightDp) {
        addGap(parent, context, heightDp);
    }
}
