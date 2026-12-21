package com.homehost.redmipad;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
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

import java.util.Locale;
import java.util.Random;

/** Touch-first native screen for the arrow-clearance Maze game. */
public final class MazeGameScreen extends ScrollView {
    private final Activity activity;
    private final Runnable onBack;
    private MazeEngine engine;

    private LinearLayout page;
    private ArrowBoardView boardView;
    private TextView levelValue;
    private TextView movesValue;
    private TextView remainingValue;
    private TextView bestValue;
    private TextView statusValue;
    private TextView newPuzzleButton;
    private MochiCompanionView companion;
    private final MochiGameSessionController gameSession;
    private boolean openingReactionSent;

    public MazeGameScreen(Activity activity, Runnable onBack, String restoredState, MochiGameSessionController gameSession) {
        super(activity);
        this.activity = activity;
        this.onBack = onBack;
        this.gameSession = gameSession;

        engine = restoreState(restoredState);
        if (engine == null) engine = MazeStore.loadSavedGame(activity);
        if (engine == null) engine = MazeEngine.newPuzzle(currentDifficulty(), 1, new Random());

        MazeStore.saveProgress(activity, engine);
        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
        buildScreen();
        updateUi();
    }

    /** Refreshes the companion when the route becomes visible again. */
    public void onShown() {
        updateUi();
        if (companion != null) {
            companion.start(engine.isSolved()
                    ? MochiCompanionBrain.Event.EXIT_REACHED
                    : MochiCompanionBrain.Event.GAME_START);
        }
        post(this::requestFocus);
    }

    /** Activity recreation state remains available even with autosave disabled. */
    public String saveState() {
        return engine.serialize();
    }

    private MazeEngine restoreState(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            return MazeEngine.restore(encoded);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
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
        page.addView(buildHeading(), topMargin(matchWrap(), 18));
        page.addView(buildStats(), topMargin(matchWrap(), 14));

        int boardSizeDp = Math.min(pageWidthDp, 520);
        FrameLayout boardFrame = new FrameLayout(activity);
        boardFrame.setBackground(surface(color(R.color.maze_board_background),
                color(R.color.maze_board_outline), 22, 1));
        boardFrame.setPadding(dp(8), dp(8), dp(8), dp(8));
        boardFrame.setElevation(dp(2));

        boardView = new ArrowBoardView(activity);
        boardView.setEngine(engine);
        boardView.setContentDescription(buildBoardDescription());
        boardView.setListener(this::onArrowTapped);
        boardFrame.addView(boardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                dp(boardSizeDp), dp(boardSizeDp));
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        boardParams.topMargin = dp(16);
        page.addView(boardFrame, boardParams);

        companion = new MochiCompanionView(
                activity,
                MochiCompanionBrain.Game.MAZE,
                boardSizeDp,
                MochiCompanionView.Placement.LOWER_DOCK,
                animationsEnabled(), gameSession);
        LinearLayout.LayoutParams companionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        companionParams.topMargin = dp(4);
        companionParams.gravity = Gravity.END;
        page.addView(companion, companionParams);

        page.addView(buildStatusCard(), topMargin(matchWrap(), 12));
        page.addView(buildActions(), topMargin(matchWrap(), 12));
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

        TextView eyebrow = text("MAZE  ·  ARROW ESCAPE", 10, true,
                R.color.arcade_tile_maze_foreground);
        eyebrow.setLetterSpacing(0.12f);
        titleStack.addView(eyebrow, matchWrap());

        TextView title = text("Maze", 25, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams titleTextParams = matchWrap();
        titleTextParams.topMargin = dp(2);
        titleStack.addView(title, titleTextParams);
        return toolbar;
    }

    private View buildHeading() {
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);

        TextView title = text("Clear the way.", 23, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        heading.addView(title, matchWrap());

        TextView subtitle = text(
                "Tap an arrow only when its path to the edge is open. Clear the whole board.",
                13, false, R.color.arcade_ink_muted);
        subtitle.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subtitleParams = topMargin(matchWrap(), 5);
        heading.addView(subtitle, subtitleParams);
        return heading;
    }

    private View buildStats() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(surface(color(R.color.arcade_surface),
                color(R.color.arcade_outline), 18, 1));

        LinearLayout level = statColumn("LEVEL");
        levelValue = statValue();
        level.addView(levelValue, topMargin(matchWrap(), 3));
        card.addView(level, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout moves = statColumn("MOVES");
        movesValue = statValue();
        moves.addView(movesValue, topMargin(matchWrap(), 3));
        card.addView(moves, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout remaining = statColumn("ARROWS LEFT");
        remainingValue = statValue();
        remaining.addView(remainingValue, topMargin(matchWrap(), 3));
        card.addView(remaining, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout best = statColumn("BEST MOVES");
        bestValue = statValue();
        best.addView(bestValue, topMargin(matchWrap(), 3));
        card.addView(best, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private LinearLayout statColumn(String label) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        TextView caption = text(label, 9, true, R.color.arcade_ink_muted);
        caption.setLetterSpacing(0.07f);
        column.addView(caption, matchWrap());
        return column;
    }

    private TextView statValue() {
        TextView value = text("0", 20, true, R.color.arcade_ink);
        value.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        value.setFontFeatureSettings("tnum");
        return value;
    }

    private View buildStatusCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(13), dp(16), dp(13));
        card.setBackground(surface(color(R.color.arcade_surface_selected),
                color(R.color.arcade_outline), 18, 1));

        statusValue = text(
                "Look for an arrow with a clear route out. The others can wait.",
                13, false, R.color.arcade_ink_muted);
        statusValue.setLineSpacing(dp(3), 1f);
        card.addView(statusValue, matchWrap());
        return card;
    }

    private View buildActions() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView restart = actionSurface("Restart", false);
        LinearLayout.LayoutParams restartParams = new LinearLayout.LayoutParams(
                0, dp(50), 1f);
        restartParams.rightMargin = dp(8);
        row.addView(restart, restartParams);
        restart.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            confirmRestart();
        });

        newPuzzleButton = actionSurface("New puzzle", true);
        row.addView(newPuzzleButton, new LinearLayout.LayoutParams(
                0, dp(50), 1f));
        newPuzzleButton.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            requestNextPuzzle();
        });
        return row;
    }

    private void onArrowTapped(int index) {
        if (engine.isSolved() || boardView.isAnimating()) return;

        if (!engine.canClear(index)) {
            int blocker = engine.firstBlocker(index);
            if (blocker >= 0) {
                boardView.showBlocked(blocker);
                int row = blocker / engine.size() + 1;
                int column = blocker % engine.size() + 1;
                statusValue.setText("That route is blocked by the arrow at row "
                        + row + ", column " + column + ". Clear it first.");
            }
            SettingsStore.performHapticOnly(boardView);
            MochiAudioController.playMazeBlocked(activity);
            if (companion != null) companion.say(
                    MochiCompanionBrain.Event.ARROW_BLOCKED, engine.remainingArrows());
            return;
        }

        MazeEngine.Direction direction = engine.directionAt(index);
        if (!engine.clearArrow(index)) return;

        if(companion!=null)companion.onAcceptedMove();
        SettingsStore.performHapticOnly(boardView);
        boardView.setEngine(engine);
        boardView.animateArrowOut(index, direction, animationsEnabled());
        MazeStore.saveProgress(activity, engine);
        updateStats();

        if (engine.isSolved()) {
            MochiAudioController.playMazeGoalReached(activity);
            statusValue.setText("All clear. Level " + engine.level() + " solved in "
                    + engine.moves() + (engine.moves() == 1 ? " move." : " moves."));
            newPuzzleButton.setText("Next puzzle");
            if (companion != null) companion.say(
                    MochiCompanionBrain.Event.EXIT_REACHED, engine.moves());
        } else {
            MochiAudioController.playMazeStep(activity);
            statusValue.setText(engine.remainingArrows() + " arrows remain. "
                    + "Look for the next one with a clear route out.");
            if (companion != null) {
                int initial = Math.max(1, engine.initialArrowCount());
                if (!openingReactionSent && engine.remainingArrows() * 2 <= initial) {
                    openingReactionSent = true;
                    companion.say(MochiCompanionBrain.Event.BOARD_OPENING,
                            engine.remainingArrows());
                } else {
                    companion.say(MochiCompanionBrain.Event.ARROW_CLEARED,
                            engine.remainingArrows());
                }
            }
        }
    }

    private void updateUi() {
        updateStats();
        if (engine.isSolved()) {
            statusValue.setText("All clear. Level " + engine.level() + " solved in "
                    + engine.moves() + (engine.moves() == 1 ? " move." : " moves."));
            newPuzzleButton.setText("Next puzzle");
        } else {
            statusValue.setText("Look for an arrow with a clear route out. The others can wait.");
            newPuzzleButton.setText("New puzzle");
        }
        if (boardView != null) {
            boardView.setEngine(engine);
            boardView.setContentDescription(buildBoardDescription());
        }
    }

    private void updateStats() {
        levelValue.setText(Integer.toString(engine.level()));
        movesValue.setText(Integer.toString(engine.moves()));
        remainingValue.setText(Integer.toString(engine.remainingArrows()));
        int best = MazeStore.bestMoves(activity, engine.difficulty());
        bestValue.setText(best == 0 ? "—" : Integer.toString(best));
        if (boardView != null) {
            boardView.setContentDescription(buildBoardDescription());
        }
    }

    private String buildBoardDescription() {
        return "Maze arrow board, " + engine.size() + " by " + engine.size()
                + ". " + engine.remainingArrows() + " arrows remain. "
                + "Use the available accessibility actions to clear arrows whose routes are open.";
    }

    private void confirmRestart() {
        new AlertDialog.Builder(activity)
                .setTitle("Restart this puzzle?")
                .setMessage("The arrows will return to their starting positions. Your best result will stay.")
                .setNegativeButton("Keep playing", (dialog, which) -> {
                    MochiAudioController.playUiCancel(activity);
                    dialog.dismiss();
                })
                .setPositiveButton("Restart", (dialog, which) -> {
                    MochiAudioController.playUiConfirm(activity);
                    restartPuzzle();
                })
                .show();
    }

    private void restartPuzzle() {
        engine.restart();
        openingReactionSent = false;
        MazeStore.saveProgress(activity, engine);
        boardView.cancelFlight();
        updateUi();
        if (companion != null) companion.say(MochiCompanionBrain.Event.NEW_BOARD, 0L);
    }

    private void requestNextPuzzle() {
        if (!engine.isSolved()) {
            new AlertDialog.Builder(activity)
                    .setTitle("Start a new puzzle?")
                    .setMessage("This puzzle is not cleared yet. Start the next level anyway?")
                    .setNegativeButton("Stay here", (dialog, which) -> {
                        MochiAudioController.playUiCancel(activity);
                        dialog.dismiss();
                    })
                    .setPositiveButton("Next puzzle", (dialog, which) -> {
                        MochiAudioController.playUiConfirm(activity);
                        startNextPuzzle();
                    })
                    .show();
        } else {
            startNextPuzzle();
        }
    }

    private void startNextPuzzle() {
        MochiAudioController.playUiPanelOpen(activity);
        engine = engine.nextPuzzle(new Random());
        openingReactionSent = false;
        boardView.cancelFlight();
        boardView.setEngine(engine);
        MazeStore.saveProgress(activity, engine);
        updateUi();
        if (companion != null) companion.say(MochiCompanionBrain.Event.GAME_START, 0L);
    }

    private String currentDifficulty() {
        String key = SettingsStore.gameKey("maze", "difficulty");
        String saved = SettingsStore.getChoice(activity, key, "Standard");
        return SettingsStore.normalizeChoice(
                SettingsCatalog.difficultyChoices("maze"), saved, "Standard");
    }

    private boolean animationsEnabled() {
        return !SettingsStore.reducedMotion(activity)
                && SettingsStore.getBoolean(activity,
                SettingsStore.gameKey("maze", "animations"), true);
    }

    private TextView actionSurface(String label, boolean primary) {
        TextView button = text(label, 14, true,
                primary ? R.color.arcade_on_accent : R.color.arcade_ink);
        button.setGravity(Gravity.CENTER);
        int fill = primary ? color(R.color.arcade_accent_primary)
                : color(R.color.arcade_surface);
        int outline = primary ? color(R.color.arcade_accent_primary)
                : color(R.color.arcade_outline);
        button.setBackground(ArcadeComponents.roundedSurface(activity, fill, outline, 16, 1));
        button.setForeground(ArcadeComponents.ripple(activity,
                ColorStateList.valueOf(primary ? 0x33FFFFFF : 0x22684A91), 16));
        button.setClickable(true);
        button.setFocusable(true);
        ArcadeComponents.installPressMotion(button, activity);
        return button;
    }

    private TextView text(String value, int size, boolean bold, int colour) {
        TextView view = ArcadeComponents.text(activity, value,
                size * SettingsStore.textScale(activity), color(colour),
                bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return view;
    }

    private GradientDrawable surface(int fill, int outline, int radius, int stroke) {
        return ArcadeComponents.roundedSurface(activity, fill, outline, radius, stroke);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams topMargin(
            LinearLayout.LayoutParams params, int marginDp) {
        params.topMargin = dp(marginDp);
        return params;
    }

    private int color(int resource) {
        return activity.getResources().getColor(resource, activity.getTheme());
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    /** A custom-drawn board keeps the grid light while exposing one action per legal arrow. */
    private static final class ArrowBoardView extends View {
        interface Listener {
            void onArrowTapped(int index);
        }

        private static final int ACCESSIBILITY_ACTION_BASE = 0x00F40B00;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path arrowHeadPath = new Path();
        private MazeEngine engine;
        private Listener listener;
        private float downX;
        private float downY;
        private int blockedIndex = -1;
        private Runnable clearBlocked;
        private int flyingIndex = -1;
        private MazeEngine.Direction flyingDirection;
        private float flightProgress;
        private ValueAnimator flightAnimator;

        ArrowBoardView(Activity activity) {
            super(activity);
            setFocusable(true);
            setClickable(true);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        void setListener(Listener listener) {
            this.listener = listener;
        }

        void setEngine(MazeEngine engine) {
            this.engine = engine;
            invalidate();
        }

        boolean isAnimating() {
            return flyingIndex >= 0;
        }

        void showBlocked(int index) {
            if (clearBlocked != null) removeCallbacks(clearBlocked);
            blockedIndex = index;
            invalidate();
            clearBlocked = () -> {
                blockedIndex = -1;
                clearBlocked = null;
                invalidate();
            };
            postDelayed(clearBlocked, 520L);
            announceForAccessibility("That arrow is blocked.");
        }

        void cancelFlight() {
            if (flightAnimator != null) flightAnimator.cancel();
            flightAnimator = null;
            flyingIndex = -1;
            flyingDirection = null;
            flightProgress = 0f;
            invalidate();
        }

        void animateArrowOut(int index, MazeEngine.Direction direction, boolean animate) {
            cancelFlight();
            if (!animate) return;
            flyingIndex = index;
            flyingDirection = direction;
            flightProgress = 0f;
            flightAnimator = ValueAnimator.ofFloat(0f, 1f);
            flightAnimator.setDuration(190L);
            flightAnimator.setInterpolator(new DecelerateInterpolator());
            flightAnimator.addUpdateListener(value -> {
                flightProgress = (float) value.getAnimatedValue();
                invalidate();
            });
            flightAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    flyingIndex = -1;
                    flyingDirection = null;
                    flightProgress = 0f;
                    invalidate();
                }
            });
            flightAnimator.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (engine == null) return;
            int size = engine.size();
            float density = getResources().getDisplayMetrics().density;
            float outer = 8f * density;
            float gap = 4f * density;
            float extent = Math.min(getWidth(), getHeight()) - outer * 2f;
            float cell = (extent - gap * (size - 1)) / size;
            float total = cell * size + gap * (size - 1);
            float left = (getWidth() - total) / 2f;
            float top = (getHeight() - total) / 2f;

            for (int index = 0; index < size * size; index++) {
                int row = index / size;
                int column = index % size;
                float x = left + column * (cell + gap);
                float y = top + row * (cell + gap);
                rect.set(x, y, x + cell, y + cell);
                boolean active = engine.isArrowActive(index);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(getResources().getColor(
                        active ? R.color.maze_arrow_tile : R.color.maze_arrow_cleared,
                        getContext().getTheme()));
                canvas.drawRoundRect(rect, cell * 0.20f, cell * 0.20f, paint);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, density));
                paint.setColor(getResources().getColor(
                        index == blockedIndex ? R.color.maze_arrow_blocked
                                : R.color.maze_board_outline,
                        getContext().getTheme()));
                canvas.drawRoundRect(rect, cell * 0.20f, cell * 0.20f, paint);

                if (active) {
                    drawArrow(canvas, x + cell / 2f, y + cell / 2f,
                            cell, engine.directionAt(index),
                            getResources().getColor(R.color.maze_arrow_ink,
                                    getContext().getTheme()), 255);
                }
            }
            drawFlyingArrow(canvas, left, top, cell, gap, density);
        }

        private void drawFlyingArrow(Canvas canvas, float left, float top,
                                     float cell, float gap, float density) {
            if (flyingIndex < 0 || flyingDirection == null) return;
            int size = engine.size();
            int row = flyingIndex / size;
            int column = flyingIndex % size;
            float centerX = left + column * (cell + gap) + cell / 2f;
            float centerY = top + row * (cell + gap) + cell / 2f;
            float distanceX = 0f;
            float distanceY = 0f;
            switch (flyingDirection) {
                case UP: distanceY = -(centerY + cell); break;
                case DOWN: distanceY = getHeight() - centerY + cell; break;
                case LEFT: distanceX = -(centerX + cell); break;
                case RIGHT: distanceX = getWidth() - centerX + cell; break;
            }
            drawArrow(canvas,
                    centerX + distanceX * flightProgress,
                    centerY + distanceY * flightProgress,
                    cell * (1f - 0.12f * flightProgress),
                    flyingDirection,
                    getResources().getColor(R.color.maze_arrow_ink, getContext().getTheme()),
                    Math.max(0, Math.round(255f * (1f - flightProgress))));
        }

        private void drawArrow(Canvas canvas, float centerX, float centerY, float cell,
                               MazeEngine.Direction direction, int colour, int alpha) {
            if (direction == null) return;
            float dx = 0f;
            float dy = 0f;
            switch (direction) {
                case UP: dy = -1f; break;
                case DOWN: dy = 1f; break;
                case LEFT: dx = -1f; break;
                case RIGHT: dx = 1f; break;
            }
            float perpendicularX = -dy;
            float perpendicularY = dx;
            float tailX = centerX - dx * cell * 0.20f;
            float tailY = centerY - dy * cell * 0.20f;
            float headX = centerX + dx * cell * 0.22f;
            float headY = centerY + dy * cell * 0.22f;
            paint.setColor(colour);
            paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, cell * 0.09f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawLine(tailX, tailY, headX, headY, paint);

            float tipX = centerX + dx * cell * 0.31f;
            float tipY = centerY + dy * cell * 0.31f;
            float baseX = centerX + dx * cell * 0.06f;
            float baseY = centerY + dy * cell * 0.06f;
            float wing = cell * 0.16f;
            arrowHeadPath.reset();
            arrowHeadPath.moveTo(tipX, tipY);
            arrowHeadPath.lineTo(baseX + perpendicularX * wing, baseY + perpendicularY * wing);
            arrowHeadPath.lineTo(baseX - perpendicularX * wing, baseY - perpendicularY * wing);
            arrowHeadPath.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(arrowHeadPath, paint);
            paint.setAlpha(255);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (engine == null || isAnimating()) return true;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    return true;
                case MotionEvent.ACTION_UP:
                    float slop = 18f * getResources().getDisplayMetrics().density;
                    if (Math.abs(event.getX() - downX) <= slop
                            && Math.abs(event.getY() - downY) <= slop) {
                        int index = indexAt(event.getX(), event.getY());
                        if (index >= 0 && listener != null) {
                            listener.onArrowTapped(index);
                            performClick();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }

        private int indexAt(float x, float y) {
            int size = engine.size();
            float density = getResources().getDisplayMetrics().density;
            float outer = 8f * density;
            float gap = 4f * density;
            float extent = Math.min(getWidth(), getHeight()) - outer * 2f;
            float cell = (extent - gap * (size - 1)) / size;
            float total = cell * size + gap * (size - 1);
            float left = (getWidth() - total) / 2f;
            float top = (getHeight() - total) / 2f;
            float relativeX = x - left;
            float relativeY = y - top;
            if (relativeX < 0 || relativeY < 0) return -1;
            int column = (int) (relativeX / (cell + gap));
            int row = (int) (relativeY / (cell + gap));
            if (row < 0 || row >= size || column < 0 || column >= size) return -1;
            float localX = relativeX - column * (cell + gap);
            float localY = relativeY - row * (cell + gap);
            if (localX > cell || localY > cell) return -1;
            return row * size + column;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (engine == null) return;
            info.setClassName("android.view.View");
            info.setContentDescription("Maze board. " + engine.remainingArrows()
                    + " arrows remain. Available actions clear arrows with an open route.");
            for (int index = 0; index < engine.size() * engine.size(); index++) {
                if (!engine.canClear(index)) continue;
                int row = index / engine.size() + 1;
                int column = index % engine.size() + 1;
                MazeEngine.Direction direction = engine.directionAt(index);
                String label = "Clear arrow at row " + row + ", column " + column
                        + ", pointing " + direction.name().toLowerCase(Locale.ROOT);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        ACCESSIBILITY_ACTION_BASE + index, label));
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            cancelFlight();
            if (clearBlocked != null) {
                removeCallbacks(clearBlocked);
                clearBlocked = null;
            }
            super.onDetachedFromWindow();
        }

        @Override
        public boolean performAccessibilityAction(int action, Bundle arguments) {
            if (engine != null && action >= ACCESSIBILITY_ACTION_BASE
                    && action < ACCESSIBILITY_ACTION_BASE + engine.size() * engine.size()) {
                int index = action - ACCESSIBILITY_ACTION_BASE;
                if (engine.canClear(index) && listener != null) {
                    listener.onArrowTapped(index);
                    return true;
                }
            }
            return super.performAccessibilityAction(action, arguments);
        }
    }
}
