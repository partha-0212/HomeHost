package com.homehost.nerdsonly;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen theme picker shown after access-code verification; the selected theme transition follows. */
final class ThemeChoiceDialog {
    interface SelectionListener {
        void onSelected(NerdsOnlyTheme theme);
    }

    private final Context context;
    private final SelectionListener listener;
    private final Dialog dialog;

    ThemeChoiceDialog(Context context, SelectionListener listener) {
        this.context = context;
        this.listener = listener;
        this.dialog = new Dialog(context);
    }

    void show() {
        LinearLayout root = Ui.column(context);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(Ui.dp(context, 24), Ui.dp(context, 42),
                Ui.dp(context, 24), Ui.dp(context, 28));
        root.setBackgroundColor(0xFF07111F);

        TextView eyebrow = Ui.text(context, "NERDS ONLY", 11, Ui.CYAN, true);
        eyebrow.setLetterSpacing(0.16f);
        eyebrow.setGravity(Gravity.CENTER);
        root.addView(eyebrow, matchWrap());

        TextView heading = Ui.text(context, "Choose your interface", 26, Color.WHITE, true);
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = Ui.dp(context, 13);
        root.addView(heading, headingParams);

        TextView description = Ui.text(context,
                "Select the style you want to use inside this workspace.",
                14, 0xFFB7C4D3, false);
        description.setGravity(Gravity.CENTER);
        description.setTextAlignment(TextView.TEXT_ALIGNMENT_CENTER);
        description.setLineSpacing(Ui.dp(context, 4), 1f);
        LinearLayout.LayoutParams descriptionParams = matchWrap();
        descriptionParams.topMargin = Ui.dp(context, 9);
        descriptionParams.bottomMargin = Ui.dp(context, 26);
        root.addView(description, descriptionParams);

        root.addView(buildThemeCard(
                NerdsOnlyTheme.JARVIS,
                "◈",
                "J.A.R.V.I.S.",
                "Precise  •  Technical  •  High-tech",
                new int[]{0xFF0A1B2C, 0xFF123B53},
                Ui.CYAN,
                Color.WHITE), cardParams());

        root.addView(buildThemeCard(
                NerdsOnlyTheme.MOCHI,
                "✦",
                "Mochi Mode",
                "Warm  •  Soft  •  Playful",
                new int[]{0xFFFFF6EF, 0xFFF2DCE7},
                0xFFE9A6C1,
                0xFF493443), cardParams());

        TextView footer = Ui.text(context, "Your selection is saved on this device.",
                12, 0xFF9BAABC, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = matchWrap();
        footerParams.topMargin = Ui.dp(context, 24);
        root.addView(footer, footerParams);

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(root);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setStatusBarColor(0xFF07111F);
            window.setNavigationBarColor(0xFF07111F);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }
    }

    private LinearLayout buildThemeCard(
            NerdsOnlyTheme theme,
            String mark,
            String title,
            String subtitle,
            int[] colors,
            int accent,
            int textColor) {
        LinearLayout card = Ui.column(context);
        card.setGravity(Gravity.CENTER);
        card.setPadding(Ui.dp(context, 22), Ui.dp(context, 20),
                Ui.dp(context, 22), Ui.dp(context, 20));
        card.setBackground(Ui.gradient(colors, accent, 24, context));
        card.setMinimumHeight(Ui.dp(context, 194));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(title + ". " + subtitle + ". Select theme.");

        TextView symbol = Ui.text(context, mark, 34, accent, true);
        symbol.setGravity(Gravity.CENTER);
        card.addView(symbol, matchWrap());

        TextView name = Ui.text(context, title, 23, textColor, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nameParams = matchWrap();
        nameParams.topMargin = Ui.dp(context, 9);
        card.addView(name, nameParams);

        TextView details = Ui.text(context, subtitle, 13,
                theme == NerdsOnlyTheme.JARVIS ? 0xFFB6D7E7 : 0xFF745C70, false);
        details.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams detailsParams = matchWrap();
        detailsParams.topMargin = Ui.dp(context, 7);
        card.addView(details, detailsParams);

        card.setOnClickListener(view -> {
            dialog.dismiss();
            if (listener != null) listener.onSelected(theme);
        });
        return card;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(context, 16);
        return params;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
