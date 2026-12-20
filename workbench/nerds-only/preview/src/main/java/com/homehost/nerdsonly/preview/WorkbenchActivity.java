package com.homehost.nerdsonly.preview;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.homehost.nerdsonly.NerdsOnlyAccess;
import com.homehost.nerdsonly.NerdsOnlyTheme;
import com.homehost.nerdsonly.ThemePreferenceStore;

/**
 * Standalone visual harness. It deliberately resembles an ordinary Settings
 * screen so the gate can be reviewed without wiring it into HomeHost.
 */
public final class WorkbenchActivity extends Activity {
    private LinearLayout content;
    private TextView selectedTheme;
    private View nerdsRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFFFAF4F0);
        getWindow().setNavigationBarColor(0xFFFAF4F0);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFFAF4F0);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int inset = dp(20);
        content.setPadding(inset, dp(26), inset, dp(34));
        scroll.addView(content);
        setContentView(scroll);

        buildScreen();
        bindGate();

        NerdsOnlyTheme theme = ThemePreferenceStore.getSelectedTheme(this);
        selectedTheme.setText(theme == null
                ? "Nerds Only theme: Not selected"
                : "Nerds Only theme: " + theme.displayName());
    }

    private void buildScreen() {
        TextView title = text("Settings", 29, 0xFF302936, true);
        content.addView(title, matchWrap());

        TextView subtitle = text("Make Mochi Hub feel right at home.", 14, 0xFF625A67, false);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(5);
        content.addView(subtitle, subtitleParams);

        LinearLayout welcome = new LinearLayout(this);
        welcome.setOrientation(LinearLayout.VERTICAL);
        welcome.setPadding(dp(18), dp(18), dp(18), dp(18));
        welcome.setBackground(round(0xFFEDE4EF, 22, 0xFFDDD0DF));
        LinearLayout.LayoutParams welcomeParams = matchWrap();
        welcomeParams.topMargin = dp(22);
        welcomeParams.bottomMargin = dp(25);
        content.addView(welcome, welcomeParams);
        welcome.addView(text("A LITTLE TUNE-UP", 10, 0xFFB84770, true), matchWrap());
        TextView welcomeTitle = text("Make yourself at home.", 20, 0xFF302936, true);
        LinearLayout.LayoutParams welcomeTitleParams = matchWrap();
        welcomeTitleParams.topMargin = dp(7);
        welcome.addView(welcomeTitle, welcomeTitleParams);
        welcome.addView(text("Your choices stay on this device.", 13, 0xFF625A67, false), matchWrap());

        addSection("Your settings");
        addOrdinaryRow("Display & appearance", "Text size, colours and layout");
        addOrdinaryRow("Accessibility & input", "Motion, touch and keyboard controls");
        addOrdinaryRow("Sound & haptics", "Interface sounds, game audio and feedback");
        addOrdinaryRow("Game library", "Individual game preferences");
        addOrdinaryRow("Saves & offline play", "Local progress and storage");
        addOrdinaryRow("Support, credits & recovery", "About, licences and recovery options");

        addSection("Advanced");
        nerdsRow = createNerdsRow();
        LinearLayout.LayoutParams rowParams = matchWrap();
        rowParams.bottomMargin = dp(10);
        content.addView(nerdsRow, rowParams);

        selectedTheme = text("Nerds Only theme: Not selected", 12, 0xFF77707A, false);
        LinearLayout.LayoutParams selectedParams = matchWrap();
        selectedParams.topMargin = dp(8);
        content.addView(selectedTheme, selectedParams);
    }

    private void bindGate() {
        boolean reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled();
        NerdsOnlyAccess.bindToSettingsRow(
                this,
                nerdsRow,
                BuildConfig.NERDS_ONLY_PIN_SALT,
                BuildConfig.NERDS_ONLY_PIN_HASH,
                reducedMotion,
                theme -> {
                    selectedTheme.setText("Nerds Only theme: " + theme.displayName());
                    Toast.makeText(this, theme.displayName() + " selected", Toast.LENGTH_SHORT).show();
                });
    }

    private View createNerdsRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(13), dp(14), dp(13));
        row.setBackground(round(Color.WHITE, 18, 0xFFDED0DC));
        row.setMinimumHeight(dp(72));
        row.setClickable(true);
        row.setFocusable(true);

        TextView icon = text("⚙", 23, 0xFF684A91, true);
        icon.setGravity(Gravity.CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(12);
        row.addView(copy, copyParams);

        copy.addView(text("Nerds Only", 15, 0xFF302936, true), matchWrap());
        TextView summary = text("Advanced tools and device diagnostics", 12,
                0xFF625A67, false);
        copy.addView(summary, matchWrap());

        TextView chevron = text("›", 25, 0xFF887D8B, false);
        row.addView(chevron, new LinearLayout.LayoutParams(
                dp(24), LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void addSection(String name) {
        TextView label = text(name.toUpperCase(), 11, 0xFF8A5A75, true);
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(18);
        params.bottomMargin = dp(9);
        content.addView(label, params);
    }

    private void addOrdinaryRow(String title, String description) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(15), dp(12), dp(15), dp(12));
        row.setBackground(round(Color.WHITE, 15, 0xFFEBE2E9));
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(8);
        content.addView(row, params);
        row.addView(text(title, 14, 0xFF302936, true), matchWrap());
        TextView note = text(description, 12, 0xFF756B78, false);
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(3);
        row.addView(note, noteParams);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private android.graphics.drawable.GradientDrawable round(int fill, int radius, int stroke) {
        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
