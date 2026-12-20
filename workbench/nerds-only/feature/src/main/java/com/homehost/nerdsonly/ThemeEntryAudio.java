package com.homehost.nerdsonly;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;

/**
 * Tiny transition-only audio bridge. The feature module owns the entry cues so they
 * begin with their animations, before the selected dashboard Activity is launched.
 */
final class ThemeEntryAudio {
    private static final String PREFS = "mochi_hub_settings";
    private static final String MASTER_MUTE = "master_mute";
    private static final String NERDS_FEEDBACK = "nerds_feedback";

    private static ThemeEntryAudio shared;
    private final SharedPreferences preferences;
    private final SoundPool pool;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SparseIntArray samples = new SparseIntArray();
    private final SparseBooleanArray ready = new SparseBooleanArray();
    private final SparseIntArray pendingGainBits = new SparseIntArray();
    private Runnable sparkleRunnable;

    private ThemeEntryAudio(Context context) {
        Context app = context.getApplicationContext();
        preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(2)
                .setAudioAttributes(attributes).build();
        pool.setOnLoadCompleteListener((soundPool, sampleId, status) -> {
            if (status != 0) return;
            ready.put(sampleId, true);
            int bits = pendingGainBits.get(sampleId, 0);
            if (bits != 0) {
                pendingGainBits.delete(sampleId);
                playLoaded(sampleId, Float.intBitsToFloat(bits));
            }
        });
        samples.put(R.raw.jarvis_boot, pool.load(app, R.raw.jarvis_boot, 1));
        samples.put(R.raw.mochi_welcome, pool.load(app, R.raw.mochi_welcome, 1));
        samples.put(R.raw.mochi_sparkle, pool.load(app, R.raw.mochi_sparkle, 1));
    }

    private static synchronized ThemeEntryAudio get(Context context) {
        if (shared == null) shared = new ThemeEntryAudio(context);
        return shared;
    }

    static void playJarvisStartup(Context context) {
        get(context).play(R.raw.jarvis_boot, 0.36f);
    }

    static void playMochiStartup(Context context, boolean reducedMotion) {
        ThemeEntryAudio audio = get(context);
        audio.play(R.raw.mochi_welcome, 0.30f);
        if (audio.sparkleRunnable != null) audio.main.removeCallbacks(audio.sparkleRunnable);
        audio.sparkleRunnable = () -> audio.play(R.raw.mochi_sparkle, 0.18f);
        audio.main.postDelayed(audio.sparkleRunnable, reducedMotion ? 110L : 760L);
    }

    private void play(int resourceId, float relativeGain) {
        if (preferences.getBoolean(MASTER_MUTE, false)) return;
        int feedback = Math.max(0, Math.min(100,
                preferences.getInt(NERDS_FEEDBACK, 40)));
        if (feedback == 0) return;
        int sampleId = samples.get(resourceId, 0);
        if (sampleId == 0) return;
        if (ready.get(sampleId, false)) playLoaded(sampleId, relativeGain);
        else pendingGainBits.put(sampleId, Float.floatToIntBits(relativeGain));
    }

    private void playLoaded(int sampleId, float relativeGain) {
        if (preferences.getBoolean(MASTER_MUTE, false)) return;
        int feedback = Math.max(0, Math.min(100,
                preferences.getInt(NERDS_FEEDBACK, 40)));
        if (feedback == 0) return;
        float gain = relativeGain * feedback / 100f;
        if (gain > 0f) pool.play(sampleId, gain, gain, 1, 0, 1f);
    }
}
