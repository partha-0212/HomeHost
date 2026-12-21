package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Native, touch-first Sudoku gameplay screen registered in the six-game arcade. */
public final class SudokuGameScreen extends ScrollView {
    private static final int ACTION_SELECT_CELL_BASE = 0x00F42000;
    private static final String SCREEN_VERSION = "SDKSCREEN2";
    private static final String PENDING_STATE_VERSION = "SDKPENDING1";
    private static final String[] DIFFICULTIES = {"Beginner", "Medium", "Hard", "Expert"};
    private static final ExecutorService PUZZLE_GENERATOR = Executors.newSingleThreadExecutor(task -> {
        Thread worker = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            task.run();
        }, "MochiSudokuGenerator");
        worker.setDaemon(true);
        return worker;
    });

    private final Activity activity;
    private final Runnable onBack;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (!timerRunning || shuttingDown) return;
            elapsedSeconds++;
            refreshStats();
            handler.postDelayed(this, 1000L);
        }
    };

    private SudokuEngine engine;
    private LinearLayout page;
    private SudokuBoardView boardView;
    private TextView timeValue;
    private TextView mistakesValue;
    private TextView bestValue;
    private TextView statusValue;
    private TextView difficultyButton;
    private TextView notesButton;
    private MochiCompanionView companion;
    private final MochiGameSessionController gameSession;
    private boolean notesEnabled;
    private boolean timerRunning;
    private boolean shuttingDown;
    private boolean solutionRecorded;
    private boolean generatingPuzzle;
    private boolean routeVisible;
    private String pendingDifficulty;
    private int generationRequestId;
    private Future<?> generationTask;
    private int selectedIndex = 40;
    private long elapsedSeconds;

    public SudokuGameScreen(Activity activity, Runnable onBack, String restoredState, MochiGameSessionController gameSession) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;
        this.gameSession = gameSession;
        restoreScreen(restoredState);
        if (engine == null && !generatingPuzzle) {
            engine = SudokuStore.loadSavedGame(activity);
            elapsedSeconds = SudokuStore.loadElapsedSeconds(activity);
        }
        if (engine == null && !generatingPuzzle) {
            pendingDifficulty = SettingsStore.getChoice(activity,
                    SettingsStore.gameKey("sudoku", "difficulty"), "Medium");
            generatingPuzzle = true;
            elapsedSeconds = 0L;
        }
        if (engine != null && (selectedIndex < 0 || selectedIndex >= SudokuEngine.CELL_COUNT
                || engine.isGiven(selectedIndex))) selectedIndex = firstEditableCell();
        solutionRecorded = engine != null && engine.isSolved();
        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setBackgroundColor(color(R.color.arcade_background));
        buildScreen();
        refresh();
        if (generatingPuzzle) startPuzzleGeneration(pendingDifficulty);
    }

    /** Starts/resumes the elapsed-time clock when this route becomes visible. */
    public void onShown() {
        routeVisible = true;
        if (generatingPuzzle) {
            if (generationTask == null && !shuttingDown) startPuzzleGeneration(pendingDifficulty);
            status("Making a fresh puzzle. This stays off the UI thread.");
            return;
        }
        if (engine == null || shuttingDown) return;
        if (companion != null) companion.start(engine.isSolved()
                ? MochiCompanionBrain.Event.SOLVED : MochiCompanionBrain.Event.GAME_START);
        if (!engine.isSolved() && !timerRunning) {
            timerRunning = true;
            handler.postDelayed(clockTick, 1000L);
        }
        if (engine.isSolved()) MochiAudioController.stopMusic(activity);
        else MochiAudioController.startGameMusic(activity, "sudoku");
        refresh();
        post(this::requestFocus);
    }

    public String saveState() {
        if (generatingPuzzle) return PENDING_STATE_VERSION + "|"
                + SudokuEngine.normalizeDifficulty(pendingDifficulty);
        return engine == null ? null : SCREEN_VERSION + "|" + elapsedSeconds
                + "|" + selectedIndex + "|" + (notesEnabled ? "1" : "0")
                + "|" + engine.serialize();
    }

    public boolean isPaused() {
        return generatingPuzzle || !timerRunning || engine == null || engine.isSolved();
    }

    public void pauseForLifecycle() { pauseForRouteChange(); }

    public void pauseForRouteChange() {
        routeVisible = false;
        stopClock();
        cancelPuzzleGeneration();
        if (engine != null && !generatingPuzzle) {
            SudokuStore.saveProgress(activity, engine, elapsedSeconds);
        }
        MochiAudioController.stopMusic(activity);
    }

    public void shutdown() {
        shuttingDown = true;
        routeVisible = false;
        stopClock();
        cancelPuzzleGeneration();
        handler.removeCallbacksAndMessages(null);
    }

    private void cancelPuzzleGeneration() {
        generationRequestId++;
        Future<?> task = generationTask;
        generationTask = null;
        if (task != null) task.cancel(true);
    }

    private void startPuzzleGeneration(String difficulty) {
        if (shuttingDown) return;
        cancelPuzzleGeneration();
        pendingDifficulty = SudokuEngine.normalizeDifficulty(difficulty);
        generatingPuzzle = true;
        solutionRecorded = false;
        stopClock();
        SettingsStore.putChoice(activity,
                SettingsStore.gameKey("sudoku", "difficulty"), pendingDifficulty);
        MochiAudioController.stopMusic(activity);
        status("Making a fresh " + pendingDifficulty.toLowerCase(Locale.ROOT) + " puzzle…");
        if (difficultyButton != null) difficultyButton.setText(pendingDifficulty + " · making");
        if (notesButton != null) notesButton.setEnabled(false);
        if (boardView != null) boardView.invalidate();

        final int requestId = generationRequestId;
        final String requestedDifficulty = pendingDifficulty;
        generationTask = PUZZLE_GENERATOR.submit(() -> {
            SudokuEngine generated = null;
            try {
                generated = SudokuEngine.newPuzzle(requestedDifficulty, new Random());
            } catch (CancellationException ignored) {
                // A route/lifecycle change cancelled this CPU-bound request.
            } catch (RuntimeException exception) {
                android.util.Log.w("MochiSudoku", "Puzzle generation failed.", exception);
            }
            final SudokuEngine result = generated;
            handler.post(() -> {
                if (shuttingDown || requestId != generationRequestId) return;
                generationTask = null;
                if (result == null) {
                    generatingPuzzle = false;
                    if (engine == null) status("Puzzle generation failed. Tap New puzzle to retry.");
                    else status("Could not make the new puzzle. Your previous board is still safe.");
                    refresh();
                    return;
                }
                engine = result;
                generatingPuzzle = false;
                pendingDifficulty = null;
                SudokuStore.clearActiveGame(activity);
                selectedIndex = firstEditableCell();
                elapsedSeconds = 0L;
                notesEnabled = false;
                solutionRecorded = false;
                refresh();
                if (routeVisible) onShown();
            });
        });
    }

    private void restoreScreen(String encoded) {
        if (encoded == null || encoded.isEmpty()) return;
        try {
            if (encoded.startsWith(PENDING_STATE_VERSION + "|")) {
                String[] fields = encoded.split("\\|", 2);
                if (fields.length != 2) throw new IllegalArgumentException("Invalid pending Sudoku state.");
                pendingDifficulty = SudokuEngine.normalizeDifficulty(fields[1]);
                generatingPuzzle = true;
            } else if (encoded.startsWith(SCREEN_VERSION + "|")) {
                String[] fields = encoded.split("\\|", 5);
                if (fields.length != 5) throw new IllegalArgumentException("Invalid Sudoku screen state.");
                elapsedSeconds = Math.max(0L, Long.parseLong(fields[1]));
                int restoredSelection = Integer.parseInt(fields[2]);
                selectedIndex = restoredSelection >= 0 && restoredSelection < SudokuEngine.CELL_COUNT
                        ? restoredSelection : 40;
                notesEnabled = "1".equals(fields[3]);
                engine = SudokuEngine.restore(fields[4]);
            } else if (encoded.startsWith("SDKSCREEN1|")) {
                String[] fields = encoded.split("\\|", 3);
                elapsedSeconds = Math.max(0L, Long.parseLong(fields[1]));
                selectedIndex = 40;
                notesEnabled = false;
                engine = SudokuEngine.restore(fields[2]);
            } else {
                engine = SudokuEngine.restore(encoded);
            }
        } catch (RuntimeException ignored) {
            engine = null;
            elapsedSeconds = 0L;
        }
    }

    private void buildScreen() {
        int widthDp = activity.getResources().getConfiguration().screenWidthDp;
        int insetDp = widthDp < 600 ? 16 : 24;
        page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(insetDp), dp(14), dp(insetDp), dp(26));
        page.setFocusable(true);
        addView(page, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        page.addView(buildToolbar(), matchWrap());
        TextView heading = text("A little logic goes a long way.", 21, true,
                R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        page.addView(heading, topMargin(matchWrap(), 14));
        TextView subheading = text(
                "Fill every row, column and 3 × 3 box with the numbers 1–9.",
                13, false, R.color.arcade_ink_muted);
        page.addView(subheading, topMargin(matchWrap(), 5));

        LinearLayout stats = new LinearLayout(activity);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        stats.addView(statCard("TIME", timeValue = text("00:00", 17, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 7));
        stats.addView(statCard("MISTAKES", mistakesValue = text("0", 17, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 7));
        stats.addView(statCard("BEST", bestValue = text("--:--", 17, true,
                R.color.arcade_ink)), weightParams(1f, 0, 0, 0));
        page.addView(stats, topMargin(matchWrap(), 16));

        LinearLayout boardFrame = new LinearLayout(activity);
        boardFrame.setGravity(Gravity.CENTER);
        boardFrame.setPadding(dp(8), dp(8), dp(8), dp(8));
        boardFrame.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 22, 1));
        int boardDp = Math.max(264, Math.min(420, widthDp - insetDp * 2 - 16));
        boardView = new SudokuBoardView();
        boardView.setFocusable(true);
        boardView.setContentDescription("Sudoku 9 by 9 puzzle board. Select a cell, then enter a digit.");
        boardFrame.addView(boardView, new LinearLayout.LayoutParams(dp(boardDp), dp(boardDp)));
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameParams.topMargin = dp(16);
        page.addView(boardFrame, frameParams);

        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        difficultyButton = actionButton("Medium", false, () -> cycleDifficulty());
        toolbar.addView(difficultyButton, weightParams(1f, 0, 0, 8));
        notesButton = actionButton("Notes off", false, () -> {
            notesEnabled = !notesEnabled;
            refresh();
        });
        toolbar.addView(notesButton, weightParams(1f, 0, 0, 0));
        page.addView(toolbar, topMargin(matchWrap(), 14));

        TextView keypadLabel = text("ENTER A NUMBER", 10, true, R.color.arcade_ink_muted);
        keypadLabel.setLetterSpacing(0.12f);
        page.addView(keypadLabel, topMargin(matchWrap(), 14));
        for (int row = 0; row < 2; row++) {
            LinearLayout keys = new LinearLayout(activity);
            keys.setOrientation(LinearLayout.HORIZONTAL);
            int start = row == 0 ? 1 : 6;
            int end = row == 0 ? 5 : 9;
            for (int digit = start; digit <= end; digit++) {
                final int value = digit;
                TextView key = actionButton(Integer.toString(digit), true,
                        () -> enterDigit(value));
                key.setTextSize(19);
                keys.addView(key, weightParams(1f, 0, 0, digit == end ? 0 : 6));
            }
            page.addView(keys, topMargin(matchWrap(), 7));
        }

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(actionButton("Erase", false, () -> eraseSelected()),
                weightParams(1f, 0, 0, 6));
        actions.addView(actionButton("Hint", false, () -> useHint()),
                weightParams(1f, 0, 0, 6));
        actions.addView(actionButton("Check", true, () -> checkBoard()),
                weightParams(1f, 0, 0, 0));
        page.addView(actions, topMargin(matchWrap(), 9));

        statusValue = text("Choose a cell and place a number. Notes help track candidates.",
                12, false, R.color.arcade_ink_muted);
        statusValue.setGravity(Gravity.CENTER);
        statusValue.setPadding(dp(10), dp(12), dp(10), dp(12));
        statusValue.setBackground(surface(color(R.color.arcade_surface_subtle),
                color(R.color.arcade_outline), 14, 1));
        page.addView(statusValue, topMargin(matchWrap(), 12));

        TextView newPuzzle = actionButton("New puzzle", false, this::confirmNewPuzzle);
        page.addView(newPuzzle, topMargin(matchWrap(), 12));

        companion = new MochiCompanionView(activity, MochiCompanionBrain.Game.SUDOKU,
                boardDp, MochiCompanionView.Placement.LOWER_DOCK, animationsEnabled(), gameSession);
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
        TextView title = text("SUDOKU", 12, true, R.color.arcade_ink_muted);
        title.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(12);
        toolbar.addView(title, titleParams);
        return toolbar;
    }

    private View statCard(String label, TextView value) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(7), dp(10));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 14, 1));
        TextView caption = text(label, 9, true, R.color.arcade_ink_muted);
        caption.setLetterSpacing(0.1f);
        card.addView(caption, matchWrap());
        value.setPadding(0, dp(4), 0, 0);
        card.addView(value, matchWrap());
        return card;
    }

    private TextView actionButton(String label, boolean emphasized, Runnable action) {
        TextView button = text(label, 13, true, emphasized
                ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(46));
        button.setPadding(dp(10), dp(8), dp(10), dp(8));
        button.setBackground(surface(color(emphasized
                        ? R.color.arcade_accent_primary : R.color.arcade_surface),
                color(emphasized ? R.color.arcade_accent_primary : R.color.arcade_outline),
                14, 1));
        button.setFocusable(true);
        button.setClickable(true);
        button.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            action.run();
        });
        return button;
    }

    private void enterDigit(int digit) {
        if (generatingPuzzle || engine == null) return;
        boolean changed = notesEnabled
                ? engine.toggleNote(selectedIndex, digit)
                : engine.setValue(selectedIndex, digit);
        if (!changed) {
            MochiAudioController.playSudokuInvalid(activity);
            status("That number conflicts with the row, column or box, or the cell is fixed.");
            return;
        }
        if(companion!=null)companion.onAcceptedMove();
        MochiAudioController.playSudokuCellSelect(activity);
        if (companion != null) {
            companion.say(notesEnabled ? MochiCompanionBrain.Event.PROGRESS
                    : engine.hasMistake(selectedIndex)
                        ? MochiCompanionBrain.Event.PROGRESS
                        : engine.remainingCells() <= 4
                            ? MochiCompanionBrain.Event.FINAL_CELLS
                            : MochiCompanionBrain.Event.CORRECT_ENTRY, digit);
        }
        afterBoardChange();
    }

    private void eraseSelected() {
        if (generatingPuzzle || engine == null) return;
        if (!engine.erase(selectedIndex)) {
            MochiAudioController.playSudokuInvalid(activity);
            return;
        }
        if(companion!=null)companion.onAcceptedMove();
        afterBoardChange();
    }

    private void useHint() {
        if (generatingPuzzle || engine == null) return;
        int index = engine.revealHint();
        if (index < 0) {
            status(engine.isSolved() ? "Puzzle complete." : "There are no empty cells to hint.");
            return;
        }
        if(companion!=null)companion.onAcceptedMove();
        selectedIndex = index;
        notesEnabled = false;
        MochiAudioController.playSudokuCellSelect(activity);
        if (companion != null) companion.say(MochiCompanionBrain.Event.HINT_USED, 0L);
        afterBoardChange();
        if (!engine.isSolved()) status("Mochi gave you one cell. Keep solving the rest.");
    }

    private void checkBoard() {
        if (generatingPuzzle || engine == null) return;
        if (engine.isSolved()) {
            status("Perfectly solved. Lovely work!");
            return;
        }
        int mistakes = engine.mistakeCount();
        if (mistakes > 0) {
            MochiAudioController.playSudokuInvalid(activity);
            status(mistakes + (mistakes == 1 ? " entry is" : " entries are")
                    + " incorrect. Check the softly highlighted cells.");
        } else if (engine.isComplete()) {
            status("The grid is full, but some entries need another look.");
        } else {
            status("No incorrect entries so far. " + engine.remainingCells() + " cells remain.");
            MochiAudioController.playUiConfirm(activity);
        }
        refresh();
    }

    private void afterBoardChange() {
        boolean solvedNow = engine.isSolved() && !solutionRecorded;
        refresh();
        if (solvedNow) {
            solutionRecorded = true;
            stopClock();
            SudokuStore.recordSolved(activity, engine, elapsedSeconds);
            MochiAudioController.playSudokuSolved(activity);
            if (companion != null) companion.say(MochiCompanionBrain.Event.SOLVED, 0L);
            status("Puzzle solved. A clean sweep!");
            refreshStats();
        }
    }

    private void cycleDifficulty() {
        if (generatingPuzzle || engine == null) return;
        int selected = 0;
        for (int index = 0; index < DIFFICULTIES.length; index++) {
            if (DIFFICULTIES[index].equals(engine.difficulty())) selected = index;
        }
        final int selectedDifficulty = selected;
        new AlertDialog.Builder(activity)
                .setTitle("Choose Sudoku difficulty")
                .setSingleChoiceItems(DIFFICULTIES, selectedDifficulty, (dialog, which) -> {
                    dialog.dismiss();
                    if (which != selectedDifficulty) startNewPuzzle(DIFFICULTIES[which]);
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void confirmNewPuzzle() {
        if (generatingPuzzle) return;
        if (engine == null) {
            startPuzzleGeneration(pendingDifficulty == null ? "Medium" : pendingDifficulty);
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle("Start another puzzle?")
                .setMessage("Your current board will be replaced. Your best time will stay saved.")
                .setNegativeButton("Keep playing", (dialog, which) -> {
                    MochiAudioController.playUiCancel(activity);
                    dialog.dismiss();
                })
                .setPositiveButton("New puzzle", (dialog, which) -> {
                    MochiAudioController.playUiConfirm(activity);
                    startNewPuzzle(engine.difficulty());
                })
                .show();
    }

    private void startNewPuzzle(String difficulty) {
        startPuzzleGeneration(difficulty);
    }

    private void refresh() {
        if (difficultyButton != null) {
            difficultyButton.setText(generatingPuzzle ? pendingDifficulty + " · making"
                    : engine == null ? (pendingDifficulty == null ? "Preparing…" : pendingDifficulty + " · retry")
                    : engine.difficulty());
            difficultyButton.setEnabled(!generatingPuzzle && engine != null);
        }
        if (notesButton != null) {
            notesButton.setText(notesEnabled ? "Notes on" : "Notes off");
            notesButton.setEnabled(!generatingPuzzle && engine != null);
        }
        if (boardView != null) boardView.invalidate();
        refreshStats();
    }

    private void refreshStats() {
        if (timeValue != null) timeValue.setText(formatTime(elapsedSeconds));
        if (mistakesValue != null) mistakesValue.setText(engine == null ? "—"
                : Integer.toString(engine.mistakeCount()));
        if (bestValue != null) {
            long best = engine == null
                    ? SudokuStore.bestTimeSeconds(activity,
                        pendingDifficulty == null ? "Medium" : pendingDifficulty)
                    : SudokuStore.bestTimeSeconds(activity, engine.difficulty());
            bestValue.setText(best == 0L ? "--:--" : formatTime(best));
        }
        if (boardView != null) boardView.invalidate();
        if (engine != null && !generatingPuzzle && !solutionRecorded) {
            SudokuStore.saveProgress(activity, engine, elapsedSeconds);
        }
    }

    private void status(String message) {
        if (statusValue != null) statusValue.setText(message);
    }

    private void selectCell(int index) {
        if (generatingPuzzle || engine == null
                || index < 0 || index >= SudokuEngine.CELL_COUNT) return;
        selectedIndex = index;
        MochiAudioController.playSudokuCellSelect(activity);
        SettingsStore.performHapticOnly(boardView);
        refresh();
    }

    private void stopClock() {
        timerRunning = false;
        handler.removeCallbacks(clockTick);
        if (engine != null) SudokuStore.saveProgress(activity, engine, elapsedSeconds);
    }

    private int firstEditableCell() {
        if (engine == null) return 40;
        for (int index = 0; index < SudokuEngine.CELL_COUNT; index++) {
            if (!engine.isGiven(index)) return index;
        }
        return 40;
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("sudoku", "animations"), true);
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

    private final class SudokuBoardView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cellRect = new RectF();

        SudokuBoardView() {
            super(activity);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (engine == null) {
                canvas.drawColor(color(R.color.sudoku_cell_plain));
                paint.setColor(color(R.color.arcade_ink_muted));
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(dp(15));
                canvas.drawText("MAKING YOUR PUZZLE", getWidth() / 2f, getHeight() / 2f, paint);
                paint.setTypeface(Typeface.DEFAULT);
                return;
            }
            float cell = Math.min(getWidth(), getHeight()) / 9f;
            int selectedRow = selectedIndex / 9;
            int selectedColumn = selectedIndex % 9;
            int selectedValue = engine.valueAt(selectedIndex);
            for (int index = 0; index < 81; index++) {
                int row = index / 9;
                int column = index % 9;
                float left = column * cell;
                float top = row * cell;
                cellRect.set(left, top, left + cell, top + cell);
                int fill = R.color.sudoku_cell_plain;
                if (row == selectedRow || column == selectedColumn
                        || (row / 3 == selectedRow / 3 && column / 3 == selectedColumn / 3)) {
                    fill = R.color.sudoku_cell_related;
                }
                if (selectedValue != 0 && engine.valueAt(index) == selectedValue) {
                    fill = R.color.sudoku_cell_same;
                }
                if (engine.hasMistake(index)) fill = R.color.sudoku_cell_error;
                if (index == selectedIndex) fill = R.color.sudoku_cell_selected;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color(fill));
                canvas.drawRect(cellRect, paint);

                int value = engine.valueAt(index);
                if (value != 0) {
                    paint.setColor(color(engine.hasMistake(index)
                            ? R.color.arcade_state_error
                            : engine.isGiven(index) ? R.color.arcade_ink
                            : R.color.arcade_accent_primary));
                    paint.setTypeface(engine.isGiven(index) ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(cell * 0.57f);
                    Paint.FontMetrics fm = paint.getFontMetrics();
                    float baseline = top + cell / 2f - (fm.ascent + fm.descent) / 2f;
                    canvas.drawText(Integer.toString(value), left + cell / 2f, baseline, paint);
                } else {
                    drawNotes(canvas, index, left, top, cell);
                }
            }

            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color(R.color.sudoku_board_grid));
            paint.setStrokeWidth(Math.max(dp(1), cell * 0.018f));
            for (int line = 0; line <= 9; line++) {
                float position = line * cell;
                canvas.drawLine(position, 0, position, cell * 9, paint);
                canvas.drawLine(0, position, cell * 9, position, paint);
            }
            paint.setColor(color(R.color.sudoku_board_box_outline));
            paint.setStrokeWidth(Math.max(dp(2), cell * 0.045f));
            for (int line = 0; line <= 9; line += 3) {
                float position = line * cell;
                canvas.drawLine(position, 0, position, cell * 9, paint);
                canvas.drawLine(0, position, cell * 9, position, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawNotes(Canvas canvas, int index, float left, float top, float cell) {
            int mask = engine.notesAt(index);
            if (mask == 0) return;
            paint.setTypeface(Typeface.DEFAULT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(cell * 0.20f);
            paint.setColor(color(R.color.sudoku_note_ink));
            Paint.FontMetrics fm = paint.getFontMetrics();
            float offset = cell / 3f;
            for (int digit = 1; digit <= 9; digit++) {
                if ((mask & (1 << digit)) == 0) continue;
                float x = left + ((digit - 1) % 3 + 0.5f) * offset;
                float y = top + ((digit - 1) / 3 + 0.5f) * offset
                        - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(Integer.toString(digit), x, y, paint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (generatingPuzzle || engine == null) return true;
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                float cell = Math.min(getWidth(), getHeight()) / 9f;
                int column = (int) (event.getX() / cell);
                int row = (int) (event.getY() / cell);
                if (row >= 0 && row < 9 && column >= 0 && column < 9) {
                    selectCell(row * 9 + column);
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
            if (engine == null || generatingPuzzle) {
                info.setContentDescription("Sudoku puzzle is being prepared. Please wait.");
                return;
            }
            info.setContentDescription("Sudoku grid, 9 rows and 9 columns. "
                    + engine.remainingCells() + " empty cells remain.");
            for (int index = 0; index < 81; index++) {
                int row = index / 9 + 1;
                int column = index % 9 + 1;
                int value = engine.valueAt(index);
                String description = "Select row " + row + ", column " + column
                        + (value == 0 ? ", empty" : ", " + value)
                        + (engine.isGiven(index) ? ", fixed clue" : ", editable");
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_SELECT_CELL_BASE + index, description));
            }
        }

        @Override public boolean performAccessibilityAction(int action, android.os.Bundle args) {
            if (generatingPuzzle || engine == null) return false;
            int index = action - ACTION_SELECT_CELL_BASE;
            if (index >= 0 && index < 81) {
                selectCell(index);
                return true;
            }
            return super.performAccessibilityAction(action, args);
        }
    }
}
