package com.homehost.nerdsonly;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import java.util.Random;

/**
 * Forward-facing warp tunnel. Star trails grow out from a central vanishing
 * point and rush towards the screen edges, creating the sensation of passing
 * from ahead of the viewer to behind them.
 */
final class WarpDriveView extends View {
    private static final int STAR_COUNT = 112;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] directionX = new float[STAR_COUNT];
    private final float[] directionY = new float[STAR_COUNT];
    private final float[] seed = new float[STAR_COUNT];
    private final boolean reducedMotion;
    private float progress;
    private LinearGradient background;
    private int backgroundWidth = -1;
    private int backgroundHeight = -1;
    private ValueAnimator animator;

    WarpDriveView(Context context, boolean reducedMotion) {
        super(context);
        this.reducedMotion = reducedMotion;
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        initialiseStars();
    }

    private void initialiseStars() {
        Random random = new Random(0x4E455244534F4E4CL);
        for (int i = 0; i < STAR_COUNT; i++) {
            float angle = (float) (random.nextDouble() * Math.PI * 2.0);
            directionX[i] = (float) Math.cos(angle);
            directionY[i] = (float) Math.sin(angle);
            seed[i] = random.nextFloat() * 0.12f;
        }
    }

    void start(Runnable onFinished) {
        boolean animationsEnabled = ValueAnimator.areAnimatorsEnabled();
        boolean still = reducedMotion || !animationsEnabled;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(still ? 180L : 1380L);
        animator.setInterpolator(still
                ? new DecelerateInterpolator()
                : new AccelerateInterpolator(1.35f));
        animator.addUpdateListener(valueAnimator -> {
            progress = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean handled;

            @Override public void onAnimationEnd(Animator animation) {
                if (handled) return;
                handled = true;
                if (onFinished != null) onFinished.run();
            }

            @Override public void onAnimationCancel(Animator animation) {
                handled = true;
            }
        });
        animator.start();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        backgroundWidth = width;
        backgroundHeight = height;
        background = new LinearGradient(0, 0, width, height,
                new int[]{0xFF030814, 0xFF081A2B, 0xFF030713},
                null, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        if (background == null || backgroundWidth != width || backgroundHeight != height) {
            backgroundWidth = width;
            backgroundHeight = height;
            background = new LinearGradient(0, 0, width, height,
                    new int[]{0xFF030814, 0xFF081A2B, 0xFF030713},
                    null, Shader.TileMode.CLAMP);
        }
        paint.setShader(background);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);

        float centerX = width * 0.5f;
        float centerY = height * 0.49f;
        float maxRadius = (float) Math.hypot(centerX, centerY) * 1.12f;
        float travel = reducedMotion || !ValueAnimator.areAnimatorsEnabled()
                ? 0.48f : progress * progress * 1.72f;

        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < STAR_COUNT; i++) {
            float phase = (seed[i] + travel) % 1f;
            if (phase < 0.035f) continue;

            float radial = phase * phase * maxRadius;
            float tail = Math.min(radial, Ui.dp(getContext(), 9) + phase * maxRadius * 0.105f);
            float outerX = centerX + directionX[i] * radial;
            float outerY = centerY + directionY[i] * radial;
            float innerX = centerX + directionX[i] * (radial - tail);
            float innerY = centerY + directionY[i] * (radial - tail);

            int alpha = Math.min(245, 70 + (int) (phase * 190f));
            paint.setColor(Color.argb(alpha, 173, 229, 255));
            paint.setStrokeWidth(Ui.dp(getContext(), 0.8f + phase * 1.1f));
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(innerX, innerY, outerX, outerY, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.argb((int) (72 * (1f - progress)), 117, 220, 255));
        paint.setStrokeWidth(Ui.dp(getContext(), 1.2f));
        float pulse = Ui.dp(getContext(), 14 + progress * 66);
        canvas.drawCircle(centerX, centerY, pulse, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFE6F8FF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Ui.dp(getContext(), 12));
        canvas.drawText("ENTERING WORKSPACE", centerX,
                height - Ui.dp(getContext(), 54), paint);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }
}
