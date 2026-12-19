package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

/** Complete native play surface for the 4x4 4096 merge game. */
public final class Game4096Screen extends ScrollView {
    private final Activity activity;
    private final Runnable onBack;
    private Game4096Engine engine;

    private LinearLayout page;
    private LinearLayout boardGrid;
    private FrameLayout boardFrame;
    private LinearLayout statusCard;
    private LinearLayout statusActions;
    private TextView scoreValue;
    private TextView bestValue;
    private TextView difficultyValue;
    private TextView undoButton;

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

    /** Refresh settings that may have changed while the game screen was off-screen. */
    public void onShown() {
        engine.setFourTileChancePercent(currentFourTileChance());
        updateGameUi(false);
        post(this::requestFocus);
    }

    /** Activity recreation state is independent from the optional persistent autosave. */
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
        page.addView(buildIntro(), topMargin(matchWrap(), 16));
        page.addView(buildScorePanel(), topMargin(matchWrap(), 16));

        int boardSizeDp = Math.min(pageWidthDp, 456);
        boardFrame = new FrameLayout(activity);
        boardFrame.setBackground(surface(Color.parseColor("#E5DCEC"),
                Color.parseColor("#D8CCDF"), 22, 1));
        boardFrame.setPadding(dp(8), dp(8), dp(8), dp(8));
        boardFrame.setContentDescription("4096 game board, four rows and four columns. Swipe or use the arrow controls.");
        boardFrame.setOnTouchListener(swipeListener);
        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                dp(boardSizeDp), dp(boardSizeDp));
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        boardParams.topMargin = dp(18);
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
        statusParams.topMargin = dp(14);
        page.addView(statusCard, statusParams);

        page.addView(buildActions(), topMargin(matchWrap(), 14));

        TextView moveLabel = text("Move the tiles", 13, true, R.color.arcade_ink_muted);
        moveLabel.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams moveLabelParams = matchWrap();
        moveLabelParams.topMargin = dp(18);
        page.addView(moveLabel, moveLabelParams);
        page.addView(buildDirectionControls(), topMargin(matchWrap(), 8));

        TextView hint = text("Swipe anywhere on the board, tap an arrow, or use the keyboard arrow keys. Equal tiles merge into one; a tile cannot merge twice in one move.",
                12, false, R.color.arcade_ink_muted);
        hint.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hintParams = matchWrap();
        hintParams.topMargin = dp(12);
        page.addView(hint, hintParams);

        TextView targetNote = text("The target is 4096. Your best score stays on this device.",
                12, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams targetParams = matchWrap();
        targetParams.topMargin = dp(8);
        page.addView(targetNote, targetParams);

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

        TextView back = actionSurface("‹", true);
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

        TextView title = text("4096", 24, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        titleStack.addView(title, matchWrap());
        TextView subtitle = text("A little number-merging challenge", 12, false,
                R.color.arcade_ink_muted);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(2);
        titleStack.addView(subtitle, subtitleParams);
        return toolbar;
    }

    private View buildIntro() {
        LinearLayout intro = new LinearLayout(activity);
        intro.setOrientation(LinearLayout.VERTICAL);

        TextView eyebrow = text("THE 4096 CHALLENGE", 10, true,
                R.color.arcade_accent_secondary);
        eyebrow.setLetterSpacing(0.14f);
        intro.addView(eyebrow, matchWrap());

        TextView heading = text("Slide. Merge. Grow.", 22, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(5);
        intro.addView(heading, headingParams);

        TextView description = text("Join matching numbers and make room for the next move.",
                13, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams descriptionParams = matchWrap();
        descriptionParams.topMargin = dp(4);
        intro.addView(description, descriptionParams);

        difficultyValue = text(currentDifficulty() + " mode", 11, true,
                R.color.arcade_accent_primary);
        LinearLayout.LayoutParams difficultyParams = matchWrap();
        difficultyParams.topMargin = dp(8);
        intro.addView(difficultyValue, difficultyParams);
        return intro;
    }

    private View buildScorePanel() {
        LinearLayout scores = new LinearLayout(activity);
        scores.setOrientation(LinearLayout.HORIZONTAL);

        scores.addView(buildScoreCard("SCORE", true), new LinearLayout.LayoutParams(
                0, dp(76), 1f));
        View gap = new View(activity);
        scores.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
        scores.addView(buildScoreCard("BEST", false), new LinearLayout.LayoutParams(
                0, dp(76), 1f));
        return scores;
    }

    private View buildScoreCard(String label, boolean currentScore) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(9), dp(14), dp(9));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 16, 1));

        TextView eyebrow = text(label, 10, true, R.color.arcade_ink_muted);
        eyebrow.setLetterSpacing(0.12f);
        card.addView(eyebrow, matchWrap());

        TextView value = text("0", 22, true, R.color.arcade_ink);
        value.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams valueParams = matchWrap();
        valueParams.topMargin = dp(3);
        card.addView(value, valueParams);
        if (currentScore) scoreValue = value;
        else bestValue = value;
        return card;
    }

    private View buildActions() {
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        undoButton = actionSurface("Undo", false);
        undoButton.setContentDescription("Undo the last move");
        actions.addView(undoButton, new LinearLayout.LayoutParams(0, dp(52), 1f));
        undoButton.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            if (engine.undo()) {
                persistAndRefresh(false);
            }
        });

        TextView newGame = actionSurface("New game", true);
        LinearLayout.LayoutParams newParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        newParams.leftMargin = dp(10);
        actions.addView(newGame, newParams);
        newGame.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            confirmNewGame();
        });
        return actions;
    }

    private View buildDirectionControls() {
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        addDirectionButton(controls, "↑", "Move up", Game4096Engine.Direction.UP, 0);
        addDirectionButton(controls, "←", "Move left", Game4096Engine.Direction.LEFT, 6);
        addDirectionButton(controls, "↓", "Move down", Game4096Engine.Direction.DOWN, 6);
        addDirectionButton(controls, "→", "Move right", Game4096Engine.Direction.RIGHT, 6);
        return controls;
    }

    private void addDirectionButton(LinearLayout row, String glyph, String description,
                                    Game4096Engine.Direction direction, int leftMargin) {
        TextView button = actionSurface(glyph, false);
        button.setTextSize(22);
        button.setContentDescription(description);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(52), 1f);
        if (leftMargin > 0) params.leftMargin = dp(leftMargin);
        row.addView(button, params);
        button.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            performMove(direction);
        });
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
                        tileTextSize(value), true, 0);
                tile.setTextColor(tileTextColor(value));
                tile.setGravity(Gravity.CENTER);
                tile.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
                tile.setMinHeight(dp(48));
                tile.setBackground(surface(tileBackground(value),
                        value == 0L ? Color.parseColor("#DDD4E4") : Color.TRANSPARENT,
                        12, value == 0L ? 1 : 0));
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
                    tile.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(110).start();
                }
            }
        }
    }

    private void updateGameUi(boolean animate) {
        difficultyValue.setText(currentDifficulty() + " mode");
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
            addStatusMessage("You reached 4096!", "That is the target tile. Take a victory lap or keep playing.");
            TextView keepPlaying = actionSurface("Keep playing", true);
            LinearLayout.LayoutParams params = topMargin(matchWrap(), 10);
            statusCard.addView(keepPlaying, params);
            keepPlaying.setOnClickListener(view -> {
                SettingsStore.performTapHaptic(view);
                if (engine.continueAfterWin()) persistAndRefresh(false);
            });
            statusCard.setVisibility(View.VISIBLE);
        } else if (engine.isGameOver()) {
            addStatusMessage("No moves left", "There are no empty spaces or matching neighbours. Start a fresh board and try another route.");
            TextView restart = actionSurface("Start a new game", true);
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
        if (!engine.move(direction)) return false;
        SettingsStore.performTapHaptic(boardFrame);
        persistAndRefresh(true);
        return true;
    }

    private void persistAndRefresh(boolean animate) {
        Game4096Store.saveProgress(activity, engine);
        updateGameUi(animate);
    }

    private void confirmNewGame() {
        new AlertDialog.Builder(activity)
                .setTitle("Start a new board?")
                .setMessage("Your current board will be replaced. Your best score will stay.")
                .setNegativeButton("Keep playing", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("New game", (dialog, which) -> startNewGame())
                .show();
    }

    private void startNewGame() {
        engine.setFourTileChancePercent(currentFourTileChance());
        engine.newGame();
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
        view.setTextColor(colourResource == 0 ? color(R.color.arcade_ink) : color(colourResource));
        view.setTypeface(bold
                ? Typeface.create("sans-serif-medium", Typeface.BOLD)
                : Typeface.create("sans-serif", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        return view;
    }

    private int tileTextSize(long value) {
        if (value >= 1024L) return 16;
        if (value >= 128L) return 19;
        if (value >= 16L) return 22;
        return 27;
    }

    private int tileBackground(long value) {
        if (value == 0L) return Color.parseColor("#F0EAF3");
        if (value <= 4L) return Color.parseColor("#F8F3FB");
        if (value <= 16L) return Color.parseColor("#E8DFF3");
        if (value <= 64L) return Color.parseColor("#F4DFE8");
        if (value <= 256L) return Color.parseColor("#F3E5C9");
        if (value <= 1024L) return Color.parseColor("#DDECE1");
        if (value <= 2048L) return Color.parseColor("#D6E9E8");
        return color(R.color.arcade_accent_primary);
    }

    private int tileTextColor(long value) {
        if (value >= 4096L) return color(R.color.arcade_on_accent);
        if (value >= 128L) return Color.parseColor("#4A3B4D");
        return color(R.color.arcade_ink);
    }

    private GradientDrawable surface(int fill, int stroke, int radiusDp, int strokeWidthDp) {
        return ArcadeComponents.roundedSurface(activity, fill, stroke, radiusDp, strokeWidthDp);
    }

    private int color(int resource) {
        return activity.getResources().getColor(resource, activity.getTheme());
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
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
