package com.homehost.nerdsonly.mochi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Original, native-vector Mochi and Pip illustrations.
 * The characters are intentionally used as punctuation, not wallpaper.
 */
public final class MochiMascotView extends View {
    public enum Scene { MARK, WELCOME, DEVICES, SHELF }

    private final Scene scene;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public MochiMascotView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setContentDescription("Mochi, a soft cream mochi character, with Pip, a small cocoa bear.");
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (scene == Scene.MARK) {
            drawMochi(canvas, w * 0.51f, h * 0.55f, Math.min(w, h) * 0.34f);
            return;
        }

        switch (scene) {
            case WELCOME:
                drawBear(canvas, w * 0.69f, h * 0.62f, Math.min(w, h) * 0.235f);
                drawMochi(canvas, w * 0.36f, h * 0.67f, Math.min(w, h) * 0.29f);
                drawSparkle(canvas, w * 0.23f, h * 0.22f, Math.min(w, h) * 0.045f);
                break;
            case DEVICES:
                drawPhone(canvas, w * 0.22f, h * 0.34f, w * 0.24f, h * 0.57f);
                drawPhone(canvas, w * 0.78f, h * 0.34f, w * 0.24f, h * 0.57f);
                drawBear(canvas, w * 0.64f, h * 0.64f, Math.min(w, h) * 0.20f);
                drawMochi(canvas, w * 0.36f, h * 0.70f, Math.min(w, h) * 0.25f);
                break;
            case SHELF:
                drawFolder(canvas, w * 0.50f, h * 0.66f, w * 0.67f, h * 0.36f);
                drawBear(canvas, w * 0.68f, h * 0.48f, Math.min(w, h) * 0.18f);
                drawMochi(canvas, w * 0.35f, h * 0.58f, Math.min(w, h) * 0.24f);
                break;
        }
    }

    private void drawMochi(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(MochiPalette.SHADOW);
        canvas.drawOval(new RectF(cx - r * 0.75f, cy + r * 0.73f,
                cx + r * 0.78f, cy + r), paint);

        path.reset();
        path.moveTo(cx - r * 0.94f, cy + r * 0.20f);
        path.cubicTo(cx - r * 1.02f, cy - r * 0.28f,
                cx - r * 0.70f, cy - r * 0.87f, cx - r * 0.12f, cy - r * 0.88f);
        path.cubicTo(cx + r * 0.48f, cy - r * 1.00f,
                cx + r * 0.98f, cy - r * 0.48f, cx + r * 0.94f, cy + r * 0.17f);
        path.cubicTo(cx + r * 0.91f, cy + r * 0.78f,
                cx + r * 0.54f, cy + r * 0.94f, cx, cy + r * 0.91f);
        path.cubicTo(cx - r * 0.58f, cy + r * 0.98f,
                cx - r * 0.91f, cy + r * 0.76f, cx - r * 0.94f, cy + r * 0.20f);
        path.close();

        paint.setColor(MochiPalette.MOCHI_CREAM);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, paint);
        paint.setColor(0xFFE8D9C8);
        paint.setStrokeWidth(Math.max(1f, r * 0.035f));
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawPath(path, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(MochiPalette.BLUSH);
        canvas.drawOval(new RectF(cx - r * 0.66f, cy + r * 0.13f,
                cx - r * 0.39f, cy + r * 0.31f), paint);
        canvas.drawOval(new RectF(cx + r * 0.39f, cy + r * 0.13f,
                cx + r * 0.66f, cy + r * 0.31f), paint);

        paint.setColor(MochiPalette.INK);
        canvas.drawCircle(cx - r * 0.31f, cy - r * 0.06f, r * 0.052f, paint);
        canvas.drawCircle(cx + r * 0.31f, cy - r * 0.06f, r * 0.052f, paint);

        paint.setColor(MochiPalette.BEAR_DARK);
        paint.setStrokeWidth(Math.max(1f, r * 0.035f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        path.reset();
        path.moveTo(cx - r * 0.10f, cy + r * 0.12f);
        path.quadTo(cx, cy + r * 0.23f, cx + r * 0.10f, cy + r * 0.12f);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawBear(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(MochiPalette.SHADOW);
        canvas.drawOval(new RectF(cx - r * 0.68f, cy + r * 0.95f,
                cx + r * 0.72f, cy + r * 1.18f), paint);

        paint.setColor(MochiPalette.BEAR_COCOA);
        canvas.drawCircle(cx - r * 0.56f, cy - r * 0.63f, r * 0.38f, paint);
        canvas.drawCircle(cx + r * 0.56f, cy - r * 0.63f, r * 0.38f, paint);
        paint.setColor(0xFFD69C86);
        canvas.drawCircle(cx - r * 0.56f, cy - r * 0.63f, r * 0.19f, paint);
        canvas.drawCircle(cx + r * 0.56f, cy - r * 0.63f, r * 0.19f, paint);

        paint.setColor(MochiPalette.BEAR_COCOA);
        canvas.drawOval(new RectF(cx - r * 0.72f, cy - r * 0.10f,
                cx + r * 0.72f, cy + r * 1.09f), paint);
        canvas.drawCircle(cx, cy - r * 0.26f, r * 0.83f, paint);

        paint.setColor(0xFFFFE9D9);
        canvas.drawOval(new RectF(cx - r * 0.34f, cy + r * 0.02f,
                cx + r * 0.34f, cy + r * 0.43f), paint);

        paint.setColor(MochiPalette.BLUSH);
        canvas.drawOval(new RectF(cx - r * 0.68f, cy - r * 0.16f,
                cx - r * 0.42f, cy + r * 0.03f), paint);
        canvas.drawOval(new RectF(cx + r * 0.42f, cy - r * 0.16f,
                cx + r * 0.68f, cy + r * 0.03f), paint);

        paint.setColor(0xFF50362D);
        canvas.drawCircle(cx - r * 0.29f, cy - r * 0.34f, r * 0.052f, paint);
        canvas.drawCircle(cx + r * 0.29f, cy - r * 0.34f, r * 0.052f, paint);
        canvas.drawOval(new RectF(cx - r * 0.07f, cy - r * 0.08f,
                cx + r * 0.07f, cy + r * 0.02f), paint);
        paint.setColor(0xFFFFF2E7);
        canvas.drawCircle(cx, cy + r * 0.20f, r * 0.045f, paint);
    }

    private void drawPhone(Canvas canvas, float cx, float top, float width, float bottom) {
        float left = cx - width * 0.5f;
        float right = cx + width * 0.5f;
        paint.setColor(0xFFDAD2EE);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(new RectF(left, top, right, bottom),
                width * 0.18f, width * 0.18f, paint);
        paint.setColor(0xFFFFFFFF);
        canvas.drawRoundRect(new RectF(left + 3, top + 4, right - 3, bottom - 5),
                width * 0.14f, width * 0.14f, paint);
        paint.setColor(MochiPalette.LILAC);
        canvas.drawCircle(cx, bottom - 9, 2.1f, paint);
    }

    private void drawFolder(Canvas canvas, float cx, float cy, float width, float height) {
        float left = cx - width * 0.5f;
        float right = cx + width * 0.5f;
        float top = cy - height * 0.46f;
        paint.setColor(0xFFF2CDAE);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(new RectF(left, top, left + width * 0.42f, top + height * 0.28f),
                8, 8, paint);
        paint.setColor(0xFFE7B98F);
        canvas.drawRoundRect(new RectF(left, top + height * 0.15f, right, cy + height * 0.48f),
                10, 10, paint);
        paint.setColor(0xFFFFE5C9);
        canvas.drawRoundRect(new RectF(left + 5, top + height * 0.29f,
                right - 5, cy + height * 0.36f), 8, 8, paint);
    }

    private void drawSparkle(Canvas canvas, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy - r);
        path.quadTo(cx + r * 0.14f, cy - r * 0.14f, cx + r, cy);
        path.quadTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r);
        path.quadTo(cx - r * 0.14f, cy + r * 0.14f, cx - r, cy);
        path.quadTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r);
        paint.setColor(MochiPalette.ROSE);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, paint);
    }
}
