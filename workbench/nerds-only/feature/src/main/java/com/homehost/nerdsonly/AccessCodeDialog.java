package com.homehost.nerdsonly;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Translucent first-use setup and returning-user passcode prompt. */
final class AccessCodeDialog {
    private enum Step { CREATE, CONFIRM, UNLOCK }

    private final Activity activity;
    private final PasscodeStore passcodeStore;
    private final PinAttemptLimiter limiter;
    private final Runnable accepted;
    private final Dialog dialog;

    private Step step;
    private char[] firstPasscode;
    private TextView heading;
    private TextView explanation;
    private EditText pinInput;
    private TextView errorText;

    AccessCodeDialog(
            Activity activity,
            PasscodeStore passcodeStore,
            PinAttemptLimiter limiter,
            Runnable accepted) {
        this.activity = activity;
        this.passcodeStore = passcodeStore;
        this.limiter = limiter;
        this.accepted = accepted;
        this.dialog = new Dialog(activity);
    }

    void show() {
        step = passcodeStore.isConfigured() ? Step.UNLOCK : Step.CREATE;

        LinearLayout panel = Ui.column(activity);
        panel.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 24),
                Ui.dp(activity, 24), Ui.dp(activity, 22));
        panel.setBackground(Ui.rounded(Ui.WHITE, Ui.OUTLINE, 24, activity));

        heading = Ui.text(activity, "", 21, Ui.INK, true);
        panel.addView(heading, matchWrap());

        explanation = Ui.text(activity, "", 14, Ui.MUTED, false);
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
        pinInput.setContentDescription("Six-digit passcode");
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
        dialog.setOnDismissListener(ignored -> {
            clearPendingPasscode();
            if (pinInput != null) pinInput.setText("");
        });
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
        updateStep();
        pinInput.requestFocus();
    }

    private void updateStep() {
        String title;
        String message;
        switch (step) {
            case CREATE:
                title = "Create a passcode";
                message = "This area is reserved for developers and beta testers. Choose a 6-digit passcode to protect access.";
                break;
            case CONFIRM:
                title = "Confirm passcode";
                message = "Enter the same six digits again to save your passcode.";
                break;
            case UNLOCK:
            default:
                title = "Enter passcode";
                message = "This area is reserved for developers and beta testers. Enter your passcode to continue.";
                break;
        }
        heading.setText(title);
        explanation.setText(message);
        pinInput.setText("");
        errorText.setText("");
        errorText.setVisibility(View.GONE);
    }

    private void submit() {
        if (pinInput.getText() == null
                || pinInput.getText().length() != PinVerifier.PIN_LENGTH) {
            showError("Enter all 6 digits to continue.");
            return;
        }

        if (step == Step.CREATE) {
            firstPasscode = readPasscode();
            if (firstPasscode == null) {
                showError("Use six numbers for your passcode.");
                return;
            }
            step = Step.CONFIRM;
            updateStep();
            pinInput.requestFocus();
            return;
        }

        if (step == Step.CONFIRM) {
            char[] confirmation = readPasscode();
            if (confirmation == null) {
                showError("Use six numbers for your passcode.");
                return;
            }
            boolean matches = firstPasscode != null
                    && java.util.Arrays.equals(firstPasscode, confirmation);
            java.util.Arrays.fill(confirmation, (char) 0);
            if (!matches) {
                clearPendingPasscode();
                step = Step.CREATE;
                updateStep();
                showError("Those digits didn't match. Please start again.");
                pinInput.requestFocus();
                return;
            }

            boolean saved = passcodeStore.setPasscode(firstPasscode);
            firstPasscode = null; // setPasscode consumes and clears the array.
            pinInput.setText("");
            if (!saved) {
                step = Step.CREATE;
                updateStep();
                showError("Couldn't save the passcode. Please try again.");
                pinInput.requestFocus();
                return;
            }
            unlockAccepted();
            return;
        }

        long remaining = limiter.remainingMs();
        if (remaining > 0L) {
            showError("Too many attempts. Try again in "
                    + ((remaining + 999L) / 1000L) + " seconds.");
            return;
        }

        if (passcodeStore.verify(pinInput.getText())) {
            limiter.clear();
            unlockAccepted();
            return;
        }

        pinInput.setText("");
        limiter.recordFailure();
        long lockRemaining = limiter.remainingMs();
        if (lockRemaining > 0L) {
            showError("That passcode didn't match. Try again in 30 seconds.");
        } else {
            showError("That passcode didn't match. Please try again.");
        }
    }

    private char[] readPasscode() {
        CharSequence value = pinInput.getText();
        if (value == null || value.length() != PinVerifier.PIN_LENGTH) return null;
        char[] result = new char[value.length()];
        for (int i = 0; i < value.length(); i++) {
            char digit = value.charAt(i);
            if (digit < '0' || digit > '9') {
                java.util.Arrays.fill(result, (char) 0);
                return null;
            }
            result[i] = digit;
        }
        return result;
    }

    private void unlockAccepted() {
        pinInput.setText("");
        dialog.dismiss();
        if (accepted != null) accepted.run();
    }

    private void clearPendingPasscode() {
        if (firstPasscode != null) {
            java.util.Arrays.fill(firstPasscode, (char) 0);
            firstPasscode = null;
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(TextUtils.isEmpty(message) ? View.GONE : View.VISIBLE);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
