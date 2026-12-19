package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

/**
 * Character-led native play surface for the 4x4 4096 merge game.
 * Rules and saved state remain in Game4096Engine and Game4096Store.
 */
public final class Game4096Screen extends ScrollView {
    private final Activity activity;
    private final Runnable onBack;
    private Game4096Engine engine;

    private LinearLayout page;
    private LinearLayout boardGrid;
    private FrameLayout boardFrame;
    private LinearLayout statusCard;
    private TextView scoreValue;
    private TextView bestValue;
    private TextView difficultyValue;
    private TextView undoButton;
    private TextView companionMessage;
    private ImageView companionMascot;
    private Runnable restoreMochiEyes;

    private float touchStartX;
    private float touchStartY;
    private final View.OnTouchListener swipeListener = this::handleSwipe;

    public Game4096Screen(Activity activity, Runnable onBack, String restoredState) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;

        int chance = currentFourTileChance();
        if (restoredState != null && !restoredState.isEmpty()) {
            try {
                engine = Game4096Engine.restore(restoredState, new Random(), chance);
            } catch (IllegalArgumentException ignored) {
                engine = null;
            }
        }
        if (engine == null) {
            engine = Game4096Store.loadSavedGame(activity, new Random(), chance);
        }
        if (engine == null) engine = new Game4096Engine(new Random(), chance);
        Game4096Store.saveProgress(activity, engine);

        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
        buildScreen();
        updateGameUi(false);
    }

    /** Refresh preferences on every entry without discarding the current board. */
    public void onShown() {
        engine.setFourTileChancePercent(currentFourTileChance());
        updateGameUi(false);
        post(this::requestFocus);
    }

    /** Activity recreation state is independent from optional persistent autosave. */
    public String saveState() {
        return engine.serialize();
    }

    private void buildScreen() {
        int screenWidthDp = activity.getResources().getConfiguration().screenWidthDp;
        int insetDp = screenWidthDp < 600 ? 18 : screenWidthDp < 840 ? 24 : 32;
        int pageWidthDp = Math.max(280, Math.min(screenWidthDp - insetDp * 2, 620));

        page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, dp(16), 0, dp(32));
        ScrollView.LayoutParams pageParams = new ScrollView.LayoutParams(
                dp(pageWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        pageParams.gravity = Gravity.CENTER_HORIZONTAL;
        addView(page, pageParams);

        page.addView(buildToolbar(), matchWrap());
        page.addView(buildCompanionCard(), topMargin(matchWrap(), 14));
        page.addView(buildScorePanel(), topMargin(matchWrap(), 14));
        page.addView(buildBoardHeading(), topMargin(matchWrap(), 18));

        int boardSizeDp = Math.min(pageWidthDp, 456);
        boardFrame = new FrameLayout(activity);
        boardFrame.setBackground(surface(color(R.color.game4096_board),
                color(R.color.game4096_cell_outline), 24, 1));
        boardFrame.setElevation(dp(2));
        boardFrame.setPadding(dp(8), dp(8), dp(8), dp(8));
        boardFrame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        boardFrame.setOnTouchListener(swipeListener);
        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                dp(boardSizeDp), dp(boardSizeDp));
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        boardParams.topMargin = dp(10);
        page.addView(boardFrame, boardParams);

        boardGrid = new LinearLayout(activity);
        boardGrid.setOrientation(LinearLayout.VERTICAL);
        boardFrame.addView(boardGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        statusCard = new LinearLayout(activity);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        statusCard.setBackground(surface(color(R.color.arcade_surface_selected),
                color(R.color.arcade_outline), 18, 1));
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(12);
        page.addView(statusCard, statusParams);

        page.addView(buildActions(), topMargin(matchWrap(), 14));
        page.addView(buildMovementPanel(), topMargin(matchWrap(), 12));

        TextView footer = text(
                "Swipe in any direction to slide. Matching neighbours merge; each tile can merge only once per move.",
                12, false, R.color.arcade_ink_muted);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams footerParams = matchWrap();
        footerParams.topMargin = dp(12);
        footerParams.leftMargin = dp(4);
        footerParams.rightMargin = dp(4);
        page.addView(footer, footerParams);

        setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_A:
                    return performMove(Game4096Engine.Direction.LEFT);
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_D:
                    return performMove(Game4096Engine.Direction.RIGHT);
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_W:
                    return performMove(Game4096Engine.Direction.UP);
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_S:
                    return performMove(Game4096Engine.Direction.DOWN);
                default:
                    return false;
            }
        });
    }

    private View buildToolbar() {
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = actionSurface("‹", false);
        back.setTextSize(30);
        back.setContentDescription("Back to arcade");
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        back.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            onBack.run();
        });

        LinearLayout titleStack = new LinearLayout(activity);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(12);
        toolbar.addView(titleStack, titleParams);

        TextView eyebrow = text("MOCHI'S ARCADE", 10, true, R.color.arcade_accent_secondary);
        eyebrow.setLetterSpacing(0.12f);
        titleStack.addView(eyebrow, matchWrap());

        TextView title = text("4096", 25, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams titleTextParams = matchWrap();
        titleTextParams.topMargin = dp(2);
        titleStack.addView(title, titleTextParams);

        TextView target = text("TARGET  ·  4096", 10, true, R.color.arcade_tile_4096_foreground);
        target.setGravity(Gravity.CENTER);
        target.setPadding(dp(10), dp(8), dp(10), dp(8));
        target.setBackground(surface(color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_outline), 14, 1));
        target.setContentDescription("Target tile is 4096");
        toolbar.addView(target, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        return toolbar;
    }

    /** Mochi becomes the on-screen guide rather than a decorative title image. */
    private View buildCompanionCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(surface(color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_outline), 22, 1));

        FrameLayout mascotDisc = new FrameLayout(activity);
        mascotDisc.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 40, 1));
        LinearLayout.LayoutParams mascotParams = new LinearLayout.LayoutParams(dp(76), dp(76));
        card.addView(mascotDisc, mascotParams);

        companionMascot = new ImageView(activity);
        companionMascot.setImageResource(R.drawable.ic_mochi_mascot);
        companionMascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        companionMascot.setContentDescription("Mochi, your 4096 game companion");
        mascotDisc.addView(companionMascot, new FrameLayout.LayoutParams(
                dp(68), dp(68), Gravity.CENTER));

        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(13);
        card.addView(copy, copyParams);

        TextView heading = text("MOCHI'S NUMBER GARDEN", 10, true,
                R.color.arcade_accent_secondary);
        heading.setLetterSpacing(0.10f);
        copy.addView(heading, matchWrap());

        TextView title = text("Let's build something big.", 17, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(4);
        copy.addView(title, titleParams);

        companionMessage = text("Find a pair. I'll cheer you on!", 12, false,
                R.color.arcade_tile_4096_foreground);
        companionMessage.setLineSpacing(dp(2), 1f);
        companionMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams messageParams = matchWrap();
        messageParams.topMargin = dp(4);
        copy.addView(companionMessage, messageParams);

        difficultyValue = text(currentDifficulty().toUpperCase(Locale.ROOT)
                + "  ·  " + currentFourTileChance() + "% FOURS", 9, true,
                R.color.arcade_ink_muted);
        difficultyValue.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams difficultyParams = matchWrap();
        difficultyParams.topMargin = dp(7);
        copy.addView(difficultyValue, difficultyParams);
        return card;
    }

    private View buildScorePanel() {
        LinearLayout scores = new LinearLayout(activity);
        scores.setOrientation(LinearLayout.HORIZONTAL);
        scores.setGravity(Gravity.CENTER_VERTICAL);
        scores.setPadding(dp(16), dp(12), dp(16), dp(12));
        scores.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 18, 1));

        LinearLayout current = new LinearLayout(activity);
        current.setOrientation(LinearLayout.VERTICAL);
        current.setGravity(Gravity.CENTER_VERTICAL);
        scores.addView(current, new LinearLayout.LayoutParams(0, dp(66), 1f));

        TextView currentLabel = text("YOUR SCORE", 10, true,
                R.color.arcade_accent_primary);
        currentLabel.setLetterSpacing(0.10f);
        current.addView(currentLabel, matchWrap());

        scoreValue = text("0", 28, true, R.color.arcade_ink);
        scoreValue.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        scoreValue.setFontFeatureSettings("tnum");
        scoreValue.setSingleLine(true);
        LinearLayout.LayoutParams scoreParams = matchWrap();
        scoreParams.topMargin = dp(3);
        current.addView(scoreValue, scoreParams);

        View divider = new View(activity);
        divider.setBackgroundColor(color(R.color.arcade_outline));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(1), dp(44));
        dividerParams.leftMargin = dp(12);
        dividerParams.rightMargin = dp(12);
        scores.addView(divider, dividerParams);

        LinearLayout best = new LinearLayout(activity);
        best.setOrientation(LinearLayout.VERTICAL);
        best.setGravity(Gravity.CENTER_VERTICAL);
        scores.addView(best, new LinearLayout.LayoutParams(0, dp(66), 1f));

        TextView bestLabel = text("PERSONAL BEST", 10, true,
                R.color.arcade_ink_muted);
        bestLabel.setLetterSpacing(0.08f);
        best.addView(bestLabel, matchWrap());

        bestValue = text("0", 24, true, R.color.arcade_accent_secondary);
        bestValue.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        bestValue.setFontFeatureSettings("tnum");
        bestValue.setSingleLine(true);
        LinearLayout.LayoutParams bestParams = matchWrap();
        bestParams.topMargin = dp(4);
        best.addView(bestValue, bestParams);
        return scores;
    }

    private View buildBoardHeading() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = text("THE BOARD", 11, true, R.color.arcade_ink);
        title.setLetterSpacing(0.10f);
        row.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView target = text("4 × 4  ·  16 SPACES", 10, true,
                R.color.arcade_ink_muted);
        target.setLetterSpacing(0.04f);
        row.addView(target, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View buildActions() {
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        undoButton = actionSurface("Undo last move", false);
        undoButton.setTextSize(14);
        undoButton.setContentDescription("Undo the last move");
        actions.addView(undoButton, new LinearLayout.LayoutParams(0, dp(52), 1f));
        undoButton.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            if (engine.undo()) {
                showCompanionReaction("One step back. No judgement from me.", false);
                persistAndRefresh(false);
            }
        });

        TextView newGame = actionSurface("New board", true);
        newGame.setTextSize(14);
        LinearLayout.LayoutParams newParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        newParams.leftMargin = dp(10);
        actions.addView(newGame, newParams);
        newGame.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            confirmNewGame();
        });
        return actions;
    }

    private View buildMovementPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(surface(color(R.color.arcade_surface_subtle),
                color(R.color.arcade_outline), 20, 1));

        LinearLayout intro = new LinearLayout(activity);
        intro.setOrientation(LinearLayout.HORIZONTAL);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(intro, matchWrap());

        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);
        intro.addView(copy, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView label = text("MAKE A MOVE", 10, true, R.color.arcade_accent_secondary);
        label.setLetterSpacing(0.10f);
        copy.addView(label, matchWrap());

        TextView instruction = text("Swipe the board or tap the pad.", 12, false,
                R.color.arcade_ink_muted);
        LinearLayout.LayoutParams instructionParams = matchWrap();
        instructionParams.topMargin = dp(3);
        copy.addView(instruction, instructionParams);

        TextView keyHint = text("ARROWS  ·  WASD", 9, true, R.color.arcade_ink_muted);
        keyHint.setLetterSpacing(0.05f);
        keyHint.setGravity(Gravity.CENTER);
        keyHint.setPadding(dp(8), dp(7), dp(8), dp(7));
        keyHint.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 12, 1));
        intro.addView(keyHint);

        GridLayout pad = new GridLayout(activity);
        pad.setColumnCount(3);
        pad.setRowCount(3);
        LinearLayout.LayoutParams padParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        padParams.gravity = Gravity.CENTER_HORIZONTAL;
        padParams.topMargin = dp(8);
        panel.addView(pad, padParams);

        addPadButton(pad, 0, 1, "↑", "Move up", Game4096Engine.Direction.UP);
        addPadButton(pad, 1, 0, "←", "Move left", Game4096Engine.Direction.LEFT);
        addPadCenter(pad);
        addPadButton(pad, 1, 2, "→", "Move right", Game4096Engine.Direction.RIGHT);
        addPadButton(pad, 2, 1, "↓", "Move down", Game4096Engine.Direction.DOWN);
        return panel;
    }

    private void addPadButton(GridLayout pad, int row, int column, String glyph,
                              String description, Game4096Engine.Direction direction) {
        TextView button = actionSurface(glyph, false);
        button.setTextSize(22);
        button.setContentDescription(description);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row), GridLayout.spec(column));
        params.width = dp(48);
        params.height = dp(48);
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        pad.addView(button, params);
        button.setOnClickListener(view -> performMove(direction));
    }

    private void addPadCenter(GridLayout pad) {
        FrameLayout center = new FrameLayout(activity);
        center.setBackground(surface(color(R.color.arcade_tile_4096_background),
                color(R.color.arcade_outline), 16, 1));
        ImageView sparkle = new ImageView(activity);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        center.addView(sparkle, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(1), GridLayout.spec(1));
        params.width = dp(48);
        params.height = dp(48);
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        pad.addView(center, params);
        center.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void renderBoard(boolean animate) {
        boardGrid.removeAllViews();
        for (int row = 0; row < Game4096Engine.SIZE; row++) {
            LinearLayout tileRow = new LinearLayout(activity);
            tileRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            if (row > 0) rowParams.topMargin = dp(6);
            boardGrid.addView(tileRow, rowParams);

            for (int column = 0; column < Game4096Engine.SIZE; column++) {
                long value = engine.tileAt(row, column);
                TextView tile = text(value == 0L ? "" : NumberFormat.getIntegerInstance(
                        Locale.getDefault()).format(value),
                        tileTextSize(value), true, R.color.arcade_ink);
                tile.setTextColor(color(tileTextColorResource(value)));
                tile.setGravity(Gravity.CENTER);
                tile.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
                tile.setFontFeatureSettings("tnum");
                tile.setMinHeight(dp(48));
                tile.setBackground(surface(color(tileBackgroundResource(value)),
                        color(R.color.game4096_cell_outline), 12, 1));
                tile.setElevation(value == 0L ? 0f : dp(2));
                tile.setContentDescription("Row " + (row + 1) + ", column " + (column + 1)
                        + (value == 0L ? ", empty" : ", " + value));
                tile.setFocusable(false);
                tile.setOnTouchListener(swipeListener);

                LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (column > 0) tileParams.leftMargin = dp(6);
                tileRow.addView(tile, tileParams);

                if (animate && value > 0L && animationsEnabled()) {
                    tile.setAlpha(0f);
                    tile.setScaleX(0.90f);
                    tile.setScaleY(0.90f);
                    tile.animate().alpha(1f).scaleX(1f).scaleY(1f)
                            .setDuration(150).start();
                }
            }
        }
    }

    private void updateGameUi(boolean animate) {
        difficultyValue.setText(currentDifficulty().toUpperCase(Locale.ROOT)
                + "  ·  " + currentFourTileChance() + "% FOURS");
        scoreValue.setText(NumberFormat.getIntegerInstance(Locale.getDefault())
                .format(engine.score()));
        bestValue.setText(NumberFormat.getIntegerInstance(Locale.getDefault())
                .format(Game4096Store.bestScore(activity)));
        undoButton.setEnabled(engine.canUndo());
        undoButton.setAlpha(engine.canUndo() ? 1f : 0.48f);
        renderBoard(animate);
        renderStatus();
    }

    private void renderStatus() {
        statusCard.removeAllViews();
        if (engine.hasWon() && !engine.isKeepingPlaying()) {
            addStatusMessage("You reached 4096!", "Mochi is doing a tiny victory dance. Keep climbing or head home.");
            TextView keepPlaying = actionSurface("Keep playing", true);
            LinearLayout.LayoutParams params = topMargin(matchWrap(), 10);
            statusCard.addView(keepPlaying, params);
            keepPlaying.setOnClickListener(view -> {
                SettingsStore.performTapHaptic(view);
                if (engine.continueAfterWin()) {
                    showCompanionReaction("Beyond 4096? You're fearless. Let's go!", true);
                    persistAndRefresh(false);
                }
            });
            statusCard.setVisibility(View.VISIBLE);
        } else if (engine.isGameOver()) {
            addStatusMessage("No moves left", "Mochi says a fresh board is a fresh chance.");
            TextView restart = actionSurface("Start a new board", true);
            LinearLayout.LayoutParams params = topMargin(matchWrap(), 10);
            statusCard.addView(restart, params);
            restart.setOnClickListener(view -> {
                SettingsStore.performTapHaptic(view);
                startNewGame();
            });
            statusCard.setVisibility(View.VISIBLE);
        } else {
            statusCard.setVisibility(View.GONE);
        }
    }

    private void addStatusMessage(String heading, String description) {
        TextView title = text(heading, 16, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        statusCard.addView(title, matchWrap());
        TextView detail = text(description, 13, false, R.color.arcade_ink_muted);
        detail.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams detailParams = topMargin(matchWrap(), 5);
        statusCard.addView(detail, detailParams);
    }

    private boolean performMove(Game4096Engine.Direction direction) {
        long scoreBefore = engine.score();
        if (!engine.move(direction)) {
            if (engine.isGameOver()) {
                showCompanionReaction("We're out of moves. One more try?", false);
                renderStatus();
            } else {
                showCompanionReaction("That lane is full. Try another direction!", false);
            }
            return false;
        }

        SettingsStore.performTapHaptic(boardFrame);
        long gained = engine.score() - scoreBefore;
        if (gained >= 512L) {
            showCompanionReaction("MEGA MERGE! +" + NumberFormat.getIntegerInstance(
                    Locale.getDefault()).format(gained) + " points!", true);
        } else if (gained >= 32L) {
            showCompanionReaction("Ooh, a lovely merge! +" + NumberFormat.getIntegerInstance(
                    Locale.getDefault()).format(gained) + ".", false);
        } else if (gained > 0L) {
            showCompanionReaction("Nice merge! +" + NumberFormat.getIntegerInstance(
                    Locale.getDefault()).format(gained) + ".", false);
        } else {
            showCompanionReaction("Good shuffle. Let's make room for more!", false);
        }
        persistAndRefresh(true);
        return true;
    }

    private void showCompanionReaction(String message, boolean wink) {
        companionMessage.setText(message);
        if (restoreMochiEyes != null) companionMascot.removeCallbacks(restoreMochiEyes);
        companionMascot.setImageResource(wink && animationsEnabled()
                ? R.drawable.ic_mochi_wink : R.drawable.ic_mochi_mascot);
        if (wink && animationsEnabled()) {
            restoreMochiEyes = () -> companionMascot.setImageResource(R.drawable.ic_mochi_mascot);
            companionMascot.postDelayed(restoreMochiEyes, 720L);
        }
    }

    private void persistAndRefresh(boolean animate) {
        Game4096Store.saveProgress(activity, engine);
        if (animate && animationsEnabled()) {
            scoreValue.animate().scaleX(1.05f).scaleY(1.05f).setDuration(90L)
                    .withEndAction(() -> scoreValue.animate().scaleX(1f).scaleY(1f)
                            .setDuration(120L).start()).start();
        }
        updateGameUi(animate);
    }

    private void confirmNewGame() {
        new AlertDialog.Builder(activity)
                .setTitle("Start a new board?")
                .setMessage("Your current board will be replaced. Your personal best will stay.")
                .setNegativeButton("Keep playing", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("New board", (dialog, which) -> startNewGame())
                .show();
    }

    private void startNewGame() {
        engine.setFourTileChancePercent(currentFourTileChance());
        engine.newGame();
        showCompanionReaction("Fresh tiles! Let's grow something brilliant.", false);
        persistAndRefresh(false);
    }

    private String currentDifficulty() {
        String key = SettingsStore.gameKey("4096", "difficulty");
        String saved = SettingsStore.getChoice(activity, key, "Classic");
        return SettingsStore.normalizeChoice(
                SettingsCatalog.difficultyChoices("4096"), saved, "Classic");
    }

    private int currentFourTileChance() {
        return Game4096Engine.fourTileChanceForDifficulty(currentDifficulty());
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("4096", "animations"), true);
    }

    private boolean handleSwipe(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = event.getX();
                touchStartY = event.getY();
                return true;
            case MotionEvent.ACTION_UP:
                float deltaX = event.getX() - touchStartX;
                float deltaY = event.getY() - touchStartY;
                float threshold = dp(26);
                if (Math.max(Math.abs(deltaX), Math.abs(deltaY)) < threshold) return true;
                if (Math.abs(deltaX) > Math.abs(deltaY)) {
                    performMove(deltaX < 0
                            ? Game4096Engine.Direction.LEFT : Game4096Engine.Direction.RIGHT);
                } else {
                    performMove(deltaY < 0
                            ? Game4096Engine.Direction.UP : Game4096Engine.Direction.DOWN);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return true;
        }
    }

    private TextView actionSurface(String label, boolean primary) {
        TextView button = text(label, 15, true, primary
                ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setClickable(true);
        int fill = primary
                ? color(R.color.arcade_accent_primary) : color(R.color.arcade_surface);
        int outline = primary
                ? color(R.color.arcade_accent_primary) : color(R.color.arcade_outline);
        button.setBackground(surface(fill, outline, 14, 1));
        button.setForeground(ArcadeComponents.ripple(activity,
                ColorStateList.valueOf(primary ? 0x33FFFFFF : 0x22684A91), 14));
        button.setOnFocusChangeListener((view, focused) -> view.setBackground(surface(
                fill, focused ? color(R.color.arcade_focus_ring) : outline,
                14, focused ? 2 : 1)));
        return button;
    }

    private TextView text(String value, float sizeSp, boolean bold, int colourResource) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(sizeSp * SettingsStore.textScale(activity));
        view.setTextColor(color(colourResource));
        view.setTypeface(bold
                ? Typeface.create("sans-serif-medium", Typeface.BOLD)
                : Typeface.create("sans-serif", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        return view;
    }

    private int tileTextSize(long value) {
        if (value >= 16384L) return 14;
        if (value >= 1024L) return 17;
        if (value >= 128L) return 20;
        if (value >= 16L) return 23;
        return 28;
    }

    private int tileBackgroundResource(long value) {
        if (value <= 0L) return R.color.game4096_cell_empty;
        if (value <= 2L) return R.color.game4096_cell_2;
        if (value <= 4L) return R.color.game4096_cell_4;
        if (value <= 8L) return R.color.game4096_cell_8;
        if (value <= 16L) return R.color.game4096_cell_16;
        if (value <= 32L) return R.color.game4096_cell_32;
        if (value <= 64L) return R.color.game4096_cell_64;
        if (value <= 128L) return R.color.game4096_cell_128;
        if (value <= 256L) return R.color.game4096_cell_256;
        if (value <= 512L) return R.color.game4096_cell_512;
        if (value <= 1024L) return R.color.game4096_cell_1024;
        if (value <= 2048L) return R.color.game4096_cell_2048;
        return R.color.game4096_cell_4096;
    }

    private int tileTextColorResource(long value) {
        return value >= 4096L ? R.color.arcade_on_accent : R.color.arcade_ink;
    }

    private GradientDrawable surface(int fill, int stroke, int radiusDp, int strokeWidthDp) {
        return ArcadeComponents.roundedSurface(activity, fill, stroke, radiusDp, strokeWidthDp);
    }

    private int color(int resource) {
        return activity.getResources().getColor(resource, activity.getTheme());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams topMargin(LinearLayout.LayoutParams params, int marginDp) {
        params.topMargin = dp(marginDp);
        return params;
    }
}
