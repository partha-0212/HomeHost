package com.homehost.redmipad;

import android.animation.AnimatorSet;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import java.util.Random;

/** A small, floating Mochi sidekick that never overlaps the board's active touch area. */
final class MochiCompanionView extends FrameLayout {
    enum Placement { LOWER_DOCK, SIDE_RAIL }

    private static final long ENTRY_FOLLOWUP_DELAY_MS = 220L;
    private static final long MESSAGE_COOLDOWN_MS = 1900L;
    private static final long WINK_HOLD_MS = 720L;

    private final MochiCompanionBrain.Game game;
    private final MochiGameSessionController gameSession;
    private final boolean animationsEnabled;
    private final int avatarSizeDp;
    private final MochiTypewriter typewriter = new MochiTypewriter();
    private final Random random = new Random();
    private final TextView speech;
    private final MochiCompanionMascotView mascot;
    private final FrameLayout mascotDisc;
    private String previousDialogueId = "";
    private MochiCharacterCast.Accessory previousAccessory;

    private boolean entryScheduled;
    private AnimatorSet entranceAnimator;
    private boolean entered;
    private boolean typing;
    private long nextAllowedAt;
    private String previousLine = "";
    private MochiCompanionBrain.Event pendingEvent;
    private long pendingValue;
    private Runnable restoreEyes;

    MochiCompanionView(Context context, MochiCompanionBrain.Game game,
                       int boardShortSideDp, Placement placement, boolean animationsEnabled,
                       MochiGameSessionController gameSession) {
        super(context);
        this.game = game;
        if (gameSession == null || gameSession.game() != game) {
            throw new IllegalArgumentException("Mochi game session must match the screen");
        }
        this.gameSession = gameSession;
        this.animationsEnabled = animationsEnabled;
        this.avatarSizeDp = MochiCompanionSizing.avatarSizeDp(boardShortSideDp);
        setClipChildren(false);
        setClipToPadding(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        setVisibility(View.INVISIBLE);
        setAlpha(0f);

        speech = createSpeech(context);
        mascotDisc = new FrameLayout(context);
        mascotDisc.setBackground(surface(context, R.color.arcade_surface_selected,
                R.color.arcade_outline, avatarSizeDp / 2, 1));
        mascotDisc.setElevation(dp(context, 2));

        mascot = new MochiCompanionMascotView(context);
        mascot.setState(MochiCharacterCast.choose(null, null, true, random, null));

        ImageView sparkle = new ImageView(context);
        sparkle.setImageResource(R.drawable.ic_mochi_sparkle);
        sparkle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sparkle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int sparkleSize = Math.max(18, avatarSizeDp / 4);
        FrameLayout.LayoutParams sparkleParams = new FrameLayout.LayoutParams(
                dp(context, sparkleSize), dp(context, sparkleSize), Gravity.TOP | Gravity.END);
        sparkleParams.rightMargin = dp(context, 1);
        sparkleParams.topMargin = dp(context, 1);
        mascotDisc.addView(sparkle, sparkleParams);

        if (placement == Placement.SIDE_RAIL) {
            buildSideRail(context);
        } else {
            buildLowerDock(context);
        }
        setContentDescription("Mochi's game companion cast");
    }

    int avatarSizeDp() {
        return avatarSizeDp;
    }

    /** Invited sessions enter on route open; uninvited sessions wait for accepted input. */
    void start(MochiCompanionBrain.Event openingEvent) {
        if (entryScheduled) return;
        MochiGameSessionController.OpenResult result = gameSession.onGameOpened();
        if (result == MochiGameSessionController.OpenResult.ENTER_INVITED) {
            if (MochiCompanionBrain.isHighPriority(openingEvent)) pendingEvent = openingEvent;
            beginEntrance(MochiCompanionBrain.Event.INVITED_ENTRANCE);
        } else if (result == MochiGameSessionController.OpenResult.SHOW_RESTORED) {
            showRestoredCompanion();
            if (MochiCompanionBrain.isHighPriority(openingEvent)) speak(openingEvent,0L,true);
        }
        // WAIT_FOR_FIRST_MOVE intentionally leaves Mochi invisible.
    }

    /** Called only after an engine accepts a state-changing player action. */
    void onAcceptedMove() {
        if (entryScheduled || entered) return;
        if (gameSession.onFirstAcceptedMove()) beginEntrance(MochiCompanionBrain.Event.UNINVITED_ENTRANCE);
    }

    void say(MochiCompanionBrain.Event event, long value) {
        if (event == null) return;
        if (!entered) {
            if (entryScheduled && MochiCompanionBrain.isHighPriority(event)) {
                pendingEvent=event; pendingValue=value;
            }
            return;
        }
        speak(event,value,MochiCompanionBrain.isHighPriority(event));
    }

    private void beginEntrance(MochiCompanionBrain.Event entranceEvent) {
        if(entryScheduled||entered)return;
        entryScheduled=true;
        setVisibility(View.VISIBLE);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        speech.setContentDescription(gameSession.invited()
                ? "Mochi arrived because you invited her."
                : "Mochi joined after your first accepted move.");
        entranceAnimator=MochiEntranceMotion.play(getContext(),this,mascotDisc,
                gameSession.entranceStyle(),animationsEnabled,()->{
            entranceAnimator=null;entryScheduled=false;entered=true;
            speak(entranceEvent,0L,true,()->{
                if(pendingEvent==null||!isAttachedToWindow())return;
                MochiCompanionBrain.Event queued=pendingEvent;long queuedValue=pendingValue;
                pendingEvent=null;pendingValue=0L;
                postDelayed(()->{if(isAttachedToWindow())speak(queued,queuedValue,true);},
                        ENTRY_FOLLOWUP_DELAY_MS);
            });
        });
    }

    private void showRestoredCompanion() {
        if(entered||entryScheduled)return;
        entered=true;setVisibility(View.VISIBLE);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        setAlpha(1f);setTranslationX(0f);setTranslationY(0f);
        mascotDisc.setScaleX(1f);mascotDisc.setScaleY(1f);mascotDisc.setRotation(0f);
    }

    private void speak(MochiCompanionBrain.Event event,long value,boolean priority) {
        speak(event,value,priority,null);
    }

    private void speak(MochiCompanionBrain.Event event,long value,boolean priority,Runnable afterComplete) {
        long now = SystemClock.uptimeMillis();
        if (typing && !priority) return;
        if (!priority && now < nextAllowedAt) return;
        if (typing) typewriter.cancel();

        MochiCompanionBrain.DialogueSelection selection = MochiCompanionBrain.chooseDialogue(
                game,event,value,random,previousLine,gameSession.invited(),previousAccessory);
        String line = selection.text;
        previousLine = line;
        previousDialogueId = selection.id;
        previousAccessory = selection.characterState.accessory;
        mascot.setState(selection.characterState);
        boolean isMochi = selection.characterState.profile.id == MochiCharacterCast.CharacterId.MOCHI;
        boolean hasKikiClip = BuildConfig.MOCHI_CUTENESS_LAB && isMochi && !line.contains("{value}")
                && MochiVoicePlayer.hasClip(getContext(), selection.id);
        boolean speakLine = MochiVoiceScheduler.shouldSpeak(
                getContext(), selection.id, hasKikiClip, priority);
        speech.setContentDescription(selection.characterState.profile.name
                + (speakLine ? " says: " : " thinks: ") + line);
        applyPalette(selection.characterState.palette);
        typing = true;
        nextAllowedAt = now + MESSAGE_COOLDOWN_MS;
        if (restoreEyes != null) mascot.removeCallbacks(restoreEyes);

        typewriter.reveal(speech, line, animationsEnabled, () -> {
            typing = false;
            if (speakLine) {
                mascot.setSpeaking(true);
                boolean started = MochiVoicePlayer.play(getContext(), selection.id,
                        SettingsStore.getVolume(getContext(), SettingsStore.MOCHI_VOICE_VOLUME, 55),
                        () -> {
                            if (isAttachedToWindow()) mascot.setSpeaking(false);
                        });
                if (!started) mascot.setSpeaking(false);
            }
            if (MochiCompanionBrain.isHighPriority(event) && animationsEnabled) {
                MochiCharacterCast.State restingState = selection.characterState;
                mascot.setState(restingState.withEmotion(MochiCharacterCast.Emotion.WINK));
                restoreEyes = () -> mascot.setState(restingState);
                mascot.postDelayed(restoreEyes, WINK_HOLD_MS);
            }
            if(afterComplete!=null)afterComplete.run();
        });
    }

    /** Stable local content key for the future pre-generated voice bank. */
    String currentDialogueId() {
        return previousDialogueId;
    }

    private void applyPalette(MochiCharacterCast.Palette palette) {
        if (palette == null) return;
        speech.setTextColor(palette.ink);
        speech.setBackground(surfaceColor(getContext(), palette.bubble, palette.outline, 18, 1));
        mascotDisc.setBackground(surfaceColor(getContext(), palette.halo, palette.outline,
                Math.max(24, avatarSizeDp / 2), 1));
    }

    private static GradientDrawable surfaceColor(Context context, int fillColor, int strokeColor,
                                                 int radiusDp, int strokeWidthDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(dp(context, radiusDp));
        drawable.setStroke(dp(context, strokeWidthDp), strokeColor);
        return drawable;
    }

    private void buildLowerDock(Context context) {
        // On phones there is no safe side rail. Dock Mochi below the board,
        // aligned to the far edge, with the speech blob visibly above its head.
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);

        speech.setGravity(Gravity.CENTER);
        speech.setMaxLines(5);
        int bubbleWidth = Math.max(dp(context, 156), Math.min(dp(context, 236),
                dp(context, avatarSizeDp * 2)));
        column.addView(speech, new LinearLayout.LayoutParams(
                bubbleWidth, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView tail = createTail(context);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(
                dp(context, 17), dp(context, 11));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(context, -1);
        column.addView(tail, tailParams);

        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(context, avatarSizeDp - 10), dp(context, avatarSizeDp - 10), Gravity.CENTER));
        LinearLayout.LayoutParams mascotParams = new LinearLayout.LayoutParams(
                dp(context, avatarSizeDp), dp(context, avatarSizeDp));
        mascotParams.topMargin = dp(context, 1);
        column.addView(mascotDisc, mascotParams);

        FrameLayout.LayoutParams columnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        addView(column, columnParams);
    }

    private void buildSideRail(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(dp(context, 4), dp(context, 10), dp(context, 4), dp(context, 10));
        speech.setGravity(Gravity.CENTER);
        speech.setMaxLines(5);
        column.addView(speech, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView tail = createTail(context);
        LinearLayout.LayoutParams tailParams = new LinearLayout.LayoutParams(
                dp(context, 16), dp(context, 10));
        tailParams.gravity = Gravity.CENTER_HORIZONTAL;
        tailParams.topMargin = dp(context, -1);
        column.addView(tail, tailParams);

        Space spacer = new Space(context);
        column.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        mascotDisc.addView(mascot, new FrameLayout.LayoutParams(
                dp(context, avatarSizeDp - 10), dp(context, avatarSizeDp - 10), Gravity.CENTER));
        column.addView(mascotDisc, new LinearLayout.LayoutParams(
                dp(context, avatarSizeDp), dp(context, avatarSizeDp)));
        addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private TextView createSpeech(Context context) {
        TextView bubble = new TextView(context);
        bubble.setText("");
        bubble.setTextSize(12f * SettingsStore.textScale(context));
        bubble.setTextColor(context.getColor(R.color.arcade_ink));
        bubble.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        bubble.setIncludeFontPadding(false);
        bubble.setLineSpacing(dp(context, 2), 1f);
        bubble.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        bubble.setMinHeight(dp(context, 42));
        bubble.setBackground(surface(context, R.color.arcade_surface,
                R.color.arcade_outline, 18, 1));
        bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        bubble.setContentDescription("Mochi is ready to cheer you on.");
        return bubble;
    }

    private ImageView createTail(Context context) {
        ImageView tail = new ImageView(context);
        tail.setImageResource(R.drawable.ic_mochi_speech_tail);
        tail.setScaleType(ImageView.ScaleType.FIT_CENTER);
        tail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return tail;
    }

    private static GradientDrawable surface(Context context, int fill, int stroke,
                                            int radiusDp, int strokeWidthDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(context.getColor(fill));
        drawable.setCornerRadius(dp(context, radiusDp));
        drawable.setStroke(dp(context, strokeWidthDp), context.getColor(stroke));
        return drawable;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDetachedFromWindow() {
        typewriter.cancel();
        MochiVoicePlayer.cancel();
        mascot.setSpeaking(false);
        if(entranceAnimator!=null)entranceAnimator.cancel();
        if (restoreEyes != null) mascot.removeCallbacks(restoreEyes);
        super.onDetachedFromWindow();
    }
}
