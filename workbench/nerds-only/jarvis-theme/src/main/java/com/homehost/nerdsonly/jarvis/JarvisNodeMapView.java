package com.homehost.nerdsonly.jarvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Compact sample node topology diagram. Not a live network visualiser. */
public final class JarvisNodeMapView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public JarvisNodeMapView(Context context) {
        super(context);
        setContentDescription(
                "Sample node map showing a local hub linked to two example devices.");
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w * 0.5f;
        float cy = h * 0.64f;
        float leftX = w * 0.23f;
        float rightX = w * 0.77f;
        float deviceY = h * 0.27f;
        float scale = getResources().getDisplayMetrics().density;

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f * scale);
        paint.setColor(0x5535DDF4);
        paint.setPathEffect(new DashPathEffect(new float[]{4f * scale, 5f * scale}, 0));
        path.reset();
        path.moveTo(leftX, deviceY + 12 * scale);
        path.lineTo(cx, cy - 19 * scale);
        path.lineTo(rightX, deviceY + 12 * scale);
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);

        paint.setColor(0x3335DDF4);
        canvas.drawCircle(cx, cy, 36 * scale, paint);
        paint.setColor(0x6635DDF4);
        canvas.drawCircle(cx, cy, 28 * scale, paint);

        drawDevice(canvas, leftX, deviceY, "M06", scale);
        drawDevice(canvas, rightX, deviceY, "PAD", scale);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF12364A);
        canvas.drawCircle(cx, cy, 19 * scale, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * scale);
        paint.setColor(JarvisPalette.CYAN);
        canvas.drawCircle(cx, cy, 19 * scale, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(JarvisPalette.CYAN_BRIGHT);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.create("monospace",
                android.graphics.Typeface.BOLD));
        paint.setTextSize(8f * scale);
        canvas.drawText("HUB", cx, cy + 3 * scale, paint);

        paint.setColor(JarvisPalette.MUTED);
        paint.setTypeface(android.graphics.Typeface.create("monospace",
                android.graphics.Typeface.NORMAL));
        paint.setTextSize(7f * scale);
        canvas.drawText("LOCAL NODE TOPOLOGY", cx, h - 5 * scale, paint);
    }

    private void drawDevice(Canvas canvas, float cx, float cy, String code, float scale) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF102A3B);
        canvas.drawRoundRect(new RectF(cx - 15 * scale, cy - 13 * scale,
                cx + 15 * scale, cy + 13 * scale),
                3 * scale, 3 * scale, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * scale);
        paint.setColor(JarvisPalette.BLUE);
        canvas.drawRoundRect(new RectF(cx - 15 * scale, cy - 13 * scale,
                cx + 15 * scale, cy + 13 * scale),
                3 * scale, 3 * scale, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(JarvisPalette.ICE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.create("monospace",
                android.graphics.Typeface.BOLD));
        paint.setTextSize(8f * scale);
        canvas.drawText(code, cx, cy + 3 * scale, paint);
    }
}
