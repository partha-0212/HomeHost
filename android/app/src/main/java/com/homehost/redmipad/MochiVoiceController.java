package com.homehost.redmipad;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Plays pre-generated Kitten TTS Mini 0.8 Kiki clips. The Android app bundles
 * compressed Ogg/Opus audio only; it never loads model weights or performs TTS.
 */
final class MochiVoiceController {
    private static final String TAG = "MochiVoice";
    private static final String ASSET_PREFIX = "mochi_voice/";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final AudioAttributes SPEECH_ATTRIBUTES =
            new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();

    private static MediaPlayer activePlayer;
    private static AudioManager audioManager;
    private static AudioFocusRequest focusRequest;
    private static boolean legacyFocusHeld;

    private static final AudioManager.OnAudioFocusChangeListener FOCUS_LISTENER = change -> {
        MediaPlayer current = activePlayer;
        if (current == null) return;
        try {
            if (change == AudioManager.AUDIOFOCUS_GAIN) {
                if (!current.isPlaying()) current.start();
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                if (current.isPlaying()) current.pause();
            } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
                releasePlayer(true);
                abandonAudioFocus();
            }
            // The game music controller receives LOSS_TRANSIENT_CAN_DUCK and fades
            // its soundtrack while Mochi speaks.
        } catch (IllegalStateException ignored) {
            releasePlayer(false);
        }
    };

    private MochiVoiceController() { }

    static boolean playGameLine(Context context, String line, boolean priority) {
        return play(context, line, SettingsStore.GAME_EFFECTS, priority);
    }

    static boolean playWelcomeLine(Context context, String line) {
        return play(context, line, SettingsStore.UI_VOLUME, true);
    }

    static boolean play(Context context, String line) {
        return play(context, line, SettingsStore.GAME_EFFECTS, true);
    }

    private static boolean play(Context context, String line, String volumeKey,
                                boolean interrupt) {
        if (context == null || line == null || line.trim().isEmpty()) return false;
        Context app = context.getApplicationContext();
        if (SettingsStore.getBoolean(app, SettingsStore.MASTER_MUTE, false)) return false;
        int volumePercent = SettingsStore.getVolume(app, volumeKey, 80);
        if (volumePercent <= 0) return false;

        if (audioManager == null) {
            audioManager = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        }
        final String assetPath = ASSET_PREFIX + assetNameForLine(line);
        Runnable request = () -> playOnMain(app, assetPath, volumePercent / 100f, interrupt);
        if (Looper.myLooper() == Looper.getMainLooper()) request.run();
        else MAIN.post(request);
        return true;
    }

    static void stop() {
        Runnable stop = () -> {
            releasePlayer(true);
            abandonAudioFocus();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) stop.run();
        else MAIN.post(stop);
    }

    static String assetNameForLine(String line) {
        if (line == null) throw new IllegalArgumentException("line must not be null");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(20);
            for (int index = 0; index < 10; index++) {
                hex.append(String.format(Locale.ROOT, "%02x", digest[index] & 0xff));
            }
            return hex + ".ogg";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required on Android", impossible);
        }
    }

    private static void playOnMain(Context context, String assetPath, float volume,
                                   boolean interrupt) {
        if (activePlayer != null && !interrupt) return;
        releasePlayer(true);
        try (AssetFileDescriptor descriptor = context.getAssets().openFd(assetPath)) {
            MediaPlayer player = new MediaPlayer();
            activePlayer = player;
            player.setAudioAttributes(SPEECH_ATTRIBUTES);
            player.setDataSource(descriptor.getFileDescriptor(),
                    descriptor.getStartOffset(), descriptor.getLength());
            player.setVolume(volume, volume);
            player.setOnPreparedListener(prepared -> {
                if (activePlayer != prepared) {
                    prepared.release();
                    return;
                }
                if (!requestAudioFocus()) {
                    releasePlayer(true);
                    return;
                }
                try {
                    prepared.start();
                } catch (IllegalStateException error) {
                    Log.w(TAG, "Kiki clip could not start", error);
                    releasePlayer(false);
                    abandonAudioFocus();
                }
            });
            player.setOnCompletionListener(completed -> {
                if (activePlayer == completed) {
                    releasePlayer(false);
                    abandonAudioFocus();
                }
            });
            player.setOnErrorListener((failed, what, extra) -> {
                Log.w(TAG, "Kiki playback failed: " + what + "/" + extra);
                if (activePlayer == failed) {
                    releasePlayer(false);
                    abandonAudioFocus();
                }
                return true;
            });
            player.prepareAsync();
        } catch (IOException | RuntimeException error) {
            Log.w(TAG, "Kiki clip not available: " + assetPath, error);
            releasePlayer(false);
            abandonAudioFocus();
        }
    }

    private static boolean requestAudioFocus() {
        if (audioManager == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (focusRequest == null) {
                focusRequest = new AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(SPEECH_ATTRIBUTES)
                        .setOnAudioFocusChangeListener(FOCUS_LISTENER, MAIN)
                        .setWillPauseWhenDucked(false)
                        .build();
            }
            return audioManager.requestAudioFocus(focusRequest)
                    == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        legacyFocusHeld = audioManager.requestAudioFocus(
                FOCUS_LISTENER, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return legacyFocusHeld;
    }

    private static void releasePlayer(boolean stopFirst) {
        MediaPlayer player = activePlayer;
        activePlayer = null;
        if (player == null) return;
        try {
            player.setOnPreparedListener(null);
            player.setOnCompletionListener(null);
            player.setOnErrorListener(null);
            if (stopFirst && player.isPlaying()) player.stop();
        } catch (IllegalStateException ignored) { }
        try {
            player.release();
        } catch (IllegalStateException ignored) { }
    }

    private static void abandonAudioFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.abandonAudioFocusRequest(focusRequest);
        } else if (legacyFocusHeld) {
            audioManager.abandonAudioFocus(FOCUS_LISTENER);
            legacyFocusHeld = false;
        }
    }
}
