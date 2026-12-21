package com.homehost.nerdsonly;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Soft, theme-specific entry animation for Mochi Mode. */
final class MochiEntryDialog {
    private final Activity activity;
    private final boolean reducedMotion;
    private final Runnable finished;
    private Dialog dialog;
    private ValueAnimator animator;

    MochiEntryDialog(Activity activity, boolean reducedMotion, Runnable finished) {
        this.activity = activity;
        this.reducedMotion = reducedMotion;
        this.finished = finished;
    }

    void show() {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout background = new FrameLayout(activity);
        GradientDrawable wash = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFFFF7EC, 0xFFFBEAF0, 0xFFF0ECFF});
        background.setBackground(wash);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(Ui.dp(activity, 28), Ui.dp(activity, 28),
                Ui.dp(activity, 28), Ui.dp(activity, 28));
        background.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        TextView eyebrow = Ui.text(activity, "MOCHI MODE", 11, 0xFFB96883, true);
        eyebrow.setLetterSpacing(0.18f);
        eyebrow.setGravity(Gravity.CENTER);
        content.addView(eyebrow, new LinearLayout.LayoutParams(-1, -2));

        MochiLoadingView mascot = new MochiLoadingView(activity);
        LinearLayout.LayoutParams mascotParams = new LinearLayout.LayoutParams(
                Ui.dp(activity, 210), Ui.dp(activity, 190));
        mascotParams.topMargin = Ui.dp(activity, 15);
        content.addView(mascot, mascotParams);

        TextView title = Ui.text(activity, "A little space is waking up.", 21, 0xFF493733, true);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = Ui.dp(activity, 7);
        content.addView(title, titleParams);

        TextView detail = Ui.text(activity, "Tucking your devices into their cozy corner…",
                13, 0xFF806F69, false);
        detail.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = Ui.dp(activity, 8);
        content.addView(detail, detailParams);

        dialog.setContentView(background);
        dialog.setCancelable(false);
        dialog.show();
        ThemeEntryAudio.playMochiStartup(activity, reducedMotion);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setStatusBarColor(0xFFFFF7EC);
            window.setNavigationBarColor(0xFFFFF7EC);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }

        long duration = reducedMotion ? 140L : 1_180L;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(duration);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addUpdateListener(value -> mascot.setProgress((float) value.getAnimatedValue()));
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                dismissAndContinue();
            }
        });
        animator.start();
    }

    private void dismissAndContinue() {
        if (animator != null) {
            animator.removeAllUpdateListeners();
            animator.removeAllListeners();
            animator = null;
        }
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        if (finished != null && !activity.isFinishing() && !activity.isDestroyed()) finished.run();
    }

    private static final class MochiLoadingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float progress;

        MochiLoadingView(Activity activity) {
            super(activity);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setContentDescription("Mochi mascot surrounded by soft animated sparkles.");
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        void setProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale = Math.min(getWidth(), getHeight()) / 190f;
            if (scale <= 0f) return;
            canvas.save();
            canvas.translate(getWidth() * 0.5f, getHeight() * 0.50f);
            canvas.scale(scale, scale);

            float bob = (float) Math.sin(progress * Math.PI * 3.0d) * 5f;
            float radius = 62f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x1C74564D);
            canvas.drawOval(new RectF(-48, 61 + bob, 49, 77 + bob), paint);

            path.reset();
            path.moveTo(-radius, 12 + bob);
            path.cubicTo(-68, -45 + bob, -35, -68 + bob, 0, -67 + bob);
            path.cubicTo(48, -71 + bob, 66, -37 + bob, radius, 10 + bob);
            path.cubicTo(65, 57 + bob, 30, 67 + bob, 0, 64 + bob);
            path.cubicTo(-39, 69 + bob, -65, 53 + bob, -radius, 12 + bob);
            path.close();
            paint.setColor(0xFFFFF6E8);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setColor(0xFFE7D7C9);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);

            paint.setColor(0xFFF3A9B7);
            canvas.drawOval(new RectF(-42, 8 + bob, -24, 19 + bob), paint);
            canvas.drawOval(new RectF(24, 8 + bob, 42, 19 + bob), paint);

            paint.setColor(0xFF493733);
            canvas.drawCircle(-24, -6 + bob, 3.2f, paint);
            canvas.drawCircle(24, -6 + bob, 3.2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFF9B6B58);
            canvas.drawArc(new RectF(-9, 1 + bob, 9, 17 + bob), 15, 150, false, paint);
            paint.setStyle(Paint.Style.FILL);

            for (int i = 0; i < 4; i++) {
                double angle = progress * Math.PI * 2.0d + i * Math.PI / 2.0d;
                float x = (float) Math.cos(angle) * 83f;
                float y = (float) Math.sin(angle) * 66f - 5f;
                float twinkle = 0.72f + 0.28f * (float) Math.sin(progress * Math.PI * 4.0d + i);
                drawSparkle(canvas, x, y, 8f * twinkle, i % 2 == 0 ? 0xFFE78FA8 : 0xFF9180C8);
            }
            canvas.restore();
        }

        private void drawSparkle(Canvas canvas, float cx, float cy, float radius, int color) {
            path.reset();
            path.moveTo(cx, cy - radius);
            path.quadTo(cx + radius * 0.12f, cy - radius * 0.12f, cx + radius, cy);
            path.quadTo(cx + radius * 0.12f, cy + radius * 0.12f, cx, cy + radius);
            path.quadTo(cx - radius * 0.12f, cy + radius * 0.12f, cx - radius, cy);
            path.quadTo(cx - radius * 0.12f, cy - radius * 0.12f, cx, cy - radius);
            path.close();
            paint.setColor(color);
            canvas.drawPath(path, paint);
        }
    }
}
