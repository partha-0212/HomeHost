package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

/** Native, touch-first Tetris play surface. Rules and records live outside the View. */
public final class TetrisGameScreen extends ScrollView {
    private static final int ACTION_LEFT = 0x00F40801;
    private static final int ACTION_RIGHT = 0x00F40802;
    private static final int ACTION_ROTATE_CW = 0x00F40803;
    private static final int ACTION_ROTATE_CCW = 0x00F40804;
    private static final int ACTION_SOFT_DROP = 0x00F40805;
    private static final int ACTION_HARD_DROP = 0x00F40806;
    private static final int ACTION_HOLD = 0x00F40807;
    private static final long STACK_WARNING_HEIGHT = 15L;

    private final Activity activity;
    private final Runnable onBack;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable gravityTick = this::runGravityTick;

    private TetrisEngine engine;
    private LinearLayout page;
    private BoardView boardView;
    private MiniPieceView holdPreview;
    private MiniPieceView[] nextPreviews;
    private TextView scoreValue;
    private TextView bestValue;
    private TextView linesValue;
    private TextView levelValue;
    private TextView statusValue;
    private TextView pauseButton;
    private TextView holdButton;
    private MochiCompanionView companion;
    private final MochiGameSessionController gameSession;

    private float touchStartX;
    private float touchStartY;
    private boolean tickScheduled;
    private boolean shuttingDown;

    public TetrisGameScreen(Activity activity, Runnable onBack, String restoredState, MochiGameSessionController gameSession) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;
        this.gameSession = gameSession;
        engine = restoreState(restoredState);
        if (engine == null) engine = TetrisStore.loadSavedGame(activity);
        if (engine == null) engine = new TetrisEngine(currentDifficulty(), new Random().nextLong());

        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
        buildScreen();
        refreshUi();
    }

    /** Called whenever the Tetris route becomes visible. */
    public void onShown() {
        refreshUi();
        if (companion != null) {
            companion.start(engine.isGameOver()
                    ? MochiCompanionBrain.Event.GAME_OVER
                    : MochiCompanionBrain.Event.GAME_START);
        }
        if (engine.isPaused() || engine.isGameOver()) {
            MochiAudioController.stopMusic(activity);
        } else {
            scheduleGravity();
        }
        post(this::requestFocus);
    }

    /** Saved-instance state is retained even when optional autosave is disabled. */
    public String saveState() {
        return engine == null ? null : engine.serialize();
    }

    public boolean isPaused() {
        return engine == null || engine.isPaused() || engine.isGameOver();
    }

    /** Activity backgrounding must stop the gravity loop and pause the game. */
    public void pauseForLifecycle() {
        pauseForRouteChange();
    }

    /** Leaving the Tetris route pauses and preserves the exact falling piece. */
    public void pauseForRouteChange() {
        if (engine == null || engine.isGameOver()) {
            stopGravity();
            return;
        }
        engine.pause();
        stopGravity();
        refreshUi();
        MochiAudioController.stopMusic(activity);
    }

    /** Removes the pending timer before the Activity releases this screen. */
    public void shutdown() {
        shuttingDown = true;
        stopGravity();
    }

    private TetrisEngine restoreState(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return TetrisEngine.restore(encoded);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void buildScreen() {
        int screenWidthDp = activity.getResources().getConfiguration().screenWidthDp;
        int insetDp = screenWidthDp < 600 ? 18 : screenWidthDp < 840 ? 24 : 32;
        int pageWidthDp = Math.max(280, Math.min(screenWidthDp - insetDp * 2, 620));
        int boardWidthDp = Math.min(pageWidthDp, 340);

        page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, dp(16), 0, dp(32));
        ScrollView.LayoutParams pageParams = new ScrollView.LayoutParams(
                dp(pageWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
        pageParams.gravity = Gravity.CENTER_HORIZONTAL;
        addView(page, pageParams);

        page.addView(buildToolbar(), matchWrap());
        page.addView(buildHeading(), topMargin(matchWrap(), 16));
        page.addView(buildScorePanel(), topMargin(matchWrap(), 12));
        page.addView(buildBoardHeading(), topMargin(matchWrap(), 16));

        FrameLayout boardFrame = new FrameLayout(activity);
        boardFrame.setBackground(surface(color(R.color.tetris_board_background),
                color(R.color.tetris_board_outline), 20, 1));
        boardFrame.setPadding(dp(7), dp(7), dp(7), dp(7));
        boardFrame.setElevation(dp(2));
        boardView = new BoardView();
        boardView.setEngine(engine);
        boardView.setContentDescription(buildBoardDescription());
        boardView.setFocusable(true);
        boardView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        boardFrame.addView(boardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        boardView.setOnTouchListener(this::handleBoardTouch);

        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                dp(boardWidthDp), dp(boardWidthDp * 2));
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        boardParams.topMargin = dp(8);
        page.addView(boardFrame, boardParams);

        page.addView(buildPreviews(), topMargin(matchWrap(), 10));
        companion = new MochiCompanionView(activity, MochiCompanionBrain.Game.TETRIS,
                boardWidthDp, MochiCompanionView.Placement.LOWER_DOCK, animationsEnabled(), gameSession);
        LinearLayout.LayoutParams companionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        companionParams.topMargin = dp(4);
        companionParams.gravity = Gravity.END;
        page.addView(companion, companionParams);

        page.addView(buildStatusCard(), topMargin(matchWrap(), 10));
        page.addView(buildControls(), topMargin(matchWrap(), 12));
        page.addView(buildActions(), topMargin(matchWrap(), 12));

        TextView footer = text(
                "Swipe to steer. Tap the board to rotate. The ghost shows where your piece will land.",
                12, false, R.color.arcade_ink_muted);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams footerParams = topMargin(matchWrap(), 12);
        footerParams.leftMargin = dp(4);
        footerParams.rightMargin = dp(4);
        page.addView(footer, footerParams);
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

        TextView eyebrow = text("MOCHI'S BLOCK PARTY", 10, true,
                R.color.arcade_tile_tetris_foreground);
        eyebrow.setLetterSpacing(0.12f);
        titleStack.addView(eyebrow, matchWrap());

        TextView title = text("Tetris", 25, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        titleStack.addView(title, topMargin(matchWrap(), 2));
        return toolbar;
    }

    private View buildHeading() {
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("Stack smart. Clear more.", 22, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        heading.addView(title, matchWrap());
        TextView subtitle = text(
                "Fit the falling shapes, make complete rows and keep the stack below the top.",
                13, false, R.color.arcade_ink_muted);
        subtitle.setLineSpacing(dp(3), 1f);
        heading.addView(subtitle, topMargin(matchWrap(), 5));
        return heading;
    }

    private View buildScorePanel() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 18, 1));

        scoreValue = statColumn(card, "SCORE", 0, true);
        bestValue = statColumn(card, "BEST", 1, false);
        linesValue = statColumn(card, "LINES", 2, false);
        levelValue = statColumn(card, "LEVEL", 3, false);
        return card;
    }

    private TextView statColumn(LinearLayout parent, String label, int index, boolean primary) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(56), 1f);
        if (index > 0) params.leftMargin = dp(5);
        parent.addView(column, params);

        TextView caption = text(label, 9, true,
                primary ? R.color.arcade_accent_primary : R.color.arcade_ink_muted);
        caption.setLetterSpacing(0.06f);
        column.addView(caption, matchWrap());

        TextView value = text("0", primary ? 21 : 18, true,
                primary ? R.color.arcade_ink : R.color.arcade_tile_tetris_foreground);
        value.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        value.setFontFeatureSettings("tnum");
        value.setSingleLine(true);
        column.addView(value, topMargin(matchWrap(), 4));
        return value;
    }

    private View buildBoardHeading() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView left = text("THE WELL", 10, true, R.color.arcade_ink);
        left.setLetterSpacing(0.1f);
        row.addView(left, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView right = text(currentDifficulty().toUpperCase(Locale.ROOT)
                + "  ·  10 × 20", 10, true, R.color.arcade_ink_muted);
        right.setLetterSpacing(0.04f);
        row.addView(right, wrap());
        return row;
    }

    private View buildPreviews() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout holdCard = previewCard("HOLD");
        holdPreview = new MiniPieceView();
        LinearLayout.LayoutParams holdPieceParams = new LinearLayout.LayoutParams(
                dp(64), dp(58));
        holdPieceParams.gravity = Gravity.CENTER_HORIZONTAL;
        holdCard.addView(holdPreview, topMargin(holdPieceParams, 6));
        row.addView(holdCard, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout nextCard = previewCard("UP NEXT");
        LinearLayout previews = new LinearLayout(activity);
        previews.setOrientation(LinearLayout.HORIZONTAL);
        previews.setGravity(Gravity.CENTER);
        nextPreviews = new MiniPieceView[3];
        for (int i = 0; i < nextPreviews.length; i++) {
            nextPreviews[i] = new MiniPieceView();
            LinearLayout.LayoutParams pieceParams = new LinearLayout.LayoutParams(0, dp(58), 1f);
            if (i > 0) pieceParams.leftMargin = dp(3);
            previews.addView(nextPreviews[i], pieceParams);
        }
        nextCard.addView(previews, topMargin(matchWrap(), 6));
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 2f);
        nextParams.leftMargin = dp(8);
        row.addView(nextCard, nextParams);
        return row;
    }

    private LinearLayout previewCard(String title) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(9));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 16, 1));
        TextView label = text(title, 9, true, R.color.arcade_ink_muted);
        label.setLetterSpacing(0.09f);
        card.addView(label, matchWrap());
        return card;
    }

    private View buildStatusCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(surface(color(R.color.arcade_surface_selected),
                color(R.color.arcade_outline), 18, 1));
        statusValue = text("Find a rhythm and leave room for the next shape.",
                13, false, R.color.arcade_ink_muted);
        statusValue.setLineSpacing(dp(3), 1f);
        card.addView(statusValue, matchWrap());
        return card;
    }

    private View buildControls() {
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.VERTICAL);

        LinearLayout directions = new LinearLayout(activity);
        directions.setOrientation(LinearLayout.HORIZONTAL);
        addControl(directions, "←", "Move piece left", () -> performAction(engine::moveLeft));
        addControl(directions, "↺", "Rotate piece counter-clockwise",
                () -> performAction(engine::rotateCounterClockwise));
        addControl(directions, "↻", "Rotate piece clockwise",
                () -> performAction(engine::rotateClockwise));
        addControl(directions, "→", "Move piece right", () -> performAction(engine::moveRight));
        controls.addView(directions, matchWrap());

        LinearLayout drops = new LinearLayout(activity);
        drops.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dropParams = topMargin(matchWrap(), 8);
        controls.addView(drops, dropParams);
        addControl(drops, "HOLD", "Hold current piece",
                () -> performAction(engine::hold));
        addControl(drops, "SOFT DROP", "Move piece down one row",
                () -> performAction(engine::softDrop));
        addControl(drops, "HARD DROP", "Drop piece to the bottom",
                () -> performAction(engine::hardDrop));
        return controls;
    }

    private void addControl(LinearLayout row, String label, String description, Runnable action) {
        TextView button = actionSurface(label, false);
        button.setTextSize(label.length() > 3 ? 11 : 20);
        button.setContentDescription(description);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(50), 1f);
        params.leftMargin = row.getChildCount() == 0 ? 0 : dp(5);
        row.addView(button, params);
        button.setOnClickListener(view -> {
            SettingsStore.performHapticOnly(view);
            action.run();
        });
        if ("HOLD".equals(label)) holdButton = button;
    }

    private View buildActions() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView newGame = actionSurface("New game", false);
        LinearLayout.LayoutParams newParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
        newParams.rightMargin = dp(8);
        row.addView(newGame, newParams);
        newGame.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            confirmNewGame();
        });

        pauseButton = actionSurface("Pause", true);
        row.addView(pauseButton, new LinearLayout.LayoutParams(0, dp(50), 1f));
        pauseButton.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            togglePause();
        });
        return row;
    }

    private void performAction(Action action) {
        if (engine.isPaused() || engine.isGameOver()) return;
        boolean changed = action.run();
        if (!changed) return;
        if(companion!=null)companion.onAcceptedMove();
        SettingsStore.performHapticOnly(boardView);
        processGameplaySignals();
        refreshUi();
        if (!engine.isPaused() && !engine.isGameOver()) scheduleGravity();
    }

    private void processGameplaySignals() {
        if (engine.lastPieceLocked()) {
            MochiAudioController.playTetrisBlockLand(activity);
            if (engine.lastClearedLines() > 0) {
                MochiAudioController.playTetrisLineClear(activity);
            }
        }
        if (engine.lastLevelUp()) {
            MochiAudioController.playTetrisLevelUp(activity);
            if (companion != null) companion.say(MochiCompanionBrain.Event.LEVEL_UP, engine.level());
        } else if (engine.lastClearedLines() == 4) {
            if (companion != null) companion.say(MochiCompanionBrain.Event.FOUR_LINE_CLEAR, 4L);
        } else if (engine.lastClearedLines() > 0) {
            if (companion != null) companion.say(MochiCompanionBrain.Event.LINE_CLEAR,
                    engine.lastClearedLines());
        } else if (engine.lastPieceLocked()) {
            if (companion != null) companion.say(MochiCompanionBrain.Event.PIECE_LANDED, 0L);
        }

        if (!engine.isGameOver() && engine.stackHeight() >= STACK_WARNING_HEIGHT
                && companion != null) {
            companion.say(MochiCompanionBrain.Event.STACK_HIGH, engine.stackHeight());
        }
        if (engine.isGameOver()) {
            stopGravity();
            MochiAudioController.stopMusic(activity);
            if (companion != null) companion.say(MochiCompanionBrain.Event.GAME_OVER, engine.score());
        }
    }

    private boolean handleBoardTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = event.getX();
                touchStartY = event.getY();
                animateBoardContact(true);
                return true;
            case MotionEvent.ACTION_UP:
                float dx = event.getX() - touchStartX;
                float dy = event.getY() - touchStartY;
                animateBoardContact(false);
                float threshold = dp(24);
                if (Math.max(Math.abs(dx), Math.abs(dy)) < threshold) {
                    performAction(engine::rotateClockwise);
                } else if (Math.abs(dx) > Math.abs(dy)) {
                    if (Math.abs(dx) > dp(72)) {
                        int steps = Math.min(4, Math.max(1, Math.round(Math.abs(dx) / dp(52))));
                        for (int i = 0; i < steps; i++) {
                            if (!(dx < 0 ? engine.moveLeft() : engine.moveRight())) break;
                        }
                        afterDirectMovement();
                    } else {
                        performAction(dx < 0 ? engine::moveLeft : engine::moveRight);
                    }
                } else if (dy < 0) {
                    performAction(engine::hardDrop);
                } else {
                    performAction(engine::softDrop);
                }
                view.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                animateBoardContact(false);
                return true;
            default:
                return true;
        }
    }

    private void afterDirectMovement() {
        if(companion!=null)companion.onAcceptedMove();
        SettingsStore.performHapticOnly(boardView);
        refreshUi();
        scheduleGravity();
    }

    private void animateBoardContact(boolean pressed) {
        if (!animationsEnabled() || boardView == null) return;
        boardView.animate().cancel();
        float scale = pressed ? 0.995f : 1f;
        boardView.animate().scaleX(scale).scaleY(scale)
                .setDuration(pressed ? 80L : 180L)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();
    }

    private void togglePause() {
        if (engine.isGameOver()) {
            newGame();
            return;
        }
        if (engine.isPaused()) {
            engine.resume();
            MochiAudioController.startGameMusic(activity, "tetris");
            scheduleGravity();
        } else {
            engine.pause();
            stopGravity();
            MochiAudioController.stopMusic(activity);
        }
        refreshUi();
    }

    private void confirmNewGame() {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Start a new stack?")
                .setMessage("Your current round will be replaced. Your personal best stays saved.")
                .setNegativeButton("Keep playing", (d, which) -> {
                    MochiAudioController.playUiCancel(activity);
                    d.dismiss();
                })
                .setPositiveButton("New game", (d, which) -> {
                    MochiAudioController.playUiConfirm(activity);
                    newGame();
                })
                .create();
        dialog.setOnCancelListener(d -> MochiAudioController.playUiCancel(activity));
        dialog.show();
    }

    private void newGame() {
        TetrisStore.saveProgress(activity, engine);
        String difficulty = currentDifficulty();
        engine = new TetrisEngine(difficulty, new Random().nextLong());
        TetrisStore.clearActiveGame(activity);
        if (companion != null) companion.say(MochiCompanionBrain.Event.GAME_START, 0L);
        MochiAudioController.startGameMusic(activity, "tetris");
        refreshUi();
        scheduleGravity();
    }

    private void runGravityTick() {
        tickScheduled = false;
        if (shuttingDown || engine.isPaused() || engine.isGameOver()) return;
        if (engine.tick()) {
            processGameplaySignals();
            refreshUi();
        }
        if (!engine.isPaused() && !engine.isGameOver()) scheduleGravity();
    }

    private void scheduleGravity() {
        stopGravity();
        if (shuttingDown || engine.isPaused() || engine.isGameOver()) return;
        tickScheduled = true;
        handler.postDelayed(gravityTick,
                TetrisEngine.gravityDelayMs(engine.difficulty(), engine.level()));
    }

    private void stopGravity() {
        handler.removeCallbacks(gravityTick);
        tickScheduled = false;
    }

    private void refreshUi() {
        if (engine == null || page == null) return;
        TetrisStore.saveProgress(activity, engine);
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.getDefault());
        scoreValue.setText(format.format(engine.score()));
        bestValue.setText(format.format(TetrisStore.bestScore(activity, engine.difficulty())));
        linesValue.setText(Integer.toString(engine.linesCleared()));
        levelValue.setText(Integer.toString(engine.level()));
        holdPreview.setPiece(engine.heldType());
        int[] next = engine.nextPieces();
        for (int i = 0; i < nextPreviews.length; i++) {
            nextPreviews[i].setPiece(i < next.length ? next[i] : -1);
        }
        holdButton.setAlpha(engine.holdAvailable() && !engine.isPaused() ? 1f : 0.5f);
        pauseButton.setText(engine.isGameOver() ? "Try again" : engine.isPaused() ? "Resume" : "Pause");
        statusValue.setText(statusMessage());
        boardView.setEngine(engine);
        boardView.setContentDescription(buildBoardDescription());
        if (engine.isPaused() || engine.isGameOver()) stopGravity();
    }

    private String statusMessage() {
        if (engine.isGameOver()) {
            return "Game over. The stack reached the top. Your best score is saved on this device.";
        }
        if (engine.isPaused()) {
            return "Paused. Your exact board and falling piece are safe. Resume when ready.";
        }
        if (engine.lastClearedLines() == 4) return "Tetris! Four rows cleared in one move.";
        if (engine.lastClearedLines() > 0) return engine.lastClearedLines() + " line"
                + (engine.lastClearedLines() == 1 ? "" : "s") + " cleared. Keep the stack tidy.";
        if (engine.stackHeight() >= STACK_WARNING_HEIGHT) {
            return "The stack is getting high. A clear at the bottom will make room.";
        }
        return "Find a rhythm and leave room for the next shape.";
    }

    private String buildBoardDescription() {
        return "Tetris well, 10 columns by 20 rows. Active piece " + pieceName(engine.currentType())
                + ", level " + engine.level() + ", " + engine.linesCleared() + " lines cleared, "
                + engine.stackHeight() + " rows high. Custom actions move, rotate, hold and drop the piece.";
    }

    private void scheduleGravityIfActive() {
        if (!engine.isPaused() && !engine.isGameOver()) scheduleGravity();
    }

    private String currentDifficulty() {
        String saved = SettingsStore.getChoice(activity,
                SettingsStore.gameKey("tetris", "difficulty"), "Standard");
        return SettingsStore.normalizeChoice(
                SettingsCatalog.difficultyChoices("tetris"), saved, "Standard");
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("tetris", "animations"), true);
    }

    private TextView actionSurface(String label, boolean primary) {
        TextView button = text(label, 15, true, primary
                ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setClickable(true);
        int fill = primary ? color(R.color.arcade_accent_primary)
                : color(R.color.arcade_surface);
        int outline = primary ? color(R.color.arcade_accent_primary)
                : color(R.color.arcade_outline);
        button.setBackground(surface(fill, outline, 14, 1));
        button.setForeground(ArcadeComponents.ripple(activity,
                ColorStateList.valueOf(primary ? 0x33FFFFFF : 0x22684A91), 14));
        button.setOnFocusChangeListener((view, focused) -> view.setBackground(surface(
                fill, focused ? color(R.color.arcade_focus_ring) : outline,
                14, focused ? 2 : 1)));
        ArcadeComponents.installPressMotion(button, activity);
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

    private int pieceColor(int cellValue) {
        switch (cellValue - 1) {
            case TetrisEngine.I: return color(R.color.tetris_piece_i);
            case TetrisEngine.O: return color(R.color.tetris_piece_o);
            case TetrisEngine.T: return color(R.color.tetris_piece_t);
            case TetrisEngine.S: return color(R.color.tetris_piece_s);
            case TetrisEngine.Z: return color(R.color.tetris_piece_z);
            case TetrisEngine.J: return color(R.color.tetris_piece_j);
            case TetrisEngine.L: return color(R.color.tetris_piece_l);
            default: return color(R.color.arcade_accent_primary);
        }
    }

    private void drawBlock(Canvas canvas, Paint paint, float x, float y,
                           float cell, int fill, boolean ghost) {
        float inset = cell * 0.075f;
        float left = x + inset;
        float top = y + inset;
        float right = x + cell - inset;
        float bottom = y + cell - inset;
        paint.setColor(fill);
        paint.setStyle(ghost ? Paint.Style.STROKE : Paint.Style.FILL);
        paint.setStrokeWidth(Math.max(1.5f, cell * 0.085f));
        paint.setAlpha(ghost ? 155 : 255);
        canvas.drawRoundRect(left, top, right, bottom,
                cell * 0.18f, cell * 0.18f, paint);
        if (!ghost) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x3CFFFFFF);
            canvas.drawRoundRect(left + cell * 0.12f, top + cell * 0.10f,
                    right - cell * 0.12f, top + cell * 0.22f,
                    cell * 0.08f, cell * 0.08f, paint);
        }
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
    }

    private static String pieceName(int type) {
        switch (type) {
            case TetrisEngine.I: return "I";
            case TetrisEngine.O: return "O";
            case TetrisEngine.T: return "T";
            case TetrisEngine.S: return "S";
            case TetrisEngine.Z: return "Z";
            case TetrisEngine.J: return "J";
            case TetrisEngine.L: return "L";
            default: return "unknown";
        }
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

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private interface Action {
        boolean run();
    }

    private final class BoardView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private TetrisEngine model;

        BoardView() {
            super(activity);
            // Keep the default HWUI path; forcing a software layer slows low-end GPUs/CPUs.
        }

        void setEngine(TetrisEngine engine) {
            model = engine;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (model == null) return;
            float cell = Math.min(getWidth() / (float) TetrisEngine.WIDTH,
                    getHeight() / (float) TetrisEngine.HEIGHT);
            float left = (getWidth() - cell * TetrisEngine.WIDTH) / 2f;
            float top = (getHeight() - cell * TetrisEngine.HEIGHT) / 2f;
            canvas.save();
            canvas.translate(left, top);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color(R.color.tetris_board_background));
            canvas.drawRect(0, 0, cell * TetrisEngine.WIDTH,
                    cell * TetrisEngine.HEIGHT, paint);
            paint.setColor(color(R.color.tetris_grid_line));
            paint.setStrokeWidth(Math.max(1f, cell * 0.018f));
            paint.setStyle(Paint.Style.STROKE);
            for (int column = 0; column <= TetrisEngine.WIDTH; column++) {
                float x = column * cell;
                canvas.drawLine(x, 0, x, cell * TetrisEngine.HEIGHT, paint);
            }
            for (int row = 0; row <= TetrisEngine.HEIGHT; row++) {
                float y = row * cell;
                canvas.drawLine(0, y, cell * TetrisEngine.WIDTH, y, paint);
            }
            paint.setStyle(Paint.Style.FILL);

            for (int row = 0; row < TetrisEngine.HEIGHT; row++) {
                for (int column = 0; column < TetrisEngine.WIDTH; column++) {
                    int value = model.cellAt(row, column);
                    if (value != 0) drawBlock(canvas, paint, column * cell, row * cell,
                            cell, pieceColor(value), false);
                }
            }

            if (!model.isGameOver()) {
                int ghostY = model.ghostY();
                for (int row = 0; row < 4; row++) {
                    for (int column = 0; column < 4; column++) {
                        if (!TetrisEngine.pieceCell(model.currentType(),
                                model.currentRotation(), row, column)) continue;
                        int x = model.currentX() + column;
                        int y = ghostY + row;
                        if (y >= 0 && y < TetrisEngine.HEIGHT && x >= 0 && x < TetrisEngine.WIDTH) {
                            drawBlock(canvas, paint, x * cell, y * cell, cell,
                                    pieceColor(model.currentType() + 1), true);
                        }
                    }
                }
                for (int row = 0; row < 4; row++) {
                    for (int column = 0; column < 4; column++) {
                        if (!TetrisEngine.pieceCell(model.currentType(),
                                model.currentRotation(), row, column)) continue;
                        int x = model.currentX() + column;
                        int y = model.currentY() + row;
                        if (y >= 0 && y < TetrisEngine.HEIGHT && x >= 0 && x < TetrisEngine.WIDTH) {
                            drawBlock(canvas, paint, x * cell, y * cell, cell,
                                    pieceColor(model.currentType() + 1), false);
                        }
                    }
                }
            }
            canvas.restore();

            if (model.isPaused() || model.isGameOver()) drawBoardOverlay(canvas,
                    model.isGameOver() ? "GAME OVER" : "PAUSED");
        }

        private void drawBoardOverlay(Canvas canvas, String label) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xBFFFFFFF);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setColor(color(R.color.arcade_ink));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            paint.setTextSize(dp(20));
            canvas.drawText(label, getWidth() / 2f, getHeight() / 2f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_LEFT, "Move piece left"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_RIGHT, "Move piece right"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_ROTATE_CW, "Rotate clockwise"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_ROTATE_CCW, "Rotate counter-clockwise"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_SOFT_DROP, "Soft drop"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_HARD_DROP, "Hard drop"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    ACTION_HOLD, "Hold piece"));
        }

        @Override
        public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
            switch (action) {
                case ACTION_LEFT: performAction(engine::moveLeft); return true;
                case ACTION_RIGHT: performAction(engine::moveRight); return true;
                case ACTION_ROTATE_CW: performAction(engine::rotateClockwise); return true;
                case ACTION_ROTATE_CCW: performAction(engine::rotateCounterClockwise); return true;
                case ACTION_SOFT_DROP: performAction(engine::softDrop); return true;
                case ACTION_HARD_DROP: performAction(engine::hardDrop); return true;
                case ACTION_HOLD: performAction(engine::hold); return true;
                default: return super.performAccessibilityAction(action, arguments);
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }

    private final class MiniPieceView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int piece = -1;

        MiniPieceView() {
            super(activity);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setPiece(int value) {
            piece = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (piece < 0 || piece >= 7) return;
            float cell = Math.min(getWidth() / 4f, getHeight() / 4f) * 0.72f;
            float left = (getWidth() - cell * 4f) / 2f;
            float top = (getHeight() - cell * 4f) / 2f;
            for (int row = 0; row < 4; row++) {
                for (int column = 0; column < 4; column++) {
                    if (TetrisEngine.pieceCell(piece, 0, row, column)) {
                        drawBlock(canvas, paint, left + column * cell, top + row * cell,
                                cell, pieceColor(piece + 1), false);
                    }
                }
            }
        }
    }
}
