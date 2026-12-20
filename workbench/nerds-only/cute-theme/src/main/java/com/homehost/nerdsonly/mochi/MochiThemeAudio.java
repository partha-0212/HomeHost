package com.homehost.nerdsonly.mochi;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;

/** Cute Mode's own rounded, quick touch pop; never borrows the J.A.R.V.I.S. sound family. */
final class MochiThemeAudio {
    private static final String PREFS = "mochi_hub_settings";
    private static final String MASTER_MUTE = "master_mute";
    private static final String NERDS_FEEDBACK = "nerds_feedback";

    private final SharedPreferences preferences;
    private final SoundPool pool;
    private int tapSample;
    private int tapStream;
    private boolean ready;
    private boolean active;
    private boolean released;
    private long lastTapAt;

    MochiThemeAudio(Context context) {
        Context app = context.getApplicationContext();
        preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(1)
                .setAudioAttributes(attributes).build();
        pool.setOnLoadCompleteListener((soundPool, sampleId, status) -> {
            if (sampleId == tapSample) ready = status == 0;
        });
        tapSample = pool.load(app, R.raw.mochi_tap, 1);
    }

    void setActive(boolean value) {
        if (released) return;
        active = value;
        if (!active && tapStream != 0) {
            pool.stop(tapStream);
            tapStream = 0;
        }
    }

    void playTap() {
        long now = SystemClock.uptimeMillis();
        if (now - lastTapAt < 55L) return;
        lastTapAt = now;
        if (!active || released || !ready
                || preferences.getBoolean(MASTER_MUTE, false)) return;
        int feedback = Math.max(0, Math.min(100,
                preferences.getInt(NERDS_FEEDBACK, 40)));
        if (feedback == 0) return;
        if (tapStream != 0) pool.stop(tapStream);
        float gain = 0.23f * feedback / 100f;
        tapStream = pool.play(tapSample, gain, gain, 1, 0, 1f);
    }

    void release() {
        if (released) return;
        active = false;
        if (tapStream != 0) pool.stop(tapStream);
        pool.setOnLoadCompleteListener(null);
        pool.release();
        released = true;
    }
}
