package com.homehost.nerdsonly.jarvis;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Original, animated J.A.R.V.I.S. hologram artwork.
 *
 * The figure is a schematic intelligence silhouette rather than a movie suit or
 * copied wallpaper frame. Its particles assemble once, then the instrument shifts
 * subtly with listening, analysis and speech states.
 */
public final class JarvisHologramView extends View {
    public enum Mode { IDLE, LISTENING, THINKING, SPEAKING }

    private static final int PARTICLE_COUNT = 88;
    private static final long ASSEMBLY_DURATION_MS = 4200L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Path silhouette = new Path();
    private final Path face = new Path();
    private ValueAnimator animator;
    private long attachedAt;
    private float phase;
    private boolean motionEnabled = true;
    private Mode mode = Mode.IDLE;

    public JarvisHologramView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentDescription("Animated blue holographic J.A.R.V.I.S. intelligence avatar.");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setMode(Mode next) {
        if (next == null || next == mode) return;
        mode = next;
        invalidate();
    }

    public void setMotionEnabled(boolean enabled) {
        motionEnabled = enabled;
        if (!enabled) {
            stopAnimation();
            phase = 1f;
            invalidate();
        } else if (isAttachedToWindow()) {
            startAnimation();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attachedAt = SystemClock.uptimeMillis();
        if (motionEnabled) startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    private void startAnimation() {
        if (animator != null || !motionEnabled) return;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(18000L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            phase = (float) value.getAnimatedValue();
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
        float cy = getHeight() * 0.49f;
        float radius = Math.min(getWidth(), getHeight()) * 0.405f;
        if (radius <= 0f) return;

        float seconds = motionEnabled
                ? (SystemClock.uptimeMillis() - attachedAt) / 1000f : 0f;
        float assembly = motionEnabled
                ? clamp((SystemClock.uptimeMillis() - attachedAt) / (float) ASSEMBLY_DURATION_MS)
                : 1f;
        assembly = smooth(assembly);

        drawAmbientField(canvas, cx, cy, radius, seconds);
        drawOrbitSystem(canvas, cx, cy, radius, seconds);
        drawHologramFigure(canvas, cx, cy, radius, assembly, seconds);
        drawParticles(canvas, cx, cy, radius, assembly, seconds);
        drawStatusSweep(canvas, cx, cy, radius, assembly, seconds);
    }

    private void drawAmbientField(Canvas canvas, float cx, float cy, float r, float t) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy - r * 0.12f, r * 1.28f,
                new int[]{0x222A9BC8, 0x10104C6C, 0x00050C15},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 1.28f, paint);
        paint.setShader(null);

        paint.setStrokeWidth(dp(0.6f));
        paint.setColor(0x1835DDF4);
        for (int i = -3; i <= 3; i++) {
            float offset = i * r * 0.29f;
            canvas.drawLine(cx - r * 1.05f, cy + offset,
                    cx + r * 1.05f, cy + offset, paint);
            canvas.drawLine(cx + offset, cy - r * 1.05f,
                    cx + offset, cy + r * 1.05f, paint);
        }

        for (int i = 0; i < 34; i++) {
            float x = cx + (float) Math.sin(i * 12.9898f + t * 0.17f) * r * 1.03f;
            float y = cy + (float) Math.cos(i * 7.233f + t * 0.13f) * r * 0.98f;
            float alpha = 70f + 45f * (0.5f + 0.5f
                    * (float) Math.sin(t * 0.8f + i * 1.9f));
            paint.setColor((Math.round(alpha) << 24) | 0x0035DDF4);
            canvas.drawCircle(x, y, dp(i % 5 == 0 ? 1.5f : 0.8f), paint);
        }
    }

    private void drawOrbitSystem(Canvas canvas, float cx, float cy, float r, float t) {
        float speed = mode == Mode.THINKING ? 1.65f : mode == Mode.LISTENING ? 1.2f : 0.52f;
        float pulse = mode == Mode.SPEAKING
                ? 0.5f + 0.5f * (float) Math.sin(t * 5.8f)
                : mode == Mode.LISTENING
                    ? 0.5f + 0.5f * (float) Math.sin(t * 3.4f)
                    : 0.5f + 0.5f * (float) Math.sin(t * 1.5f);

        canvas.save();
        canvas.translate(cx, cy);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.9f));
        paint.setColor(0x5535DDF4);
        oval.set(-r * 1.02f, -r * 0.72f, r * 1.02f, r * 0.72f);
        canvas.drawOval(oval, paint);

        canvas.rotate(t * 9f * speed);
        oval.set(-r * 0.91f, -r * 0.34f, r * 0.91f, r * 0.34f);
        paint.setStrokeWidth(dp(1.1f));
        paint.setColor(0x8835DDF4);
        canvas.drawArc(oval, 24f, 146f, false, paint);
        paint.setColor(0x6676B6E8);
        canvas.drawArc(oval, 204f, 104f, false, paint);

        canvas.rotate(-t * 21f * speed);
        oval.set(-r * 0.78f, -r * 0.52f, r * 0.78f, r * 0.52f);
        paint.setStrokeWidth(dp(1.5f));
        paint.setColor(0xAA35DDF4);
        canvas.drawArc(oval, 196f, 78f + 18f * pulse, false, paint);
        paint.setColor(0x88E6B36F);
        canvas.drawArc(oval, 16f, 22f, false, paint);

        oval.set(-r * 1.13f, -r * 0.22f, r * 1.13f, r * 0.22f);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(0x4435DDF4);
        canvas.drawOval(oval, paint);

        paint.setStrokeWidth(dp(1.15f));
        paint.setColor(0x9976B6E8);
        for (int i = 0; i < 64; i++) {
            float a = (float) (Math.PI * 2d * i / 64d);
            float inner = r * (i % 4 == 0 ? 0.96f : 0.99f);
            float outer = r * (i % 4 == 0 ? 1.09f : 1.025f);
            canvas.drawLine((float) Math.cos(a) * inner,
                    (float) Math.sin(a) * inner,
                    (float) Math.cos(a) * outer,
                    (float) Math.sin(a) * outer, paint);
        }
        canvas.restore();

        if (mode == Mode.LISTENING || mode == Mode.SPEAKING) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.2f));
            paint.setColor(mode == Mode.LISTENING ? 0xAA35DDF4 : 0x8876B6E8);
            float spread = r * (0.68f + 0.22f * pulse);
            canvas.drawCircle(cx, cy + r * 0.12f, spread, paint);
        }
    }

    private void drawHologramFigure(Canvas canvas, float cx, float cy,
                                     float r, float assembly, float t) {
        canvas.save();
        canvas.translate(cx, cy - r * 0.02f);
        float reveal = 0.42f + 0.58f * assembly;
        float breathing = 1f + 0.012f * (float) Math.sin(t * 1.25f);
        canvas.scale(reveal, reveal * breathing);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        // The outer head and neck are deliberately schematic, not a face portrait.
        oval.set(-r * 0.205f, -r * 0.77f, r * 0.205f, -r * 0.315f);
        paint.setStrokeWidth(dp(1.9f));
        paint.setColor(0xCC76B6E8);
        canvas.drawOval(oval, paint);
        oval.inset(r * 0.046f, r * 0.052f);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(0x8835DDF4);
        canvas.drawOval(oval, paint);

        face.reset();
        face.moveTo(-r * 0.105f, -r * 0.44f);
        face.lineTo(-r * 0.055f, -r * 0.37f);
        face.lineTo(0f, -r * 0.35f);
        face.lineTo(r * 0.055f, -r * 0.37f);
        face.lineTo(r * 0.105f, -r * 0.44f);
        paint.setStrokeWidth(dp(1.05f));
        paint.setColor(0xAA9AF4FF);
        canvas.drawPath(face, paint);
        canvas.drawLine(-r * 0.11f, -r * 0.535f,
                -r * 0.035f, -r * 0.535f, paint);
        canvas.drawLine(r * 0.035f, -r * 0.535f,
                r * 0.11f, -r * 0.535f, paint);
        paint.setColor(0x8835DDF4);
        canvas.drawLine(0f, -r * 0.69f, 0f, -r * 0.39f, paint);

        silhouette.reset();
        silhouette.moveTo(-r * 0.13f, -r * 0.34f);
        silhouette.lineTo(-r * 0.12f, -r * 0.17f);
        silhouette.cubicTo(-r * 0.27f, -r * 0.12f, -r * 0.38f, -r * 0.04f,
                -r * 0.43f, r * 0.12f);
        silhouette.lineTo(-r * 0.49f, r * 0.52f);
        silhouette.lineTo(r * 0.49f, r * 0.52f);
        silhouette.lineTo(r * 0.43f, r * 0.12f);
        silhouette.cubicTo(r * 0.38f, -r * 0.04f, r * 0.27f, -r * 0.12f,
                r * 0.12f, -r * 0.17f);
        silhouette.lineTo(r * 0.13f, -r * 0.34f);
        paint.setStrokeWidth(dp(2.1f));
        paint.setColor(0xDD35DDF4);
        canvas.drawPath(silhouette, paint);

        // A clipped contour mesh gives the avatar the depth of a technical projection.
        canvas.save();
        canvas.clipPath(silhouette);
        paint.setStrokeWidth(dp(0.75f));
        paint.setColor(0x6676B6E8);
        for (int i = 0; i < 9; i++) {
            float y = -r * 0.13f + i * r * 0.078f;
            float half = r * (0.19f + i * 0.027f);
            canvas.drawLine(-half, y, half, y, paint);
        }
        for (int i = -4; i <= 4; i++) {
            float x = i * r * 0.086f;
            canvas.drawLine(x, -r * 0.16f, x * 1.13f, r * 0.54f, paint);
        }
        paint.setColor(0x5535DDF4);
        canvas.drawLine(-r * 0.45f, r * 0.28f, r * 0.45f, -r * 0.02f, paint);
        canvas.drawLine(-r * 0.45f, -r * 0.02f, r * 0.45f, r * 0.28f, paint);
        canvas.restore();

        // Chest emitter: a bright point with a soft radial field, not a health metric.
        float corePulse = mode == Mode.SPEAKING
                ? 0.9f + 0.22f * (float) Math.sin(t * 7f)
                : mode == Mode.LISTENING
                    ? 0.92f + 0.12f * (float) Math.sin(t * 4f)
                    : 0.92f + 0.06f * (float) Math.sin(t * 1.8f);
        float coreR = r * 0.115f * corePulse;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(0f, r * 0.20f, coreR * 3.1f,
                new int[]{0xFFE9FDFF, 0xAA35DDF4, 0x0035DDF4},
                new float[]{0f, 0.34f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(0f, r * 0.20f, coreR * 3.1f, paint);
        paint.setShader(null);
        paint.setColor(0xFFE6FDFF);
        canvas.drawCircle(0f, r * 0.20f, coreR * 0.48f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.3f));
        paint.setColor(0xCC9AF4FF);
        oval.set(-coreR * 1.7f, r * 0.20f - coreR * 1.7f,
                coreR * 1.7f, r * 0.20f + coreR * 1.7f);
        canvas.drawOval(oval, paint);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(0x889AF4FF);
        canvas.drawLine(-r * 0.18f, r * 0.20f, r * 0.18f, r * 0.20f, paint);
        canvas.drawLine(0f, r * 0.02f, 0f, r * 0.38f, paint);

        // Two small amber registration marks are the only warm accent on the avatar.
        paint.setColor(0xDDE6B36F);
        paint.setStrokeWidth(dp(1.5f));
        canvas.drawLine(-r * 0.39f, r * 0.12f, -r * 0.32f, r * 0.12f, paint);
        canvas.drawLine(r * 0.32f, r * 0.12f, r * 0.39f, r * 0.12f, paint);
        canvas.restore();
    }

    private void drawParticles(Canvas canvas, float cx, float cy,
                               float r, float assembly, float t) {
        float blend = smooth(assembly);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            float a = i * 2.3999632f;
            float orbit = r * (1.14f + 0.36f * (float) Math.sin(i * 5.13f));
            float sx = cx + (float) Math.cos(a) * orbit;
            float sy = cy + (float) Math.sin(a) * orbit * 0.82f;

            float tx = cx + (float) Math.sin(i * 17.173f) * r * 0.40f;
            float ty = cy + (float) Math.cos(i * 9.713f) * r * 0.55f;
            float drift = motionEnabled ? 0.012f * r
                    * (float) Math.sin(t * 1.4f + i * 0.67f) : 0f;
            float x = sx + (tx - sx) * blend + drift;
            float y = sy + (ty - sy) * blend - drift;

            int alpha = Math.round(42f + 150f * blend);
            if (i % 7 == 0) alpha = Math.min(240, alpha + 28);
            paint.setColor((alpha << 24) | 0x0035DDF4);
            float size = dp(i % 7 == 0 ? 2.1f : 1.0f);
            canvas.drawCircle(x, y, size * 2.5f, paint);
            paint.setColor((Math.min(255, alpha + 65) << 24) | 0x009AF4FF);
            canvas.drawCircle(x, y, size, paint);

            if (i > 0 && i % 3 != 0) {
                float priorA = (i - 1) * 2.3999632f;
                float priorTx = cx + (float) Math.sin((i - 1) * 17.173f) * r * 0.40f;
                float priorTy = cy + (float) Math.cos((i - 1) * 9.713f) * r * 0.55f;
                float priorOrbit = r * (1.14f + 0.36f * (float) Math.sin((i - 1) * 5.13f));
                float priorX = cx + (float) Math.cos(priorA) * priorOrbit
                        + (priorTx - cx - (float) Math.cos(priorA) * priorOrbit) * blend;
                float priorY = cy + (float) Math.sin(priorA) * priorOrbit * 0.82f
                        + (priorTy - cy - (float) Math.sin(priorA) * priorOrbit * 0.82f) * blend;
                float dx = x - priorX;
                float dy = y - priorY;
                if (dx * dx + dy * dy < r * r * 0.095f) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(0.55f));
                    paint.setColor((Math.round(32f + 50f * blend) << 24) | 0x0035DDF4);
                    canvas.drawLine(x, y, priorX, priorY, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        }
    }

    private void drawStatusSweep(Canvas canvas, float cx, float cy,
                                 float r, float assembly, float t) {
        float sweep = (float) Math.sin(t * (mode == Mode.THINKING ? 2.4f : 0.8f));
        float y = cy + sweep * r * 0.62f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(Math.round(35f + 40f * assembly) << 24 | 0x0035DDF4);
        canvas.drawLine(cx - r * 0.76f, y, cx + r * 0.76f, y, paint);

        paint.setStrokeWidth(dp(1f));
        paint.setColor(0xAA35DDF4);
        canvas.drawLine(cx - r * 0.84f, cy - r * 0.88f,
                cx - r * 0.68f, cy - r * 0.88f, paint);
        canvas.drawLine(cx - r * 0.84f, cy - r * 0.88f,
                cx - r * 0.84f, cy - r * 0.72f, paint);
        canvas.drawLine(cx + r * 0.84f, cy + r * 0.88f,
                cx + r * 0.68f, cy + r * 0.88f, paint);
        canvas.drawLine(cx + r * 0.84f, cy + r * 0.88f,
                cx + r * 0.84f, cy + r * 0.72f, paint);

        if (mode == Mode.THINKING) {
            paint.setColor(0x99E6B36F);
            paint.setStrokeWidth(dp(1.4f));
            float a = t * 110f;
            canvas.save();
            canvas.rotate(a, cx, cy);
            oval.set(cx - r * 1.12f, cy - r * 0.22f,
                    cx + r * 1.12f, cy + r * 0.22f);
            canvas.drawArc(oval, 22f, 24f, false, paint);
            canvas.restore();
        }
    }

    private static float smooth(float value) {
        float x = clamp(value);
        return x * x * (3f - 2f * x);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
