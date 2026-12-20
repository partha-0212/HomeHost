package com.homehost.nerdsonly.jarvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;

/** Dark instrument panel with a thin perimeter and restrained corner reticles. */
public final class HudPanel extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    HudPanel(Context context, int fill) {
        super(context);
        setOrientation(VERTICAL);
        int inset = JarvisComponents.dp(context, 15);
        setPadding(inset, inset, inset, inset);
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{fill, JarvisPalette.SURFACE});
        background.setCornerRadius(JarvisComponents.dp(context, 6));
        background.setStroke(JarvisComponents.dp(context, 1), JarvisPalette.OUTLINE);
        setBackground(background);
        setWillNotDraw(false);
        setClipToPadding(false);
        setElevation(JarvisComponents.dp(context, 1));
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float inset = 1.5f * density;
        float length = 14f * density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.35f * density);
        paint.setStrokeCap(Paint.Cap.SQUARE);
        paint.setColor(JarvisPalette.CYAN);
        float w = getWidth();
        float h = getHeight();

        canvas.drawLine(inset, inset, inset + length, inset, paint);
        canvas.drawLine(inset, inset, inset, inset + length, paint);
        canvas.drawLine(w - inset, inset, w - inset - length, inset, paint);
        canvas.drawLine(w - inset, inset, w - inset, inset + length, paint);
        canvas.drawLine(inset, h - inset, inset + length, h - inset, paint);
        canvas.drawLine(inset, h - inset, inset, h - inset - length, paint);
        canvas.drawLine(w - inset, h - inset, w - inset - length, h - inset, paint);
        canvas.drawLine(w - inset, h - inset, w - inset, h - inset - length, paint);
    }
}
