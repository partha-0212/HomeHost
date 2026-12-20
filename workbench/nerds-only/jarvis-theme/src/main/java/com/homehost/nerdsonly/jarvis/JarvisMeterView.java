package com.homehost.nerdsonly.jarvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Compact segmented meter for real values supplied later by the host feature layer. */
public final class JarvisMeterView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float value;
    private int accent = JarvisPalette.CYAN;

    public JarvisMeterView(Context context, float value) {
        super(context);
        setValue(value);
        setContentDescription("Measured value " + Math.round(this.value * 100f) + " percent");
    }

    public void setValue(float value) {
        this.value = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    public void setAccent(int color) {
        accent = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;
        int segments = 26;
        float gap = 2.5f * getResources().getDisplayMetrics().density;
        float segmentWidth = (width - gap * (segments - 1)) / segments;
        float radius = height / 2f;
        int filled = Math.round(segments * value);
        for (int i = 0; i < segments; i++) {
            float left = i * (segmentWidth + gap);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(i < filled ? accent : 0xFF183044);
            canvas.drawRoundRect(new RectF(left, 0, left + segmentWidth, height),
                    radius, radius, paint);
        }
    }
}
