package com.homehost.nerdsonly;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.view.Window;
import android.view.WindowManager;

/** Full-screen J.A.R.V.I.S.-specific boot sequence shown after the theme is selected. */
final class WarpDriveDialog {
    private final Activity activity;
    private final boolean reducedMotion;
    private final Runnable finished;
    private Dialog dialog;

    WarpDriveDialog(Activity activity, boolean reducedMotion, Runnable finished) {
        this.activity = activity;
        this.reducedMotion = reducedMotion;
        this.finished = finished;
    }

    void show() {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        WarpDriveView warpView = new WarpDriveView(activity, reducedMotion);
        dialog.setContentView(warpView);
        dialog.setCancelable(false);
        dialog.show();
        ThemeEntryAudio.playJarvisStartup(activity);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setStatusBarColor(Color.rgb(4, 9, 18));
            window.setNavigationBarColor(Color.rgb(4, 9, 18));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }

        warpView.start(() -> {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
            if (finished != null && !activity.isFinishing() && !activity.isDestroyed()) {
                finished.run();
            }
        });
    }
}
