package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.Random;

/** Native Minesweeper gameplay screen with reveal/flag modes and a scrollable expert board. */
public final class MinesweeperGameScreen extends ScrollView {
    private static final int ACTION_REVEAL_CELL_BASE = 0x00F43000;
    private static final String SCREEN_VERSION = "MNSSCREEN1";
    private static final int CELL_DP = 42;

    private final Activity activity;
    private final Runnable onBack;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (!timerRunning || shuttingDown || engine.isGameOver()) return;
            elapsedSeconds++;
            refreshStats();
            handler.postDelayed(this, 1000L);
        }
    };

    private MinesweeperEngine engine;
    private LinearLayout page;
    private MineBoardView boardView;
    private HorizontalScrollView boardScroll;
    private LinearLayout difficultySelector;
    private TextView mineValue;
    private MochiCompanionView companion;
    private final MochiGameSessionController gameSession;
    private TextView timeValue;
    private TextView bestValue;
    private TextView statusValue;
    private TextView modeButton;
    private boolean flagMode;
    private boolean timerRunning;
    private boolean shuttingDown;
    private boolean resultRecorded;
    private long elapsedSeconds;

    public MinesweeperGameScreen(Activity activity, Runnable onBack, String restoredState, MochiGameSessionController gameSession) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;
        this.gameSession = gameSession;
        restoreScreen(restoredState);
        if (engine == null) {
            engine = MinesweeperStore.loadSavedGame(activity);
            elapsedSeconds = MinesweeperStore.loadElapsedSeconds(activity);
        }
        if (engine == null) {
            String difficulty = SettingsStore.getChoice(activity,
                    SettingsStore.gameKey("minesweeper", "difficulty"), "Beginner");
            engine = MinesweeperEngine.newGame(difficulty, new Random());
            elapsedSeconds = 0L;
        }
        resultRecorded = engine.isWon();
        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setBackgroundColor(color(R.color.arcade_background));
        buildScreen();
        refresh();
    }

    public void onShown() {
        if (companion != null) companion.start(engine.isGameOver()
                ? (engine.isWon() ? MochiCompanionBrain.Event.CLEARED : MochiCompanionBrain.Event.MINE_HIT)
                : engine.isInitialized() ? MochiCompanionBrain.Event.PROGRESS
                : MochiCompanionBrain.Event.GAME_START);
        if (engine.isInitialized() && !engine.isGameOver() && !timerRunning && !shuttingDown) {
            timerRunning = true;
            handler.postDelayed(clockTick, 1000L);
        }
        if (!engine.isGameOver()) MochiAudioController.startGameMusic(activity, "minesweeper");
        else MochiAudioController.stopMusic(activity);
        refresh();
        post(this::requestFocus);
    }

    public String saveState() {
        return engine == null ? null : SCREEN_VERSION + "|" + elapsedSeconds + "|"
                + (flagMode ? "1" : "0") + "|" + engine.serialize();
    }

    public boolean isPaused() { return engine == null || engine.isGameOver(); }

    public void pauseForLifecycle() { pauseForRouteChange(); }

    public void pauseForRouteChange() {
        stopClock();
        if (engine != null) MinesweeperStore.saveProgress(activity, engine, elapsedSeconds);
        MochiAudioController.stopMusic(activity);
    }

    public void shutdown() {
        shuttingDown = true;
        stopClock();
        handler.removeCallbacksAndMessages(null);
    }

    private void restoreScreen(String encoded) {
        if (encoded == null || encoded.isEmpty()) return;
        try {
            if (encoded.startsWith(SCREEN_VERSION + "|")) {
                String[] fields = encoded.split("\\|", 4);
                elapsedSeconds = Math.max(0L, Long.parseLong(fields[1]));
                flagMode = "1".equals(fields[2]);
                engine = MinesweeperEngine.restore(fields[3]);
            } else {
                engine = MinesweeperEngine.restore(encoded);
            }
        } catch (RuntimeException ignored) {
            engine = null;
            elapsedSeconds = 0L;
            flagMode = false;
        }
    }

    private void buildScreen() {
        int widthDp = activity.getResources().getConfiguration().screenWidthDp;
        int insetDp = widthDp < 600 ? 16 : 24;
        page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(insetDp), dp(14), dp(insetDp), dp(26));
        addView(page, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        page.addView(buildToolbar(), matchWrap());
        TextView heading = text("Every number is a clue.", 21, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        page.addView(heading, topMargin(matchWrap(), 14));
        page.addView(text("Reveal the safe squares. Mark the mines. One wrong reveal ends the run.",
                13, false, R.color.arcade_ink_muted), topMargin(matchWrap(), 5));

        LinearLayout stats = new LinearLayout(activity);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.addView(statCard("MINES LEFT", mineValue = text("10", 18, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 7));
        stats.addView(statCard("TIME", timeValue = text("00:00", 18, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 7));
        stats.addView(statCard("BEST", bestValue = text("--:--", 18, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 0));
        page.addView(stats, topMargin(matchWrap(), 16));

        difficultySelector = new LinearLayout(activity);
        difficultySelector.setOrientation(LinearLayout.HORIZONTAL);
        for (String label : new String[]{"Beginner", "Intermediate", "Expert"}) {
            TextView preset = actionButton(label, label.equals(engine.difficulty()),
                    () -> confirmDifficulty(label));
            preset.setTag(label);
            difficultySelector.addView(preset, weightParams(1f, 0, 0, 5));
        }
        page.addView(difficultySelector, topMargin(matchWrap(), 14));

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        modeButton = actionButton("Mode: Reveal", true, () -> toggleMode());
        actions.addView(modeButton, weightParams(1f, 0, 0, 7));
        actions.addView(actionButton("New board", false, this::confirmNewGame),
                weightParams(1f, 0, 0, 0));
        page.addView(actions, topMargin(matchWrap(), 8));

        boardScroll = new HorizontalScrollView(activity);
        boardScroll.setFillViewport(false);
        boardScroll.setHorizontalScrollBarEnabled(true);
        boardScroll.setClipToPadding(false);
        boardScroll.setPadding(dp(2), dp(2), dp(2), dp(5));
        boardView = new MineBoardView();
        boardView.setFocusable(true);
        boardView.setContentDescription("Minesweeper board. Use Reveal or Flag mode before selecting a square.");
        int boardWidth = engine.columns() * CELL_DP;
        int boardHeight = engine.rows() * CELL_DP;
        boardScroll.addView(boardView, new HorizontalScrollView.LayoutParams(
                dp(boardWidth), dp(boardHeight)));
        LinearLayout.LayoutParams boardParams = matchWrap();
        boardParams.topMargin = dp(15);
        page.addView(boardScroll, boardParams);

        statusValue = text("Your first reveal is protected by an empty 3 × 3 opening.",
                12, false, R.color.arcade_ink_muted);
        statusValue.setGravity(Gravity.CENTER);
        statusValue.setPadding(dp(10), dp(12), dp(10), dp(12));
        statusValue.setBackground(surface(color(R.color.arcade_surface_subtle),
                color(R.color.arcade_outline), 14, 1));
        page.addView(statusValue, topMargin(matchWrap(), 12));

        TextView controls = text(
                "Reveal mode opens a square. Flag mode marks a suspected mine. Tap an opened number again to chord when its neighbouring flags match.",
                11, false, R.color.arcade_ink_muted);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(4), dp(8), dp(4), dp(2));
        page.addView(controls, topMargin(matchWrap(), 5));

        int boardShortSideDp = Math.min(engine.rows(), engine.columns()) * CELL_DP;
        companion = new MochiCompanionView(activity, MochiCompanionBrain.Game.MINESWEEPER,
                boardShortSideDp, MochiCompanionView.Placement.LOWER_DOCK, animationsEnabled(), gameSession);
        LinearLayout.LayoutParams companionParams = matchWrap();
        companionParams.topMargin = dp(5);
        companionParams.gravity = Gravity.END;
        page.addView(companion, companionParams);
    }

    private View buildToolbar() {
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = actionButton("‹", false, () -> onBack.run());
        back.setTextSize(28);
        back.setContentDescription("Back to arcade");
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(46)));
        TextView title = text("MINESWEEPER", 12, true, R.color.arcade_ink_muted);
        title.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.leftMargin = dp(12);
        toolbar.addView(title, params);
        return toolbar;
    }

    private View statCard(String label, TextView value) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(6), dp(10));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 14, 1));
        TextView caption = text(label, 9, true, R.color.arcade_ink_muted);
        caption.setLetterSpacing(0.08f);
        card.addView(caption, matchWrap());
        value.setPadding(0, dp(4), 0, 0);
        card.addView(value, matchWrap());
        return card;
    }

    private TextView actionButton(String label, boolean emphasized, Runnable action) {
        TextView button = text(label, 12, true, emphasized
                ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(44));
        button.setPadding(dp(7), dp(7), dp(7), dp(7));
        button.setBackground(surface(color(emphasized
                        ? R.color.arcade_accent_primary : R.color.arcade_surface),
                color(emphasized ? R.color.arcade_accent_primary : R.color.arcade_outline),
                13, 1));
        button.setFocusable(true);
        button.setClickable(true);
        button.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            action.run();
        });
        return button;
    }

    private void toggleMode() {
        flagMode = !flagMode;
        if (modeButton != null) modeButton.setText(flagMode ? "Mode: Flag" : "Mode: Reveal");
        MochiAudioController.playUiToggle(activity, flagMode);
        status(flagMode ? "Flag mode: tap a covered square to mark or unmark a mine."
                : "Reveal mode: tap a covered square to open it.");
    }

    private void confirmDifficulty(String difficulty) {
        if (difficulty.equals(engine.difficulty())) return;
        new AlertDialog.Builder(activity)
                .setTitle("Change board size?")
                .setMessage("Starting " + difficulty + " replaces the current board.")
                .setNegativeButton("Keep board", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Change", (dialog, which) -> startNewGame(difficulty))
                .show();
    }

    private void confirmNewGame() {
        new AlertDialog.Builder(activity)
                .setTitle("Start a new board?")
                .setMessage("Your current board will be replaced. Your best time stays saved.")
                .setNegativeButton("Keep playing", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("New board", (dialog, which) -> startNewGame(engine.difficulty()))
                .show();
    }

    private void startNewGame(String difficulty) {
        stopClock();
        MinesweeperStore.clearActiveGame(activity);
        SettingsStore.putChoice(activity, SettingsStore.gameKey("minesweeper", "difficulty"),
                difficulty);
        engine = MinesweeperEngine.newGame(difficulty, new Random());
        elapsedSeconds = 0L;
        flagMode = false;
        resultRecorded = false;
        if (companion != null) companion.say(MochiCompanionBrain.Event.GAME_START, 0L);
        if (modeButton != null) modeButton.setText("Mode: Reveal");
        refresh();
        onShown();
    }

    private void onCellSelected(int row, int column) {
        if (engine.isGameOver()) return;
        int result;
        if (flagMode) {
            if (!engine.toggleFlag(row, column)) return;
            if(companion!=null)companion.onAcceptedMove();
            MochiAudioController.playMinesweeperFlag(activity);
            SettingsStore.performHapticOnly(boardView);
            if (companion != null) {
                if (engine.isFlagged(row, column)) {
                    companion.say(MochiCompanionBrain.Event.FLAG_PLACED, engine.remainingMines());
                    if (engine.remainingMines() <= 3) {
                        companion.say(MochiCompanionBrain.Event.LAST_MINES, engine.remainingMines());
                    }
                } else {
                    companion.say(MochiCompanionBrain.Event.PROGRESS, engine.remainingMines());
                }
            }
            result = MinesweeperEngine.RESULT_REVEALED;
        } else {
            boolean wasInitialized = engine.isInitialized();
            result = engine.reveal(row, column);
            if (result == MinesweeperEngine.RESULT_NO_CHANGE) return;
            if(companion!=null)companion.onAcceptedMove();
            if (result == MinesweeperEngine.RESULT_EXPLODED) {
                stopClock();
                MochiAudioController.playMinesweeperMineHit(activity);
                MochiAudioController.stopMusic(activity);
                if (companion != null) companion.say(MochiCompanionBrain.Event.MINE_HIT, 0L);
                status("Mine hit. The board is shown; start a fresh round when ready.");
            } else if (result == MinesweeperEngine.RESULT_WON) {
                stopClock();
                MochiAudioController.playMinesweeperBoardCleared(activity);
                MochiAudioController.stopMusic(activity);
                if (!resultRecorded) {
                    resultRecorded = true;
                    MinesweeperStore.recordWin(activity, engine, elapsedSeconds);
                }
                if (companion != null) companion.say(MochiCompanionBrain.Event.CLEARED, 0L);
                status("Board cleared. Every safe square is open. Nicely done!");
            } else {
                MochiAudioController.playMinesweeperReveal(activity);
                if (companion != null) {
                    int clue = engine.adjacentMinesAt(row, column);
                    companion.say(clue > 0 ? MochiCompanionBrain.Event.NUMBER_CLUE
                            : MochiCompanionBrain.Event.SAFE_REVEAL, clue);
                    if (engine.remainingMines() <= 3) {
                        companion.say(MochiCompanionBrain.Event.LAST_MINES, engine.remainingMines());
                    }
                }
                if (!wasInitialized && engine.isInitialized()) {
                    timerRunning = true;
                    handler.removeCallbacks(clockTick);
                    handler.postDelayed(clockTick, 1000L);
                }
                status("Good. Read the numbers, then use them to place flags.");
            }
        }
        refresh();
    }

    private void refresh() {
        if (mineValue != null) mineValue.setText(Integer.toString(engine.remainingMines()));
        if (timeValue != null) timeValue.setText(formatTime(elapsedSeconds));
        if (bestValue != null) {
            long best = MinesweeperStore.bestTimeSeconds(activity, engine.difficulty());
            bestValue.setText(best == 0L ? "--:--" : formatTime(best));
        }
        if (boardView != null) boardView.invalidate();
        if (modeButton != null) modeButton.setText(flagMode ? "Mode: Flag" : "Mode: Reveal");
        styleDifficultyButtons();
        updateBoardSizeIfNeeded();
        MinesweeperStore.saveProgress(activity, engine, elapsedSeconds);
    }

    private void styleDifficultyButtons() {
        if (difficultySelector == null) return;
        for (int index = 0; index < difficultySelector.getChildCount(); index++) {
            View child = difficultySelector.getChildAt(index);
            if (!(child instanceof TextView)) continue;
            String label = String.valueOf(child.getTag());
            boolean selected = label.equals(engine.difficulty());
            ((TextView) child).setTextColor(color(selected
                    ? R.color.arcade_on_accent : R.color.arcade_ink));
            child.setBackground(surface(color(selected
                            ? R.color.arcade_accent_primary : R.color.arcade_surface),
                    color(selected ? R.color.arcade_accent_primary : R.color.arcade_outline),
                    13, 1));
        }
    }

    private void updateBoardSizeIfNeeded() {
        if (boardView == null || boardScroll == null) return;
        ViewGroup.LayoutParams params = boardView.getLayoutParams();
        int width = dp(engine.columns() * CELL_DP);
        int height = dp(engine.rows() * CELL_DP);
        if (params.width != width || params.height != height) {
            params.width = width;
            params.height = height;
            boardView.setLayoutParams(params);
            boardScroll.scrollTo(0, 0);
        }
    }

    private void refreshStats() {
        if (mineValue != null) mineValue.setText(Integer.toString(engine.remainingMines()));
        if (timeValue != null) timeValue.setText(formatTime(elapsedSeconds));
        if (bestValue != null) {
            long best = MinesweeperStore.bestTimeSeconds(activity, engine.difficulty());
            bestValue.setText(best == 0L ? "--:--" : formatTime(best));
        }
        MinesweeperStore.saveProgress(activity, engine, elapsedSeconds);
    }

    private void status(String message) {
        if (statusValue != null) statusValue.setText(message);
    }

    private void stopClock() {
        timerRunning = false;
        handler.removeCallbacks(clockTick);
        if (engine != null) MinesweeperStore.saveProgress(activity, engine, elapsedSeconds);
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("minesweeper", "animations"), true);
    }

    private static String formatTime(long seconds) {
        long safe = Math.max(0L, seconds);
        return String.format(Locale.ROOT, "%02d:%02d", safe / 60L, safe % 60L);
    }

    private int color(int resource) {
        return activity.getResources().getColor(resource, activity.getTheme());
    }

    private GradientDrawable surface(int fill, int stroke, int radiusDp, int strokeDp) {
        return ArcadeComponents.roundedSurface(activity, fill, stroke, radiusDp, strokeDp);
    }

    private TextView text(String value, int size, boolean bold, int colour) {
        return ArcadeComponents.text(activity, value, size, color(colour),
                bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams topMargin(LinearLayout.LayoutParams params, int margin) {
        params.topMargin = dp(margin);
        return params;
    }

    private LinearLayout.LayoutParams weightParams(float weight, int left, int top, int right) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        params.leftMargin = dp(left);
        params.topMargin = dp(top);
        params.rightMargin = dp(right);
        return params;
    }

    private final class MineBoardView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cellRect = new RectF();
        private final Path path = new Path();

        MineBoardView() {
            super(activity);
            // Keep this horizontally scrolling Canvas board reliable on OEM renderers.
            // The footprint is bounded to the largest 30 × 16 Expert board.
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setWillNotDraw(false);
            setBackgroundColor(color(R.color.mine_cell_closed));
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            // HorizontalScrollView can supply an unconstrained width and an AT_MOST height.
            // This board owns its natural grid dimensions and the parent ScrollView pans vertically.
            setMeasuredDimension(dp(engine.columns() * CELL_DP), dp(engine.rows() * CELL_DP));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cell = Math.min(getWidth() / (float) engine.columns(),
                    getHeight() / (float) engine.rows());
            for (int row = 0; row < engine.rows(); row++) {
                for (int column = 0; column < engine.columns(); column++) {
                    int index = row * engine.columns() + column;
                    float left = column * cell;
                    float top = row * cell;
                    cellRect.set(left + 1f, top + 1f, left + cell - 1f, top + cell - 1f);
                    boolean revealed = engine.isRevealed(row, column);
                    boolean mine = engine.isMineShown(row, column);
                    int fill = revealed ? R.color.mine_cell_revealed : R.color.mine_cell_closed;
                    if (index == engine.explodedIndex()) fill = R.color.mine_cell_exploded;
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(color(fill));
                    canvas.drawRoundRect(cellRect, cell * 0.12f, cell * 0.12f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1f, cell * 0.035f));
                    paint.setColor(color(R.color.mine_cell_border));
                    canvas.drawRoundRect(cellRect, cell * 0.12f, cell * 0.12f, paint);
                    paint.setStyle(Paint.Style.FILL);

                    if (mine) {
                        drawMine(canvas, left + cell / 2f, top + cell / 2f, cell);
                    } else if (engine.isFlagged(row, column) && !revealed) {
                        drawFlag(canvas, left + cell / 2f, top + cell / 2f, cell);
                    } else if (revealed) {
                        int number = engine.adjacentMinesAt(row, column);
                        if (number > 0) drawNumber(canvas, number,
                                left + cell / 2f, top + cell / 2f, cell);
                    }
                }
            }
        }

        private void drawNumber(Canvas canvas, int number, float x, float y, float cell) {
            int[] colours = {
                    0, R.color.arcade_accent_primary, R.color.arcade_accent_teal,
                    R.color.arcade_accent_secondary, R.color.arcade_state_error,
                    R.color.arcade_accent_warm, R.color.arcade_ink,
                    R.color.arcade_ink_muted, R.color.arcade_ink
            };
            paint.setColor(color(colours[Math.min(number, 8)]));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(cell * 0.58f);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText(Integer.toString(number), x,
                    y - (fm.ascent + fm.descent) / 2f, paint);
        }

        private void drawFlag(Canvas canvas, float x, float y, float cell) {
            paint.setColor(color(R.color.mine_flag_ink));
            paint.setStrokeWidth(Math.max(2f, cell * 0.07f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(x - cell * 0.12f, y - cell * 0.28f,
                    x - cell * 0.12f, y + cell * 0.28f, paint);
            paint.setStyle(Paint.Style.FILL);
            path.reset();
            path.moveTo(x - cell * 0.09f, y - cell * 0.26f);
            path.lineTo(x + cell * 0.27f, y - cell * 0.13f);
            path.lineTo(x - cell * 0.09f, y + cell * 0.01f);
            path.close();
            canvas.drawPath(path, paint);
            canvas.drawLine(x - cell * 0.27f, y + cell * 0.29f,
                    x + cell * 0.10f, y + cell * 0.29f, paint);
        }

        private void drawMine(Canvas canvas, float x, float y, float cell) {
            float radius = cell * 0.19f;
            paint.setColor(color(R.color.mine_mine_ink));
            paint.setStrokeWidth(Math.max(2f, cell * 0.055f));
            for (int direction = 0; direction < 8; direction++) {
                double angle = direction * Math.PI / 4d;
                canvas.drawLine(x + (float) Math.cos(angle) * radius * 1.3f,
                        y + (float) Math.sin(angle) * radius * 1.3f,
                        x + (float) Math.cos(angle) * radius * 1.9f,
                        y + (float) Math.sin(angle) * radius * 1.9f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, radius * 1.45f, paint);
            paint.setColor(color(R.color.arcade_on_accent));
            canvas.drawCircle(x - radius * 0.38f, y - radius * 0.38f,
                    Math.max(1f, radius * 0.25f), paint);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                float cell = Math.min(getWidth() / (float) engine.columns(),
                        getHeight() / (float) engine.rows());
                int column = (int) (event.getX() / cell);
                int row = (int) (event.getY() / cell);
                if (row >= 0 && row < engine.rows()
                        && column >= 0 && column < engine.columns()) {
                    onCellSelected(row, column);
                    performClick();
                }
                return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.view.View");
            info.setContentDescription("Minesweeper grid. " + engine.rows() + " rows, "
                    + engine.columns() + " columns. " + engine.remainingMines()
                    + " mines remaining. Current mode: " + (flagMode ? "flag" : "reveal"));
            for (int row = 0; row < engine.rows(); row++) {
                for (int column = 0; column < engine.columns(); column++) {
                    int index = row * engine.columns() + column;
                    String state = engine.isRevealed(row, column)
                            ? (engine.isMineShown(row, column) ? "mine" : "revealed")
                            : engine.isFlagged(row, column) ? "flagged" : "covered";
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                            ACTION_REVEAL_CELL_BASE + index,
                            "Select row " + (row + 1) + ", column " + (column + 1) + ", " + state));
                }
            }
        }

        @Override public boolean performAccessibilityAction(int action, android.os.Bundle args) {
            int index = action - ACTION_REVEAL_CELL_BASE;
            int cells = engine.rows() * engine.columns();
            if (index >= 0 && index < cells) {
                onCellSelected(index / engine.columns(), index % engine.columns());
                return true;
            }
            return super.performAccessibilityAction(action, args);
        }
    }
}
