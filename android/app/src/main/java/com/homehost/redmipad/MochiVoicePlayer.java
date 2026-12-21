package com.homehost.redmipad;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;

import java.io.IOException;

/**
 * Interruptible player for pre-generated Kiki clips.
 * Speech is selected by stable line ID; the app never synthesises audio at runtime.
 */
final class MochiVoicePlayer {
    private static MediaPlayer activePlayer;
    private static Runnable activeCompletion;
    private static String activeLineId;
    private static AudioManager activeAudioManager;
    private static AudioFocusRequest activeFocusRequest;
    private static boolean prepared;
    private static boolean focusHeld;
    private static boolean resumeAfterFocusGain;
    private static int baseVolumePercent;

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
        int volume = Math.max(0, Math.min(100, volumePercent));
        if (path == null || context == null || volume == 0) return false;

        MediaPlayer player = null;
        AssetFileDescriptor descriptor = null;
        try {
            Context app = context.getApplicationContext();
            activeAudioManager = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            if (activeAudioManager == null) return false;

            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();

            player = new MediaPlayer();
            player.setAudioAttributes(attributes);
            MediaPlayer current = player;
            activePlayer = current;
            activeLineId = lineId;
            activeCompletion = onComplete;
            baseVolumePercent = volume;
            prepared = false;
            resumeAfterFocusGain = false;

            activeFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attributes)
                    .setOnAudioFocusChangeListener(change -> onAudioFocusChange(current, change))
                    .build();
            int focus = activeAudioManager.requestAudioFocus(activeFocusRequest);
            if (focus != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                releaseCurrentLocked(current, true);
                return false;
            }
            focusHeld = true;

            descriptor = app.getAssets().openFd(path);
            current.setDataSource(descriptor.getFileDescriptor(),
                    descriptor.getStartOffset(), descriptor.getLength());
            current.setVolume(volume / 100f, volume / 100f);
            current.setOnCompletionListener(done -> finish(done));
            current.setOnErrorListener((failed, what, extra) -> {
                finish(failed);
                return true;
            });
            current.setOnPreparedListener(done -> {
                synchronized (MochiVoicePlayer.class) {
                    if (activePlayer != done) {
                        try { done.release(); } catch (RuntimeException ignored) { }
                        return;
                    }
                    prepared = true;
                    if (!focusHeld) {
                        resumeAfterFocusGain = true;
                        return;
                    }
                    try {
                        done.start();
                        resumeAfterFocusGain = false;
                    } catch (RuntimeException startFailure) {
                        finish(done);
                    }
                }
            });
            // Packaged assets are prepared asynchronously so speech never blocks a game frame.
            current.prepareAsync();
            return true;
        } catch (IOException | RuntimeException failure) {
            if (player != null) releaseCurrentLocked(player, true);
            else releaseFocusLocked();
            return false;
        } finally {
            if (descriptor != null) {
                try { descriptor.close(); } catch (IOException ignored) { }
            }
        }
    }

    private static synchronized void onAudioFocusChange(MediaPlayer player, int change) {
        if (activePlayer != player) return;
        switch (change) {
            case AudioManager.AUDIOFOCUS_GAIN:
                focusHeld = true;
                setVolumeLocked(baseVolumePercent);
                if (resumeAfterFocusGain && prepared) {
                    resumeAfterFocusGain = false;
                    try { player.start(); } catch (RuntimeException failure) { finish(player); }
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                focusHeld = false;
                // If focus is lost while the asset is still preparing, remember to
                // start it after preparation and the later focus-gain callback.
                resumeAfterFocusGain = true;
                if (safeIsPlaying(player)) {
                    try { player.pause(); } catch (RuntimeException ignored) { }
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                setVolumeLocked(Math.round(baseVolumePercent * 0.25f));
                break;
            case AudioManager.AUDIOFOCUS_LOSS:
                finish(player);
                break;
            default:
                break;
        }
    }

    private static void setVolumeLocked(int percent) {
        if (activePlayer == null) return;
        float level = Math.max(0, Math.min(100, percent)) / 100f;
        try { activePlayer.setVolume(level, level); } catch (RuntimeException ignored) { }
    }

    private static boolean safeIsPlaying(MediaPlayer player) {
        try { return player.isPlaying(); } catch (RuntimeException ignored) { return false; }
    }

    static synchronized void cancel() {
        MediaPlayer player = activePlayer;
        Runnable callback = activeCompletion;
        activePlayer = null;
        activeLineId = null;
        activeCompletion = null;
        prepared = false;
        focusHeld = false;
        resumeAfterFocusGain = false;
        if (player != null) {
            try {
                if (safeIsPlaying(player)) player.stop();
            } catch (RuntimeException ignored) { }
            try { player.release(); } catch (RuntimeException ignored) { }
        }
        releaseFocusLocked();
        if (callback != null) callback.run();
    }

    static synchronized String activeLineId() {
        return activeLineId;
    }

    private static synchronized void finish(MediaPlayer finished) {
        if (finished == null || activePlayer != finished) return;
        Runnable callback = activeCompletion;
        releaseCurrentLocked(finished, true);
        if (callback != null) callback.run();
    }

    private static void releaseCurrentLocked(MediaPlayer player, boolean abandonFocus) {
        if (activePlayer == player) {
            activePlayer = null;
            activeLineId = null;
            activeCompletion = null;
            prepared = false;
            focusHeld = false;
            resumeAfterFocusGain = false;
        }
        try { player.release(); } catch (RuntimeException ignored) { }
        if (abandonFocus) releaseFocusLocked();
    }

    private static void releaseFocusLocked() {
        AudioManager manager = activeAudioManager;
        AudioFocusRequest request = activeFocusRequest;
        activeAudioManager = null;
        activeFocusRequest = null;
        if (manager != null && request != null) {
            try { manager.abandonAudioFocusRequest(request); } catch (RuntimeException ignored) { }
        }
    }
}
