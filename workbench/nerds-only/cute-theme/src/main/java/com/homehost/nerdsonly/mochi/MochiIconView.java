package com.homehost.nerdsonly.mochi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small, consistent rounded-line icons used by Mochi navigation and cards. */
public final class MochiIconView extends View {
    public enum Kind { HOME, DEVICES, SHELF, BELL, MORE }

    private final Kind kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int color;

    public MochiIconView(Context context, Kind kind, int color) {
        super(context);
        this.kind = kind;
        this.color = color;
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float sx = getWidth() / 24f;
        float sy = getHeight() / 24f;
        canvas.save();
        canvas.scale(sx, sy);
        paint.setColor(color);
        paint.setStrokeWidth(1.75f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);

        switch (kind) {
            case HOME: drawHome(canvas); break;
            case DEVICES: drawDevices(canvas); break;
            case SHELF: drawShelf(canvas); break;
            case BELL: drawBell(canvas); break;
            case MORE:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5, 12, 1.65f, paint);
                canvas.drawCircle(12, 12, 1.65f, paint);
                canvas.drawCircle(19, 12, 1.65f, paint);
                break;
        }
        canvas.restore();
    }

    private void drawHome(Canvas canvas) {
        path.reset();
        path.moveTo(3.5f, 10.5f);
        path.lineTo(12, 3.8f);
        path.lineTo(20.5f, 10.5f);
        canvas.drawPath(path, paint);
        canvas.drawRoundRect(new RectF(5.5f, 9.5f, 18.5f, 20.5f), 2.2f, 2.2f, paint);
        canvas.drawRoundRect(new RectF(10, 14, 14, 20.5f), 1.2f, 1.2f, paint);
    }

    private void drawDevices(Canvas canvas) {
        canvas.drawRoundRect(new RectF(3.5f, 3f, 14.1f, 21f), 2.1f, 2.1f, paint);
        canvas.drawLine(7.5f, 5.5f, 10.1f, 5.5f, paint);
        canvas.drawLine(7.8f, 18.3f, 9.8f, 18.3f, paint);
        canvas.drawRoundRect(new RectF(13.2f, 6.5f, 20.5f, 18.8f), 1.8f, 1.8f, paint);
        canvas.drawLine(15.8f, 8.7f, 17.9f, 8.7f, paint);
    }

    private void drawShelf(Canvas canvas) {
        path.reset();
        path.moveTo(3, 7.5f);
        path.lineTo(9, 7.5f);
        path.lineTo(11, 10);
        path.lineTo(21, 10);
        path.lineTo(19.6f, 19.5f);
        path.quadTo(19.4f, 20.5f, 18.3f, 20.5f);
        path.lineTo(4.7f, 20.5f);
        path.quadTo(3.5f, 20.5f, 3.4f, 19.2f);
        path.close();
        canvas.drawPath(path, paint);
        canvas.drawLine(3.4f, 11.5f, 20.8f, 11.5f, paint);
    }

    private void drawBell(Canvas canvas) {
        path.reset();
        path.moveTo(5, 17.5f);
        path.quadTo(7, 15.2f, 7, 11.5f);
        path.cubicTo(7, 5.2f, 10.1f, 3.7f, 12, 3.7f);
        path.cubicTo(13.9f, 3.7f, 17, 5.2f, 17, 11.5f);
        path.quadTo(17, 15.2f, 19, 17.5f);
        path.close();
        canvas.drawPath(path, paint);
        canvas.drawLine(5, 17.5f, 19, 17.5f, paint);
        canvas.drawArc(new RectF(9.2f, 18, 14.8f, 22), 0, 180, false, paint);
    }
}
