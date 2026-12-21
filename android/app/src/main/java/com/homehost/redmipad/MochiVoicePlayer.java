package com.homehost.redmipad;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import java.io.IOException;

/**
 * Small, interruptible player for pre-generated Kiki clips.
 * It never performs synthesis, opens the microphone, or contacts a service.
 */
final class MochiVoicePlayer {
    private static MediaPlayer activePlayer;
    private static Runnable activeCompletion;
    private static String activeLineId;

    private MochiVoicePlayer() { }

    static String assetPath(String lineId) {
        if (lineId == null || !lineId.matches("[a-zA-Z0-9._-]{1,180}")) return null;
        return "mochi_voice/kiki/" + lineId.replace('.', '_') + ".ogg";
    }

    static boolean hasClip(Context context, String lineId) {
        String path = assetPath(lineId);
        if (path == null || context == null) return false;
        try (AssetFileDescriptor ignored = context.getAssets().openFd(path)) {
            return true;
        } catch (IOException | RuntimeException missing) {
            return false;
        }
    }

    static synchronized boolean play(Context context, String lineId, int volumePercent,
                                     Runnable onComplete) {
        cancel();
        String path = assetPath(lineId);
        if (path == null || context == null || volumePercent <= 0) return false;
        AssetFileDescriptor descriptor = null;
        MediaPlayer player = null;
        try {
            descriptor = context.getAssets().openFd(path);
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            player.setDataSource(descriptor.getFileDescriptor(),
                    descriptor.getStartOffset(), descriptor.getLength());
            player.setVolume(Math.min(100, volumePercent) / 100f,
                    Math.min(100, volumePercent) / 100f);
            MediaPlayer prepared = player;
            activePlayer = prepared;
            activeLineId = lineId;
            activeCompletion = onComplete;
            prepared.setOnCompletionListener(done -> finish(done, true));
            prepared.setOnErrorListener((failed, what, extra) -> {
                finish(failed, false);
                return true;
            });
            prepared.setOnPreparedListener(done -> {
                synchronized (MochiVoicePlayer.class) {
                    if (activePlayer != done) {
                        try { done.release(); } catch (RuntimeException ignored) { }
                        return;
                    }
                    try {
                        done.start();
                    } catch (RuntimeException startFailure) {
                        finish(done, false);
                    }
                }
            });
            // Preparing from a packaged asset should not block the game/UI thread.
            prepared.prepareAsync();
            return true;
        } catch (IOException | RuntimeException failure) {
            if (player != null) {
                try { player.release(); } catch (RuntimeException ignored) { }
            }
            activePlayer = null;
            activeLineId = null;
            activeCompletion = null;
            return false;
        } finally {
            if (descriptor != null) {
                try { descriptor.close(); } catch (IOException ignored) { }
            }
        }
    }

    static synchronized void cancel() {
        MediaPlayer player = activePlayer;
        Runnable callback = activeCompletion;
        activePlayer = null;
        activeLineId = null;
        activeCompletion = null;
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (RuntimeException ignored) { }
            try { player.release(); } catch (RuntimeException ignored) { }
        }
        if (callback != null) callback.run();
    }

    static synchronized String activeLineId() {
        return activeLineId;
    }

    private static synchronized void finish(MediaPlayer finished, boolean completed) {
        if (finished == null || activePlayer != finished) return;
        Runnable callback = activeCompletion;
        activePlayer = null;
        activeLineId = null;
        activeCompletion = null;
        try { finished.release(); } catch (RuntimeException ignored) { }
        if (callback != null) callback.run();
    }
}
