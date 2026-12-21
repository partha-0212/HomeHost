package com.homehost.nerdsonly.plugin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.homehost.nerdsonly.NerdsOnlyAccess;
import com.homehost.nerdsonly.NerdsOnlyTheme;
import com.homehost.nerdsonly.jarvis.JarvisDashboardActivity;
import com.homehost.nerdsonly.mochi.MochiDashboardActivity;

/** Standalone entry point for the independently installed Nerds Only sidecar app. */
public final class NerdsOnlyPluginActivity extends Activity {
    private static final int CANVAS = 0xFFF7F2F5;
    private static final int INK = 0xFF2D2631;
    private static final int MUTED = 0xFF706674;
    private static final int PLUM = 0xFF6A4A83;
    private TextView bridgeTitle;
    private TextView bridgeDetail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(CANVAS);
        getWindow().setNavigationBarColor(CANVAS);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CANVAS);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int inset = dp(22);
        root.setPadding(inset, dp(30), inset, dp(28));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text("HOMEHOST  /  OPTIONAL COMPANION", 10, PLUM, true), matchWrap());
        TextView title = text("Nerds Only", 34, INK, true);
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(7);
        root.addView(title, titleParams);

        TextView subtitle = text(
                "A separately installed companion for the J.A.R.V.I.S. and Mochi control-room experiences.",
                14, MUTED, false);
        subtitle.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(5);
        root.addView(subtitle, subtitleParams);

        LinearLayout unlockCard = card(0xFFEDE5F2, 0xFFDCCDE7);
        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.topMargin = dp(24);
        root.addView(unlockCard, cardParams);
        unlockCard.addView(text("PRIVATE WORKSPACES", 10, PLUM, true), matchWrap());
        TextView unlockTitle = text("Your control room, kept separate.", 20, INK, true);
        LinearLayout.LayoutParams unlockTitleParams = matchWrap();
        unlockTitleParams.topMargin = dp(6);
        unlockCard.addView(unlockTitle, unlockTitleParams);
        TextView unlockCopy = text(
                "Unlock with the local six-digit passcode, then choose J.A.R.V.I.S. or Mochi Mode. The gate is a local convenience lock, not account security.",
                13, MUTED, false);
        unlockCopy.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams unlockCopyParams = matchWrap();
        unlockCopyParams.topMargin = dp(5);
        unlockCard.addView(unlockCopy, unlockCopyParams);

        Button unlock = button("UNLOCK NERDS ONLY", true);
        LinearLayout.LayoutParams unlockParams = matchWrap();
        unlockParams.topMargin = dp(16);
        unlockCard.addView(unlock, unlockParams);
        boolean reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled();
        NerdsOnlyAccess.bindToSettingsRow(this, unlock, reducedMotion, this::openTheme);

        LinearLayout statusCard = card(Color.WHITE, 0xFFE5DDE5);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(16);
        root.addView(statusCard, statusParams);
        statusCard.addView(text("HOMEHOST CONNECTION", 10, PLUM, true), matchWrap());
        bridgeTitle = text("Checking host…", 15, INK, true);
        LinearLayout.LayoutParams bridgeTitleParams = matchWrap();
        bridgeTitleParams.topMargin = dp(6);
        statusCard.addView(bridgeTitle, bridgeTitleParams);
        bridgeDetail = text("", 12, MUTED, false);
        bridgeDetail.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams bridgeDetailParams = matchWrap();
        bridgeDetailParams.topMargin = dp(4);
        statusCard.addView(bridgeDetail, bridgeDetailParams);

        Button openHost = button("OPEN HOMEHOST GAMES", false);
        LinearLayout.LayoutParams hostParams = matchWrap();
        hostParams.topMargin = dp(14);
        root.addView(openHost, hostParams);
        openHost.setOnClickListener(view -> openHomeHost());

        TextView boundary = text(
                "This companion does not silently control the phone or request camera, microphone, notification-listener or broad-storage access. The host app remains responsible for account authentication, device permissions and live service state. Until its read-only bridge is available, dashboards show unavailable or unknown values.",
                11, MUTED, false);
        boundary.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams boundaryParams = matchWrap();
        boundaryParams.topMargin = dp(20);
        root.addView(boundary, boundaryParams);

        TextView version = text("PLUGIN 1.0  ·  PROTOCOL " + PluginContract.PROTOCOL_VERSION,
                9, MUTED, true);
        LinearLayout.LayoutParams versionParams = matchWrap();
        versionParams.topMargin = dp(24);
        root.addView(version, versionParams);

        refreshBridgeStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshBridgeStatus();
    }

    private void openTheme(NerdsOnlyTheme theme) {
        if (theme == null) return;
        Intent destination = new Intent(this,
                theme == NerdsOnlyTheme.MOCHI
                        ? MochiDashboardActivity.class : JarvisDashboardActivity.class);
        startActivity(destination);
    }

    private void refreshBridgeStatus() {
        if (bridgeTitle == null || bridgeDetail == null) return;
        HostBridgeStatus.Result result = HostBridgeStatus.inspect(this);
        bridgeTitle.setText(result.title);
        bridgeDetail.setText(result.detail);
        bridgeTitle.setTextColor(result.isAvailable() ? 0xFF28734D : 0xFF8B5A32);
    }

    private void openHomeHost() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(PluginContract.HOST_PACKAGE);
        if (launch == null) {
            new AlertDialog.Builder(this)
                    .setTitle("HomeHost isn't installed")
                    .setMessage("Install the HomeHost games app first. This companion cannot install or grant permissions on its behalf.")
                    .setPositiveButton("CLOSE", null)
                    .show();
            return;
        }
        try {
            startActivity(launch);
        } catch (RuntimeException error) {
            new AlertDialog.Builder(this)
                    .setTitle("Couldn't open HomeHost")
                    .setMessage("Android did not allow the HomeHost app to open. Open it from the launcher and try again.")
                    .setPositiveButton("CLOSE", null)
                    .show();
        }
    }

    private LinearLayout card(int fill, int stroke) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(17), dp(17), dp(17), dp(17));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), stroke);
        view.setBackground(shape);
        return view;
    }

    private Button button(String label, boolean primary) {
        Button view = new Button(this);
        view.setText(label);
        view.setTextSize(12);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setTextColor(primary ? Color.WHITE : PLUM);
        view.setAllCaps(false);
        view.setMinHeight(dp(50));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(primary ? PLUM : 0xFFF1EBF3);
        shape.setCornerRadius(dp(15));
        view.setBackground(shape);
        view.setContentDescription(label);
        return view;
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

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
