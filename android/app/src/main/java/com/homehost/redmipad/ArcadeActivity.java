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
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.graphics.drawable.Drawable;

/**
 * Mochi Hub's game-first entry surface.
 *
 * The six public games and ordinary Settings destinations are routed through this
 * Activity. It contains no account, camera, storage, messaging or remote-device
 * controls; those capabilities remain outside the public arcade and belong behind
 * the separately gated Nerds Only area.
 */
public final class ArcadeActivity extends android.app.Activity {
    private static final String STATE_HOME_SCROLL = "arcade.home.scroll";
    private static final String STATE_4096_GAME = "arcade.4096.game";
    private static final String STATE_MAZE_GAME = "arcade.maze.game";
    private static final String STATE_TETRIS_GAME = "arcade.tetris.game";
    private static final String STATE_SNAKE_GAME = "arcade.snake.game";
    private static final String STATE_SUDOKU_GAME = "arcade.sudoku.game";
    private static final String STATE_MINESWEEPER_GAME = "arcade.minesweeper.game";
    private static final String STATE_MOCHI_GAME_SESSION = "arcade.mochi.session";
    // Timing is centralised and covered by JVM tests.


    private FrameLayout contentHost;
    private ArcadeNavigator navigator;
    private ScrollView homeScroll;
    private int homeScrollPosition;
    private boolean hasResumedOnce;
    private boolean preserveHomeOnNextResume;
    private Game4096Screen game4096Screen;
    private String restored4096State;
    private MazeGameScreen mazeGameScreen;
    private String restoredMazeState;
    private TetrisGameScreen tetrisGameScreen;
    private String restoredTetrisState;
    private SnakeGameScreen snakeGameScreen;
    private String restoredSnakeState;
    private SudokuGameScreen sudokuGameScreen;
    private String restoredSudokuState;
    private MinesweeperGameScreen minesweeperGameScreen;
    private String restoredMinesweeperState;
    private MochiGameSessionController activeMochiSession;
    private String restoredMochiSessionState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!BuildConfig.MOCHI_CUTENESS_LAB) DeviceStatusRuntime.startIfAuthenticated(this);
        applySystemChrome();

        contentHost = new FrameLayout(this);
        contentHost.setBackgroundColor(color(R.color.arcade_background));
        setContentView(contentHost);
        MochiAudioController.get(this);

        navigator = new ArcadeNavigator(this::renderRoute);
        if (savedInstanceState == null) {
            // Local-only startup preparation runs off the UI thread during Mochi's welcome.
            ArcadeStartupPreparation.start(getApplicationContext());
        }
        if (savedInstanceState != null) {
            homeScrollPosition = savedInstanceState.getInt(STATE_HOME_SCROLL, 0);
            restored4096State = savedInstanceState.getString(STATE_4096_GAME);
            restoredMazeState = savedInstanceState.getString(STATE_MAZE_GAME);
            restoredTetrisState = savedInstanceState.getString(STATE_TETRIS_GAME);
            restoredSnakeState = savedInstanceState.getString(STATE_SNAKE_GAME);
            restoredSudokuState = savedInstanceState.getString(STATE_SUDOKU_GAME);
            restoredMinesweeperState = savedInstanceState.getString(STATE_MINESWEEPER_GAME);
            restoredMochiSessionState = savedInstanceState.getString(STATE_MOCHI_GAME_SESSION);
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
        DeviceStatusRuntime.startIfAuthenticated(this);
        // Rebuild the home after returning from Settings so text-size and motion
        // preferences changed there are reflected immediately.
        boolean preserveCurrentHome = preserveHomeOnNextResume;
        preserveHomeOnNextResume = false;
        if (hasResumedOnce && !preserveCurrentHome && navigator != null
                && navigator.current().destination() == ArcadeNavigator.Destination.HOME) {
            renderRoute(ArcadeNavigator.Route.home());
        }
        if (navigator != null && navigator.current().destination() == ArcadeNavigator.Destination.GAME) {
            if (navigator.current().game() == ArcadeNavigator.GameId.SUDOKU
                    && sudokuGameScreen != null) sudokuGameScreen.onShown();
            if (navigator.current().game() == ArcadeNavigator.GameId.MINESWEEPER
                    && minesweeperGameScreen != null) minesweeperGameScreen.onShown();
        }
        hasResumedOnce = true;
        MochiAudioController.resumeForLifecycle(this, activeGameId());
    }

    @Override
    protected void onPause() {
        if (tetrisGameScreen != null) tetrisGameScreen.pauseForLifecycle();
        if (snakeGameScreen != null) snakeGameScreen.pauseForLifecycle();
        if (sudokuGameScreen != null) sudokuGameScreen.pauseForLifecycle();
        if (minesweeperGameScreen != null) minesweeperGameScreen.pauseForLifecycle();
        MochiVoicePlayer.cancel();
        MochiAudioController.pauseForLifecycle(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tetrisGameScreen != null) tetrisGameScreen.shutdown();
        if (snakeGameScreen != null) snakeGameScreen.shutdown();
        if (sudokuGameScreen != null) sudokuGameScreen.shutdown();
        if (minesweeperGameScreen != null) minesweeperGameScreen.shutdown();
        MochiVoicePlayer.cancel();
        MochiAudioController.release(this);
        super.onDestroy();
    }

    private String activeGameId() {
        if (navigator == null || navigator.current().destination() != ArcadeNavigator.Destination.GAME) {
            return null;
        }
        if (navigator.current().game() == ArcadeNavigator.GameId.GAME_4096) return "4096";
        if (navigator.current().game() == ArcadeNavigator.GameId.MAZE) return "maze";
        if (navigator.current().game() == ArcadeNavigator.GameId.TETRIS
                && tetrisGameScreen != null && !tetrisGameScreen.isPaused()) return "tetris";
        if (navigator.current().game() == ArcadeNavigator.GameId.SNAKE
                && snakeGameScreen != null && !snakeGameScreen.isPaused()) return "snake";
        if (navigator.current().game() == ArcadeNavigator.GameId.SUDOKU
                && sudokuGameScreen != null && !sudokuGameScreen.isPaused()) return "sudoku";
        if (navigator.current().game() == ArcadeNavigator.GameId.MINESWEEPER
                && minesweeperGameScreen != null && !minesweeperGameScreen.isPaused()) return "minesweeper";
        return null;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (homeScroll != null) homeScrollPosition = homeScroll.getScrollY();
        if (navigator != null) navigator.saveState(outState);
        String gameState = game4096Screen != null
                ? game4096Screen.saveState() : restored4096State;
        if (gameState != null) outState.putString(STATE_4096_GAME, gameState);
        String mazeState = mazeGameScreen != null
                ? mazeGameScreen.saveState() : restoredMazeState;
        if (mazeState != null) outState.putString(STATE_MAZE_GAME, mazeState);
        String tetrisState = tetrisGameScreen != null
                ? tetrisGameScreen.saveState() : restoredTetrisState;
        if (tetrisState != null) outState.putString(STATE_TETRIS_GAME, tetrisState);
        String snakeState = snakeGameScreen != null
                ? snakeGameScreen.saveState() : restoredSnakeState;
        if (snakeState != null) outState.putString(STATE_SNAKE_GAME, snakeState);
        String sudokuState = sudokuGameScreen != null
                ? sudokuGameScreen.saveState() : restoredSudokuState;
        if (sudokuState != null) outState.putString(STATE_SUDOKU_GAME, sudokuState);
        String minesweeperState = minesweeperGameScreen != null
                ? minesweeperGameScreen.saveState() : restoredMinesweeperState;
        if (minesweeperState != null) outState.putString(STATE_MINESWEEPER_GAME, minesweeperState);
        if(navigator!=null&&navigator.current().destination()==ArcadeNavigator.Destination.GAME
                && activeMochiSession!=null) {
            outState.putString(STATE_MOCHI_GAME_SESSION,activeMochiSession.serialize());
        } else if(restoredMochiSessionState!=null) {
            outState.putString(STATE_MOCHI_GAME_SESSION,restoredMochiSessionState);
        }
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
        MochiCompanionBrain.Game routeGame=route.destination()==ArcadeNavigator.Destination.GAME
                ? companionGameFor(route.game()) : null;
        if(routeGame==null||(activeMochiSession!=null&&activeMochiSession.game()!=routeGame))
            activeMochiSession=null;
        if(routeGame==null)restoredMochiSessionState=null;
        if (snakeGameScreen != null
                && !(route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SNAKE)) {
            snakeGameScreen.pauseForRouteChange();
            restoredSnakeState = snakeGameScreen.saveState();
            snakeGameScreen.shutdown();
            snakeGameScreen = null;
        }
        if (tetrisGameScreen != null
                && !(route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.TETRIS)) {
            tetrisGameScreen.pauseForRouteChange();
            restoredTetrisState = tetrisGameScreen.saveState();
            tetrisGameScreen.shutdown();
            tetrisGameScreen = null;
        }
        if (sudokuGameScreen != null
                && !(route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SUDOKU)) {
            sudokuGameScreen.pauseForRouteChange();
            restoredSudokuState = sudokuGameScreen.saveState();
            sudokuGameScreen.shutdown();
            sudokuGameScreen = null;
        }
        if (minesweeperGameScreen != null
                && !(route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.MINESWEEPER)) {
            minesweeperGameScreen.pauseForRouteChange();
            restoredMinesweeperState = minesweeperGameScreen.saveState();
            minesweeperGameScreen.shutdown();
            minesweeperGameScreen = null;
        }
        View outgoing = contentHost.getChildCount() == 0
                ? null : contentHost.getChildAt(contentHost.getChildCount() - 1);
        if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.GAME_4096) {
            MochiAudioController.startGameMusic(this, "4096");
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.MAZE) {
            MochiAudioController.startGameMusic(this, "maze");
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.TETRIS) {
            MochiAudioController.startGameMusic(this, "tetris");
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SNAKE) {
            MochiAudioController.startGameMusic(this, "snake");
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SUDOKU) {
            MochiAudioController.startGameMusic(this, "sudoku");
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.MINESWEEPER) {
            MochiAudioController.startGameMusic(this, "minesweeper");
        } else {
            MochiAudioController.stopMusic(this);
        }
        if (outgoing != null) {
            if (route.destination() == ArcadeNavigator.Destination.GAME) {
                MochiAudioController.playUiPanelOpen(this);
            } else if (route.destination() == ArcadeNavigator.Destination.HOME) {
                MochiAudioController.playUiPanelClose(this);
            }
            outgoing.animate().cancel();
        }

        homeScroll = null;
        View next;
        if (route.destination() == ArcadeNavigator.Destination.HOME) {
            next = buildHomeScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.GAME_4096) {
            next = build4096GameScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.MAZE) {
            next = buildMazeGameScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.TETRIS) {
            next = buildTetrisGameScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SNAKE) {
            next = buildSnakeGameScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.SUDOKU) {
            next = buildSudokuGameScreen();
        } else if (route.destination() == ArcadeNavigator.Destination.GAME
                && route.game() == ArcadeNavigator.GameId.MINESWEEPER) {
            next = buildMinesweeperGameScreen();
        } else {
            next = buildHandoffScreen(route);
        }

        float durationScale = 1f;
        try {
            durationScale = Settings.Global.getFloat(
                    getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception ignored) {
            // A system setting may be unavailable on a restricted device profile.
        }
        boolean animateTransition = outgoing != null && durationScale > 0f
                && !SettingsStore.reducedMotion(this);
        if (outgoing != null) {
            for (int index = contentHost.getChildCount() - 1; index >= 0; index--) {
                View existing = contentHost.getChildAt(index);
                if (existing != outgoing) contentHost.removeViewAt(index);
            }
            outgoing.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            outgoing.setEnabled(false);
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        contentHost.addView(next, params);

        if (route.destination() == ArcadeNavigator.Destination.HOME && homeScroll != null) {
            homeScroll.post(() -> homeScroll.scrollTo(0, homeScrollPosition));
        }

        if (animateTransition) {
            PathInterpolator curve = new PathInterpolator(0.2f, 0f, 0f, 1f);
            next.setAlpha(0f);
            next.setScaleX(0.985f);
            next.setScaleY(0.985f);
            next.setTranslationY(dp(10));
            next.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            next.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(Math.round(260f * durationScale))
                    .setInterpolator(curve)
                    .withStartAction(() -> next.setImportantForAccessibility(
                            View.IMPORTANT_FOR_ACCESSIBILITY_AUTO))
                    .withEndAction(() -> {
                        if (outgoing.getParent() == contentHost) {
                            contentHost.removeView(outgoing);
                        }
                    }).start();
            outgoing.animate().alpha(0f).scaleX(0.99f).scaleY(0.99f)
                    .translationY(-dp(4))
                    .setDuration(Math.round(150f * durationScale))
                    .setInterpolator(curve).start();
        } else {
            next.setAlpha(1f);
            next.setScaleX(1f);
            next.setScaleY(1f);
            next.setTranslationY(0f);
            if (outgoing != null) contentHost.removeView(outgoing);
            next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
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
        page.setPadding(0, dp(18), 0, dp(24));
        ScrollView.LayoutParams pageParams = new ScrollView.LayoutParams(
                dp(pageWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        pageParams.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(page, pageParams);

        page.addView(buildHomeHeader(), matchWrap());

        LinearLayout.LayoutParams heroParams = matchWrap();
        heroParams.topMargin = dp(14);
        page.addView(buildMochiHomePresence(), heroParams);

        TextView heading = text("Choose a game", 24, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        heading.setLetterSpacing(-0.015f);
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(22);
        headingParams.bottomMargin = dp(14);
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

        // Mochi is present and open-eyed from the first frame, not hidden behind a blank canvas.
        TextView speech = text("",
                Math.round(18 * SettingsStore.textScale(this)), true, R.color.arcade_ink);
        speech.setGravity(Gravity.CENTER);
        speech.setLineSpacing(dp(3), 1.02f);
        speech.setPadding(dp(22), dp(18), dp(22), dp(18));
        speech.setBackground(rounded(color(R.color.arcade_surface),
                color(R.color.arcade_outline), dp(22), dp(1)));
        speech.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        speech.setAlpha(0f);
        composition.addView(speech, matchWrap());

        ImageView speechTail = new ImageView(this);
        speechTail.setImageResource(R.drawable.ic_mochi_speech_tail);
        speechTail.setScaleType(ImageView.ScaleType.FIT_CENTER);
        speechTail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        speechTail.setAlpha(0f);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(dp(18), dp(12));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(-1);
        composition.addView(speechTail, tailParams);

        FrameLayout mascotDisc = new FrameLayout(this);
        mascotDisc.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_surface), 88, 1));
        LinearLayout.LayoutParams discParams = new LinearLayout.LayoutParams(dp(176), dp(176));
        discParams.gravity = Gravity.CENTER_HORIZONTAL;
        discParams.topMargin = dp(18);
        composition.addView(mascotDisc, discParams);

        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription(null);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(158), dp(158), Gravity.CENTER));

        ImageView sparkle = new ImageView(this);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(34), dp(34), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(4);
        sparkleParams.topMargin = dp(8);
        mascotDisc.addView(sparkle, sparkleParams);

        TextView wordmark = text("Mochi Hub", 27, true, R.color.arcade_ink);
        wordmark.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        wordmark.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wordmarkParams = matchWrap();
        wordmarkParams.topMargin = dp(20);
        composition.addView(wordmark, wordmarkParams);

        TextView tagline = text("Warming up your little world…", 13, false,
                R.color.arcade_ink_muted);
        tagline.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams taglineParams = matchWrap();
        taglineParams.topMargin = dp(6);
        composition.addView(tagline, taglineParams);

        android.widget.ProgressBar preparation = new android.widget.ProgressBar(
                this, null, android.R.attr.progressBarStyleHorizontal);
        preparation.setIndeterminate(true);
        preparation.setIndeterminateTintList(
                ColorStateList.valueOf(color(R.color.arcade_accent_secondary)));
        preparation.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(132), dp(4));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = dp(14);
        composition.addView(preparation, progressParams);

        // The actual game home is built underneath; it remains inaccessible until the splash exits.
        View arcadeContent = contentHost.getChildAt(0);
        if (arcadeContent != null) {
            arcadeContent.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        contentHost.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.bringToFront();

        if (!shouldAnimateWelcome()) {
            preparation.setVisibility(View.GONE);
        }
        overlay.postDelayed(() -> revealStartupWelcome(
                overlay, composition, speech, speechTail, mascotDisc, mascot,
                sparkle, tagline, preparation), MochiWelcomeTiming.PREPARATION_MS);
    }

    private void revealStartupWelcome(
            FrameLayout overlay,
            LinearLayout composition,
            TextView speech,
            ImageView speechTail,
            FrameLayout mascotDisc,
            ImageView mascot,
            ImageView sparkle,
            TextView tagline,
            android.widget.ProgressBar preparation) {
        if (overlay.getParent() != contentHost) return;
        composition.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);

        String phrase = MochiWelcomePhrases.next(this);
        String phraseId = MochiVoiceCatalog.startupIdFor(phrase);
        boolean speakWelcome = BuildConfig.MOCHI_CUTENESS_LAB
                && phraseId != null && MochiVoicePlayer.hasClip(this, phraseId)
                && MochiVoiceScheduler.shouldSpeak(this, phraseId, true, false);
        MochiAudioController.playStartupPuff(this);
        tagline.setText("a little world of games");
        preparation.setVisibility(View.GONE);

        // Mochi stays open-eyed while the complete line is visible and readable.
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        if (!shouldAnimateWelcome()) {
            speech.setAlpha(1f);
            speechTail.setAlpha(1f);
        } else {
            speech.setAlpha(0f);
            speech.setScaleX(0.92f);
            speech.setScaleY(0.92f);
            speech.setTranslationY(dp(8));
            speech.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(300).setInterpolator(new DecelerateInterpolator()).start();
            speechTail.animate().alpha(1f).setDuration(220).start();
            mascotDisc.animate().scaleX(1.025f).scaleY(1.025f)
                    .setDuration(260).withEndAction(() -> {
                        if (overlay.getParent() == contentHost) {
                            mascotDisc.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(180).start();
                        }
                    }).start();
            sparkle.animate().rotationBy(25f).setDuration(520)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        // The same local typewriter used by the game companion reveals the greeting
        // character-by-character. The full 4.8-second reading window starts after the last glyph.
        MochiTypewriter typewriter = new MochiTypewriter();
        typewriter.reveal(speech, phrase, shouldAnimateWelcome(), () -> {
            if (overlay.getParent() == contentHost) {
                if (speakWelcome) {
                    MochiVoicePlayer.play(this, phraseId,
                            SettingsStore.getVolume(this, SettingsStore.MOCHI_VOICE_VOLUME, 55), null);
                }
                overlay.postDelayed(() -> beginMochiLookPause(
                        overlay, speech, speechTail, mascotDisc, mascot, sparkle, tagline),
                        MochiWelcomeTiming.GREETING_HOLD_MS);
            }
        });
    }

    private void beginMochiLookPause(
            FrameLayout overlay,
            TextView speech,
            ImageView speechTail,
            FrameLayout mascotDisc,
            ImageView mascot,
            ImageView sparkle,
            TextView tagline) {
        if (overlay.getParent() != contentHost) return;
        tagline.setText("Ready?");
        if (shouldAnimateWelcome()) {
            speech.animate().alpha(0f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator()).start();
            speechTail.animate().alpha(0f).setDuration(180).start();
            sparkle.animate().rotationBy(12f).setDuration(220).start();
        } else {
            speech.setAlpha(0f);
            speechTail.setAlpha(0f);
        }

        overlay.postDelayed(() -> startMochiWink(overlay, mascotDisc, mascot),
                MochiWelcomeTiming.LOOK_PAUSE_MS);
    }

    private void startMochiWink(
            FrameLayout overlay, FrameLayout mascotDisc, ImageView mascot) {
        if (overlay.getParent() != contentHost) return;
        mascot.setImageResource(R.drawable.ic_mochi_wink);
        MochiAudioController.playUiSuccess(this);

        if (shouldAnimateWelcome()) {
            mascotDisc.animate().scaleX(1.045f).scaleY(1.045f)
                    .setDuration(180).setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (overlay.getParent() == contentHost) {
                            mascotDisc.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(180).start();
                        }
                    }).start();
        }

        // The wink is deliberately the final character beat. Reduced Motion keeps the same reserved
        // final slot but removes the visual fade itself.
        overlay.postDelayed(() -> {
            if (shouldAnimateWelcome()) {
                removeWelcomeOverlay(overlay, true);
            } else {
                overlay.postDelayed(() -> removeWelcomeOverlay(overlay, false),
                        MochiWelcomeTiming.EXIT_FADE_MS);
            }
        }, MochiWelcomeTiming.WINK_HOLD_MS);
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

    /**
     * Compact home companion presence. This replaces the old promotional
     * promotional home tile with a real, rotating Mochi thought and invite bell.
     */
    private View buildMochiHomePresence() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(9), dp(9), dp(9));
        card.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 20, 1));

        FrameLayout mascotDisc = new FrameLayout(this);
        mascotDisc.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_surface), 30, 1));
        mascotDisc.setContentDescription("Open Mochi's Little World");
        mascotDisc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        mascotDisc.setClickable(true);
        mascotDisc.setFocusable(true);
        mascotDisc.setForeground(ArcadeComponents.ripple(this,
                ColorStateList.valueOf(0x22684A91), 30));
        ArcadeComponents.installPressMotion(mascotDisc, this);
        mascotDisc.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            preserveHomeOnNextResume = true;
            startActivity(new Intent(this, LittleWorldActivity.class));
        });
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER));

        ImageView sparkle = new ImageView(this);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(16), dp(16), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(-1);
        sparkleParams.topMargin = dp(-2);
        mascotDisc.addView(sparkle, sparkleParams);
        card.addView(mascotDisc, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(10);
        copyParams.rightMargin = dp(8);
        card.addView(copy, copyParams);

        MochiHomeContent.HomeLine homeLine = MochiHomeContent.nextLine(this);
        boolean homeCanSpeak = BuildConfig.MOCHI_CUTENESS_LAB
                && MochiVoicePlayer.hasClip(this, homeLine.id);
        boolean speakHome = MochiVoiceScheduler.shouldSpeakHome(this, homeLine.id, homeCanSpeak);
        TextView eyebrow = text(speakHome ? "MOCHI SAYS" : "MOCHI'S THOUGHT", 9, true,
                R.color.arcade_accent_secondary);
        eyebrow.setLetterSpacing(0.11f);
        copy.addView(eyebrow, matchWrap());

        TextView thought = text(homeLine.text,
                Math.round(14 * SettingsStore.textScale(this)), true, R.color.arcade_ink);
        thought.setMaxLines(2);
        thought.setEllipsize(android.text.TextUtils.TruncateAt.END);
        thought.setIncludeFontPadding(false);
        thought.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams thoughtParams = matchWrap();
        thoughtParams.topMargin = dp(5);
        copy.addView(thought, thoughtParams);
        if (speakHome) {
            card.postDelayed(() -> {
                if (!isFinishing() && card.isAttachedToWindow()) {
                    MochiVoicePlayer.play(this, homeLine.id,
                            SettingsStore.getVolume(this, SettingsStore.MOCHI_VOICE_VOLUME, 55), null);
                }
            }, 480L);
        }

        FrameLayout bell = buildMochiInviteBell();
        card.addView(bell, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return card;
    }

    private FrameLayout buildMochiInviteBell() {
        final FrameLayout bell = new FrameLayout(this);
        final ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bell.addView(icon, new FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER));

        Runnable refresh = () -> {
            boolean invited = MochiHomeContent.isInvitedToNextGame(this);
            icon.setImageResource(invited
                    ? R.drawable.ic_mochi_invite_bell_active
                    : R.drawable.ic_mochi_invite_bell);
            bell.setContentDescription(invited
                    ? "Mochi is invited to the next game. Tap to cancel."
                    : "Invite Mochi to the next game.");
            int fill = invited ? color(R.color.arcade_surface_selected)
                    : color(R.color.arcade_surface);
            int stroke = invited ? color(R.color.arcade_accent_primary)
                    : color(R.color.arcade_outline);
            bell.setBackground(ArcadeComponents.roundedSurface(this, fill, stroke,
                    15, invited ? 2 : 1));
        };
        bell.setForeground(ArcadeComponents.ripple(this,
                ColorStateList.valueOf(0x22684A91), 15));
        bell.setClickable(true);
        bell.setFocusable(true);
        bell.setDefaultFocusHighlightEnabled(false);
        bell.setOnFocusChangeListener((view, focused) -> {
            boolean invited = MochiHomeContent.isInvitedToNextGame(this);
            int fill = invited ? color(R.color.arcade_surface_selected)
                    : color(R.color.arcade_surface);
            int stroke = focused ? color(R.color.arcade_focus_ring)
                    : invited ? color(R.color.arcade_accent_primary)
                    : color(R.color.arcade_outline);
            view.setBackground(ArcadeComponents.roundedSurface(this, fill, stroke,
                    15, focused || invited ? 2 : 1));
        });
        ArcadeComponents.installPressMotion(bell, this);
        bell.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            MochiHomeContent.toggleNextGameInvitation(this);
            refresh.run();
        });
        refresh.run();
        return bell;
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

        TextView name = text("Mochi Hub", 28, true, R.color.arcade_ink);
        name.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        wordmark.addView(name, matchWrap());

        TextView tagline = text("A little world of games.", 12, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams taglineParams = matchWrap();
        taglineParams.topMargin = dp(2);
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
        int cardHeightDp = widthDp >= 600
                ? clamp((int) (cellWidthDp * 0.94f), 176, 220)
                : clamp((int) (cellWidthDp * 1.02f), 156, 192);
        int artworkDp = widthDp >= 600
                ? clamp((int) (cellWidthDp * 0.46f), 88, 112)
                : clamp((int) (cellWidthDp * 0.50f), 72, 92);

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


    private MochiGameSessionController sessionFor(MochiCompanionBrain.Game game) {
        if(activeMochiSession!=null&&activeMochiSession.game()==game)return activeMochiSession;
        MochiGameSessionController restored=MochiGameSessionController.restore(game,restoredMochiSessionState);
        restoredMochiSessionState=null;
        activeMochiSession=restored!=null?restored:MochiGameSessionController.begin(this,game);
        return activeMochiSession;
    }

    private MochiCompanionBrain.Game companionGameFor(ArcadeNavigator.GameId game) {
        if(game==null)return null;
        switch(game) {
            case GAME_4096:return MochiCompanionBrain.Game.NUMBER_GARDEN;
            case MAZE:return MochiCompanionBrain.Game.MAZE;
            case TETRIS:return MochiCompanionBrain.Game.TETRIS;
            case SNAKE:return MochiCompanionBrain.Game.SNAKE;
            case SUDOKU:return MochiCompanionBrain.Game.SUDOKU;
            case MINESWEEPER:return MochiCompanionBrain.Game.MINESWEEPER;
            default:return null;
        }
    }

    private View build4096GameScreen() {
        // Recreate the view on entry so text scaling and other Settings changes
        // are applied immediately, while retaining the exact in-memory board.
        String savedGame = game4096Screen != null
                ? game4096Screen.saveState() : restored4096State;
        game4096Screen = new Game4096Screen(this,
                () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.NUMBER_GARDEN));
        restored4096State = null;
        game4096Screen.onShown();
        return game4096Screen;
    }

    private View buildMazeGameScreen() {
        // Keep the exact puzzle in memory across route changes and restore the
        // serialized board after Activity recreation.
        String savedGame = mazeGameScreen != null
                ? mazeGameScreen.saveState() : restoredMazeState;
        mazeGameScreen = new MazeGameScreen(this,
                () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.MAZE));
        restoredMazeState = null;
        mazeGameScreen.onShown();
        return mazeGameScreen;
    }

    private View buildTetrisGameScreen() {
        String savedGame = tetrisGameScreen != null
                ? tetrisGameScreen.saveState() : restoredTetrisState;
        tetrisGameScreen = new TetrisGameScreen(this,
                () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.TETRIS));
        restoredTetrisState = null;
        tetrisGameScreen.onShown();
        return tetrisGameScreen;
    }

    private View buildSnakeGameScreen() {
        String savedGame = snakeGameScreen != null
                ? snakeGameScreen.saveState() : restoredSnakeState;
        snakeGameScreen = new SnakeGameScreen(this,
                () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.SNAKE));
        restoredSnakeState = null;
        snakeGameScreen.onShown();
        return snakeGameScreen;
    }

    private View buildSudokuGameScreen() {
        String savedGame = sudokuGameScreen != null
                ? sudokuGameScreen.saveState() : restoredSudokuState;
        sudokuGameScreen = new SudokuGameScreen(this, () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.SUDOKU));
        restoredSudokuState = null;
        sudokuGameScreen.onShown();
        return sudokuGameScreen;
    }

    private View buildMinesweeperGameScreen() {
        String savedGame = minesweeperGameScreen != null
                ? minesweeperGameScreen.saveState() : restoredMinesweeperState;
        minesweeperGameScreen = new MinesweeperGameScreen(this,
                () -> navigator.goBack(), savedGame,sessionFor(MochiCompanionBrain.Game.MINESWEEPER));
        restoredMinesweeperState = null;
        minesweeperGameScreen.onShown();
        return minesweeperGameScreen;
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
