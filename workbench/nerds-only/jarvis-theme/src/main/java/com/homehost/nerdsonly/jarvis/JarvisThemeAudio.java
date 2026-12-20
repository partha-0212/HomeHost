package com.homehost.nerdsonly.jarvis;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;

/** J.A.R.V.I.S.-only low-fatigue console clicks. Uses the shared protected-area volume and mute preferences. */
final class JarvisThemeAudio {
    private static final String PREFS = "mochi_hub_settings";
    private static final String MASTER_MUTE = "master_mute";
    private static final String NERDS_FEEDBACK = "nerds_feedback";

    private final Context app;
    private final SharedPreferences preferences;
    private final SoundPool pool;
    private final SparseIntArray samples = new SparseIntArray();
    private final SparseBooleanArray ready = new SparseBooleanArray();
    private boolean active;
    private long lastTapAt;
    private int tapStream;
    private int selectStream;
    private boolean released;

    JarvisThemeAudio(Context context) {
        app = context.getApplicationContext();
        preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(2)
                .setAudioAttributes(attributes).build();
        pool.setOnLoadCompleteListener((soundPool, sampleId, status) -> {
            if (status == 0) ready.put(sampleId, true);
        });
        samples.put(R.raw.jarvis_tap, pool.load(app, R.raw.jarvis_tap, 1));
        samples.put(R.raw.jarvis_select, pool.load(app, R.raw.jarvis_select, 1));
    }

    void setActive(boolean value) {
        if (released) return;
        active = value;
        if (!active) stopStreams();
    }

    void playTap() {
        long now = SystemClock.uptimeMillis();
        if (now - lastTapAt < 55L) return;
        lastTapAt = now;
        tapStream = play(R.raw.jarvis_tap, 0.25f, tapStream);
    }

    void playSelect() {
        selectStream = play(R.raw.jarvis_select, 0.24f, selectStream);
    }

    private int play(int resourceId, float relativeGain, int previousStream) {
        if (!active || released || preferences.getBoolean(MASTER_MUTE, false)) return 0;
        int feedback = clamp(preferences.getInt(NERDS_FEEDBACK, 40));
        if (feedback == 0) return 0;
        int sampleId = samples.get(resourceId, 0);
        if (sampleId == 0 || !ready.get(sampleId, false)) return 0;
        if (previousStream != 0) pool.stop(previousStream);
        float gain = relativeGain * feedback / 100f;
        return pool.play(sampleId, gain, gain, 1, 0, 1f);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private void stopStreams() {
        if (tapStream != 0) pool.stop(tapStream);
        if (selectStream != 0) pool.stop(selectStream);
        tapStream = 0;
        selectStream = 0;
    }

    void release() {
        if (released) return;
        active = false;
        stopStreams();
        pool.setOnLoadCompleteListener(null);
        pool.release();
        released = true;
    }
}
