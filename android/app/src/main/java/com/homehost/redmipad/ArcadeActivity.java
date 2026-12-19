package com.homehost.redmipad;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.graphics.drawable.Drawable;

/**
 * Mochi Hub's game-first entry surface.
 *
 * This Activity contains no account, camera, storage, messaging or remote-device
 * controls. Those capabilities stay behind the protected internal area planned
 * for later milestones. Game and Settings destinations are wired into the shared
 * navigation stack and display an explicit milestone handoff until implemented.
 */
public final class ArcadeActivity extends android.app.Activity {
    private static final String STATE_HOME_SCROLL = "arcade.home.scroll";
    private static final String STATE_4096_GAME = "arcade.4096.game";
    // Timing is centralised and covered by JVM tests.


    private FrameLayout contentHost;
    private ArcadeNavigator navigator;
    private ScrollView homeScroll;
    private int homeScrollPosition;
    private boolean hasResumedOnce;
    private Game4096Screen game4096Screen;
    private String restored4096State;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applySystemChrome();

        contentHost = new FrameLayout(this);
        contentHost.setBackgroundColor(color(R.color.arcade_background));
        setContentView(contentHost);

        navigator = new ArcadeNavigator(this::renderRoute);
        if (savedInstanceState != null) {
            homeScrollPosition = savedInstanceState.getInt(STATE_HOME_SCROLL, 0);
            restored4096State = savedInstanceState.getString(STATE_4096_GAME);
            navigator.restoreState(savedInstanceState);
            renderRoute(navigator.current());
        } else {
            renderRoute(ArcadeNavigator.Route.home());
            showStartupWelcome();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rebuild the home after returning from Settings so text-size and motion
        // preferences changed there are reflected immediately.
        if (hasResumedOnce && navigator != null
                && navigator.current().destination() == ArcadeNavigator.Destination.HOME) {
            renderRoute(ArcadeNavigator.Route.home());
        }
        hasResumedOnce = true;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (homeScroll != null) homeScrollPosition = homeScroll.getScrollY();
        if (navigator != null) navigator.saveState(outState);
        String gameState = game4096Screen != null
                ? game4096Screen.saveState() : restored4096State;
        if (gameState != null) outState.putString(STATE_4096_GAME, gameState);
        outState.putInt(STATE_HOME_SCROLL, homeScrollPosition);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (navigator != null && navigator.goBack()) return;
        super.onBackPressed();
    }

    private void applySystemChrome() {
        int canvas = color(R.color.arcade_background);
        getWindow().setStatusBarColor(canvas);
        getWindow().setNavigationBarColor(canvas);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private void renderRoute(ArcadeNavigator.Route route) {
        homeScroll = null;
        View next;
        if (route.destination() == ArcadeNavigator.Destination.HOME) {
            next = buildHomeScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.GAME_4096) {
            next = build4096GameScreen();
        } else {
            next = buildHandoffScreen(route);
        }

        contentHost.removeAllViews();
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        contentHost.addView(next, params);

        if (route.destination() == ArcadeNavigator.Destination.HOME && homeScroll != null) {
            homeScroll.post(() -> homeScroll.scrollTo(0, homeScrollPosition));
        }

        float durationScale = 1f;
        try {
            durationScale = Settings.Global.getFloat(
                    getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception ignored) {
            // A system setting may be unavailable on a restricted device profile.
        }
        if (durationScale > 0f && !SettingsStore.reducedMotion(this)) {
            next.setAlpha(0f);
            next.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();
        } else {
            next.setAlpha(1f);
        }
    }

    private View buildHomeScreen() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int insetDp = widthDp < 600 ? clamp(widthDp / 30, 16, 20)
                : widthDp < 840 ? 24 : widthDp < 1200 ? 32 : 40;
        int pageWidthDp = Math.max(280, Math.min(widthDp - insetDp * 2, 1188));
        int columns = widthDp < 600 ? 2 : 3;
        int gapDp = widthDp < 600 ? 12 : widthDp < 840 ? 16 : widthDp < 1200 ? 20 : 24;
        int maxCardWidthDp = widthDp < 840 ? 240 : 320;
        int gridWidthDp = Math.min(pageWidthDp,
                maxCardWidthDp * columns + gapDp * (columns - 1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        homeScroll = scroll;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, dp(22), 0, dp(32));
        ScrollView.LayoutParams pageParams = new ScrollView.LayoutParams(
                dp(pageWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        pageParams.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(page, pageParams);

        page.addView(buildHomeHeader(), matchWrap());

        LinearLayout.LayoutParams heroParams = matchWrap();
        heroParams.topMargin = dp(18);
        page.addView(buildMochiWelcomeCard(), heroParams);

        TextView heading = text("Choose a game", 24, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(20);
        headingParams.bottomMargin = dp(16);
        page.addView(heading, headingParams);

        LinearLayout grid = buildGameGrid(columns, gapDp, gridWidthDp, widthDp);
        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(
                dp(gridWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        gridParams.gravity = Gravity.CENTER_HORIZONTAL;
        page.addView(grid, gridParams);

        return scroll;
    }

    /**
     * Shows a one-shot cold-start interstitial. The first 1.5 seconds are deliberately
     * blank; Mochi's wink and randomly selected greeting are revealed together.
     */
    private void showStartupWelcome() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(color(R.color.arcade_background));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);

        LinearLayout composition = new LinearLayout(this);
        composition.setOrientation(LinearLayout.VERTICAL);
        composition.setGravity(Gravity.CENTER_HORIZONTAL);
        composition.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int compositionWidthDp = Math.max(240, Math.min(widthDp - 48, 420));
        FrameLayout.LayoutParams compositionParams = new FrameLayout.LayoutParams(
                dp(compositionWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(composition, compositionParams);

        // The phrase is intentionally not selected or exposed until the blank
        // loading interval has elapsed.
        TextView speech = text("",
                Math.round(18 * SettingsStore.textScale(this)), true, R.color.arcade_ink);
        speech.setGravity(Gravity.CENTER);
        speech.setLineSpacing(dp(3), 1.02f);
        speech.setPadding(dp(22), dp(18), dp(22), dp(18));
        speech.setBackground(rounded(color(R.color.arcade_surface),
                color(R.color.arcade_outline), dp(22), dp(1)));
        speech.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        composition.addView(speech, matchWrap());

        ImageView speechTail = new ImageView(this);
        speechTail.setImageResource(R.drawable.ic_mochi_speech_tail);
        speechTail.setScaleType(ImageView.ScaleType.FIT_CENTER);
        speechTail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(dp(18), dp(12));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(-1);
        composition.addView(speechTail, tailParams);

        FrameLayout mascotDisc = new FrameLayout(this);
        mascotDisc.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_surface), 80, 1));
        LinearLayout.LayoutParams discParams = new LinearLayout.LayoutParams(dp(160), dp(160));
        discParams.gravity = Gravity.CENTER_HORIZONTAL;
        discParams.topMargin = dp(22);
        composition.addView(mascotDisc, discParams);

        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription(null);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(140), dp(140), Gravity.CENTER));

        ImageView sparkle = new ImageView(this);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(32), dp(32), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(4);
        sparkleParams.topMargin = dp(7);
        mascotDisc.addView(sparkle, sparkleParams);

        TextView wordmark = text("Mochi Hub", 27, true, R.color.arcade_ink);
        wordmark.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        wordmark.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wordmarkParams = matchWrap();
        wordmarkParams.topMargin = dp(22);
        composition.addView(wordmark, wordmarkParams);

        TextView tagline = text("a little world of games", 13, false, R.color.arcade_ink_muted);
        tagline.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams taglineParams = matchWrap();
        taglineParams.topMargin = dp(3);
        composition.addView(tagline, taglineParams);

        // Keep the app underneath inaccessible until the interstitial is gone.
        View arcadeContent = contentHost.getChildAt(0);
        if (arcadeContent != null) {
            arcadeContent.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        contentHost.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.bringToFront();

        // During this phase the overlay is a plain, uninterrupted Soft Arcade
        // canvas: no character, phrase, logo, speech tail or decorative movement is visible.
        speechTail.setAlpha(0f);
        if (shouldAnimateWelcome()) {
            speech.setAlpha(0f);
            speech.setScaleX(0.78f);
            speech.setScaleY(0.78f);
            speech.setTranslationY(dp(18));
            mascotDisc.setAlpha(0f);
            mascotDisc.setScaleX(0.58f);
            mascotDisc.setScaleY(0.58f);
            mascotDisc.setTranslationY(dp(26));
            mascotDisc.setRotation(-9f);
            sparkle.setAlpha(0f);
            sparkle.setScaleX(0.55f);
            sparkle.setScaleY(0.55f);
            wordmark.setAlpha(0f);
            tagline.setAlpha(0f);
        } else {
            // Reduced motion still observes the same quiet loading interval.
            // The revealed wink is a static illustration, not a moving effect.
            speech.setAlpha(0f);
            mascotDisc.setAlpha(0f);
            sparkle.setAlpha(0f);
            wordmark.setAlpha(0f);
            tagline.setAlpha(0f);
        }

        overlay.postDelayed(() -> revealStartupWelcome(
                overlay, composition, speech, speechTail, mascotDisc, mascot, sparkle, wordmark, tagline),
                MochiWelcomeTiming.BLANK_LOADING_MS);
    }

    private void revealStartupWelcome(
            FrameLayout overlay,
            LinearLayout composition,
            TextView speech,
            ImageView speechTail,
            FrameLayout mascotDisc,
            ImageView mascot,
            ImageView sparkle,
            TextView wordmark,
            TextView tagline) {
        if (overlay.getParent() != contentHost) return;
        composition.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);

        String phrase = MochiWelcomePhrases.next(this);
        speech.setText(phrase);
        speech.setContentDescription("Mochi says: " + phrase);
        mascot.setImageResource(R.drawable.ic_mochi_wink);

        if (!shouldAnimateWelcome()) {
            speech.setAlpha(1f);
            speechTail.setAlpha(1f);
            mascotDisc.setAlpha(1f);
            mascotDisc.setScaleX(1f);
            mascotDisc.setScaleY(1f);
            mascotDisc.setTranslationY(0f);
            mascotDisc.setRotation(0f);
            sparkle.setAlpha(1f);
            sparkle.setScaleX(1f);
            sparkle.setScaleY(1f);
            wordmark.setAlpha(1f);
            tagline.setAlpha(1f);
            // Keep the static greeting on screen for the same full duration.
            overlay.postDelayed(() -> removeWelcomeOverlay(overlay, false),
                    MochiWelcomeTiming.GREETING_HOLD_MS + MochiWelcomeTiming.EXIT_FADE_MS);
            return;
        }

        // Reveal both the speech bubble and the already-winking Mochi together.
        speech.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(520).setInterpolator(new OvershootInterpolator(1.15f)).start();
        speechTail.animate().alpha(1f).setDuration(220).start();

        // A larger, more deliberate bounce gives the wink a clear visual beat.
        mascotDisc.animate().alpha(1f).scaleX(1.12f).scaleY(1.12f)
                .translationY(0f).rotation(0f)
                .setDuration(620).setInterpolator(new OvershootInterpolator(1.8f))
                .withEndAction(() -> {
                    if (overlay.getParent() == contentHost) {
                        mascotDisc.animate().scaleX(1f).scaleY(1f)
                                .setDuration(180)
                                .setInterpolator(new DecelerateInterpolator()).start();
                    }
                }).start();

        sparkle.animate().alpha(1f).scaleX(1f).scaleY(1f).rotationBy(55f)
                .setDuration(560).setInterpolator(new OvershootInterpolator(1.4f)).start();
        wordmark.animate().alpha(1f).setStartDelay(140).setDuration(280).start();
        tagline.animate().alpha(1f).setStartDelay(220).setDuration(280).start();

        mascotDisc.postDelayed(() -> {
            if (overlay.getParent() == contentHost) {
                mascot.setImageResource(R.drawable.ic_mochi_mascot);
                mascotDisc.animate().translationY(-dp(3)).setDuration(150)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> mascotDisc.animate().translationY(0f)
                                .setDuration(150).start()).start();
            }
        }, MochiWelcomeTiming.WINK_HOLD_MS);

        // The greeting stays completely readable for 3.5 seconds after reveal,
        // followed by a gentle 400ms exit. Total launch-to-home is ~5.4 seconds.
        overlay.postDelayed(() -> removeWelcomeOverlay(overlay, true),
                MochiWelcomeTiming.GREETING_HOLD_MS);
    }

    private boolean shouldAnimateWelcome() {
        if (SettingsStore.reducedMotion(this)) return false;
        try {
            return Settings.Global.getFloat(
                    getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Exception ignored) {
            return true;
        }
    }

    private void restoreWelcomeAccessibility() {
        View arcadeContent = contentHost.getChildAt(0);
        if (arcadeContent != null) {
            arcadeContent.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
    }

    private void removeWelcomeOverlay(View overlay, boolean fadeOut) {
        if (overlay.getParent() != contentHost) return;
        if (fadeOut) {
            overlay.animate().alpha(0f).setDuration(MochiWelcomeTiming.EXIT_FADE_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (overlay.getParent() == contentHost) contentHost.removeView(overlay);
                        restoreWelcomeAccessibility();
                    }).start();
        } else {
            contentHost.removeView(overlay);
            restoreWelcomeAccessibility();
        }
    }

    private View buildMochiWelcomeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(14), dp(14), dp(14));
        card.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface_selected), color(R.color.arcade_outline), 24, 1));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.rightMargin = dp(8);
        card.addView(copy, copyParams);

        TextView eyebrow = text("MOCHI'S ARCADE", 10, true, R.color.arcade_accent_secondary);
        eyebrow.setLetterSpacing(0.14f);
        copy.addView(eyebrow, matchWrap());

        TextView heading = text("A little play break?", 20, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(6);
        copy.addView(heading, headingParams);

        TextView subtitle = text("Mochi has a few favourites.", 13, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(4);
        copy.addView(subtitle, subtitleParams);

        FrameLayout mascotDisc = new FrameLayout(this);
        mascotDisc.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_tile_4096_background), color(R.color.arcade_surface), 48, 1));
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription(null);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER));

        ImageView sparkle = new ImageView(this);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(-2);
        sparkleParams.topMargin = dp(-3);
        mascotDisc.addView(sparkle, sparkleParams);
        card.addView(mascotDisc, new LinearLayout.LayoutParams(dp(88), dp(88)));
        return card;
    }

    private View buildHomeHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription(null);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mascot, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout wordmark = new LinearLayout(this);
        wordmark.setOrientation(LinearLayout.VERTICAL);
        wordmark.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wordmarkParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wordmarkParams.leftMargin = dp(10);
        header.addView(wordmark, wordmarkParams);

        TextView name = text("Mochi Hub", 30, true, R.color.arcade_ink);
        name.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        wordmark.addView(name, matchWrap());

        TextView tagline = text("A little world of games.", 13, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams taglineParams = matchWrap();
        taglineParams.topMargin = dp(1);
        wordmark.addView(tagline, taglineParams);

        FrameLayout settings = ArcadeComponents.iconAction(
                this, R.drawable.ic_settings_gear, "Settings",
                color(R.color.arcade_surface), color(R.color.arcade_outline),
                color(R.color.arcade_focus_ring), 0x22684A91, 16, 24,
                v -> {
                    if (homeScroll != null) homeScrollPosition = homeScroll.getScrollY();
                    startActivity(new Intent(this, SettingsActivity.class));
                });
        header.addView(settings, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return header;
    }

    private LinearLayout buildGameGrid(int columns, int gapDp, int gridWidthDp, int widthDp) {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);

        int cellWidthDp = (gridWidthDp - gapDp * (columns - 1)) / columns;
        int cardHeightDp = clamp((int) (cellWidthDp * 1.04f), 156, 260);
        int artworkDp = widthDp >= 600
                ? clamp((int) (cellWidthDp * 0.60f), 96, 124)
                : clamp((int) (cellWidthDp * 0.66f), 88, 104);

        ArcadeNavigator.GameId[] games = ArcadeNavigator.GameId.values();
        for (int start = 0; start < games.length; start += columns) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = matchWrap();
            if (start > 0) rowParams.topMargin = dp(gapDp);
            grid.addView(row, rowParams);

            for (int col = 0; col < columns && start + col < games.length; col++) {
                ArcadeNavigator.GameId game = games[start + col];
                LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                        0, dp(cardHeightDp), 1f);
                if (col > 0) tileParams.leftMargin = dp(gapDp);
                row.addView(buildGameTile(game, artworkDp,
                        Math.round((widthDp >= 600 ? 20 : 18) * SettingsStore.textScale(this))), tileParams);
            }
        }
        return grid;
    }

    private View buildGameTile(ArcadeNavigator.GameId game, int artworkDp, int labelSizeSp) {
        int background;
        int foreground;
        int icon;
        switch (game) {
            case GAME_4096:
                background = color(R.color.arcade_tile_4096_background);
                foreground = color(R.color.arcade_tile_4096_foreground);
                icon = R.drawable.ic_game_4096;
                break;
            case MAZE:
                background = color(R.color.arcade_tile_maze_background);
                foreground = color(R.color.arcade_tile_maze_foreground);
                icon = R.drawable.ic_game_maze;
                break;
            case TETRIS:
                background = color(R.color.arcade_tile_tetris_background);
                foreground = color(R.color.arcade_tile_tetris_foreground);
                icon = R.drawable.ic_game_tetris;
                break;
            case SNAKE:
                background = color(R.color.arcade_tile_snake_background);
                foreground = color(R.color.arcade_tile_snake_foreground);
                icon = R.drawable.ic_game_snake;
                break;
            case SUDOKU:
                background = color(R.color.arcade_tile_sudoku_background);
                foreground = color(R.color.arcade_tile_sudoku_foreground);
                icon = R.drawable.ic_game_sudoku;
                break;
            case MINESWEEPER:
                background = color(R.color.arcade_tile_minesweeper_background);
                foreground = color(R.color.arcade_tile_minesweeper_foreground);
                icon = R.drawable.ic_game_minesweeper;
                break;
            default:
                throw new IllegalArgumentException("Unsupported arcade game: " + game);
        }

        return ArcadeComponents.gameTile(
                this, game.displayName(), icon, background, foreground,
                color(R.color.arcade_outline), color(R.color.arcade_focus_ring),
                artworkDp, labelSizeSp,
                v -> navigateFromHome(ArcadeNavigator.Route.game(game)));
    }


    private View build4096GameScreen() {
        // Recreate the view on entry so text scaling and other Settings changes
        // are applied immediately, while retaining the exact in-memory board.
        String savedGame = game4096Screen != null
                ? game4096Screen.saveState() : restored4096State;
        game4096Screen = new Game4096Screen(this,
                () -> navigator.goBack(), savedGame);
        restored4096State = null;
        game4096Screen.onShown();
        return game4096Screen;
    }

    private View buildHandoffScreen(ArcadeNavigator.Route route) {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int insetDp = widthDp < 600 ? 20 : widthDp < 840 ? 24 : widthDp < 1200 ? 32 : 40;
        int pageWidthDp = Math.max(280, Math.min(widthDp - insetDp * 2, 760));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, dp(20), 0, dp(32));
        ScrollView.LayoutParams pageParams = new ScrollView.LayoutParams(
                dp(pageWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        pageParams.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(page, pageParams);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        TextView back = text("‹", 34, false, R.color.arcade_ink);
        back.setGravity(Gravity.CENTER);
        back.setBackground(rounded(color(R.color.arcade_surface),
                color(R.color.arcade_outline), dp(16), dp(1)));
        back.setForeground(ripple(ColorStateList.valueOf(0x22684A91), dp(16)));
        back.setContentDescription("Back");
        back.setClickable(true);
        back.setFocusable(true);
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        back.setOnClickListener(v -> navigator.goBack());

        String title = route.destination() == ArcadeNavigator.Destination.SETTINGS
                ? "Settings" : route.game().displayName();
        TextView pageTitle = text(title, 22, true, R.color.arcade_ink);
        pageTitle.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(14);
        toolbar.addView(pageTitle, titleParams);

        TextView heading = text(
                route.destination() == ArcadeNavigator.Destination.SETTINGS
                        ? "One place for the details."
                        : "This game has its own build goal.",
                27, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(44);
        page.addView(heading, headingParams);

        String detail = route.destination() == ArcadeNavigator.Destination.SETTINGS
                ? "The Settings destination and back-navigation are connected. Its nested Android-style pages are implemented in Goal 05."
                : "The arcade route is connected, but gameplay is not simulated here. " +
                  "The playable " + title + " module is added in its dedicated game milestone.";
        TextView description = text(detail, 16, false, R.color.arcade_ink_muted);
        description.setLineSpacing(dp(5), 1f);
        LinearLayout.LayoutParams descriptionParams = matchWrap();
        descriptionParams.topMargin = dp(14);
        page.addView(description, descriptionParams);

        LinearLayout note = new LinearLayout(this);
        note.setOrientation(LinearLayout.VERTICAL);
        note.setPadding(dp(18), dp(18), dp(18), dp(18));
        note.setBackground(rounded(color(R.color.arcade_surface),
                color(R.color.arcade_outline), dp(18), dp(1)));
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(28);
        page.addView(note, noteParams);

        TextView noteTitle = text("Navigation is ready", 16, true, R.color.arcade_ink);
        note.addView(noteTitle, matchWrap());
        TextView noteBody = text(
                "No buttons on this screen pretend that an unfinished feature is available. " +
                "Use Back to return to the arcade.",
                14, false, R.color.arcade_ink_muted);
        noteBody.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams noteBodyParams = matchWrap();
        noteBodyParams.topMargin = dp(8);
        note.addView(noteBody, noteBodyParams);

        TextView returnButton = text("Back to arcade", 16, true, R.color.arcade_on_accent);
        returnButton.setGravity(Gravity.CENTER);
        returnButton.setBackground(rounded(color(R.color.arcade_accent_primary),
                color(R.color.arcade_accent_primary), dp(14), dp(1)));
        returnButton.setForeground(ripple(ColorStateList.valueOf(0x33FFFFFF), dp(14)));
        returnButton.setClickable(true);
        returnButton.setFocusable(true);
        returnButton.setContentDescription("Return to arcade home");
        LinearLayout.LayoutParams returnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        returnParams.topMargin = dp(26);
        page.addView(returnButton, returnParams);
        returnButton.setOnClickListener(v -> navigator.goHome());

        return scroll;
    }

    private void navigateFromHome(ArcadeNavigator.Route route) {
        if (homeScroll != null) homeScrollPosition = homeScroll.getScrollY();
        navigator.navigate(route);
    }

    private TextView text(String value, int sizeSp, boolean bold, int colorResource) {
        return ArcadeComponents.text(this, value, sizeSp, color(colorResource),
                bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private GradientDrawable rounded(int fill, int stroke, int radius, int strokeWidth) {
        float density = getResources().getDisplayMetrics().density;
        return ArcadeComponents.roundedSurface(this, fill, stroke,
                Math.round(radius / density), Math.round(strokeWidth / density));
    }

    private Drawable ripple(ColorStateList colour, int radius) {
        return ArcadeComponents.ripple(this, colour, Math.round(radius
                / getResources().getDisplayMetrics().density));
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int color(int resource) {
        return getResources().getColor(resource, getTheme());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
