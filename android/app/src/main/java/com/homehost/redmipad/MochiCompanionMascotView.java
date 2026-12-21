package com.homehost.redmipad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Lightweight reusable Canvas rig for the Mochi cast; no bitmap or 3D runtime is used. */
final class MochiCompanionMascotView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private MochiCharacterCast.State state =
            MochiCharacterCast.choose(null, null, true, null, null);
    private boolean speaking;

    MochiCompanionMascotView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentDescription("Mochi, the main companion and host.");
    }

    void setState(MochiCharacterCast.State next) {
        if (next == null) return;
        state = next;
        setContentDescription(next.profile.name + ", " + next.profile.role
                + ". Expression: " + next.emotion.name().toLowerCase(java.util.Locale.ROOT)
                + ". Accessory: " + next.accessory.name().toLowerCase(java.util.Locale.ROOT) + ".");
        invalidate();
    }

    MochiCharacterCast.State getState() {
        return state;
    }

    void setSpeaking(boolean value) {
        speaking = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0 || state == null) return;
        float scale = Math.min(getWidth(), getHeight()) / 210f;
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(scale, scale);
        drawShadow(canvas);
        drawCharacter(canvas);
        drawFace(canvas);
        drawAccessory(canvas);
        canvas.restore();
    }

    private void drawShadow(Canvas canvas) {
        fill(state.palette.outline & 0x18FFFFFF);
        canvas.drawOval(new RectF(-62, 75, 64, 91), paint);
    }

    private void drawCharacter(Canvas canvas) {
        switch (state.profile.id) {
            case MOCHI: drawMochi(canvas); break;
            case PIP: drawChick(canvas); break;
            case NORI: drawNori(canvas); break;
            case SUNNY:
            case MISO:
            case BERRY:
            case MATCHA: drawBlob(canvas); break;
        }
    }

    private void drawMochi(Canvas canvas) {
        // Curled plum tail remains a recognisable part of Mochi's silhouette.
        stroke(0xFF684A91, 13f);
        path.reset();
        path.moveTo(52, 35);
        path.cubicTo(93, 2, 103, 57, 75, 62);
        path.cubicTo(61, 65, 57, 51, 68, 45);
        canvas.drawPath(path, paint);

        fill(state.profile.outline);
        path.reset();
        path.moveTo(-60, -43);
        path.lineTo(-74, -91);
        path.quadTo(-77, -101, -63, -96);
        path.lineTo(-24, -67);
        path.close();
        canvas.drawPath(path, paint);
        path.reset();
        path.moveTo(25, -66);
        path.lineTo(52, -99);
        path.quadTo(64, -108, 67, -93);
        path.lineTo(70, -38);
        path.close();
        canvas.drawPath(path, paint);

        fill(state.profile.body);
        path.reset();
        path.moveTo(-83, -10);
        path.cubicTo(-84, -67, -48, -86, -6, -82);
        path.cubicTo(37, -91, 81, -58, 83, -12);
        path.cubicTo(92, 31, 68, 72, 27, 79);
        path.cubicTo(-23, 91, -70, 68, -82, 29);
        path.cubicTo(-89, 14, -87, 1, -83, -10);
        path.close();
        canvas.drawPath(path, paint);
        stroke(state.profile.outline, 4.2f);
        canvas.drawPath(path, paint);

        fill(0xFFFFF0E8);
        canvas.drawOval(new RectF(-59, -68, -31, -44), paint);
        canvas.drawOval(new RectF(34, -66, 55, -42), paint);
    }

    private void drawChick(Canvas canvas) {
        fill(state.profile.outline);
        canvas.drawOval(new RectF(-72, -62, -43, 30), paint);
        canvas.drawOval(new RectF(43, -62, 72, 30), paint);
        fill(state.profile.body);
        canvas.drawOval(new RectF(-73, -73, 73, 78), paint);
        stroke(state.profile.outline, 4f);
        canvas.drawOval(new RectF(-73, -73, 73, 78), paint);

        fill(0xFFF2B45A);
        canvas.drawOval(new RectF(-45, 65, -16, 83), paint);
        canvas.drawOval(new RectF(16, 65, 45, 83), paint);

        fill(state.profile.body);
        path.reset();
        path.moveTo(-8, -73);
        path.quadTo(-29, -101, -6, -94);
        path.quadTo(8, -111, 12, -86);
        path.quadTo(25, -99, 25, -75);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawNori(Canvas canvas) {
        fill(state.profile.outline);
        canvas.drawCircle(-51, -68, 28, paint);
        canvas.drawCircle(51, -68, 28, paint);
        fill(0xFFECC6B7);
        canvas.drawCircle(-51, -68, 17, paint);
        canvas.drawCircle(51, -68, 17, paint);

        fill(state.profile.body);
        canvas.drawOval(new RectF(-76, -65, 76, 82), paint);
        stroke(state.profile.outline, 4f);
        canvas.drawOval(new RectF(-76, -65, 76, 82), paint);

        fill(0xFFFFFDF8);
        canvas.drawOval(new RectF(-37, 10, 37, 62), paint);
        fill(state.profile.body);
        canvas.drawOval(new RectF(-68, 58, -27, 83), paint);
        canvas.drawOval(new RectF(27, 58, 68, 83), paint);
    }

    private void drawBlob(Canvas canvas) {
        fill(state.profile.body);
        path.reset();
        path.moveTo(-75, 23);
        path.cubicTo(-87, -8, -70, -62, -28, -75);
        path.cubicTo(10, -91, 53, -69, 72, -36);
        path.cubicTo(93, 1, 77, 52, 44, 72);
        path.cubicTo(12, 90, -42, 83, -66, 55);
        path.cubicTo(-78, 43, -81, 33, -75, 23);
        path.close();
        canvas.drawPath(path, paint);
        stroke(state.profile.outline, 4.5f);
        canvas.drawPath(path, paint);
        if (state.profile.id == MochiCharacterCast.CharacterId.MATCHA) {
            fill(0x337C8A45);
            canvas.drawOval(new RectF(-48, -52, 48, -37), paint);
        }
    }

    private void drawFace(Canvas canvas) {
        int eye = state.profile.outline;
        int cheek = state.profile.blush;
        boolean sleepy = state.emotion == MochiCharacterCast.Emotion.SLEEPY;
        boolean bashful = state.emotion == MochiCharacterCast.Emotion.BASHFUL;
        boolean wink = state.emotion == MochiCharacterCast.Emotion.WINK
                || state.emotion == MochiCharacterCast.Emotion.PLAYFUL;

        fill(cheek);
        canvas.drawOval(new RectF(-57, 16, -34, 30), paint);
        canvas.drawOval(new RectF(34, 16, 57, 30), paint);

        if (sleepy || bashful) {
            stroke(eye, 5f);
            path.reset();
            path.moveTo(-39, -13);
            path.quadTo(-28, -1, -17, -13);
            canvas.drawPath(path, paint);
            path.reset();
            path.moveTo(17, -13);
            path.quadTo(28, -1, 39, -13);
            canvas.drawPath(path, paint);
        } else {
            fill(eye);
            if (!wink) canvas.drawOval(new RectF(-39, -26, -23, -2), paint);
            else {
                stroke(eye, 5f);
                path.reset();
                path.moveTo(-41, -12);
                path.quadTo(-31, -2, -21, -12);
                canvas.drawPath(path, paint);
            }
            canvas.drawOval(new RectF(23, -26, 39, -2), paint);
            fill(0xFFFFFFFF);
            canvas.drawCircle(-30, -19, 3.2f, paint);
            canvas.drawCircle(32, -19, 3.2f, paint);
        }

        if (state.emotion == MochiCharacterCast.Emotion.CONFUSED
                || state.emotion == MochiCharacterCast.Emotion.CURIOUS) {
            stroke(eye, 4f);
            path.reset();
            path.moveTo(-42, -36);
            path.quadTo(-30, -45, -20, -35);
            canvas.drawPath(path, paint);
            path.reset();
            path.moveTo(19, -37);
            path.quadTo(31, -46, 43, -34);
            canvas.drawPath(path, paint);
        }

        if (state.emotion == MochiCharacterCast.Emotion.MOCK_OFFENDED
                || state.emotion == MochiCharacterCast.Emotion.FOCUSED) {
            stroke(eye, 5f);
            path.reset();
            path.moveTo(-42, -39);
            path.lineTo(-22, -32);
            path.moveTo(22, -32);
            path.lineTo(42, -39);
            canvas.drawPath(path, paint);
        }

        if (speaking) {
            float open = 7f + (float) Math.abs(Math.sin(getDrawingTime() / 95.0)) * 10f;
            fill(0xFF5E3D3F);
            canvas.drawOval(new RectF(-11, 24, 11, 24 + open), paint);
            fill(0xFFFFB0B8);
            canvas.drawOval(new RectF(-7, 24 + open * 0.56f, 7, 24 + open * 0.84f), paint);
            postInvalidateDelayed(105L);
        } else if (state.emotion == MochiCharacterCast.Emotion.DELIGHTED
                || state.emotion == MochiCharacterCast.Emotion.PLAYFUL) {
            fill(0xFF5E3D3F);
            canvas.drawOval(new RectF(-15, 19, 15, 42), paint);
            fill(0xFFFFB0B8);
            canvas.drawOval(new RectF(-8, 31, 8, 38), paint);
        } else if (state.emotion == MochiCharacterCast.Emotion.MOCK_OFFENDED
                || state.emotion == MochiCharacterCast.Emotion.DISAPPOINTED) {
            stroke(eye, 4.3f);
            path.reset();
            path.moveTo(-11, 32);
            path.quadTo(0, 22, 11, 32);
            canvas.drawPath(path, paint);
        } else if (state.emotion == MochiCharacterCast.Emotion.CONFUSED) {
            fill(eye);
            canvas.drawCircle(0, 29, 5, paint);
        } else {
            stroke(eye, 4f);
            path.reset();
            path.moveTo(-11, 28);
            path.quadTo(0, 39, 11, 28);
            canvas.drawPath(path, paint);
        }
    }

    private void drawAccessory(Canvas canvas) {
        MochiCharacterCast.Accessory accessory = state.accessory;
        if (accessory == null) return;
        switch (accessory) {
            case TEAL_SPARK:
                drawStar(canvas, 49, -65, 13, 0xFF277A72);
                break;
            case STAR_CLIP:
            case SUN_PIN:
                drawStar(canvas, 48, -64, 16,
                        accessory == MochiCharacterCast.Accessory.SUN_PIN ? 0xFFF2B84E : state.palette.accent);
                break;
            case PLUM_SCARF:
            case SOFT_SCARF:
                fill(accessory == MochiCharacterCast.Accessory.PLUM_SCARF
                        ? 0xFF684A91 : 0xFFE8CBB8);
                canvas.drawRoundRect(new RectF(-48, 47, 49, 60), 7, 7, paint);
                canvas.drawRoundRect(new RectF(28, 52, 40, 75), 5, 5, paint);
                break;
            case BELL:
                stroke(0xFF9A733F, 3f);
                path.reset();
                path.moveTo(-20, 62);
                path.quadTo(0, 80, 20, 62);
                canvas.drawPath(path, paint);
                fill(0xFFE8BD57);
                canvas.drawCircle(0, 72, 8, paint);
                break;
            case SATCHEL:
            case BOOK:
            case TINY_MAP:
                fill(accessory == MochiCharacterCast.Accessory.BOOK
                        ? 0xFFB77D73 : 0xFFB78556);
                canvas.drawRoundRect(new RectF(-68, 26, -35, 61), 6, 6, paint);
                fill(0xFFFFE8C2);
                canvas.drawRect(-63, 31, -40, 55, paint);
                stroke(0xFF765040, 2.2f);
                canvas.drawLine(-51, 33, -51, 53, paint);
                break;
            case FEATHER_CLIP:
            case LEAF_PIN:
                fill(accessory == MochiCharacterCast.Accessory.FEATHER_CLIP
                        ? 0xFFFFB56E : 0xFF6D9C70);
                path.reset();
                path.moveTo(34, -57);
                path.quadTo(61, -87, 63, -53);
                path.quadTo(48, -42, 34, -57);
                path.close();
                canvas.drawPath(path, paint);
                stroke(0xFF547C5C, 2f);
                canvas.drawLine(39, -56, 59, -61, paint);
                break;
            case FLOWER_CLIP:
                for (int i = 0; i < 5; i++) {
                    double angle = Math.PI * 2 * i / 5;
                    fill(0xFFFFD4DF);
                    canvas.drawCircle(48 + (float)Math.cos(angle) * 8,
                            -63 + (float)Math.sin(angle) * 8, 7, paint);
                }
                fill(0xFFFFC85D);
                canvas.drawCircle(48, -63, 5, paint);
                break;
            case BOW:
            case HEART_PIN:
                fill(accessory == MochiCharacterCast.Accessory.HEART_PIN
                        ? 0xFFE98198 : 0xFFD984A5);
                path.reset();
                path.moveTo(34, -54);
                path.lineTo(51, -72);
                path.lineTo(55, -49);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(52, -55);
                path.lineTo(70, -72);
                path.lineTo(67, -48);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawCircle(53, -55, 5, paint);
                break;
            case PAJAMA_CAP:
                fill(0xFFC7B6DD);
                canvas.drawOval(new RectF(-47, -91, 47, -60), paint);
                fill(0xFFF7F0FF);
                canvas.drawCircle(0, -90, 7, paint);
                break;
            case GLASSES:
                stroke(0xFF755A4E, 3f);
                canvas.drawCircle(-30, -13, 17, paint);
                canvas.drawCircle(30, -13, 17, paint);
                canvas.drawLine(-13, -13, 13, -13, paint);
                break;
            case DETECTIVE_CAP:
                fill(0xFFD8B58C);
                canvas.drawOval(new RectF(-50, -93, 50, -53), paint);
                canvas.drawRoundRect(new RectF(-62, -63, 62, -53), 7, 7, paint);
                break;
            case MAGNIFIER:
                stroke(0xFF996D46, 5f);
                canvas.drawCircle(50, 38, 14, paint);
                canvas.drawLine(60, 49, 72, 62, paint);
                break;
        }
    }

    private void drawStar(Canvas canvas, float cx, float cy, float radius, int color) {
        fill(color);
        path.reset();
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            float r = i % 2 == 0 ? radius : radius * 0.43f;
            float x = cx + (float)Math.cos(angle) * r;
            float y = cy + (float)Math.sin(angle) * r;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        canvas.drawPath(path, paint);
    }

    private void fill(int color) {
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private void stroke(int color, float width) {
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }
}