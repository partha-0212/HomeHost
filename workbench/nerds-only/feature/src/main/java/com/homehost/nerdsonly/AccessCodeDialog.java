package com.homehost.nerdsonly;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Centered six-digit prompt; the underlying Settings screen remains visible. */
final class AccessCodeDialog {
    private final Activity activity;
    private final PinVerifier verifier;
    private final PinAttemptLimiter limiter;
    private final Runnable accepted;
    private final Dialog dialog;

    private EditText pinInput;
    private TextView errorText;

    AccessCodeDialog(
            Activity activity,
            PinVerifier verifier,
            PinAttemptLimiter limiter,
            Runnable accepted) {
        this.activity = activity;
        this.verifier = verifier;
        this.limiter = limiter;
        this.accepted = accepted;
        this.dialog = new Dialog(activity);
    }

    void show() {
        LinearLayout panel = Ui.column(activity);
        panel.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 24),
                Ui.dp(activity, 24), Ui.dp(activity, 22));
        panel.setBackground(Ui.rounded(Ui.WHITE, Ui.OUTLINE, 24, activity));

        TextView heading = Ui.text(activity, "Developer access", 21, Ui.INK, true);
        panel.addView(heading, matchWrap());

        TextView explanation = Ui.text(activity,
                "This area is reserved for developers and beta testers. Enter the 6-digit access code to continue.",
                14, Ui.MUTED, false);
        explanation.setGravity(Gravity.TOP);
        explanation.setLineSpacing(Ui.dp(activity, 4), 1f);
        LinearLayout.LayoutParams explanationParams = matchWrap();
        explanationParams.topMargin = Ui.dp(activity, 9);
        panel.addView(explanation, explanationParams);

        pinInput = new EditText(activity);
        pinInput.setSingleLine(true);
        pinInput.setTextSize(22);
        pinInput.setTextColor(Ui.INK);
        pinInput.setHintTextColor(0xFFB4AAB7);
        pinInput.setHint("•  •  •  •  •  •");
        pinInput.setGravity(Gravity.CENTER);
        pinInput.setLetterSpacing(0.22f);
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pinInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PinVerifier.PIN_LENGTH)});
        pinInput.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 14),
                Ui.dp(activity, 12), Ui.dp(activity, 14));
        pinInput.setBackground(Ui.rounded(0xFFFAF7FA, Ui.OUTLINE, 14, activity));
        pinInput.setContentDescription("Six-digit developer access code");
        LinearLayout.LayoutParams inputParams = matchWrap();
        inputParams.topMargin = Ui.dp(activity, 20);
        panel.addView(pinInput, inputParams);

        errorText = Ui.text(activity, "", 12, 0xFFB33A42, false);
        errorText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams errorParams = matchWrap();
        errorParams.topMargin = Ui.dp(activity, 8);
        panel.addView(errorText, errorParams);

        TextView continueButton = Ui.button(activity, "Continue", Ui.PLUM, Color.WHITE);
        LinearLayout.LayoutParams buttonParams = matchWrap();
        buttonParams.topMargin = Ui.dp(activity, 14);
        panel.addView(continueButton, buttonParams);
        continueButton.setOnClickListener(v -> submit());

        TextView cancel = Ui.text(activity, "Cancel", 14, Ui.MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setMinHeight(Ui.dp(activity, 44));
        cancel.setClickable(true);
        cancel.setFocusable(true);
        LinearLayout.LayoutParams cancelParams = matchWrap();
        cancelParams.topMargin = Ui.dp(activity, 5);
        panel.addView(cancel, cancelParams);
        cancel.setOnClickListener(v -> dialog.dismiss());

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.dimAmount = 0.46f;
            window.setAttributes(attributes);
            int width = Math.min(Ui.dp(activity, 360),
                    activity.getResources().getDisplayMetrics().widthPixels
                            - Ui.dp(activity, 36));
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        pinInput.requestFocus();
    }

    private void submit() {
        CharSequence candidate = pinInput.getText();
        if (candidate == null || candidate.length() != PinVerifier.PIN_LENGTH) {
            showError("Enter all 6 digits to continue.");
            return;
        }

        long remaining = limiter.remainingMs();
        if (remaining > 0L) {
            showError("Too many attempts. Try again in " + ((remaining + 999L) / 1000L) + " seconds.");
            return;
        }

        if (!verifier.isConfigured()) {
            showError("An access code has not been provisioned for this build.");
            return;
        }

        if (verifier.verify(candidate)) {
            limiter.clear();
            pinInput.setText("");
            dialog.dismiss();
            if (accepted != null) accepted.run();
            return;
        }

        limiter.recordFailure();
        pinInput.setText("");
        long lockRemaining = limiter.remainingMs();
        if (lockRemaining > 0L) {
            showError("That code didn't match. Try again in 30 seconds.");
        } else {
            showError("That code didn't match. Please try again.");
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(TextUtils.isEmpty(message)
                ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
