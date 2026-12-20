package com.homehost.nerdsonly.mochi;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Rounded progress track for file transfers and other measurable operations. */
public final class MochiProgressView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress;
    private int trackColor = 0xFFF1E6E2;
    private int progressColor = MochiPalette.ROSE;

    public MochiProgressView(Context context, float initialProgress) {
        super(context); setProgress(initialProgress);
    }
    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(1f, value));
        setContentDescription("Progress " + Math.round(progress * 100f) + " percent");
        invalidate();
    }
    public void setColors(int trackColor, int progressColor) {
        this.trackColor = trackColor; this.progressColor = progressColor; invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float height = getHeight();
        if (height <= 0 || getWidth() <= 0) return;
        float radius = height / 2f;
        paint.setStyle(Paint.Style.FILL); paint.setColor(trackColor);
        canvas.drawRoundRect(new RectF(0,0,getWidth(),height),radius,radius,paint);
        paint.setColor(progressColor);
        canvas.drawRoundRect(new RectF(0,0,getWidth()*progress,height),radius,radius,paint);
    }
}
