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
import android.view.KeyEvent;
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

/** Native, swipe-first Snake game with accessible controls and a reserved Mochi dock. */
public final class SnakeGameScreen extends ScrollView {
    private static final int ACTION_UP = 0x00F40901;
    private static final int ACTION_RIGHT = 0x00F40902;
    private static final int ACTION_DOWN = 0x00F40903;
    private static final int ACTION_LEFT = 0x00F40904;
    private static final int WALL_WARNING_DISTANCE = 2;

    private final Activity activity;
    private final Runnable onBack;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable step = this::runStep;

    private SnakeEngine engine;
    private LinearLayout page;
    private BoardView boardView;
    private TextView scoreValue;
    private TextView bestValue;
    private TextView lengthValue;
    private TextView levelValue;
    private TextView statusValue;
    private TextView pauseButton;
    private MochiCompanionView companion;
    private final MochiGameSessionController gameSession;

    private float touchStartX;
    private float touchStartY;
    private boolean shuttingDown;

    public SnakeGameScreen(Activity activity, Runnable onBack, String restoredState, MochiGameSessionController gameSession) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;
        this.gameSession = gameSession;
        engine = restoreState(restoredState);
        if (engine == null) engine = SnakeStore.loadSavedGame(activity);
        if (engine == null) engine = new SnakeEngine(currentDifficulty(), new Random().nextLong());

        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
        buildScreen();
        refreshUi();
    }

    public void onShown() {
        refreshUi();
        if (companion != null) {
            companion.start(engine.hasWon()
                    ? MochiCompanionBrain.Event.WIN
                    : engine.isGameOver()
                        ? MochiCompanionBrain.Event.GAME_OVER
                        : MochiCompanionBrain.Event.GAME_START);
        }
        if (engine.isPaused() || engine.isGameOver()) {
            MochiAudioController.stopMusic(activity);
        } else {
            MochiAudioController.startGameMusic(activity, "snake");
            scheduleStep();
        }
        post(() -> { if (boardView != null) boardView.requestFocus(); });
    }

    /** Activity recreation keeps the exact run even when optional autosave is off. */
    public String saveState() {
        return engine == null ? null : engine.serialize();
    }

    public boolean isPaused() {
        return engine == null || engine.isPaused() || engine.isGameOver();
    }

    public void pauseForLifecycle() {
        pauseForRouteChange();
    }

    /** Preserve the current body, heading, food and PRNG state when leaving the game. */
    public void pauseForRouteChange() {
        if (engine == null || engine.isGameOver()) {
            stopStep();
            return;
        }
        engine.pause();
        stopStep();
        SnakeStore.saveProgress(activity, engine);
        refreshUi();
        MochiAudioController.stopMusic(activity);
    }

    public void shutdown() {
        shuttingDown = true;
        stopStep();
        handler.removeCallbacksAndMessages(null);
    }

    private SnakeEngine restoreState(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return SnakeEngine.restore(encoded);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void buildScreen() {
        int screenWidthDp = activity.getResources().getConfiguration().screenWidthDp;
        int insetDp = screenWidthDp < 600 ? 18 : screenWidthDp < 840 ? 24 : 32;
        int pageWidthDp = Math.max(280, Math.min(screenWidthDp - insetDp * 2, 620));
        int boardWidthDp = Math.min(pageWidthDp, 390);
        int boardHeightDp = Math.round(boardWidthDp * SnakeEngine.HEIGHT
                / (float) SnakeEngine.WIDTH);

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
        boardFrame.setBackground(surface(color(R.color.snake_board_background),
                color(R.color.snake_board_outline), 22, 1));
        boardFrame.setPadding(dp(7), dp(7), dp(7), dp(7));
        boardFrame.setElevation(dp(2));
        boardView = new BoardView();
        boardView.setContentDescription(buildBoardDescription());
        boardView.setFocusable(true);
        boardView.setFocusableInTouchMode(true);
        boardView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        boardFrame.addView(boardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        boardView.setOnTouchListener(this::handleBoardTouch);
        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                dp(boardWidthDp), dp(boardHeightDp));
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        boardParams.topMargin = dp(8);
        page.addView(boardFrame, boardParams);

        companion = new MochiCompanionView(activity, MochiCompanionBrain.Game.SNAKE,
                boardWidthDp, MochiCompanionView.Placement.LOWER_DOCK, animationsEnabled(), gameSession);
        LinearLayout.LayoutParams companionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        companionParams.topMargin = dp(4);
        companionParams.gravity = Gravity.END;
        page.addView(companion, companionParams);

        page.addView(buildStatusCard(), topMargin(matchWrap(), 8));
        page.addView(buildDirectionPad(), topMargin(matchWrap(), 12));
        page.addView(buildActions(), topMargin(matchWrap(), 10));

        TextView footer = text(
                "Swipe anywhere on the garden, use the direction pad, or steer with a keyboard. "
                        + "Plan your next turn before the noodle gets there.",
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

        TextView eyebrow = text("MOCHI'S LITTLE NOODLE RUN", 10, true,
                R.color.arcade_tile_snake_foreground);
        eyebrow.setLetterSpacing(0.12f);
        titleStack.addView(eyebrow, matchWrap());
        TextView title = text("Snake", 25, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        titleStack.addView(title, topMargin(matchWrap(), 2));
        return toolbar;
    }

    private View buildHeading() {
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("One more bite. One more turn.", 22, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        heading.addView(title, matchWrap());
        TextView subtitle = text(
                "Guide the growing noodle, collect every apple and leave yourself room to turn.",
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
        lengthValue = statColumn(card, "LENGTH", 2, false);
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
                primary ? R.color.arcade_tile_snake_foreground : R.color.arcade_ink_muted);
        caption.setLetterSpacing(0.06f);
        column.addView(caption, matchWrap());

        TextView value = text("0", primary ? 21 : 18, true,
                primary ? R.color.arcade_ink : R.color.arcade_tile_snake_foreground);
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

        TextView left = text("THE GARDEN", 10, true, R.color.arcade_ink);
        left.setLetterSpacing(0.1f);
        row.addView(left, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView right = text(currentDifficulty().toUpperCase(Locale.ROOT)
                + "  ·  20 × 22", 10, true, R.color.arcade_ink_muted);
        right.setLetterSpacing(0.04f);
        row.addView(right, wrap());
        return row;
    }

    private View buildStatusCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(surface(color(R.color.arcade_surface_selected),
                color(R.color.arcade_outline), 18, 1));
        statusValue = text("Collect an apple and keep a clear path ahead.",
                13, false, R.color.arcade_ink_muted);
        statusValue.setLineSpacing(dp(3), 1f);
        card.addView(statusValue, matchWrap());
        return card;
    }

    private View buildDirectionPad() {
        LinearLayout pad = new LinearLayout(activity);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setGravity(Gravity.CENTER);

        LinearLayout upper = new LinearLayout(activity);
        upper.setOrientation(LinearLayout.HORIZONTAL);
        upper.setGravity(Gravity.CENTER);
        TextView up = directionButton("↑", "Move up", SnakeEngine.UP);
        upper.addView(up, new LinearLayout.LayoutParams(dp(66), dp(52)));
        pad.addView(upper, matchWrap());

        LinearLayout lower = new LinearLayout(activity);
        lower.setOrientation(LinearLayout.HORIZONTAL);
        lower.setGravity(Gravity.CENTER);
        addDirectionButton(lower, "←", "Move left", SnakeEngine.LEFT);
        addDirectionButton(lower, "↓", "Move down", SnakeEngine.DOWN);
        addDirectionButton(lower, "→", "Move right", SnakeEngine.RIGHT);
        LinearLayout.LayoutParams lowerParams = topMargin(matchWrap(), 5);
        pad.addView(lower, lowerParams);
        return pad;
    }

    private void addDirectionButton(LinearLayout row, String glyph, String description, int direction) {
        TextView button = directionButton(glyph, description, direction);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(66), dp(52));
        params.leftMargin = row.getChildCount() == 0 ? 0 : dp(5);
        row.addView(button, params);
    }

    private TextView directionButton(String glyph, String description, int direction) {
        TextView button = actionSurface(glyph, false);
        button.setTextSize(23);
        button.setContentDescription(description);
        button.setOnClickListener(view -> queueDirection(direction, view));
        return button;
    }

    private View buildActions() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView newGame = actionSurface("New run", false);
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

    private void queueDirection(int direction, View source) {
        if (engine.queueDirection(direction)) {
            if(companion!=null)companion.onAcceptedMove();
            SettingsStore.performHapticOnly(source);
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
                if (Math.max(Math.abs(dx), Math.abs(dy)) >= dp(20)) {
                    if (Math.abs(dx) > Math.abs(dy)) {
                        queueDirection(dx > 0 ? SnakeEngine.RIGHT : SnakeEngine.LEFT, view);
                    } else {
                        queueDirection(dy > 0 ? SnakeEngine.DOWN : SnakeEngine.UP, view);
                    }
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

    private void animateBoardContact(boolean pressed) {
        if (!animationsEnabled() || boardView == null) return;
        boardView.animate().cancel();
        float scale = pressed ? 0.997f : 1f;
        boardView.animate().scaleX(scale).scaleY(scale)
                .setDuration(pressed ? 75L : 150L)
                .setInterpolator(new DecelerateInterpolator(1.3f)).start();
    }

    private void togglePause() {
        if (engine.isGameOver()) {
            confirmNewGame();
            return;
        }
        if (engine.isPaused()) {
            engine.resume();
            MochiAudioController.startGameMusic(activity, "snake");
            scheduleStep();
        } else {
            engine.pause();
            stopStep();
            MochiAudioController.stopMusic(activity);
        }
        refreshUi();
    }

    private void confirmNewGame() {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Start a fresh run?")
                .setMessage("Your current run will be replaced. Your best score and longest snake stay saved.")
                .setNegativeButton("Keep this run", (d, which) -> {
                    MochiAudioController.playUiCancel(activity);
                    d.dismiss();
                })
                .setPositiveButton("New run", (d, which) -> {
                    MochiAudioController.playUiConfirm(activity);
                    newGame();
                })
                .create();
        dialog.setOnCancelListener(d -> MochiAudioController.playUiCancel(activity));
        dialog.show();
    }

    private void newGame() {
        SnakeStore.saveProgress(activity, engine);
        engine = new SnakeEngine(currentDifficulty(), new Random().nextLong());
        SnakeStore.clearActiveGame(activity);
        if (companion != null) companion.say(MochiCompanionBrain.Event.GAME_START, 0L);
        MochiAudioController.startGameMusic(activity, "snake");
        refreshUi();
        scheduleStep();
    }

    private void runStep() {
        if (shuttingDown || engine.isPaused() || engine.isGameOver()) return;
        if (engine.tick()) {
            processGameplaySignals();
            refreshUi();
        }
        if (!engine.isPaused() && !engine.isGameOver()) scheduleStep();
    }

    private void processGameplaySignals() {
        if (engine.lastAteFood()) {
            MochiAudioController.playSnakeFoodPickup(activity);
        }
        boolean lengthMilestone = engine.lastAteFood()
                && engine.length() >= 10 && engine.length() % 10 == 0;
        if (engine.lastSpeedUp() || lengthMilestone) {
            MochiAudioController.playSnakeGrowth(activity);
        }

        // A single companion line wins per step; higher-value progression and
        // danger reactions take precedence over the routine food acknowledgement.
        if (companion != null) {
            if (engine.lastSpeedUp()) {
                companion.say(MochiCompanionBrain.Event.SPEED_UP, engine.level());
            } else if (lengthMilestone) {
                companion.say(MochiCompanionBrain.Event.SNAKE_LONG, engine.length());
            } else if (engine.lastNearWall()) {
                companion.say(MochiCompanionBrain.Event.WALL_DANGER,
                        engine.distanceAheadToWall());
            } else if (engine.lastAteFood()) {
                companion.say(MochiCompanionBrain.Event.FOOD_EATEN, engine.foodEaten());
            }
        }

        if (engine.isGameOver()) {
            stopStep();
            if (engine.lastWallCollision()) MochiAudioController.playSnakeWallBump(activity);
            MochiAudioController.stopMusic(activity);
            if (companion != null) companion.say(engine.hasWon()
                    ? MochiCompanionBrain.Event.WIN
                    : MochiCompanionBrain.Event.GAME_OVER, engine.score());
        }
    }

    private void scheduleStep() {
        stopStep();
        if (shuttingDown || engine.isPaused() || engine.isGameOver()) return;
        handler.postDelayed(step, engine.stepDelayMs());
    }

    private void stopStep() {
        handler.removeCallbacks(step);
    }

    private void refreshUi() {
        if (engine == null || page == null) return;
        SnakeStore.saveProgress(activity, engine);
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.getDefault());
        scoreValue.setText(format.format(engine.score()));
        bestValue.setText(format.format(SnakeStore.bestScore(activity, engine.difficulty())));
        lengthValue.setText(Integer.toString(engine.length()));
        levelValue.setText(Integer.toString(engine.level()));
        pauseButton.setText(engine.isGameOver() ? "Play again"
                : engine.isPaused() ? "Resume" : "Pause");
        statusValue.setText(statusMessage());
        boardView.setContentDescription(buildBoardDescription());
        boardView.invalidate();
        if (engine.isPaused() || engine.isGameOver()) stopStep();
    }

    private String statusMessage() {
        int recordLength = SnakeStore.bestLength(activity, engine.difficulty());
        if (engine.hasWon()) return "Garden complete! You filled every cell. Longest run: " + recordLength + ".";
        if (engine.isGameOver()) {
            if (engine.lastWallCollision()) return "A little too close to the edge. Best length: " + recordLength + ".";
            if (engine.lastSelfCollision()) return "That tail loop caught you. Best length: " + recordLength + ".";
            return "Run over. Best score and longest length " + recordLength + " are saved.";
        }
        if (engine.isPaused()) return "Paused. Your exact snake, food and next turn are safe. Best length: " + recordLength + ". Resume when ready.";
        if (engine.level() > 1) return "Level " + engine.level() + " · Best length " + recordLength + ". The noodle is quicker now.";
        if (engine.lastNearWall()) return "The edge is close. Turn gently and keep a clear path. Best length: " + recordLength + ".";
        return "Best length " + recordLength + " · Collect an apple and keep a clear path ahead.";
    }

    private String buildBoardDescription() {
        String direction;
        switch (engine.direction()) {
            case SnakeEngine.UP: direction = "up"; break;
            case SnakeEngine.DOWN: direction = "down"; break;
            case SnakeEngine.LEFT: direction = "left"; break;
            default: direction = "right"; break;
        }
        return "Snake garden, " + SnakeEngine.WIDTH + " columns by " + SnakeEngine.HEIGHT
                + " rows. Snake length " + engine.length() + ", score " + engine.score()
                + ", level " + engine.level() + ", moving " + direction
                + ". Direction pad, swipe gestures and keyboard arrows steer the snake.";
    }

    private String currentDifficulty() {
        String saved = SettingsStore.getChoice(activity,
                SettingsStore.gameKey("snake", "difficulty"), "Standard");
        return SettingsStore.normalizeChoice(
                SettingsCatalog.difficultyChoices("snake"), saved, "Standard");
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("snake", "animations"), true);
    }

    private TextView actionSurface(String label, boolean primary) {
        TextView button = text(label, 15, true, primary
                ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setClickable(true);
        int fill = primary ? color(R.color.arcade_tile_snake_foreground)
                : color(R.color.arcade_surface);
        int outline = primary ? color(R.color.arcade_tile_snake_foreground)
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

    private void drawSegment(Canvas canvas, Paint paint, float x, float y,
                             float cell, int fill, boolean head) {
        float inset = cell * (head ? 0.065f : 0.105f);
        float left = x + inset;
        float top = y + inset;
        float right = x + cell - inset;
        float bottom = y + cell - inset;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        float radius = cell * (head ? 0.34f : 0.28f);
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
        paint.setColor(head ? color(R.color.snake_head_highlight)
                : color(R.color.snake_body_highlight));
        canvas.drawRoundRect(left + cell * 0.12f, top + cell * 0.10f,
                right - cell * 0.12f, top + cell * 0.24f,
                cell * 0.12f, cell * 0.12f, paint);
    }

    private void drawFood(Canvas canvas, Paint paint, float x, float y, float cell) {
        float cx = x + cell / 2f;
        float cy = y + cell / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x303C7B45);
        canvas.drawCircle(cx, cy + cell * 0.04f, cell * 0.37f, paint);
        paint.setColor(color(R.color.snake_food));
        canvas.drawCircle(cx, cy + cell * 0.03f, cell * 0.31f, paint);
        paint.setColor(0x66FFFFFF);
        canvas.drawCircle(cx - cell * 0.10f, cy - cell * 0.09f, cell * 0.075f, paint);
        paint.setColor(color(R.color.snake_food_leaf));
        canvas.save();
        canvas.rotate(-28f, cx + cell * 0.10f, cy - cell * 0.27f);
        canvas.drawOval(cx + cell * 0.02f, cy - cell * 0.43f,
                cx + cell * 0.30f, cy - cell * 0.22f, paint);
        canvas.restore();
    }

    private void drawEyes(Canvas canvas, Paint paint, float x, float y,
                          float cell, int direction) {
        float firstX;
        float firstY;
        float secondX;
        float secondY;
        switch (direction) {
            case SnakeEngine.LEFT:
                firstX = secondX = 0.34f;
                firstY = 0.34f; secondY = 0.66f;
                break;
            case SnakeEngine.UP:
                firstX = 0.34f; secondX = 0.66f;
                firstY = secondY = 0.34f;
                break;
            case SnakeEngine.DOWN:
                firstX = 0.34f; secondX = 0.66f;
                firstY = secondY = 0.66f;
                break;
            case SnakeEngine.RIGHT:
            default:
                firstX = secondX = 0.66f;
                firstY = 0.34f; secondY = 0.66f;
                break;
        }
        float radius = cell * 0.075f;
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(x + cell * firstX, y + cell * firstY, radius * 1.5f, paint);
        canvas.drawCircle(x + cell * secondX, y + cell * secondY, radius * 1.5f, paint);
        paint.setColor(color(R.color.snake_eye));
        canvas.drawCircle(x + cell * firstX, y + cell * firstY, radius * 0.76f, paint);
        canvas.drawCircle(x + cell * secondX, y + cell * secondY, radius * 0.76f, paint);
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

    private final class BoardView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BoardView() {
            super(activity);
            // Keep the default HWUI path; repaint only after a real game-state change.
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cell = Math.min(getWidth() / (float) SnakeEngine.WIDTH,
                    getHeight() / (float) SnakeEngine.HEIGHT);
            float left = (getWidth() - cell * SnakeEngine.WIDTH) / 2f;
            float top = (getHeight() - cell * SnakeEngine.HEIGHT) / 2f;
            canvas.save();
            canvas.translate(left, top);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color(R.color.snake_board_background));
            canvas.drawRect(0, 0, cell * SnakeEngine.WIDTH,
                    cell * SnakeEngine.HEIGHT, paint);
            paint.setColor(color(R.color.snake_grid_line));
            paint.setStrokeWidth(Math.max(0.7f, cell * 0.018f));
            for (int column = 0; column <= SnakeEngine.WIDTH; column++) {
                float x = column * cell;
                canvas.drawLine(x, 0, x, cell * SnakeEngine.HEIGHT, paint);
            }
            for (int row = 0; row <= SnakeEngine.HEIGHT; row++) {
                float y = row * cell;
                canvas.drawLine(0, y, cell * SnakeEngine.WIDTH, y, paint);
            }

            if (engine.foodCell() >= 0) {
                int food = engine.foodCell();
                drawFood(canvas, paint, (food % SnakeEngine.WIDTH) * cell,
                        (food / SnakeEngine.WIDTH) * cell, cell);
            }

            for (int index = engine.length() - 1; index >= 0; index--) {
                int bodyCell = engine.cellAt(index);
                float x = (bodyCell % SnakeEngine.WIDTH) * cell;
                float y = (bodyCell / SnakeEngine.WIDTH) * cell;
                boolean head = index == 0;
                drawSegment(canvas, paint, x, y, cell,
                        color(head ? R.color.snake_head : R.color.snake_body), head);
                if (head) drawEyes(canvas, paint, x, y, cell, engine.direction());
            }
            canvas.restore();

            if (engine.isPaused() || engine.isGameOver()) {
                drawBoardOverlay(canvas, engine.hasWon() ? "GARDEN COMPLETE"
                        : engine.isGameOver() ? "RUN OVER" : "PAUSED");
            }
        }

        private void drawBoardOverlay(Canvas canvas, String label) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xBFFFFFFF);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setColor(color(R.color.arcade_ink));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            paint.setTextSize(dp(18));
            canvas.drawText(label, getWidth() / 2f, getHeight() / 2f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_UP, "Move up"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_RIGHT, "Move right"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_DOWN, "Move down"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_LEFT, "Move left"));
        }

        @Override
        public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
            switch (action) {
                case ACTION_UP: queueDirection(SnakeEngine.UP, this); return true;
                case ACTION_RIGHT: queueDirection(SnakeEngine.RIGHT, this); return true;
                case ACTION_DOWN: queueDirection(SnakeEngine.DOWN, this); return true;
                case ACTION_LEFT: queueDirection(SnakeEngine.LEFT, this); return true;
                default: return super.performAccessibilityAction(action, arguments);
            }
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_W:
                    queueDirection(SnakeEngine.UP, this); return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_D:
                    queueDirection(SnakeEngine.RIGHT, this); return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_S:
                    queueDirection(SnakeEngine.DOWN, this); return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_A:
                    queueDirection(SnakeEngine.LEFT, this); return true;
                case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_ENTER:
                    togglePause(); return true;
                default:
                    return super.onKeyDown(keyCode, event);
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
