package com.homehost.nerdsonly.jarvis;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Original J.A.R.V.I.S. hologram stage.
 *
 * The projection is built from a physical-looking emitter, a depth-layered
 * reactor tunnel and an articulated synthetic envoy. It is deliberately an
 * original design: no film frame, armour model, logo or actor likeness is used.
 */
public final class JarvisHologramView extends View {
    public enum Mode { IDLE, LISTENING, THINKING, SPEAKING, CONFIRMING, ALERT }

    private static final int PARTICLES = 124;
    private static final long BOOT_REVEAL_MS = 6200L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Path path = new Path();
    private final Path clip = new Path();
    private ValueAnimator animator;
    private long attachedAt;
    private float phase;
    private float voiceLevel;
    private boolean motionEnabled = true;
    private Mode mode = Mode.IDLE;

    public JarvisHologramView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentDescription("J.A.R.V.I.S. holographic intelligence projection, with a rotating reactor field and articulated cyan wireframe envoy.");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setMode(Mode next) {
        if (next == null || next == mode) return;
        mode = next;
        invalidate();
    }

    /** Normalised microphone energy, supplied only during an explicit listen session. */
    public void setVoiceLevel(float level) {
        voiceLevel = clamp(level);
        if (mode == Mode.LISTENING) invalidate();
    }

    public void setMotionEnabled(boolean enabled) {
        motionEnabled = enabled;
        if (!enabled) {
            stopAnimation();
            phase = 1f;
            voiceLevel = 0f;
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
        animator.setDuration(16000L);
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
        float w = getWidth();
        float h = getHeight();
        float r = Math.min(w * 0.43f, h * 0.405f);
        if (r <= 0f) return;

        float cx = w * 0.5f;
        float cy = h * 0.515f;
        float seconds = motionEnabled
                ? (SystemClock.uptimeMillis() - attachedAt) / 1000f : BOOT_REVEAL_MS / 1000f;
        float reveal = motionEnabled
                ? smooth(clamp((SystemClock.uptimeMillis() - attachedAt) / (float) BOOT_REVEAL_MS))
                : 1f;

        drawAtmosphere(canvas, cx, cy, r, seconds);
        drawProjectionBeam(canvas, cx, cy, r, reveal);
        drawReactorTunnel(canvas, cx, cy, r, seconds);
        drawEmitterPlatform(canvas, cx, cy, r, seconds);
        drawEnvoy(canvas, cx, cy, r, reveal, seconds);
        drawParticleAssembly(canvas, cx, cy, r, reveal, seconds);
        drawScanningArchitecture(canvas, cx, cy, r, seconds);
        drawTelemetry(canvas, w, h, cx, cy, r, seconds);
    }

    private void drawAtmosphere(Canvas canvas, float cx, float cy, float r, float t) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy - r * 0.22f, r * 1.65f,
                new int[]{0x26318DB6, 0x14204463, 0x00050C15},
                new float[]{0f, 0.57f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.55f));
        paint.setColor(0x172E9CB9);
        for (int i = 0; i < 8; i++) {
            float y = cy - r * 1.04f + i * r * 0.28f;
            canvas.drawLine(cx - r * 1.34f, y, cx + r * 1.34f, y, paint);
        }
        for (int i = -4; i <= 4; i++) {
            float x = cx + i * r * 0.29f;
            canvas.drawLine(x, cy - r * 1.05f, x, cy + r * 1.08f, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 38; i++) {
            float x = cx + (float) Math.sin(i * 12.9898f + t * 0.11f) * r * 1.24f;
            float y = cy + (float) Math.cos(i * 7.233f + t * 0.08f) * r * 1.00f;
            float flicker = 0.5f + 0.5f * (float) Math.sin(t * 1.3f + i * 2.1f);
            int alpha = 24 + Math.round(82f * flicker);
            paint.setColor((alpha << 24) | 0x0035DDF4);
            float size = dp(i % 7 == 0 ? 1.65f : 0.75f);
            canvas.drawCircle(x, y, size, paint);
        }
    }

    private void drawProjectionBeam(Canvas canvas, float cx, float cy, float r, float reveal) {
        float beamTop = cy - r * 0.93f;
        float beamBottom = cy + r * 0.91f;
        int alpha = Math.round(18f + reveal * 22f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(cx, beamTop, cx, beamBottom,
                new int[]{0x00000000, (alpha << 24) | 0x0035DDF4,
                        0x1635DDF4, 0x00000000},
                new float[]{0f, 0.28f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(cx - r * 0.34f, beamTop, cx + r * 0.34f, beamBottom, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(0x3335DDF4);
        canvas.drawLine(cx - r * 0.29f, beamTop, cx - r * 0.29f, beamBottom, paint);
        canvas.drawLine(cx + r * 0.29f, beamTop, cx + r * 0.29f, beamBottom, paint);
        paint.setColor(0x5576B6E8);
        canvas.drawLine(cx, beamTop + r * 0.12f, cx, beamBottom - r * 0.12f, paint);
    }

    private void drawReactorTunnel(Canvas canvas, float cx, float cy, float r, float t) {
        float motion = t * stateSpeed();
        float focus = mode == Mode.LISTENING ? voiceLevel : 0f;
        float pulse = pulse(t);
        canvas.save();
        canvas.translate(cx, cy + r * 0.08f);

        // Four independent elliptical planes create the perspective of a deep,
        // receding mechanical tunnel rather than a flat circular HUD.
        for (int i = 0; i < 5; i++) {
            float depth = i / 4f;
            float rx = r * (0.43f + depth * 0.72f);
            float ry = r * (0.095f + depth * 0.19f);
            float y = r * (0.56f + depth * 0.17f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(i == 0 ? 1.5f : 0.75f));
            paint.setColor(i == 0 ? 0xAA9AF4FF : 0x3545B8DB);
            oval.set(-rx, y - ry, rx, y + ry);
            canvas.drawOval(oval, paint);
            if (i > 0) {
                paint.setColor(0x5576B6E8);
                canvas.drawArc(oval, 196f + motion * (i % 2 == 0 ? 1f : -0.7f),
                        64f + pulse * 10f, false, paint);
                paint.setColor(0x77E6B36F);
                canvas.drawArc(oval, 16f - motion * 0.45f, 19f, false, paint);
            }
        }

        // Ribbed depth vanes connect the rings and sweep around a common centre.
        paint.setStrokeWidth(dp(0.7f));
        for (int i = 0; i < 20; i++) {
            float angle = (float) (Math.PI * 2d * i / 20d) + motion * 0.035f;
            float x1 = (float) Math.cos(angle) * r * 0.49f;
            float y1 = r * 0.57f + (float) Math.sin(angle) * r * 0.08f;
            float x2 = (float) Math.cos(angle + 0.10f) * r * 1.10f;
            float y2 = r * 1.23f + (float) Math.sin(angle + 0.10f) * r * 0.20f;
            paint.setColor(i % 5 == 0 ? 0x6676B6E8 : 0x2835DDF4);
            canvas.drawLine(x1, y1, x2, y2, paint);
        }

        // A rotating inner lens remains visible through the figure's lower body.
        float lensR = r * (0.31f + 0.025f * pulse + focus * 0.035f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.1f));
        paint.setColor(0x8876B6E8);
        oval.set(-lensR, r * 0.53f - lensR * 0.35f,
                lensR, r * 0.53f + lensR * 0.35f);
        canvas.drawArc(oval, motion * 3.4f, 208f, false, paint);
        paint.setColor(0xBB35DDF4);
        canvas.drawArc(oval, -motion * 4.2f + 175f, 82f, false, paint);
        paint.setColor(0x99E6B36F);
        canvas.drawArc(oval, motion * 2.1f + 20f, 24f, false, paint);

        // A rotating triangular core glyph sits at the tunnel's vanishing point.
        // It is a decorative identity mark, not a telemetry indicator.
        canvas.save();
        canvas.translate(0f, r * 0.53f);
        canvas.rotate(motion * 18f);
        float glyph = r * 0.105f;
        path.reset();
        path.moveTo(0f, -glyph);
        path.lineTo(glyph * 0.88f, glyph * 0.62f);
        path.lineTo(-glyph * 0.88f, glyph * 0.62f);
        path.close();
        paint.setStrokeWidth(dp(1.15f));
        paint.setColor(0xBB9AF4FF);
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(0x88E6B36F);
        canvas.drawCircle(0f, 0f, glyph * 1.24f, paint);
        canvas.restore();

        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(0x6676B6E8);
        for (int i = 0; i < 48; i++) {
            float angle = (float) (Math.PI * 2d * i / 48d);
            float inner = lensR * 0.78f;
            float outer = lensR * (i % 4 == 0 ? 1.05f : 0.91f);
            canvas.drawLine((float) Math.cos(angle) * inner,
                    r * 0.53f + (float) Math.sin(angle) * inner * 0.34f,
                    (float) Math.cos(angle) * outer,
                    r * 0.53f + (float) Math.sin(angle) * outer * 0.34f, paint);
        }
        canvas.restore();
    }

    private void drawEmitterPlatform(Canvas canvas, float cx, float cy, float r, float t) {
        float y = cy + r * 0.88f;
        float pulse = pulse(t);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, y, r * 0.88f,
                new int[]{0x6635DDF4, 0x1B35DDF4, 0x00050C15},
                new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, y, r * 0.88f, paint);
        paint.setShader(null);

        canvas.save();
        canvas.translate(cx, y);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.05f));
        paint.setColor(0xAA35DDF4);
        oval.set(-r * 0.82f, -r * 0.145f, r * 0.82f, r * 0.145f);
        canvas.drawOval(oval, paint);
        paint.setColor(0x6676B6E8);
        oval.inset(r * 0.10f, r * 0.045f);
        canvas.drawOval(oval, paint);
        paint.setColor(0x9955DDF4);
        oval.inset(r * 0.15f, r * 0.06f);
        canvas.drawArc(oval, t * 38f, 122f, false, paint);
        paint.setColor(0x99E6B36F);
        canvas.drawArc(oval, -t * 25f + 155f, 28f, false, paint);

        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(0x6656CDEB);
        for (int i = 0; i < 32; i++) {
            float angle = (float) (Math.PI * 2d * i / 32d);
            float x = (float) Math.cos(angle) * r * 0.78f;
            float yy = (float) Math.sin(angle) * r * 0.14f;
            canvas.drawLine(x, yy, x * 0.94f, yy * 0.92f, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(0, 0, r * (0.22f + pulse * 0.04f),
                new int[]{0xFFE9FDFF, 0xAA35DDF4, 0x0035DDF4},
                new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(0, 0, r * 0.38f, paint);
        paint.setShader(null);
        canvas.restore();
    }

    private void drawEnvoy(Canvas canvas, float cx, float cy, float r,
                           float reveal, float t) {
        float presence = mode == Mode.THINKING
                ? 0.56f + 0.05f * (float) Math.sin(t * 2.2f)
                : mode == Mode.ALERT ? 0.88f : 1f;
        float revealAlpha = (0.12f + 0.88f * reveal) * presence;
        float breath = (float) Math.sin(t * 1.25f);
        float headTurn = (float) Math.sin(t * 0.44f) * 0.035f;
        float gesture;
        switch (mode) {
            case SPEAKING: gesture = (float) Math.sin(t * 2.8f) * 0.085f; break;
            case LISTENING: gesture = voiceLevel * 0.065f; break;
            case THINKING: gesture = 0.035f + 0.025f * (float) Math.sin(t * 1.7f); break;
            case CONFIRMING: gesture = 0.075f + 0.012f * (float) Math.sin(t * 2.3f); break;
            case ALERT: gesture = 0.10f + 0.018f * (float) Math.sin(t * 2.0f); break;
            default: gesture = (float) Math.sin(t * 0.78f) * 0.018f; break;
        }

        canvas.save();
        canvas.translate(cx, cy - r * 0.01f);
        canvas.scale(0.94f, 0.94f + breath * 0.009f);
        canvas.rotate(headTurn * 24f, 0, -r * 0.72f);

        // The envoy is reconstructed from the emitter upward, as a moving
        // projection plane reveals successive sections of the wireframe.
        canvas.save();
        float revealTop = r * 0.96f - reveal * r * 1.90f;
        canvas.clipRect(-r * 0.66f, revealTop, r * 0.66f, r * 1.02f);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        // Helmet: an original, faceted synthetic envoy profile.
        path.reset();
        path.moveTo(-r * 0.14f, -r * 0.84f);
        path.cubicTo(-r * 0.23f, -r * 0.80f, -r * 0.25f, -r * 0.64f,
                -r * 0.18f, -r * 0.52f);
        path.lineTo(-r * 0.12f, -r * 0.45f);
        path.lineTo(0, -r * 0.42f);
        path.lineTo(r * 0.12f, -r * 0.45f);
        path.lineTo(r * 0.18f, -r * 0.52f);
        path.cubicTo(r * 0.25f, -r * 0.64f, r * 0.23f, -r * 0.80f,
                r * 0.14f, -r * 0.84f);
        path.cubicTo(r * 0.06f, -r * 0.89f, -r * 0.06f, -r * 0.89f,
                -r * 0.14f, -r * 0.84f);
        paint.setStrokeWidth(dp(2.2f));
        paint.setColor(withAlpha(0xFF76B6E8, revealAlpha));
        canvas.drawPath(path, paint);

        path.reset();
        path.moveTo(-r * 0.17f, -r * 0.64f);
        path.lineTo(-r * 0.07f, -r * 0.68f);
        path.lineTo(0, -r * 0.66f);
        path.lineTo(r * 0.07f, -r * 0.68f);
        path.lineTo(r * 0.17f, -r * 0.64f);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(withAlpha(0xFF9AF4FF, revealAlpha));
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(withAlpha(0xBB35DDF4, revealAlpha));
        canvas.drawLine(-r * 0.11f, -r * 0.53f, 0, -r * 0.49f, paint);
        canvas.drawLine(0, -r * 0.49f, r * 0.11f, -r * 0.53f, paint);
        canvas.drawLine(0, -r * 0.83f, 0, -r * 0.70f, paint);
        canvas.drawLine(-r * 0.20f, -r * 0.59f, -r * 0.16f, -r * 0.49f, paint);
        canvas.drawLine(r * 0.20f, -r * 0.59f, r * 0.16f, -r * 0.49f, paint);

        // Narrow, luminous optical slits give the helmet a recognisable gaze.
        float gaze = (float) Math.sin(t * 0.52f) * r * 0.012f;
        float eyePulse = mode == Mode.LISTENING ? 0.72f + voiceLevel * 0.28f
                : mode == Mode.THINKING ? 0.62f + 0.38f * pulse(t)
                : 0.64f + 0.36f * pulse(t);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dp(3.8f));
        paint.setColor(withAlpha(0x5535DDF4, revealAlpha * eyePulse));
        canvas.drawLine(-r * 0.132f, -r * 0.60f, -r * 0.045f + gaze, -r * 0.58f, paint);
        canvas.drawLine(r * 0.132f, -r * 0.60f, r * 0.045f + gaze, -r * 0.58f, paint);
        paint.setStrokeWidth(dp(1.25f));
        paint.setColor(withAlpha(0xFFE6FDFF, revealAlpha * eyePulse));
        canvas.drawLine(-r * 0.126f, -r * 0.60f, -r * 0.047f + gaze, -r * 0.582f, paint);
        canvas.drawLine(r * 0.126f, -r * 0.60f, r * 0.047f + gaze, -r * 0.582f, paint);
        paint.setStrokeWidth(dp(0.85f));
        paint.setColor(withAlpha(0xFF76B6E8, revealAlpha));
        canvas.drawLine(-r * 0.12f, -r * 0.47f, 0f, -r * 0.445f, paint);
        canvas.drawLine(0f, -r * 0.445f, r * 0.12f, -r * 0.47f, paint);

        // Neck and collar stack.
        paint.setStrokeWidth(dp(2f));
        paint.setColor(withAlpha(0xCC35DDF4, revealAlpha));
        canvas.drawLine(-r * 0.07f, -r * 0.44f, -r * 0.08f, -r * 0.34f, paint);
        canvas.drawLine(r * 0.07f, -r * 0.44f, r * 0.08f, -r * 0.34f, paint);
        path.reset();
        path.moveTo(-r * 0.20f, -r * 0.36f);
        path.lineTo(-r * 0.12f, -r * 0.43f);
        path.lineTo(0, -r * 0.39f);
        path.lineTo(r * 0.12f, -r * 0.43f);
        path.lineTo(r * 0.20f, -r * 0.36f);
        paint.setColor(withAlpha(0xFF9AF4FF, revealAlpha));
        canvas.drawPath(path, paint);

        // Core torso outline and layered chest plates.
        path.reset();
        path.moveTo(-r * 0.12f, -r * 0.36f);
        path.cubicTo(-r * 0.22f, -r * 0.34f, -r * 0.36f, -r * 0.30f,
                -r * 0.39f, -r * 0.18f);
        path.lineTo(-r * 0.32f, r * 0.14f);
        path.lineTo(-r * 0.21f, r * 0.23f);
        path.lineTo(-r * 0.17f, r * 0.35f);
        path.lineTo(r * 0.17f, r * 0.35f);
        path.lineTo(r * 0.21f, r * 0.23f);
        path.lineTo(r * 0.32f, r * 0.14f);
        path.lineTo(r * 0.39f, -r * 0.18f);
        path.cubicTo(r * 0.36f, -r * 0.30f, r * 0.22f, -r * 0.34f,
                r * 0.12f, -r * 0.36f);
        paint.setStrokeWidth(dp(2.25f));
        paint.setColor(withAlpha(0xFF35DDF4, revealAlpha));
        canvas.drawPath(path, paint);
        clip.set(path);

        // Shoulder caps and upper-arm plates.
        drawShoulder(canvas, -1f, r, revealAlpha);
        drawShoulder(canvas, 1f, r, revealAlpha);
        drawArm(canvas, -1f, r, revealAlpha, -gesture);
        drawArm(canvas, 1f, r, revealAlpha, gesture);

        // The chest mesh uses curved plate seams rather than a rectangular grid.
        canvas.save();
        canvas.clipPath(clip);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(withAlpha(0x8876B6E8, revealAlpha));
        for (int i = 0; i < 7; i++) {
            float y = -r * 0.29f + i * r * 0.086f;
            float half = r * (0.16f + i * 0.027f);
            canvas.drawLine(-half, y, half, y + r * 0.008f, paint);
        }
        canvas.drawLine(-r * 0.29f, -r * 0.20f, -r * 0.12f, r * 0.20f, paint);
        canvas.drawLine(r * 0.29f, -r * 0.20f, r * 0.12f, r * 0.20f, paint);
        canvas.drawLine(0, -r * 0.35f, 0, -r * 0.24f, paint);
        canvas.restore();

        // Sternum emitter with three concentric technical rings.
        drawChestEmitter(canvas, r, t);

        // Waist, segmented pelvis and hip hinges.
        path.reset();
        path.moveTo(-r * 0.20f, r * 0.22f);
        path.lineTo(-r * 0.17f, r * 0.38f);
        path.lineTo(-r * 0.24f, r * 0.48f);
        path.lineTo(0, r * 0.54f);
        path.lineTo(r * 0.24f, r * 0.48f);
        path.lineTo(r * 0.17f, r * 0.38f);
        path.lineTo(r * 0.20f, r * 0.22f);
        paint.setStrokeWidth(dp(1.8f));
        paint.setColor(withAlpha(0xCC76B6E8, revealAlpha));
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(dp(0.85f));
        paint.setColor(withAlpha(0x9976B6E8, revealAlpha));
        canvas.drawLine(-r * 0.16f, r * 0.40f, r * 0.16f, r * 0.40f, paint);
        canvas.drawLine(0, r * 0.42f, 0, r * 0.52f, paint);

        drawLeg(canvas, -1f, r, revealAlpha, t);
        drawLeg(canvas, 1f, r, revealAlpha, t);

        // Projection edge highlights, moving independently from the armour mesh.
        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(withAlpha(0x669AF4FF, revealAlpha));
        canvas.drawLine(-r * 0.46f, -r * 0.15f, -r * 0.38f, r * 0.26f, paint);
        canvas.drawLine(r * 0.46f, -r * 0.15f, r * 0.38f, r * 0.26f, paint);
        canvas.restore();
        canvas.restore();

        drawProjectionCrosshair(canvas, cx, cy, r, reveal, t);
    }

    private void drawShoulder(Canvas canvas, float side, float r, float alpha) {
        canvas.save();
        canvas.scale(side, 1f);
        path.reset();
        path.moveTo(r * 0.13f, -r * 0.34f);
        path.cubicTo(r * 0.22f, -r * 0.41f, r * 0.38f, -r * 0.34f,
                r * 0.44f, -r * 0.23f);
        path.lineTo(r * 0.40f, -r * 0.08f);
        path.lineTo(r * 0.28f, -r * 0.11f);
        path.lineTo(r * 0.18f, -r * 0.20f);
        path.close();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.8f));
        paint.setColor(withAlpha(0xFF9AF4FF, alpha));
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(withAlpha(0x8876B6E8, alpha));
        canvas.drawLine(r * 0.22f, -r * 0.31f, r * 0.37f, -r * 0.20f, paint);
        canvas.drawLine(r * 0.26f, -r * 0.16f, r * 0.40f, -r * 0.23f, paint);
        canvas.restore();
    }

    private void drawArm(Canvas canvas, float side, float r, float alpha, float gesture) {
        canvas.save();
        canvas.scale(side, 1f);
        float shoulderX = r * 0.34f;
        float shoulderY = -r * 0.22f;
        float elbowX = r * (0.48f + gesture * 0.45f);
        float elbowY = r * (0.01f - gesture * 0.5f);
        float wristX = r * (0.51f + gesture * 0.95f);
        float wristY = r * (0.25f - gesture * 0.8f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dp(15f));
        paint.setColor(withAlpha(0x3335DDF4, alpha));
        canvas.drawLine(shoulderX, shoulderY, elbowX, elbowY, paint);
        canvas.drawLine(elbowX, elbowY, wristX, wristY, paint);
        paint.setStrokeWidth(dp(1.8f));
        paint.setColor(withAlpha(0xDD35DDF4, alpha));
        canvas.drawLine(shoulderX, shoulderY, elbowX, elbowY, paint);
        canvas.drawLine(elbowX, elbowY, wristX, wristY, paint);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(withAlpha(0xAA9AF4FF, alpha));
        canvas.drawLine(shoulderX + r * 0.018f, shoulderY, elbowX + r * 0.018f, elbowY, paint);
        canvas.drawLine(elbowX + r * 0.018f, elbowY, wristX + r * 0.018f, wristY, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(0xFF76B6E8, alpha));
        canvas.drawCircle(elbowX, elbowY, dp(3.4f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.9f));
        paint.setColor(withAlpha(0xFF9AF4FF, alpha));
        canvas.drawCircle(elbowX, elbowY, dp(5.6f), paint);

        path.reset();
        path.moveTo(wristX - r * 0.045f, wristY - r * 0.035f);
        path.lineTo(wristX + r * 0.045f, wristY - r * 0.045f);
        path.lineTo(wristX + r * 0.075f, wristY + r * 0.04f);
        path.lineTo(wristX, wristY + r * 0.11f);
        path.lineTo(wristX - r * 0.065f, wristY + r * 0.06f);
        path.close();
        paint.setColor(withAlpha(0xCC9AF4FF, alpha));
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private void drawLeg(Canvas canvas, float side, float r, float alpha, float t) {
        canvas.save();
        canvas.scale(side, 1f);
        float sway = mode == Mode.IDLE ? (float) Math.sin(t * 0.72f) * 0.012f : 0f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dp(18f));
        paint.setColor(withAlpha(0x3335DDF4, alpha));
        canvas.drawLine(r * 0.13f, r * 0.48f, r * (0.17f + sway), r * 0.72f, paint);
        canvas.drawLine(r * (0.17f + sway), r * 0.72f, r * (0.18f + sway), r * 0.91f, paint);
        paint.setStrokeWidth(dp(2f));
        paint.setColor(withAlpha(0xFF35DDF4, alpha));
        canvas.drawLine(r * 0.13f, r * 0.48f, r * (0.17f + sway), r * 0.72f, paint);
        canvas.drawLine(r * (0.17f + sway), r * 0.72f, r * (0.18f + sway), r * 0.91f, paint);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(withAlpha(0x9976B6E8, alpha));
        canvas.drawLine(r * 0.15f, r * 0.52f, r * (0.20f + sway), r * 0.70f, paint);
        canvas.drawLine(r * (0.20f + sway), r * 0.74f, r * (0.21f + sway), r * 0.87f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(0xFF76B6E8, alpha));
        canvas.drawCircle(r * (0.17f + sway), r * 0.72f, dp(4f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(withAlpha(0xFF9AF4FF, alpha));
        canvas.drawCircle(r * (0.17f + sway), r * 0.72f, dp(6.4f), paint);
        path.reset();
        path.moveTo(r * 0.10f, r * 0.86f);
        path.lineTo(r * 0.25f, r * 0.86f);
        path.lineTo(r * 0.30f, r * 0.96f);
        path.lineTo(r * 0.07f, r * 0.96f);
        path.close();
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private void drawChestEmitter(Canvas canvas, float r, float t) {
        float p = mode == Mode.SPEAKING ? 0.5f + 0.5f * (float) Math.sin(t * 7f)
                : mode == Mode.LISTENING ? 0.35f + voiceLevel * 0.65f
                : 0.5f + 0.5f * (float) Math.sin(t * 1.8f);
        float x = 0f;
        float y = -r * 0.03f;
        float core = r * (0.084f + p * 0.018f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x, y, core * 3.6f,
                new int[]{0xFFF2FEFF, 0xCC35DDF4, 0x0035DDF4},
                new float[]{0f, 0.33f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, core * 3.6f, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            float rr = core * (0.72f + i * 0.47f);
            oval.set(-rr, y - rr, rr, y + rr);
            paint.setStrokeWidth(dp(i == 0 ? 1.4f : 0.8f));
            paint.setColor(i == 1 ? 0xBB9AF4FF : 0x8876B6E8);
            canvas.drawArc(oval, t * (i % 2 == 0 ? 52f : -37f) + i * 71f,
                    i == 0 ? 292f : 198f, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFF0FDFF);
        canvas.drawCircle(x, y, core * 0.32f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(0x99E6B36F);
        canvas.drawLine(-r * 0.11f, y, -r * 0.085f, y, paint);
        canvas.drawLine(r * 0.085f, y, r * 0.11f, y, paint);
    }

    private void drawParticleAssembly(Canvas canvas, float cx, float cy,
                                      float r, float reveal, float t) {
        paint.setStyle(Paint.Style.FILL);
        float blend = smooth(reveal);
        for (int i = 0; i < PARTICLES; i++) {
            float angle = i * 2.3999632f;
            float orbit = r * (1.26f + 0.30f * (float) Math.sin(i * 4.81f));
            float sx = cx + (float) Math.cos(angle + t * 0.12f) * orbit;
            float sy = cy + (float) Math.sin(angle + t * 0.16f) * orbit * 0.82f;
            float targetX = cx + (float) Math.sin(i * 17.173f) * r * 0.42f;
            float targetY = cy + (float) Math.cos(i * 9.713f) * r * 0.80f;
            float x = sx + (targetX - sx) * blend;
            float y = sy + (targetY - sy) * blend;
            float alive = 0.55f + 0.45f * (float) Math.sin(t * 1.1f + i * 0.73f);
            int alpha = Math.round((22f + 112f * (1f - blend) + 40f * blend) * alive);
            paint.setColor((alpha << 24) | 0x0035DDF4);
            float size = dp(i % 11 == 0 ? 1.8f : 0.85f);
            canvas.drawCircle(x, y, size * 2.1f, paint);
            paint.setColor((Math.min(255, alpha + 70) << 24) | 0x009AF4FF);
            canvas.drawCircle(x, y, size, paint);
            if (i % 5 == 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(0.55f));
                paint.setColor((Math.max(0, alpha - 8) << 24) | 0x0076B6E8);
                canvas.drawLine(x - size * 2.2f, y, x + size * 2.2f, y, paint);
                canvas.drawLine(x, y - size * 2.2f, x, y + size * 2.2f, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    private void drawScanningArchitecture(Canvas canvas, float cx, float cy,
                                          float r, float t) {
        float scanSpeed = mode == Mode.THINKING ? 2.9f : mode == Mode.LISTENING ? 1.8f : 0.72f;
        float scanY = cy - r * 0.92f + (fract(t * scanSpeed / 5.2f)) * r * 1.82f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.75f));
        paint.setColor(mode == Mode.ALERT ? 0xAAE6B36F : 0x7735DDF4);
        canvas.drawLine(cx - r * 0.83f, scanY, cx + r * 0.83f, scanY, paint);
        paint.setColor(0x4476B6E8);
        canvas.drawLine(cx - r * 0.72f, scanY + dp(2f),
                cx + r * 0.72f, scanY + dp(2f), paint);

        // A short burst of radial telemetry appears during analysis and confirmation.
        if (mode == Mode.THINKING || mode == Mode.CONFIRMING || mode == Mode.ALERT) {
            float radius = r * (0.66f + 0.10f * pulse(t));
            paint.setStrokeWidth(dp(1f));
            paint.setColor(mode == Mode.ALERT ? 0x99E6B36F : 0x7735DDF4);
            canvas.drawCircle(cx, cy - r * 0.05f, radius, paint);
            for (int i = 0; i < 12; i++) {
                float a = (float) (Math.PI * 2d * i / 12d) + t * 0.28f;
                canvas.drawLine(cx + (float) Math.cos(a) * radius * 0.94f,
                        cy - r * 0.05f + (float) Math.sin(a) * radius * 0.94f,
                        cx + (float) Math.cos(a) * radius * 1.04f,
                        cy - r * 0.05f + (float) Math.sin(a) * radius * 1.04f, paint);
            }
        }

        // Corner registration brackets.
        paint.setStrokeWidth(dp(1.1f));
        paint.setColor(0xAA35DDF4);
        float left = cx - r * 1.12f;
        float right = cx + r * 1.12f;
        float top = cy - r * 1.13f;
        float bottom = cy + r * 1.08f;
        float arm = r * 0.13f;
        canvas.drawLine(left, top, left + arm, top, paint);
        canvas.drawLine(left, top, left, top + arm, paint);
        canvas.drawLine(right, top, right - arm, top, paint);
        canvas.drawLine(right, top, right, top + arm, paint);
        canvas.drawLine(left, bottom, left + arm, bottom, paint);
        canvas.drawLine(left, bottom, left, bottom - arm, paint);
        canvas.drawLine(right, bottom, right - arm, bottom, paint);
        canvas.drawLine(right, bottom, right, bottom - arm, paint);
    }

    private void drawTelemetry(Canvas canvas, float w, float h,
                               float cx, float cy, float r, float t) {
        paint.setTypeface(Typeface.create("monospace", Typeface.NORMAL));
        paint.setTextSize(dp(6.8f));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xAA9AF4FF);
        canvas.drawText("J.A.R.V.I.S.", dp(7), dp(12), paint);
        paint.setTextSize(dp(5.8f));
        paint.setColor(0x8876B6E8);
        canvas.drawText("HOLOGRAPHIC SESSION", dp(7), dp(21), paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(dp(6.2f));
        paint.setColor(0xAAE6B36F);
        canvas.drawText(modeLabel(), w - dp(7), dp(13), paint);
        paint.setTextSize(dp(5.6f));
        paint.setColor(0x8876B6E8);
        canvas.drawText("LOCAL / USER INITIATED", w - dp(7), dp(22), paint);

        paint.setTextAlign(Paint.Align.LEFT);
        float x = dp(7);
        float y = h - dp(28);
        paint.setColor(0x8876B6E8);
        paint.setTextSize(dp(5.7f));
        canvas.drawText("PROJECTION", x, y, paint);
        canvas.drawText("PERSONA", x, y + dp(8), paint);

        float indicator = mode == Mode.LISTENING ? voiceLevel
                : mode == Mode.THINKING ? 0.84f : mode == Mode.SPEAKING ? 0.72f : 0.46f;
        drawTelemetryBar(canvas, x + dp(65), y - dp(4), r * 0.42f, indicator);
        drawTelemetryBar(canvas, x + dp(65), y + dp(4), r * 0.42f,
                mode == Mode.ALERT ? 0.92f : 0.58f);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(0x8876B6E8);
        canvas.drawText("RENDER FIELD / DECORATIVE", w - dp(7), h - dp(9), paint);
    }

    private void drawTelemetryBar(Canvas canvas, float x, float y, float width, float value) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.55f));
        paint.setColor(0x5576B6E8);
        canvas.drawRect(x, y, x + width, y + dp(2.2f), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(mode == Mode.ALERT ? 0xCCE6B36F : 0xBB35DDF4);
        canvas.drawRect(x, y, x + width * clamp(value), y + dp(2.2f), paint);
    }

    private String modeLabel() {
        switch (mode) {
            case LISTENING: return "VOICE / INPUT";
            case THINKING: return "ANALYSIS";
            case SPEAKING: return "VOICE / OUTPUT";
            case CONFIRMING: return "COMMAND / ACK";
            case ALERT: return "ATTENTION";
            default: return "PRESENCE / IDLE";
        }
    }

    private float pulse(float t) {
        switch (mode) {
            case LISTENING: return 0.30f + voiceLevel * 0.70f;
            case THINKING: return 0.5f + 0.5f * (float) Math.sin(t * 4.8f);
            case SPEAKING: return 0.5f + 0.5f * (float) Math.sin(t * 6.4f);
            case CONFIRMING: return 0.5f + 0.5f * (float) Math.sin(t * 3.2f);
            case ALERT: return 0.5f + 0.5f * (float) Math.sin(t * 2.2f);
            default: return 0.5f + 0.5f * (float) Math.sin(t * 1.4f);
        }
    }

    private float stateSpeed() {
        switch (mode) {
            case LISTENING: return 1.45f;
            case THINKING: return 1.9f;
            case SPEAKING: return 1.5f;
            case CONFIRMING: return 2.0f;
            case ALERT: return 1.25f;
            default: return 0.68f;
        }
    }

    private void drawProjectionCrosshair(Canvas canvas, float cx, float cy,
                                         float r, float reveal, float t) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(0x6676B6E8);
        float y = cy + r * 0.95f;
        canvas.drawLine(cx - r * 0.20f, y, cx + r * 0.20f, y, paint);
        canvas.drawLine(cx, y - dp(5f), cx, y + dp(5f), paint);
        if (reveal < 0.95f) {
            paint.setColor(0xAA35DDF4);
            float sweep = r * (0.2f + 0.8f * reveal);
            canvas.drawLine(cx - sweep, y - r * 0.03f, cx + sweep, y - r * 0.03f, paint);
        }
    }

    private int withAlpha(int colour, float alpha) {
        int a = Math.round(((colour >>> 24) & 0xFF) * clamp(alpha));
        return (colour & 0x00FFFFFF) | (a << 24);
    }

    private static float smooth(float value) {
        float x = clamp(value);
        return x * x * (3f - 2f * x);
    }

    private static float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
