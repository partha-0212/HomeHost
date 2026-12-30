package com.homehost.nerdsonly.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.homehost.nerdsonly.status.DeviceStatusRegistry;
import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.DeviceStatusSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Private, interactive J.A.R.V.I.S. companion surface.
 *
 * Speech recognition is push-to-talk only. The screen does not register a
 * background listener or wake word. Device answers are derived from the shared
 * read-only status snapshot; unsupported requests are labelled honestly.
 */
public final class JarvisCompanionActivity extends Activity
        implements TextToSpeech.OnInitListener {
    private static final int REQUEST_RECORD_AUDIO = 7314;
    private static final String PREFS = "mochi_hub_settings";
    private static final String MASTER_MUTE = "master_mute";
    private static final String NERDS_FEEDBACK = "nerds_feedback";
    private static final String VOICE_ENABLED = "jarvis_companion_voice_enabled";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final JarvisPersona persona = new JarvisPersona();
    private final ArrayList<String> dialogueHistory = new ArrayList<>();
    private final Runnable greeting = this::runGreeting;

    private void runGreeting() {
        if (foreground && !hasGreeted && !isFinishing() && !isDestroyed() && !hasInteracted) {
            hasGreeted = true;
            String welcome = persona.welcomeBack(snapshot);
            appendDialogue("J.A.R.V.I.S.", welcome);
            lastResponseSpoken = welcome;
            lastResponseMode = JarvisHologramView.Mode.CONFIRMING;
            lastResponseAccent = JarvisPalette.CYAN_BRIGHT;
            setState("PRESENCE / ATTENTIVE", JarvisPalette.CYAN_BRIGHT,
                    JarvisHologramView.Mode.CONFIRMING);
            speak(welcome, lastResponseMode);
        }
    }

    private JarvisHologramView hologram;
    private TextView stateLabel;
    private TextView conversation;
    private TextView listenButton;
    private TextView voiceButton;
    private EditText commandInput;
    private TextToSpeech textToSpeech;
    private SpeechRecognizer speechRecognizer;
    private DeviceStatusSnapshot snapshot = DeviceStatusRegistry.currentSnapshot();
    private DeviceStatusSource.Subscription statusSubscription;
    private SharedPreferences preferences;
    private boolean ttsReady;
    private boolean voiceEnabled = true;
    private boolean listening;
    private boolean hasInteracted;
    private boolean hasGreeted;
    private boolean foreground;
    private boolean destroyed;
    private JarvisHologramView.Mode settledMode = JarvisHologramView.Mode.IDLE;
    private int settledAccent = JarvisPalette.CYAN;
    private String settledState = "READY / AWAITING REQUEST";
    private String lastResponseSpoken;
    private JarvisHologramView.Mode lastResponseMode = JarvisHologramView.Mode.IDLE;
    private int lastResponseAccent = JarvisPalette.CYAN;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(JarvisPalette.CANVAS);
        getWindow().setNavigationBarColor(JarvisPalette.CANVAS);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        voiceEnabled = preferences.getBoolean(VOICE_ENABLED, true);

        LinearLayout root = JarvisComponents.column(this);
        root.setBackgroundColor(JarvisPalette.CANVAS);
        root.setPadding(dp(12), 0, dp(12), dp(9));
        setContentView(root);

        root.addView(buildHeader(), new LinearLayout.LayoutParams(-1, dp(60)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout content = JarvisComponents.column(this);
        content.setPadding(dp(3), dp(8), dp(3), dp(12));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView overline = JarvisComponents.label(this, "PERSONAL INTELLIGENCE / SECURE SESSION");
        overline.setGravity(Gravity.CENTER);
        overline.setTextColor(JarvisPalette.BLUE);
        content.addView(overline, JarvisComponents.matchWrap());

        FrameLayout stage = new FrameLayout(this);
        LinearLayout.LayoutParams stageParams = new LinearLayout.LayoutParams(-1, dp(316));
        stageParams.topMargin = dp(2);
        content.addView(stage, stageParams);
        hologram = new JarvisHologramView(this);
        stage.addView(hologram, new FrameLayout.LayoutParams(-1, -1));

        TextView welcome = JarvisComponents.displayText(
                this, "WELCOME BACK, SIR.", 15, JarvisPalette.ICE);
        welcome.setGravity(Gravity.CENTER);
        content.addView(welcome, JarvisComponents.matchWrap());

        stateLabel = JarvisComponents.monoText(
                this, "●  ASSEMBLING HOLOGRAM", 9, JarvisPalette.CYAN);
        stateLabel.setGravity(Gravity.CENTER);
        stateLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams stateParams = JarvisComponents.matchWrap();
        stateParams.topMargin = dp(7);
        content.addView(stateLabel, stateParams);

        TextView signature = JarvisComponents.monoText(
                this, "COMPOSED  /  OBSERVANT  /  PRECISE", 7.3f, JarvisPalette.MUTED);
        signature.setGravity(Gravity.CENTER);
        signature.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams signatureParams = JarvisComponents.matchWrap();
        signatureParams.topMargin = dp(5);
        content.addView(signature, signatureParams);

        content.addView(JarvisComponents.gap(this, 13));
        HudPanel messagePanel = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        messagePanel.addView(JarvisComponents.label(this, "J.A.R.V.I.S. / PERSONAL RESPONSE"),
                JarvisComponents.matchWrap());
        conversation = JarvisComponents.bodyText(
                this, "The projection is ready, sir. I shall keep the reports precise and the theatrics to a sensible minimum.",
                12, JarvisPalette.ICE);
        conversation.setGravity(Gravity.TOP | Gravity.START);
        conversation.setMinHeight(dp(48));
        conversation.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams messageParams = JarvisComponents.matchWrap();
        messageParams.topMargin = dp(8);
        messagePanel.addView(conversation, messageParams);
        content.addView(messagePanel, JarvisComponents.matchWrap());

        content.addView(JarvisComponents.gap(this, 11));
        TextView quickLabel = JarvisComponents.label(this, "SUGGESTED REQUESTS");
        content.addView(quickLabel, JarvisComponents.matchWrap());

        LinearLayout quickRowOne = JarvisComponents.row(this);
        LinearLayout.LayoutParams quickRowParams = JarvisComponents.matchWrap();
        quickRowParams.topMargin = dp(7);
        content.addView(quickRowOne, quickRowParams);
        quickRowOne.addView(quickCommand("FLEET STATUS", "System status", JarvisPalette.CYAN),
                new LinearLayout.LayoutParams(0, -2, 1f));
        quickRowOne.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        quickRowOne.addView(quickCommand("DEVICE LIST", "List devices", JarvisPalette.BLUE),
                new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout quickRowTwo = JarvisComponents.row(this);
        LinearLayout.LayoutParams quickRowTwoParams = JarvisComponents.matchWrap();
        quickRowTwoParams.topMargin = dp(6);
        content.addView(quickRowTwo, quickRowTwoParams);
        quickRowTwo.addView(quickCommand("BATTERY", "Battery report", JarvisPalette.AMBER),
                new LinearLayout.LayoutParams(0, -2, 1f));
        quickRowTwo.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        quickRowTwo.addView(quickCommand("SESSIONS", "Active sessions", JarvisPalette.BLUE),
                new LinearLayout.LayoutParams(0, -2, 1f));
        quickRowTwo.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        quickRowTwo.addView(quickCommand("HELP", "Help", JarvisPalette.CYAN_BRIGHT),
                new LinearLayout.LayoutParams(0, -2, 1f));

        root.addView(buildComposer(), JarvisComponents.matchWrap());

        textToSpeech = new TextToSpeech(getApplicationContext(), this);
        setState("ASSEMBLING HOLOGRAM", JarvisPalette.CYAN,
                JarvisHologramView.Mode.IDLE);
    }

    private View buildHeader() {
        LinearLayout header = JarvisComponents.row(this);
        header.setPadding(dp(2), dp(8), dp(2), dp(6));

        TextView back = JarvisComponents.displayText(this, "‹", 31, JarvisPalette.CYAN_BRIGHT);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Return to the J.A.R.V.I.S. dashboard.");
        back.setClickable(true);
        back.setFocusable(true);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(44)));

        LinearLayout identity = JarvisComponents.column(this);
        LinearLayout.LayoutParams identityParams = new LinearLayout.LayoutParams(0, -2, 1f);
        identityParams.leftMargin = dp(7);
        header.addView(identity, identityParams);
        identity.addView(JarvisComponents.displayText(
                this, "J.A.R.V.I.S.", 13, JarvisPalette.ICE), JarvisComponents.matchWrap());
        TextView sub = JarvisComponents.label(this, "COMPANION INTERFACE");
        sub.setTextSize(7.5f);
        identity.addView(sub, JarvisComponents.matchWrap());

        TextView local = JarvisComponents.chip(this, "LOCAL SESSION", JarvisPalette.AMBER);
        header.addView(local, JarvisComponents.wrapWrap());
        return header;
    }

    private View buildComposer() {
        LinearLayout composer = JarvisComponents.column(this);
        composer.addView(JarvisComponents.divider(this),
                new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout controls = JarvisComponents.row(this);
        LinearLayout.LayoutParams controlParams = JarvisComponents.matchWrap();
        controlParams.topMargin = dp(9);
        composer.addView(controls, controlParams);

        listenButton = hudButton("◉  LISTEN", true);
        listenButton.setContentDescription("Start voice input. The microphone is not active until this button is pressed.");
        listenButton.setOnClickListener(v -> {
            if (listening) stopListening(true);
            else requestOrStartListening();
        });
        controls.addView(listenButton, new LinearLayout.LayoutParams(0, dp(46), 1f));

        View gap = new View(this);
        controls.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));

        voiceButton = hudButton(voiceEnabled ? "VOICE  ON" : "VOICE  OFF", false);
        voiceButton.setContentDescription("Toggle spoken J.A.R.V.I.S. responses.");
        voiceButton.setOnClickListener(v -> toggleVoice());
        controls.addView(voiceButton, new LinearLayout.LayoutParams(0, dp(46), 1f));

        LinearLayout inputRow = JarvisComponents.row(this);
        LinearLayout.LayoutParams inputRowParams = JarvisComponents.matchWrap();
        inputRowParams.topMargin = dp(8);
        composer.addView(inputRow, inputRowParams);

        commandInput = new EditText(this);
        commandInput.setSingleLine(true);
        commandInput.setTextSize(13);
        commandInput.setTextColor(JarvisPalette.ICE);
        commandInput.setHintTextColor(JarvisPalette.MUTED);
        commandInput.setHint("Type a request, sir...");
        commandInput.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        commandInput.setPadding(dp(13), 0, dp(10), 0);
        commandInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        commandInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(JarvisPalette.SURFACE);
        inputBg.setCornerRadius(dp(5));
        inputBg.setStroke(dp(1), JarvisPalette.OUTLINE);
        commandInput.setBackground(inputBg);
        inputRow.addView(commandInput, new LinearLayout.LayoutParams(0, dp(50), 1f));
        commandInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitCommand(commandInput.getText().toString());
                return true;
            }
            return false;
        });

        TextView send = hudButton("SEND", true);
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(dp(76), dp(50));
        sendParams.leftMargin = dp(8);
        inputRow.addView(send, sendParams);
        send.setOnClickListener(v -> submitCommand(commandInput.getText().toString()));

        TextView privacy = JarvisComponents.monoText(
                this, "MICROPHONE OFF BY DEFAULT  /  PUSH TO TALK  /  ANDROID SPEECH SERVICE",
                7.2f, JarvisPalette.MUTED);
        privacy.setGravity(Gravity.CENTER);
        privacy.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams privacyParams = JarvisComponents.matchWrap();
        privacyParams.topMargin = dp(7);
        composer.addView(privacy, privacyParams);
        return composer;
    }

    private TextView quickCommand(String label, String command, int accent) {
        TextView chip = JarvisComponents.chip(this, label, accent);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setMinHeight(dp(48));
        chip.setOnClickListener(v -> submitCommand(command));
        return chip;
    }

    private TextView hudButton(String label, boolean primary) {
        TextView button = JarvisComponents.bodyText(this, label, 10,
                primary ? JarvisPalette.CANVAS : JarvisPalette.CYAN_BRIGHT);
        button.setTypeface(Typeface.create("monospace", Typeface.BOLD));
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(46));
        button.setPadding(dp(10), dp(7), dp(10), dp(7));
        GradientDrawable background = new GradientDrawable();
        background.setColor(primary ? JarvisPalette.CYAN : JarvisPalette.SURFACE_BLUE);
        background.setCornerRadius(dp(5));
        background.setStroke(dp(1), primary ? JarvisPalette.CYAN : JarvisPalette.OUTLINE_BRIGHT);
        button.setBackground(background);
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    @Override
    protected void onStart() {
        super.onStart();
        statusSubscription = DeviceStatusRegistry.observe(this::runOnUiThread, next -> {
            snapshot = next;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        if (hologram != null) {
            hologram.setMotionEnabled(android.animation.ValueAnimator.areAnimatorsEnabled());
        }
        scheduleGreeting();
    }

    @Override
    protected void onPause() {
        foreground = false;
        mainHandler.removeCallbacks(greeting);
        stopListening(false);
        if (textToSpeech != null) textToSpeech.stop();
        if (hologram != null) hologram.setMotionEnabled(false);
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (statusSubscription != null) {
            statusSubscription.close();
            statusSubscription = null;
        }
        stopListening(false);
        releaseSpeechRecognizer();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        mainHandler.removeCallbacks(greeting);
        stopListening(false);
        releaseSpeechRecognizer();
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
        super.onDestroy();
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || textToSpeech == null) {
            setAssistantMessage("The text interface is ready. Android's speech engine is unavailable on this device.");
            setState("TEXT MODE / SPEECH ENGINE UNAVAILABLE",
                    JarvisPalette.AMBER, JarvisHologramView.Mode.IDLE);
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                textToSpeech.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
            }
            textToSpeech.setLanguage(Locale.UK);
            selectBritishVoice();
            // A lower pitch and slightly slower cadence give a calm, measured
            // synthetic assistant delivery without copying a performer's voice.
            textToSpeech.setPitch(0.79f);
            textToSpeech.setSpeechRate(0.86f);
            textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String utteranceId) {
                    mainHandler.post(() -> {
                        if (!destroyed) setState("SPEAKING", JarvisPalette.CYAN_BRIGHT,
                                JarvisHologramView.Mode.SPEAKING);
                    });
                }

                @Override public void onDone(String utteranceId) {
                    mainHandler.post(() -> {
                        if (!destroyed && !listening) {
                            setState(settledState, settledAccent, settledMode);
                        }
                    });
                }

                @Override public void onError(String utteranceId) {
                    mainHandler.post(() -> {
                        if (!destroyed) setState("READY / TEXT RESPONSE AVAILABLE",
                                JarvisPalette.AMBER, JarvisHologramView.Mode.IDLE);
                    });
                }
            });
            ttsReady = true;
            scheduleGreeting();
        } catch (Exception error) {
            ttsReady = false;
            setAssistantMessage("The text interface is ready, but the selected speech voice could not be prepared.");
            setState("TEXT MODE / VOICE UNAVAILABLE",
                    JarvisPalette.AMBER, JarvisHologramView.Mode.IDLE);
        }
    }

    private void scheduleGreeting() {
        if (!ttsReady || !foreground || hasGreeted || hasInteracted || destroyed) return;
        mainHandler.removeCallbacks(greeting);
        mainHandler.postDelayed(greeting, 1850L);
    }

    private void selectBritishVoice() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;
        try {
            List<Voice> voices = textToSpeech.getVoices() == null
                    ? new ArrayList<>() : new ArrayList<>(textToSpeech.getVoices());
            Voice best = null;
            int bestScore = Integer.MIN_VALUE;
            for (Voice candidate : voices) {
                Locale locale = candidate.getLocale();
                if (locale == null || !"en".equalsIgnoreCase(locale.getLanguage())
                        || !"GB".equalsIgnoreCase(locale.getCountry())) continue;
                Set<String> features = candidate.getFeatures();
                if (features != null && (features.contains(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS)
                        || features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))) continue;
                String name = candidate.getName() == null
                        ? "" : candidate.getName().toLowerCase(Locale.ROOT);
                if (name.contains("network")) continue;
                int score = candidate.getQuality() * 100 - candidate.getLatency();
                if (best == null || score > bestScore) {
                    best = candidate;
                    bestScore = score;
                }
            }
            if (best != null) textToSpeech.setVoice(best);
        } catch (Exception ignored) {
            // Keep the engine's default voice if voice enumeration is unsupported.
        }
    }

    private void toggleVoice() {
        hasInteracted = true;
        voiceEnabled = !voiceEnabled;
        preferences.edit().putBoolean(VOICE_ENABLED, voiceEnabled).apply();
        voiceButton.setText(voiceEnabled ? "VOICE  ON" : "VOICE  OFF");
        if (!voiceEnabled && textToSpeech != null) textToSpeech.stop();
        setAssistantMessage(voiceEnabled
                ? "Spoken responses are enabled, sir."
                : "Understood. I will keep responses on screen.");
        if (voiceEnabled) speak("Spoken responses enabled.");
    }

    private void requestOrStartListening() {
        hasInteracted = true;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setAssistantMessage("This device does not currently provide an Android speech-recognition service. You can continue by typing a request.");
            setState("VOICE INPUT UNAVAILABLE", JarvisPalette.AMBER,
                    JarvisHologramView.Mode.IDLE);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
            setAssistantMessage("Android microphone permission is required only for the push-to-talk session.");
            return;
        }
        beginListening();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_RECORD_AUDIO) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            beginListening();
        } else {
            setAssistantMessage("Microphone permission was not granted. Typed commands remain available.");
            setState("VOICE INPUT DISABLED", JarvisPalette.AMBER,
                    JarvisHologramView.Mode.IDLE);
        }
    }

    private void beginListening() {
        if (listening || destroyed) return;
        try {
            if (speechRecognizer != null) {
                speechRecognizer.destroy();
                speechRecognizer = null;
            }
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {
                    listening = true;
                    listenButton.setText("■  STOP");
                    setState("LISTENING / PUSH TO TALK", JarvisPalette.CYAN_BRIGHT,
                            JarvisHologramView.Mode.LISTENING);
                    appendDialogue("J.A.R.V.I.S.", "At your service, sir. I'm listening.");
                }

                @Override public void onBeginningOfSpeech() {
                    setState("LISTENING / YOUR TURN", JarvisPalette.CYAN_BRIGHT,
                            JarvisHologramView.Mode.LISTENING);
                }

                @Override public void onRmsChanged(float rmsdB) {
                    float level = Math.max(0f, Math.min(1f, (rmsdB + 12f) / 34f));
                    if (hologram != null) hologram.setVoiceLevel(level);
                }

                @Override public void onBufferReceived(byte[] buffer) { }

                @Override public void onEndOfSpeech() {
                    listening = false;
                    listenButton.setText("◉  LISTEN");
                    if (hologram != null) hologram.setVoiceLevel(0f);
                    setState("ANALYSING / INTERPRETING", JarvisPalette.BLUE,
                            JarvisHologramView.Mode.THINKING);
                }

                @Override public void onError(int error) {
                    listening = false;
                    listenButton.setText("◉  LISTEN");
                    if (hologram != null) hologram.setVoiceLevel(0f);
                    String message = recognitionError(error);
                    appendDialogue("J.A.R.V.I.S.", message);
                    setState("READY / VOICE INPUT ENDED", JarvisPalette.AMBER,
                            JarvisHologramView.Mode.IDLE);
                }

                @Override public void onResults(Bundle results) {
                    listening = false;
                    listenButton.setText("◉  LISTEN");
                    ArrayList<String> matches = results == null ? null
                            : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (hologram != null) hologram.setVoiceLevel(0f);
                    if (matches == null || matches.isEmpty() || matches.get(0).trim().isEmpty()) {
                        appendDialogue("J.A.R.V.I.S.", "I didn't catch that, sir. Please try again or type your request.");
                        setState("READY / NO SPEECH MATCH", JarvisPalette.AMBER,
                                JarvisHologramView.Mode.IDLE);
                    } else {
                        submitCommand(matches.get(0));
                    }
                }

                @Override public void onPartialResults(Bundle partialResults) { }

                @Override public void onEvent(int eventType, Bundle params) { }
            });

            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.UK.toLanguageTag());
            request.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
            request.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            request.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            speechRecognizer.startListening(request);
            listening = true;
            listenButton.setText("■  STOP");
            setState("CONNECTING MICROPHONE", JarvisPalette.CYAN,
                    JarvisHologramView.Mode.LISTENING);
        } catch (Exception error) {
            listening = false;
            listenButton.setText("◉  LISTEN");
            setAssistantMessage("The Android speech service could not start. Typed requests are still available.");
            setState("VOICE INPUT UNAVAILABLE", JarvisPalette.AMBER,
                    JarvisHologramView.Mode.IDLE);
        }
    }

    private void stopListening(boolean showReady) {
        if (speechRecognizer != null) {
            try {
                if (showReady) speechRecognizer.stopListening();
                else speechRecognizer.cancel();
            } catch (Exception ignored) { }
        }
        if (showReady) {
            listening = false;
            if (listenButton != null) listenButton.setText("◉  LISTEN");
            if (hologram != null) hologram.setVoiceLevel(0f);
            if (!destroyed) setState(settledState, settledAccent, settledMode);
        } else {
            listening = false;
            if (listenButton != null) listenButton.setText("◉  LISTEN");
            if (hologram != null) hologram.setVoiceLevel(0f);
        }
    }

    private void releaseSpeechRecognizer() {
        if (speechRecognizer == null) return;
        try {
            speechRecognizer.cancel();
        } catch (Exception ignored) { }
        try {
            speechRecognizer.destroy();
        } catch (Exception ignored) { }
        speechRecognizer = null;
        listening = false;
    }

    private String recognitionError(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_AUDIO: return "The microphone returned an audio error. Please try again.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "Android did not grant microphone access.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "The configured speech service could not complete recognition. Try again or type your request.";
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "I didn't detect a clear request. Please try again.";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "The speech service is busy. Please try again in a moment.";
            default: return "Voice input ended unexpectedly. Typed requests remain available.";
        }
    }

    private void submitCommand(String raw) {
        if (raw == null || raw.trim().isEmpty()) return;
        hasInteracted = true;
        mainHandler.removeCallbacks(greeting);
        String command = raw.trim();
        commandInput.setText("");
        hideKeyboard();

        if (isStopSpeechCommand(command)) {
            if (textToSpeech != null) textToSpeech.stop();
        }

        if (isRepeatCommand(command)) {
            appendDialogue("YOU", command);
            if (lastResponseSpoken == null || lastResponseSpoken.isEmpty()) {
                String nothingToRepeat = "I have not yet given a response in this session, sir.";
                appendDialogue("J.A.R.V.I.S.", nothingToRepeat);
                setState("PRESENCE / ATTENTIVE", JarvisPalette.CYAN,
                        JarvisHologramView.Mode.IDLE);
            } else {
                appendDialogue("J.A.R.V.I.S.", "Certainly, sir. " + lastResponseSpoken);
                setState("REPEATING / LAST RESPONSE", lastResponseAccent, lastResponseMode);
                speak(lastResponseSpoken, lastResponseMode);
            }
            return;
        }

        setState("ANALYSING / INTERPRETING", JarvisPalette.BLUE,
                JarvisHologramView.Mode.THINKING);
        JarvisPersona.Reply response = persona.answer(command, snapshot,
                Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                        || checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED);

        appendDialogue("YOU", command);
        appendDialogue("J.A.R.V.I.S.", response.text);
        setState(stateFor(response.mode), response.accent, response.mode);

        if (response.spoken != null && !response.spoken.isEmpty()
                && !isStopSpeechCommand(command)) {
            lastResponseSpoken = response.spoken;
            lastResponseMode = response.mode;
            lastResponseAccent = response.accent;
            speak(response.spoken, response.mode);
        }

        if (response.route != null) {
            final String route = response.route;
            mainHandler.postDelayed(() -> {
                if (!isFinishing() && !isDestroyed()) openDashboardPage(route);
            }, Math.min(3200L, Math.max(1500L, response.spoken.length() * 30L)));
        }
    }

    private boolean isRepeatCommand(String command) {
        String text = command.toLowerCase(Locale.ROOT);
        return text.equals("repeat") || text.equals("repeat that")
                || text.equals("say that again") || text.equals("repeat your last response")
                || text.equals("could you repeat that");
    }

    private boolean isStopSpeechCommand(String command) {
        String text = command.toLowerCase(Locale.ROOT);
        return text.contains("stop speaking") || text.contains("cancel speech")
                || text.equals("be quiet") || text.equals("silence");
    }

    private String stateFor(JarvisHologramView.Mode mode) {
        switch (mode) {
            case LISTENING: return "LISTENING / YOUR TURN";
            case THINKING: return "ANALYSING / INTERPRETING";
            case SPEAKING: return "SPEAKING / RESPONSE";
            case CONFIRMING: return "COMMAND / ACKNOWLEDGED";
            case ALERT: return "ATTENTION / REPORT REVIEW";
            default: return "PRESENCE / ATTENTIVE";
        }
    }

    private void openDashboardPage(String route) {
        Intent intent = new Intent(this, JarvisDashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(JarvisDashboardActivity.EXTRA_OPEN_PAGE, route);
        startActivity(intent);
        finish();
    }

    private void setAssistantMessage(String value) {
        if (conversation != null) conversation.setText(value);
    }

    private void appendDialogue(String speaker, String message) {
        dialogueHistory.add(speaker + "  /  " + message);
        while (dialogueHistory.size() > 8) dialogueHistory.remove(0);
        if (conversation != null) {
            StringBuilder transcript = new StringBuilder();
            for (String line : dialogueHistory) {
                if (transcript.length() > 0) transcript.append(System.lineSeparator()).append(System.lineSeparator());
                transcript.append(line);
            }
            conversation.setText(transcript.toString());
        }
    }

    private void setState(String label, int colour, JarvisHologramView.Mode mode) {
        if (mode != JarvisHologramView.Mode.SPEAKING) {
            settledState = label;
            settledAccent = colour;
            settledMode = mode;
        }
        if (stateLabel != null) {
            stateLabel.setText("●  " + label);
            stateLabel.setTextColor(colour);
        }
        if (hologram != null) hologram.setMode(mode);
    }

    private void speak(String text) {
        speak(text, settledMode);
    }

    private void speak(String text, JarvisHologramView.Mode delivery) {
        if (!voiceEnabled || !ttsReady || textToSpeech == null || isMuted()) {
            if (!voiceEnabled || isMuted()) {
                setState("TEXT / SPEECH MUTED", JarvisPalette.MUTED,
                        JarvisHologramView.Mode.IDLE);
            }
            return;
        }
        float gain = Math.max(0f, Math.min(1f,
                preferences.getInt(NERDS_FEEDBACK, 40) / 100f));
        if (gain <= 0f) return;

        // Context changes cadence subtly: acknowledgements are brisk, while
        // attention-worthy reports are lower and more deliberate.
        float pitch = 0.79f;
        float rate = 0.86f;
        if (delivery == JarvisHologramView.Mode.CONFIRMING) {
            pitch = 0.82f;
            rate = 0.91f;
        } else if (delivery == JarvisHologramView.Mode.ALERT) {
            pitch = 0.75f;
            rate = 0.81f;
        } else if (delivery == JarvisHologramView.Mode.SPEAKING) {
            pitch = 0.80f;
            rate = 0.85f;
        }
        textToSpeech.setPitch(pitch);
        textToSpeech.setSpeechRate(rate);
        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, gain);
        textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, params,
                "jarvis-" + System.currentTimeMillis());
    }

    private boolean isMuted() {
        return preferences.getBoolean(MASTER_MUTE, false)
                || preferences.getInt(NERDS_FEEDBACK, 40) <= 0;
    }

    private void hideKeyboard() {
        if (commandInput == null) return;
        try {
            InputMethodManager input = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (input != null) input.hideSoftInputFromWindow(commandInput.getWindowToken(), 0);
            commandInput.clearFocus();
        } catch (Exception ignored) { }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
