package com.homehost.nerdsonly.jarvis;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Original concentric core visualization. This is artwork, not live telemetry. */
public final class JarvisCoreView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private ValueAnimator animator;
    private float rotation;
    private boolean motionEnabled = true;

    public JarvisCoreView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentDescription("Decorative system core visualization.");
    }

    public void setMotionEnabled(boolean enabled) {
        motionEnabled = enabled;
        if (!enabled) {
            stopAnimation();
            rotation = 0f;
            invalidate();
        } else if (isAttachedToWindow()) {
            startAnimation();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (motionEnabled) startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    private void startAnimation() {
        if (animator != null || !motionEnabled) return;
        animator = ValueAnimator.ofFloat(0f, 360f);
        animator.setDuration(28000L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            rotation = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float radius = Math.min(getWidth(), getHeight()) * 0.43f;
        if (radius <= 0) return;

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(0x5535DDF4);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStrokeWidth(dp(2));
        paint.setColor(0x8835DDF4);
        canvas.drawCircle(cx, cy, radius * 0.77f, paint);
        paint.setStrokeWidth(dp(1));
        paint.setColor(0x5535DDF4);
        canvas.drawCircle(cx, cy, radius * 0.62f, paint);

        paint.setStrokeWidth(dp(2.3f));
        paint.setColor(JarvisPalette.CYAN);
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawArc(bounds, rotation, 68f, false, paint);
        paint.setColor(JarvisPalette.BLUE);
        bounds.inset(radius * 0.14f, radius * 0.14f);
        canvas.drawArc(bounds, -rotation * 0.72f, 104f, false, paint);
        paint.setColor(JarvisPalette.CYAN_BRIGHT);
        bounds.inset(radius * 0.18f, radius * 0.18f);
        canvas.drawArc(bounds, rotation * 0.46f + 145f, 38f, false, paint);

        paint.setStrokeWidth(dp(1));
        paint.setColor(0xAA76B6E8);
        for (int i = 0; i < 48; i++) {
            float angle = (float) (Math.PI * 2 * i / 48.0);
            float inner = radius * (i % 4 == 0 ? 0.82f : 0.87f);
            float outer = radius * 0.94f;
            float x1 = cx + (float) Math.cos(angle) * inner;
            float y1 = cy + (float) Math.sin(angle) * inner;
            float x2 = cx + (float) Math.cos(angle) * outer;
            float y2 = cy + (float) Math.sin(angle) * outer;
            canvas.drawLine(x1, y1, x2, y2, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, radius * 0.5f,
                new int[]{0xFFBFFAFF, 0xFF2B9FC0, 0x00116A8C},
                new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.48f, paint);
        paint.setShader(null);
        paint.setColor(0xFFDBFCFF);
        canvas.drawCircle(cx, cy, radius * 0.12f, paint);
        paint.setColor(0xBB35DDF4);
        canvas.drawCircle(cx, cy, radius * 0.28f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(0xFFB9F6FF);
        canvas.drawCircle(cx, cy, radius * 0.35f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
