package com.homehost.redmipad;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;

import java.io.IOException;

/** Shared Soft Arcade audio engine for all six game modules. */
public final class MochiAudioController {
    private static MochiAudioController shared;

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioManager audioManager;
    private final SoundPool uiPool;
    private final SoundPool gamePool;
    private final SparseIntArray uiSamples = new SparseIntArray();
    private final SparseIntArray gameSamples = new SparseIntArray();
    private final SparseBooleanArray uiReady = new SparseBooleanArray();
    private final SparseBooleanArray gameReady = new SparseBooleanArray();
    private final AudioManager.OnAudioFocusChangeListener focusListener = this::onAudioFocusChanged;

    private MediaPlayer musicPlayer;
    private String activeTrack;
    private boolean musicPrepared;
    private boolean lifecyclePaused;
    private boolean focusHeld;
    private float currentMusicVolume;
    private Runnable fadeRunnable;
    private long lastUiTapAt;
    private AudioFocusRequest focusRequest;

    private MochiAudioController(Context context) {
        app = context.getApplicationContext();
        audioManager = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);

        AudioAttributes uiAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        uiPool = new SoundPool.Builder().setMaxStreams(4)
                .setAudioAttributes(uiAttributes).build();
        uiPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) uiReady.put(sampleId, true);
        });

        AudioAttributes gameAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        gamePool = new SoundPool.Builder().setMaxStreams(4)
                .setAudioAttributes(gameAttributes).build();
        gamePool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) gameReady.put(sampleId, true);
        });

        load(uiPool, uiSamples, R.raw.ui_tap_soft);
        load(uiPool, uiSamples, R.raw.ui_select_plip);
        load(uiPool, uiSamples, R.raw.ui_toggle_on);
        load(uiPool, uiSamples, R.raw.ui_toggle_off);
        load(uiPool, uiSamples, R.raw.ui_confirm_chime);
        load(uiPool, uiSamples, R.raw.ui_cancel_note);
        load(uiPool, uiSamples, R.raw.ui_invalid_soft);
        load(uiPool, uiSamples, R.raw.ui_panel_open);
        load(uiPool, uiSamples, R.raw.ui_panel_close);
        load(uiPool, uiSamples, R.raw.ui_swipe_whoosh);
        load(uiPool, uiSamples, R.raw.ui_notification_bell);
        load(uiPool, uiSamples, R.raw.ui_success_sparkle);
        load(uiPool, uiSamples, R.raw.startup_mochi_puff);

        load(gamePool, gameSamples, R.raw.game4096_tile_slide);
        load(gamePool, gameSamples, R.raw.game4096_merge_small);
        load(gamePool, gameSamples, R.raw.game4096_merge_large);
        load(gamePool, gameSamples, R.raw.game4096_undo);
        load(gamePool, gameSamples, R.raw.game4096_victory);
        load(gamePool, gameSamples, R.raw.game4096_no_moves);
        load(gamePool, gameSamples, R.raw.maze_step);
        load(gamePool, gameSamples, R.raw.maze_goal_reached);
        load(gamePool, gameSamples, R.raw.ui_invalid_soft);

        // Preload selected effects for the remaining modules. Their game screens
        // will emit these events when those modules are implemented.
        load(gamePool, gameSamples, R.raw.tetris_block_land);
        load(gamePool, gameSamples, R.raw.tetris_line_clear);
        load(gamePool, gameSamples, R.raw.tetris_level_up);
        load(gamePool, gameSamples, R.raw.snake_food_pickup);
        load(gamePool, gameSamples, R.raw.snake_growth);
        load(gamePool, gameSamples, R.raw.snake_wall_bump);
        load(gamePool, gameSamples, R.raw.sudoku_cell_select);
        load(gamePool, gameSamples, R.raw.sudoku_entry_invalid);
        load(gamePool, gameSamples, R.raw.sudoku_puzzle_solved);
        load(gamePool, gameSamples, R.raw.minesweeper_reveal);
        load(gamePool, gameSamples, R.raw.minesweeper_flag_place);
        load(gamePool, gameSamples, R.raw.minesweeper_mine_hit);
        load(gamePool, gameSamples, R.raw.minesweeper_board_cleared);
    }

    static synchronized MochiAudioController get(Context context) {
        if (shared == null) shared = new MochiAudioController(context);
        return shared;
    }

    private void load(SoundPool pool, SparseIntArray samples, int resourceId) {
        samples.put(resourceId, pool.load(app, resourceId, 1));
    }

    static void playUiTap(Context context) {
        MochiAudioController audio = get(context);
        long now = SystemClock.uptimeMillis();
        if (now - audio.lastUiTapAt < 65L) return;
        audio.lastUiTapAt = now;
        audio.playUi(R.raw.ui_tap_soft);
    }
    static void playUiSelect(Context context) { get(context).playUi(R.raw.ui_select_plip); }
    static void playUiSwipe(Context context) { get(context).playUi(R.raw.ui_swipe_whoosh); }
    static void playUiToggle(Context context, boolean enabled) {
        get(context).playUi(enabled ? R.raw.ui_toggle_on : R.raw.ui_toggle_off);
    }
    static void playUiConfirm(Context context) { get(context).playUi(R.raw.ui_confirm_chime); }
    static void playUiCancel(Context context) { get(context).playUi(R.raw.ui_cancel_note); }
    static void playUiInvalid(Context context) { get(context).playUi(R.raw.ui_invalid_soft); }
    static void playUiPanelOpen(Context context) { get(context).playUi(R.raw.ui_panel_open); }
    static void playUiPanelClose(Context context) { get(context).playUi(R.raw.ui_panel_close); }
    static void playUiSuccess(Context context) { get(context).playUi(R.raw.ui_success_sparkle); }
    static void playUiNotification(Context context) { get(context).playUi(R.raw.ui_notification_bell); }
    static void playStartupPuff(Context context) { get(context).playUi(R.raw.startup_mochi_puff); }

    static void play4096Slide(Context context) {
        get(context).playGame("4096", R.raw.game4096_tile_slide);
    }
    static void play4096Merge(Context context, long highestMergedValue) {
        MergeAudioProfile profile = MergeAudioProfile.forHighestMergedValue(highestMergedValue);
        if (profile == null) return;
        int sampleId = profile.usesLargeSample()
                ? R.raw.game4096_merge_large : R.raw.game4096_merge_small;
        get(context).playGame("4096", sampleId,
                profile.intensityMultiplier(), profile.playbackRate());
    }
    static void play4096Undo(Context context) {
        get(context).playGame("4096", R.raw.game4096_undo);
    }
    static void play4096Victory(Context context) {
        get(context).playGame("4096", R.raw.game4096_victory);
    }
    static void play4096NoMoves(Context context) {
        get(context).playGame("4096", R.raw.game4096_no_moves);
    }

    static void playMazeBlocked(Context context) {
        get(context).playGame("maze", R.raw.ui_invalid_soft);
    }
    static void playMazeStep(Context context) {
        get(context).playGame("maze", R.raw.maze_step);
    }
    static void playMazeGoalReached(Context context) {
        get(context).playGame("maze", R.raw.maze_goal_reached);
    }

    // Stable event API for the queued modules; no events fire until their
    // corresponding game screens exist.
    static void playTetrisBlockLand(Context c) { get(c).playGame("tetris", R.raw.tetris_block_land); }
    static void playTetrisLineClear(Context c) { get(c).playGame("tetris", R.raw.tetris_line_clear); }
    static void playTetrisLevelUp(Context c) { get(c).playGame("tetris", R.raw.tetris_level_up); }
    static void playSnakeFoodPickup(Context c) { get(c).playGame("snake", R.raw.snake_food_pickup); }
    static void playSnakeGrowth(Context c) { get(c).playGame("snake", R.raw.snake_growth); }
    static void playSnakeWallBump(Context c) { get(c).playGame("snake", R.raw.snake_wall_bump); }
    static void playSudokuCellSelect(Context c) { get(c).playGame("sudoku", R.raw.sudoku_cell_select); }
    static void playSudokuInvalid(Context c) { get(c).playGame("sudoku", R.raw.sudoku_entry_invalid); }
    static void playSudokuSolved(Context c) { get(c).playGame("sudoku", R.raw.sudoku_puzzle_solved); }
    static void playMinesweeperReveal(Context c) { get(c).playGame("minesweeper", R.raw.minesweeper_reveal); }
    static void playMinesweeperFlag(Context c) { get(c).playGame("minesweeper", R.raw.minesweeper_flag_place); }
    static void playMinesweeperMineHit(Context c) { get(c).playGame("minesweeper", R.raw.minesweeper_mine_hit); }
    static void playMinesweeperBoardCleared(Context c) { get(c).playGame("minesweeper", R.raw.minesweeper_board_cleared); }

    static void startGameMusic(Context context, String gameId) { get(context).startMusic(gameId); }
    static void stopMusic(Context context) { get(context).stopMusic(); }
    static void pauseForLifecycle(Context context) { get(context).pauseForLifecycle(); }
    static void resumeForLifecycle(Context context, String gameId) {
        MochiAudioController audio = get(context);
        audio.lifecyclePaused = false;
        if (gameId == null) audio.stopMusic();
        else audio.startMusic(gameId);
    }
    static void refreshVolumes(Context context) { get(context).refreshVolumes(); }
    static synchronized void release(Context context) {
        if (shared == null) return;
        shared.releaseInternal();
        shared = null;
    }

    private void playUi(int resourceId) {
        if (isMuted()) return;
        int sampleId = uiSamples.get(resourceId, 0);
        if (sampleId == 0 || !uiReady.get(sampleId, false)) return;
        float volume = effectivePercent(false,
                SettingsStore.getVolume(app, SettingsStore.UI_VOLUME, 55), 100) / 100f;
        if (volume > 0f) uiPool.play(sampleId, volume, volume, 1, 0, 1f);
    }

    private void playGame(String gameId, int resourceId) {
        playGame(gameId, resourceId, 1f, 1f);
    }

    private void playGame(String gameId, int resourceId,
                          float intensityMultiplier, float playbackRate) {
        if (isMuted()) return;
        int sampleId = gameSamples.get(resourceId, 0);
        if (sampleId == 0 || !gameReady.get(sampleId, false)) return;
        int global = SettingsStore.getVolume(app, SettingsStore.GAME_EFFECTS, 75);
        int perGame = SettingsStore.getVolume(app,
                SettingsStore.gameKey(gameId, "effects_volume"), 75);
        float baseVolume = effectivePercent(false, global, perGame) / 100f;
        float intensity = Math.max(0f, Math.min(1f, intensityMultiplier));
        float volume = baseVolume * intensity;
        float rate = Math.max(0.5f, Math.min(2f, playbackRate));
        if (volume > 0f) gamePool.play(sampleId, volume, volume, 1, 0, rate);
    }

    private boolean isMuted() {
        return SettingsStore.getBoolean(app, SettingsStore.MASTER_MUTE, false);
    }

    /** Deterministic volume composition, also covered by local JVM tests. */
    static int effectivePercent(boolean muted, int categoryPercent, int perGamePercent) {
        if (muted) return 0;
        int category = SettingsStore.clampVolume(categoryPercent);
        int game = SettingsStore.clampVolume(perGamePercent);
        return (category * game + 50) / 100;
    }

    private int musicVolumePercent(String gameId) {
        return effectivePercent(isMuted(),
                SettingsStore.getVolume(app, SettingsStore.GAME_MUSIC, 75),
                SettingsStore.getVolume(app, SettingsStore.gameKey(gameId, "music_volume"), 75));
    }

    private void startMusic(String gameId) {
        int resourceId = musicResourceForGame(gameId);
        if (resourceId == 0) {
            stopMusic();
            return;
        }

        if (gameId.equals(activeTrack)) {
            refreshVolumes();
            return;
        }
        activeTrack = gameId;
        Runnable replace = () -> {
            if (!gameId.equals(activeTrack) || lifecyclePaused) return;
            releaseMusicPlayer();
            prepareMusic(gameId, resourceId);
        };
        if (musicPlayer != null && musicPrepared && musicPlayer.isPlaying()) {
            fadeMusicTo(0f, 220L, replace);
        } else replace.run();
    }

    /** Shared lookup for start/resume/volume refresh; 0 means not acquired. */
    static int musicResourceForGame(String gameId) {
        if ("4096".equals(gameId)) return R.raw.music_4096_quiet_gears;
        if ("maze".equals(gameId)) return R.raw.music_maze_moonwell_glade;
        if ("tetris".equals(gameId)) return R.raw.music_tetris_peak_performance;
        if ("snake".equals(gameId)) return R.raw.music_snake_harmony_in_the_mists;
        if ("minesweeper".equals(gameId)) return R.raw.music_minesweeper_dark_woods;
        // Sudoku's owner-approved candidate is paid and has not been acquired.
        return 0;
    }

    private void prepareMusic(String gameId, int resourceId) {
        if (lifecyclePaused || musicVolumePercent(gameId) <= 0 || !requestAudioFocus()) return;
        MediaPlayer player = new MediaPlayer();
        musicPlayer = player;
        musicPrepared = false;
        currentMusicVolume = 0f;
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            try (AssetFileDescriptor descriptor = app.getResources().openRawResourceFd(resourceId)) {
                if (descriptor == null) throw new IOException("Music resource has no file descriptor");
                player.setDataSource(descriptor.getFileDescriptor(),
                        descriptor.getStartOffset(), descriptor.getLength());
            }
            player.setLooping(true);
            player.setOnPreparedListener(prepared -> {
                if (musicPlayer != prepared) { prepared.release(); return; }
                musicPrepared = true;
                if (!lifecyclePaused && activeTrack != null && focusHeld
                        && musicVolumePercent(activeTrack) > 0) {
                    prepared.setVolume(0f, 0f);
                    prepared.start();
                    fadeMusicTo(musicVolumePercent(activeTrack) / 100f, 700L, null);
                }
            });
            player.setOnErrorListener((failed, what, extra) -> {
                if (musicPlayer == failed) releaseMusicPlayer();
                return true;
            });
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            releaseMusicPlayer();
            abandonAudioFocus();
        }
    }

    private boolean requestAudioFocus() {
        if (audioManager == null) return false;
        if (focusHeld) return true;
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (focusRequest == null) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attributes)
                        .setOnAudioFocusChangeListener(focusListener, main)
                        .setWillPauseWhenDucked(false).build();
            }
            focusHeld = audioManager.requestAudioFocus(focusRequest)
                    == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } else {
            focusHeld = audioManager.requestAudioFocus(focusListener,
                    AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                    == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return focusHeld;
    }

    private void onAudioFocusChanged(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            focusHeld = true;
            if (!lifecyclePaused && activeTrack != null && musicPrepared
                    && musicVolumePercent(activeTrack) > 0) {
                if (musicPlayer != null && !musicPlayer.isPlaying()) musicPlayer.start();
                fadeMusicTo(musicVolumePercent(activeTrack) / 100f, 320L, null);
            }
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            if (musicPlayer != null && musicPlayer.isPlaying() && activeTrack != null) {
                fadeMusicTo(musicVolumePercent(activeTrack) / 500f, 150L, null);
            }
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                || change == AudioManager.AUDIOFOCUS_LOSS) {
            focusHeld = false;
            pausePreparedMusic();
        }
    }

    private void refreshVolumes() {
        if (activeTrack == null) return;
        if (isMuted() || musicVolumePercent(activeTrack) <= 0) {
            fadeMusicTo(0f, 150L, this::pausePreparedMusic);
            return;
        }
        if (lifecyclePaused || !requestAudioFocus()) return;
        if (musicPlayer == null) {
            int resourceId = musicResourceForGame(activeTrack);
            if (resourceId == 0) {
                stopMusic();
                return;
            }
            prepareMusic(activeTrack, resourceId);
        } else if (musicPrepared) {
            if (!musicPlayer.isPlaying()) musicPlayer.start();
            fadeMusicTo(musicVolumePercent(activeTrack) / 100f, 220L, null);
        }
    }

    private void pauseForLifecycle() {
        lifecyclePaused = true;
        fadeMusicTo(0f, 260L, () -> {
            pausePreparedMusic();
            abandonAudioFocus();
        });
    }

    private void stopMusic() {
        activeTrack = null;
        fadeMusicTo(0f, 220L, () -> {
            releaseMusicPlayer();
            abandonAudioFocus();
        });
    }

    private void fadeMusicTo(float target, long durationMs, Runnable endAction) {
        if (fadeRunnable != null) main.removeCallbacks(fadeRunnable);
        if (musicPlayer == null || !musicPrepared || !musicPlayer.isPlaying()) {
            currentMusicVolume = target;
            if (endAction != null) endAction.run();
            return;
        }
        final float start = currentMusicVolume;
        final long startedAt = SystemClock.uptimeMillis();
        fadeRunnable = new Runnable() {
            @Override public void run() {
                if (musicPlayer == null || !musicPrepared) return;
                float fraction = Math.min(1f,
                        (SystemClock.uptimeMillis() - startedAt) / (float) Math.max(1L, durationMs));
                float eased = fraction * fraction * (3f - 2f * fraction);
                float value = start + (target - start) * eased;
                currentMusicVolume = value;
                try { musicPlayer.setVolume(value, value); }
                catch (IllegalStateException ignored) { return; }
                if (fraction < 1f) main.postDelayed(this, 35L);
                else {
                    fadeRunnable = null;
                    if (endAction != null) endAction.run();
                }
            }
        };
        main.post(fadeRunnable);
    }

    private void pausePreparedMusic() {
        if (musicPlayer != null && musicPrepared && musicPlayer.isPlaying()) {
            try { musicPlayer.pause(); } catch (IllegalStateException ignored) { }
        }
    }

    private void releaseMusicPlayer() {
        if (fadeRunnable != null) {
            main.removeCallbacks(fadeRunnable);
            fadeRunnable = null;
        }
        if (musicPlayer != null) {
            try {
                musicPlayer.setOnPreparedListener(null);
                musicPlayer.setOnErrorListener(null);
                musicPlayer.release();
            } catch (IllegalStateException ignored) { }
        }
        musicPlayer = null;
        musicPrepared = false;
        currentMusicVolume = 0f;
    }

    private void abandonAudioFocus() {
        if (audioManager == null || !focusHeld) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.abandonAudioFocusRequest(focusRequest);
        } else audioManager.abandonAudioFocus(focusListener);
        focusHeld = false;
    }

    private void releaseInternal() {
        activeTrack = null;
        main.removeCallbacksAndMessages(null);
        releaseMusicPlayer();
        abandonAudioFocus();
        uiPool.setOnLoadCompleteListener(null);
        gamePool.setOnLoadCompleteListener(null);
        uiPool.release();
        gamePool.release();
    }
}
