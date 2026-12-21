package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The single nested Settings destination for the public-facing Mochi Hub app. */
public final class SettingsActivity extends Activity {
    private static final String STATE_ROUTE = "settings.route";
    private static final String STATE_HISTORY = "settings.history";
    private static final String STATE_SEARCH = "settings.search";
    private static final String STATE_SCROLL_KEYS = "settings.scroll.keys";
    private static final String STATE_SCROLL_VALUES = "settings.scroll.values";
    private static final int REQUEST_IMPORT_NERDS_PLUGIN = 4206;

    private FrameLayout contentHost;
    private SettingsNavigator navigator;
    private ScrollView currentScroll;
    private String landingQuery = "";
    private final Map<String, Integer> scrollPositions = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applySystemChrome();
        contentHost = new FrameLayout(this);
        contentHost.setBackgroundColor(color(R.color.arcade_background));
        setContentView(contentHost);

        navigator = new SettingsNavigator();
        if (savedInstanceState != null) {
            ArrayList<String> history = savedInstanceState.getStringArrayList(STATE_HISTORY);
            navigator.restore(savedInstanceState.getString(STATE_ROUTE), history);
            landingQuery = savedInstanceState.getString(STATE_SEARCH, "");
            ArrayList<String> keys = savedInstanceState.getStringArrayList(STATE_SCROLL_KEYS);
            ArrayList<Integer> values = savedInstanceState.getIntegerArrayList(STATE_SCROLL_VALUES);
            if (keys != null && values != null) {
                for (int i = 0; i < Math.min(keys.size(), values.size()); i++) {
                    scrollPositions.put(keys.get(i), values.get(i));
                }
            }
        }
        render(navigator.current());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (navigator != null) {
            saveCurrentPosition();
            outState.putString(STATE_ROUTE, navigator.snapshotCurrent());
            outState.putStringArrayList(STATE_HISTORY,
                    new ArrayList<>(navigator.snapshotHistory()));
            outState.putString(STATE_SEARCH, landingQuery);
            ArrayList<String> keys = new ArrayList<>();
            ArrayList<Integer> values = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : scrollPositions.entrySet()) {
                keys.add(entry.getKey());
                values.add(entry.getValue());
            }
            outState.putStringArrayList(STATE_SCROLL_KEYS, keys);
            outState.putIntegerArrayList(STATE_SCROLL_VALUES, values);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (navigator != null) saveCurrentPosition();
        if (navigator != null && navigator.goBack()) {
            render(navigator.current());
        } else {
            finish();
        }
    }

    private void applySystemChrome() {
        int canvas = color(R.color.arcade_background);
        getWindow().setStatusBarColor(canvas);
        getWindow().setNavigationBarColor(canvas);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private void render(SettingsNavigator.Route route) {
        View screen;
        switch (route.page()) {
            case HOME:
                screen = buildLanding();
                break;
            case CATEGORY:
                screen = buildCategory(route.categoryId());
                break;
            case DETAIL:
                screen = buildDetail(route.categoryId(), route.itemId());
                break;
            case GAME:
                screen = buildGame(route.categoryId());
                break;
            case NERDS:
                screen = buildDeveloperAccess();
                break;
            default:
                screen = buildLanding();
        }
        contentHost.removeAllViews();
        contentHost.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (currentScroll != null) {
            ScrollView scrollToRestore = currentScroll;
            int position = scrollPositions.containsKey(route.toString())
                    ? scrollPositions.get(route.toString()) : 0;
            scrollToRestore.post(() -> scrollToRestore.scrollTo(0, position));
        }

        if (!SettingsStore.reducedMotion(this)) {
            screen.setAlpha(0f);
            screen.animate().alpha(1f).setDuration(150)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } else {
            screen.setAlpha(1f);
        }
    }

    private ScrollView newPage(LinearLayout[] pageOut) {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int insetDp = widthDp < 600 ? 18 : widthDp < 840 ? 24 : widthDp < 1200 ? 32 : 40;
        int pageWidth = Math.max(280, Math.min(widthDp - insetDp * 2, 760));

        ScrollView scroll = new ScrollView(this);
        currentScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, dp(20), 0, dp(36));
        ScrollView.LayoutParams params = new ScrollView.LayoutParams(
                dp(pageWidth), ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(page, params);
        pageOut[0] = page;
        return scroll;
    }

    private View buildLanding() {
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView scroll = newPage(holder);
        LinearLayout page = holder[0];

        page.addView(buildTopBar("Settings", "Make Mochi Hub feel right at home.", true), matchWrap());
        page.addView(buildSettingsWelcome(), matchWrap());

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(scaled(15));
        search.setHint("Search settings or a game");
        search.setHintTextColor(color(R.color.arcade_ink_muted));
        search.setTextColor(color(R.color.arcade_ink));
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        search.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 14, 1));
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        LinearLayout.LayoutParams searchParams = matchWrap();
        searchParams.topMargin = dp(18);
        page.addView(search, searchParams);

        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams resultsParams = matchWrap();
        resultsParams.topMargin = dp(20);
        page.addView(results, resultsParams);

        search.setText(landingQuery);
        renderLandingResults(results, landingQuery);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                landingQuery = s == null ? "" : s.toString().trim();
                renderLandingResults(results, landingQuery);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        return scroll;
    }

    private View buildSettingsWelcome() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(14), dp(14), dp(14));
        card.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface_selected), color(R.color.arcade_outline), 22, 1));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.rightMargin = dp(8);
        card.addView(copy, copyParams);

        TextView eyebrow = text("A LITTLE TUNE-UP", 10, true, R.color.arcade_accent_secondary);
        eyebrow.setLetterSpacing(0.12f);
        copy.addView(eyebrow, matchWrap());

        TextView heading = text("Make yourself at home.", 19, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        LinearLayout.LayoutParams headingParams = matchWrap();
        headingParams.topMargin = dp(5);
        copy.addView(heading, headingParams);

        TextView note = text("Your choices stay on this device.", 12, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(4);
        copy.addView(note, noteParams);

        FrameLayout artHolder = new FrameLayout(this);
        artHolder.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_tile_4096_background), color(R.color.arcade_surface), 48, 1));
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.ic_mochi_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription(null);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams mascotParams = new FrameLayout.LayoutParams(dp(66), dp(66), Gravity.CENTER);
        artHolder.addView(mascot, mascotParams);
        card.addView(artHolder, new LinearLayout.LayoutParams(dp(82), dp(82)));
        return card;
    }

    private void renderLandingResults(LinearLayout target, String query) {
        target.removeAllViews();
        String needle = query.toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            addSectionLabel(target, "Your settings");
            for (SettingsCatalog.Category category : SettingsCatalog.categories()) {
                target.addView(buildCategoryRow(category), rowSpacing());
            }
            if (!BuildConfig.MOCHI_CUTENESS_LAB) target.addView(buildNerdsRow(), rowSpacing());
            return;
        }

        int matches = 0;
        addSectionLabel(target, "Matches");
        for (SettingsCatalog.Category category : SettingsCatalog.categories()) {
            boolean categoryMatch = contains(category.title, needle) || contains(category.summary, needle);
            if (categoryMatch) {
                target.addView(buildCategoryRow(category), rowSpacing());
                matches++;
            }
            for (SettingsCatalog.Entry entry : SettingsCatalog.entries(category.id)) {
                if (contains(entry.title, needle) || contains(entry.summary, needle)) {
                    target.addView(buildSettingRow(category.id, category.icon, entry), rowSpacing());
                    matches++;
                }
            }
        }
        if (!BuildConfig.MOCHI_CUTENESS_LAB
                && ("nerds".contains(needle) || "plugin".contains(needle)
                || "developer".contains(needle) || "beta".contains(needle) || "optional add-on".contains(needle))) {
            target.addView(buildNerdsRow(), rowSpacing());
            matches++;
        }
        if (matches == 0) {
            TextView empty = text("No settings found. Try a shorter search.", 14, false,
                    R.color.arcade_ink_muted);
            empty.setPadding(dp(4), dp(16), dp(4), dp(16));
            target.addView(empty, matchWrap());
        }
    }

    private View buildCategory(String categoryId) {
        SettingsCatalog.Category category = SettingsCatalog.category(categoryId);
        if (category == null) return buildLanding();

        LinearLayout[] holder = new LinearLayout[1];
        ScrollView scroll = newPage(holder);
        LinearLayout page = holder[0];
        page.addView(buildTopBar(category.title, category.summary, false), matchWrap());
        addSectionLabel(page, "Preferences");

        for (SettingsCatalog.Entry entry : SettingsCatalog.entries(categoryId)) {
            page.addView(buildSettingRow(categoryId, iconForEntry(categoryId, entry), entry), rowSpacing());
        }
        if ("games".equals(categoryId)) {
            TextView note = text("Each game's preferences are saved locally now. They become active as the corresponding game module is released.",
                    13, false, R.color.arcade_ink_muted);
            note.setLineSpacing(dp(4), 1f);
            LinearLayout.LayoutParams noteParams = matchWrap();
            noteParams.topMargin = dp(12);
            page.addView(note, noteParams);
        }
        return scroll;
    }

    private View buildGame(String gameId) {
        String title = SettingsCatalog.gameTitle(gameId);
        int icon = gameIcon(gameId);
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView scroll = newPage(holder);
        LinearLayout page = holder[0];
        page.addView(buildTopBar(title, "Personalise this game's defaults.", false), matchWrap());

        page.addView(buildGameIdentity(gameId, icon), matchWrap());
        addSectionLabel(page, "Game preferences");
        String categoryId = "game_" + gameId;
        for (SettingsCatalog.Entry entry : SettingsCatalog.gamePreferences(gameId)) {
            page.addView(buildSettingRow(categoryId, icon, entry), rowSpacing());
        }

        String noteCopy = "4096".equals(gameId)
                ? "Difficulty and tile animation now affect 4096. Music and effects levels are saved; playback is not bundled until the selected track is acquired and integrated."
                : "These preferences are stored on this device. Difficulty, animation and audio choices take effect when this game module is installed in its own milestone.";
        TextView note = text(noteCopy, 13, false, R.color.arcade_ink_muted);
        note.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(14);
        page.addView(note, noteParams);
        return scroll;
    }

    private View buildGameIdentity(String gameId, int iconResource) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 18, 1));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(56), dp(56));
        card.addView(icon, iconParams);

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(12);
        card.addView(copy, copyParams);
        TextView title = text(SettingsCatalog.gameTitle(gameId), 17, true, R.color.arcade_ink);
        copy.addView(title, matchWrap());
        TextView subtitle = text("Default play style", 13, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(3);
        copy.addView(subtitle, subtitleParams);
        return card;
    }

    private void saveCurrentPosition() {
        if (navigator != null && currentScroll != null) {
            scrollPositions.put(navigator.snapshotCurrent(), currentScroll.getScrollY());
        }
    }

    private void openRoute(SettingsNavigator.Route route) {
        saveCurrentPosition();
        navigator.navigate(route);
        render(navigator.current());
    }

    private void goBackInSettings() {
        saveCurrentPosition();
        if (navigator.goBack()) render(navigator.current());
        else finish();
    }

    private View buildDetail(String categoryId, String itemId) {
        SettingsCatalog.Entry entry = SettingsCatalog.findEntry(categoryId, itemId);
        if (entry == null) return buildLanding();

        LinearLayout[] holder = new LinearLayout[1];
        ScrollView scroll = newPage(holder);
        LinearLayout page = holder[0];
        page.addView(buildTopBar(entry.title, entry.summary, false), matchWrap());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(18));
        panel.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 20, 1));
        LinearLayout.LayoutParams panelParams = matchWrap();
        panelParams.topMargin = dp(18);
        page.addView(panel, panelParams);

        switch (entry.kind) {
            case TOGGLE:
                buildToggleDetail(panel, entry);
                break;
            case CHOICE:
                buildChoiceDetail(panel, entry);
                break;
            case SLIDER:
                buildSliderDetail(panel, entry);
                break;
            case INFO:
                buildInfoDetail(panel, entry);
                break;
            case ACTION:
                buildActionDetail(panel, entry);
                break;
            default:
                buildInfoDetail(panel, entry);
        }

        TextView saved = text("Preferences are saved locally on this device.", 12, false,
                R.color.arcade_ink_muted);
        LinearLayout.LayoutParams savedParams = matchWrap();
        savedParams.topMargin = dp(16);
        page.addView(saved, savedParams);
        return scroll;
    }

    private void buildToggleDetail(LinearLayout panel, SettingsCatalog.Entry entry) {
        TextView description = text(entry.summary, 15, false, R.color.arcade_ink_muted);
        description.setLineSpacing(dp(4), 1f);
        panel.addView(description, matchWrap());

        Switch control = new Switch(this);
        control.setText("Enabled");
        control.setTextSize(scaled(15));
        control.setTextColor(color(R.color.arcade_ink));
        boolean fallback = entry.defaultVolume == 1;
        control.setChecked(SettingsStore.getBoolean(this, entry.storageKey, fallback));
        LinearLayout.LayoutParams controlParams = matchWrap();
        controlParams.topMargin = dp(18);
        control.setPadding(0, dp(10), 0, dp(10));
        panel.addView(control, controlParams);
        control.setOnCheckedChangeListener((button, checked) -> {
            SettingsStore.putBoolean(this, entry.storageKey, checked);
            MochiAudioController.playUiToggle(this, checked);
            if (SettingsStore.MASTER_MUTE.equals(entry.storageKey)) {
                MochiAudioController.refreshVolumes(this);
                if (checked) MochiVoicePlayer.cancel();
            }
            if (SettingsStore.MOCHI_VOICE_ENABLED.equals(entry.storageKey) && !checked) {
                MochiVoicePlayer.cancel();
            }
        });
        if (entry.storageKey.equals(SettingsStore.OFFLINE_PLAY)
                || entry.storageKey.equals(SettingsStore.AUTO_SAVE)
                || entry.storageKey.startsWith("game.")) {
            TextView availability = text(
                    "Saved locally. This preference becomes active as the relevant game or audio feature is released.",
                    12, false, R.color.arcade_ink_muted);
            LinearLayout.LayoutParams availabilityParams = matchWrap();
            availabilityParams.topMargin = dp(10);
            panel.addView(availability, availabilityParams);
        }
    }

    private void buildChoiceDetail(LinearLayout panel, SettingsCatalog.Entry entry) {
        TextView description = text(entry.summary, 15, false, R.color.arcade_ink_muted);
        description.setLineSpacing(dp(4), 1f);
        panel.addView(description, matchWrap());

        String fallback = entry.information.isEmpty() ? entry.choices[0] : entry.information;
        String current = SettingsStore.normalizeChoice(entry.choices,
                SettingsStore.getChoice(this, entry.storageKey, fallback), fallback);
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        LinearLayout.LayoutParams groupParams = matchWrap();
        groupParams.topMargin = dp(14);
        panel.addView(group, groupParams);
        for (String option : entry.choices) {
            RadioButton radio = new RadioButton(this);
            radio.setText(optionLabel(option));
            radio.setTextSize(scaled(15));
            radio.setTextColor(color(R.color.arcade_ink));
            radio.setMinHeight(dp(48));
            radio.setChecked(option.equals(current));
            radio.setTag(option);
            group.addView(radio, new RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            RadioButton selected = radioGroup.findViewById(checkedId);
            if (selected != null && selected.getTag() instanceof String) {
                SettingsStore.putChoice(this, entry.storageKey, (String) selected.getTag());
                MochiAudioController.playUiSelect(this);
                if ("text_size".equals(entry.id)) render(navigator.current());
            }
        });
    }

    private void buildSliderDetail(LinearLayout panel, SettingsCatalog.Entry entry) {
        TextView description = text(entry.summary, 15, false, R.color.arcade_ink_muted);
        description.setLineSpacing(dp(4), 1f);
        panel.addView(description, matchWrap());

        TextView value = text("", 16, true, R.color.arcade_accent_primary);
        LinearLayout.LayoutParams valueParams = matchWrap();
        valueParams.topMargin = dp(18);
        panel.addView(value, valueParams);

        SeekBar slider = new SeekBar(this);
        slider.setMax(100);
        slider.setProgress(SettingsStore.getVolume(this, entry.storageKey, entry.defaultVolume));
        LinearLayout.LayoutParams sliderParams = matchWrap();
        sliderParams.topMargin = dp(4);
        panel.addView(slider, sliderParams);
        updateVolumeLabel(value, slider.getProgress());
        String note = "voice_volume".equals(entry.id)
                ? "Changes apply to the next spoken Mochi line. The voice bank plays offline."
                : "Changes take effect immediately. Music and game effects play only in supported games.";
        TextView savedNote = text(note, 12, false, R.color.arcade_ink_muted);
        LinearLayout.LayoutParams savedNoteParams = matchWrap();
        savedNoteParams.topMargin = dp(10);
        panel.addView(savedNote, savedNoteParams);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateVolumeLabel(value, progress);
                if (fromUser) {
                    SettingsStore.putVolume(SettingsActivity.this, entry.storageKey, progress);
                    MochiAudioController.refreshVolumes(SettingsActivity.this);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
    }

    private void buildInfoDetail(LinearLayout panel, SettingsCatalog.Entry entry) {
        String information = entry.information;
        if ("updates".equals(entry.id)) information += "\n\nInstalled version: " + installedVersion();
        if ("sound_status".equals(entry.id) || "curated_assets".equals(entry.id)) {
            information += "\n\nSee docs/audio/SOUND-ASSET-REGISTER.md in the project source for creator, source and license notes.";
        }
        if ("credits".equals(entry.id)) {
            information += "\n\nThe mascot and game icon family are original Mochi Hub project artwork.";
        }
        TextView body = text(information, 15, false, R.color.arcade_ink);
        body.setLineSpacing(dp(5), 1f);
        panel.addView(body, matchWrap());
    }

    private void buildActionDetail(LinearLayout panel, SettingsCatalog.Entry entry) {
        TextView description = text(entry.information, 15, false, R.color.arcade_ink_muted);
        description.setLineSpacing(dp(4), 1f);
        panel.addView(description, matchWrap());

        Button action = button(actionLabel(entry.id));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        actionParams.topMargin = dp(22);
        panel.addView(action, actionParams);
        action.setOnClickListener(v -> {
            SettingsStore.performTapHaptic(v);
            switch (entry.id) {
                case "app_notifications":
                    openAppNotificationSettings();
                    break;
                case "app_storage":
                    openAppDetails();
                    break;
                case "reset_preferences":
                    confirmResetPreferences();
                    break;
                case "voice_audition":
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://huggingface.co/spaces/KittenML/KittenTTS-Demo")));
                    } catch (Exception ex) {
                        Toast.makeText(this, "The Kiki audition page could not be opened.", Toast.LENGTH_SHORT).show();
                    }
                    break;
                default:
                    Toast.makeText(this, "This action is not available in this build.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** Truthful pre-import state for the optional in-app Nerds Only extension. */
    private View buildDeveloperAccess() {
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView scroll = newPage(holder);
        LinearLayout page = holder[0];
        page.addView(buildTopBar("Developer & Beta Tester Access",
                "Nerds Only · optional in-app extension", false), matchWrap());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(20), dp(20), dp(20));
        panel.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface_selected), color(R.color.arcade_outline), 22, 1));
        LinearLayout.LayoutParams panelParams = matchWrap();
        panelParams.topMargin = dp(22);
        page.addView(panel, panelParams);

        TextView heading = text("A private extension, inside HomeHost.", 20, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        panel.addView(heading, matchWrap());

        TextView explanation = text(
                "Nerds Only is imported into this app and runs in a restricted in-app workspace. It is not a second APK or a separate Android app.",
                14, false, R.color.arcade_ink_muted);
        explanation.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams explanationParams = matchWrap();
        explanationParams.topMargin = dp(9);
        panel.addView(explanation, explanationParams);

        TextView requirements = text(
                "Access requires both a verified, signed Nerds Only .hhplugin and an owner-provisioned safety key.",
                14, true, R.color.arcade_ink);
        requirements.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams requirementsParams = matchWrap();
        requirementsParams.topMargin = dp(18);
        panel.addView(requirements, requirementsParams);

        boolean installed = hasActiveNerdsOnlyBundle();
        TextView status = text(installed ? "VERIFIED PLUGIN INSTALLED" : "PLUGIN NOT PUBLISHED YET",
                11, true, R.color.arcade_accent_secondary);
        status.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(20);
        panel.addView(status, statusParams);
        if (installed) {
            Button openWorkspace = button("Open Nerds Only workspace");
            LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
            openParams.topMargin = dp(10);
            panel.addView(openWorkspace, openParams);
            openWorkspace.setOnClickListener(view -> {
                SettingsStore.performTapHaptic(view);
                try {
                    startActivity(new Intent(this, NerdsOnlyPluginActivity.class));
                } catch (RuntimeException unavailable) {
                    Toast.makeText(this, "The private workspace could not be opened.", Toast.LENGTH_SHORT).show();
                }
            });
        }

        Button download = button(installed ? "No signed update release published" : "Plugin not published yet");
        download.setEnabled(false);
        download.setAlpha(0.58f);
        LinearLayout.LayoutParams downloadParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        downloadParams.topMargin = dp(10);
        panel.addView(download, downloadParams);

        Button importBundle = button("Choose .hhplugin");
        importBundle.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            openPluginDocumentPicker();
        });
        LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        importParams.topMargin = dp(9);
        panel.addView(importBundle, importParams);

        TextView unavailable = text(
                "No signed release is published. A local .hhplugin is accepted only after the pinned release signature, archive inventory and private staging checks pass.",
                12, false, R.color.arcade_ink_muted);
        unavailable.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams unavailableParams = matchWrap();
        unavailableParams.topMargin = dp(12);
        panel.addView(unavailable, unavailableParams);

        TextView reassurance = text(
                "Your six games and ordinary Settings remain fully separate and usable without this extension.",
                13, false, R.color.arcade_ink_muted);
        reassurance.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams reassuranceParams = matchWrap();
        reassuranceParams.topMargin = dp(18);
        page.addView(reassurance, reassuranceParams);
        return scroll;
    }

    private boolean hasActiveNerdsOnlyBundle() {
        try {
            return new PluginBundleStore(getFilesDir()).hasActiveBundle();
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }

    private void openPluginDocumentPicker() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("*/*");
        picker.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/zip", "application/octet-stream"});
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(picker, REQUEST_IMPORT_NERDS_PLUGIN);
        } catch (RuntimeException unavailable) {
            new AlertDialog.Builder(this)
                    .setTitle("File picker unavailable")
                    .setMessage("Android could not open the document picker. No plugin file was changed.")
                    .setPositiveButton("CLOSE", null)
                    .show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT_NERDS_PLUGIN || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return; // User cancellation is an ordinary no-op.
        }
        Uri selected = data.getData();
        Toast.makeText(this, "Checking selected plugin…", Toast.LENGTH_SHORT).show();
        new Thread(() -> verifySelectedPlugin(selected), "HomeHostPluginImport").start();
    }

    private void verifySelectedPlugin(Uri selected) {
        File temporary = null;
        String resultTitle;
        String resultMessage;
        try {
            temporary = File.createTempFile("nerds-only-import-", ".hhplugin", getCacheDir());
            copySelectedPluginBounded(selected, temporary);

            int hostVersionCode;
            try {
                hostVersionCode = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
            } catch (Exception packageError) {
                throw new IOException("HomeHost could not determine its current version.", packageError);
            }
            PluginArchiveVerifier verifier = new PluginArchiveVerifier(hostVersionCode);
            PluginArchiveVerifier.VerifiedPlugin verified = verifier.verify(
                    temporary, PluginArchiveVerifier.productionTrustAnchor());

            // The trust anchor is deliberately unconfigured in this development build.
            // This guard also prevents activation until the restricted WebView host ships.
            if (!PluginArchiveVerifier.isProductionTrustConfigured()) {
                throw new PluginArchiveVerifier.VerificationException(
                        PluginArchiveVerifier.Rejection.RELEASE_KEY_NOT_CONFIGURED,
                        "The production Nerds Only release key is not pinned in this build.");
            }
            PluginBundleStore.InstallResult installed =
                    new PluginBundleStore(getFilesDir()).installVerified(verified);
            resultTitle = "Plugin verified and imported";
            resultMessage = "The signed " + installed.getPluginVersion()
                    + " bundle is stored in HomeHost private storage. Open Nerds Only from Settings to use it.";
        } catch (PluginArchiveVerifier.VerificationException rejected) {
            resultTitle = "Plugin not installed";
            resultMessage = pluginRejectionMessage(rejected.getRejection());
        } catch (IOException | SecurityException failure) {
            resultTitle = "Plugin import failed";
            resultMessage = "HomeHost could not safely read or stage this file. Your current games and settings are unchanged.";
        } catch (RuntimeException failure) {
            resultTitle = "Plugin import failed";
            resultMessage = "HomeHost rejected the selected file because it could not be safely processed. Your current games and settings are unchanged.";
        } finally {
            if (temporary != null && temporary.exists()) temporary.delete();
        }

        final String title = resultTitle;
        final String message = resultMessage;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (navigator != null && navigator.current().page() == SettingsNavigator.Page.NERDS) {
                render(navigator.current());
            }
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton("GOT IT", null)
                    .show();
        });
    }

    private void copySelectedPluginBounded(Uri selected, File destination) throws IOException {
        InputStream input = getContentResolver().openInputStream(selected);
        if (input == null) throw new IOException("The selected file could not be opened.");
        long total = 0L;
        try (InputStream source = input; FileOutputStream output = new FileOutputStream(destination, false)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = source.read(buffer)) != -1) {
                total += read;
                if (total > PluginArchiveVerifier.MAX_COMPRESSED_ARCHIVE_BYTES) {
                    throw new IOException("The selected archive exceeds the compressed size limit.");
                }
                output.write(buffer, 0, read);
            }
            output.flush();
            output.getFD().sync();
        }
        if (total <= 0L || destination.length() != total) {
            throw new IOException("The selected archive was empty or incomplete.");
        }
    }

    private String pluginRejectionMessage(PluginArchiveVerifier.Rejection rejection) {
        switch (rejection) {
            case RELEASE_KEY_NOT_CONFIGURED:
            case UNTRUSTED_KEY:
                return "HomeHost has no pinned production Nerds Only release public key yet. The file was not installed.";
            case UNSIGNED_PREVIEW:
            case MISSING_SIGNATURE:
                return "Unsigned development previews cannot be installed. Choose a signed release bundle.";
            case BAD_SIGNATURE:
            case INVALID_SIGNATURE_METADATA:
                return "The bundle's release signature is invalid. The file was not installed.";
            case ARCHIVE_TOO_LARGE:
            case ENTRY_TOO_LARGE:
            case TOTAL_TOO_LARGE:
            case COMPRESSION_RATIO_TOO_HIGH:
            case TOO_MANY_ENTRIES:
                return "The bundle exceeds HomeHost's safe archive limits. The file was not installed.";
            case UNSAFE_PATH:
            case DUPLICATE_PATH:
            case NON_REGULAR_ENTRY:
            case ENCRYPTED_ENTRY:
            case FORBIDDEN_PAYLOAD:
                return "The bundle contains an unsafe archive entry. The file was not installed.";
            case INCOMPATIBLE_HOST:
                return "This bundle requires a different HomeHost version.";
            default:
                return "The selected file is not a compatible, verifiable Nerds Only release. The file was not installed.";
        }
    }

    private View buildTopBar(String title, String subtitle, boolean home) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout back = ArcadeComponents.iconAction(
                this, R.drawable.ic_settings_back, home ? "Back to arcade" : "Back",
                color(R.color.arcade_surface), color(R.color.arcade_outline),
                color(R.color.arcade_focus_ring), 0x22684A91, 16, 22,
                v -> {
                    SettingsStore.performTapHaptic(v);
                    if (!home && navigator.goBack()) render(navigator.current());
                    else finish();
                });
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesParams.leftMargin = dp(14);
        bar.addView(titles, titlesParams);

        TextView heading = text(title, 23, true, R.color.arcade_ink);
        heading.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        titles.addView(heading, matchWrap());
        TextView supporting = text(subtitle, 12, false, R.color.arcade_ink_muted);
        supporting.setMaxLines(2);
        LinearLayout.LayoutParams supportingParams = matchWrap();
        supportingParams.topMargin = dp(2);
        titles.addView(supporting, supportingParams);
        column.addView(bar, matchWrap());
        return column;
    }


    private View buildNerdsRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(72));
        row.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface_selected), color(R.color.arcade_outline_strong), 18, 1));
        row.setForeground(ArcadeComponents.ripple(this,
                android.content.res.ColorStateList.valueOf(0x22684A91), 18));
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout icon = iconHolder(R.drawable.ic_settings_lock, R.color.arcade_surface);
        row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.leftMargin = dp(12);
        row.addView(copy, params);
        TextView title = text("Nerds Only", 15, true, R.color.arcade_ink);
        copy.addView(title, matchWrap());
        TextView summary = text("Optional in-app extension. Requires a verified .hhplugin and a safety key.",
                12, false, R.color.arcade_ink_muted);
        summary.setMaxLines(2);
        copy.addView(summary, matchWrap());
        addChevron(row);
        row.setContentDescription("Nerds Only. Open Developer and Beta Tester Access.");
        row.setOnClickListener(view -> {
            SettingsStore.performTapHaptic(view);
            saveCurrentPosition();
            navigator.navigate(SettingsNavigator.Route.nerds());
            render(navigator.current());
        });
        return row;
    }

    private View buildCategoryRow(SettingsCatalog.Category category) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 18, 1));
        row.setMinimumHeight(dp(76));
        row.setFocusable(true);
        row.setClickable(true);
        row.setForeground(ArcadeComponents.ripple(this,
                android.content.res.ColorStateList.valueOf(0x22684A91), 18));

        FrameLayout iconHolder = iconHolder(category.icon, R.color.arcade_surface_subtle);
        row.addView(iconHolder, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(12);
        row.addView(copy, copyParams);

        TextView title = text(category.title, 15, true, R.color.arcade_ink);
        copy.addView(title, matchWrap());
        TextView summary = text(category.summary, 12, false, R.color.arcade_ink_muted);
        summary.setMaxLines(2);
        LinearLayout.LayoutParams summaryParams = matchWrap();
        summaryParams.topMargin = dp(3);
        copy.addView(summary, summaryParams);
        addChevron(row);

        row.setContentDescription(category.title + ". " + category.summary);
        row.setOnClickListener(v -> {
            SettingsStore.performTapHaptic(v);
            openRoute(SettingsNavigator.Route.category(category.id));
        });
        return row;
    }

    private View buildSettingRow(String categoryId, int iconResource, SettingsCatalog.Entry entry) {
        if (entry.kind == SettingsCatalog.Kind.GAME) {
            return buildGameSettingRow(entry);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setMinimumHeight(dp(68));
        row.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 16, 1));
        row.setForeground(ArcadeComponents.ripple(this,
                android.content.res.ColorStateList.valueOf(0x22684A91), 16));
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout icon = iconHolder(iconResource, R.color.arcade_surface_subtle);
        row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(12);
        row.addView(copy, copyParams);

        TextView title = text(entry.title, 14, true, R.color.arcade_ink);
        copy.addView(title, matchWrap());
        TextView summary = text(entry.summary, 12, false, R.color.arcade_ink_muted);
        summary.setMaxLines(2);
        LinearLayout.LayoutParams summaryParams = matchWrap();
        summaryParams.topMargin = dp(2);
        copy.addView(summary, summaryParams);
        addChevron(row);
        row.setContentDescription(entry.title + ". " + entry.summary);

        row.setOnClickListener(v -> openEntry(categoryId, entry, v));
        return row;
    }

    private View buildGameSettingRow(SettingsCatalog.Entry entry) {
        String gameId = entry.id;
        int iconResource = iconFromEntry(entry);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setMinimumHeight(dp(76));
        row.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_surface), color(R.color.arcade_outline), 18, 1));
        row.setForeground(ArcadeComponents.ripple(this,
                android.content.res.ColorStateList.valueOf(0x22684A91), 18));
        row.setClickable(true);
        row.setFocusable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(dp(50), dp(50)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(12);
        row.addView(copy, copyParams);
        TextView title = text(entry.title, 16, true, R.color.arcade_ink);
        title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        copy.addView(title, matchWrap());
        TextView summary = text(entry.summary, 12, false, R.color.arcade_ink_muted);
        summary.setMaxLines(2);
        LinearLayout.LayoutParams summaryParams = matchWrap();
        summaryParams.topMargin = dp(2);
        copy.addView(summary, summaryParams);
        addChevron(row);
        row.setOnClickListener(v -> {
            SettingsStore.performTapHaptic(v);
            openRoute(SettingsNavigator.Route.game(gameId));
        });
        return row;
    }


    private FrameLayout iconHolder(int iconResource, int backgroundResource) {
        FrameLayout holder = new FrameLayout(this);
        holder.setBackground(ArcadeComponents.roundedSurface(this,
                color(backgroundResource), color(R.color.arcade_outline), 14, 1));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER);
        holder.addView(icon, params);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return holder;
    }

    private void addChevron(LinearLayout row) {
        TextView chevron = text("›", 24, false, R.color.arcade_ink_muted);
        chevron.setGravity(Gravity.CENTER);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(24), dp(32)));
    }

    private void openEntry(String categoryId, SettingsCatalog.Entry entry, View source) {
        SettingsStore.performTapHaptic(source);
        if (entry.kind == SettingsCatalog.Kind.GAME) {
            openRoute(SettingsNavigator.Route.game(entry.id));
        } else {
            openRoute(SettingsNavigator.Route.detail(categoryId, entry.id));
        }
    }

    private int iconForEntry(String categoryId, SettingsCatalog.Entry entry) {
        if ("games".equals(categoryId) && entry.kind == SettingsCatalog.Kind.GAME) return iconFromEntry(entry);
        SettingsCatalog.Category category = SettingsCatalog.category(
                categoryId.startsWith("game_") ? "games" : categoryId);
        return category == null ? R.drawable.ic_settings_support : category.icon;
    }

    private int iconFromEntry(SettingsCatalog.Entry entry) {
        switch (entry.id) {
            case "4096": return R.drawable.ic_game_4096;
            case "maze": return R.drawable.ic_game_maze;
            case "tetris": return R.drawable.ic_game_tetris;
            case "snake": return R.drawable.ic_game_snake;
            case "sudoku": return R.drawable.ic_game_sudoku;
            case "minesweeper": return R.drawable.ic_game_minesweeper;
            default: return R.drawable.ic_settings_games;
        }
    }

    private int gameIcon(String gameId) {
        switch (gameId) {
            case "4096": return R.drawable.ic_game_4096;
            case "maze": return R.drawable.ic_game_maze;
            case "tetris": return R.drawable.ic_game_tetris;
            case "snake": return R.drawable.ic_game_snake;
            case "sudoku": return R.drawable.ic_game_sudoku;
            case "minesweeper": return R.drawable.ic_game_minesweeper;
            default: return R.drawable.ic_settings_games;
        }
    }

    private void addSectionLabel(LinearLayout parent, String label) {
        TextView heading = text(label, 12, true, R.color.arcade_ink_muted);
        heading.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(18);
        params.bottomMargin = dp(9);
        parent.addView(heading, params);
    }

    private LinearLayout.LayoutParams rowSpacing() {
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(8);
        return params;
    }

    private TextView text(String value, float sizeSp, boolean bold, int colourResource) {
        TextView view = ArcadeComponents.text(this, value, scaled(sizeSp),
                color(colourResource), bold
                        ? Typeface.create("sans-serif-medium", Typeface.BOLD)
                        : Typeface.create("sans-serif", Typeface.NORMAL));
        return view;
    }

    private float scaled(float sizeSp) {
        return sizeSp * SettingsStore.textScale(this);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int color(int resource) {
        return getResources().getColor(resource, getTheme());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(scaled(14));
        button.setAllCaps(false);
        button.setTextColor(color(R.color.arcade_on_accent));
        button.setBackground(ArcadeComponents.roundedSurface(this,
                color(R.color.arcade_accent_primary), color(R.color.arcade_accent_primary), 14, 1));
        return button;
    }

    private String actionLabel(String id) {
        switch (id) {
            case "app_notifications": return "Open Android notification settings";
            case "app_storage": return "Open Android app details";
            case "reset_preferences": return "Reset ordinary preferences";
            case "voice_audition": return "Open Kiki voice audition";
            default: return "Open";
        }
    }

    private void updateVolumeLabel(TextView label, int value) {
        label.setText(value + "%");
    }

    private String optionLabel(String value) {
        if ("standard".equals(value)) return "Standard";
        return value.length() == 0 ? value : value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }

    private boolean contains(String source, String query) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(query);
    }

    private String installedVersion() {
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "Not set" : info.versionName;
        } catch (Exception ignored) {
            return "Unavailable";
        }
    }

    private void openAppNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra("android.provider.extra.APP_PACKAGE", getPackageName());
            startActivity(intent);
        } catch (Exception ex) {
            openAppDetails();
        }
    }

    private void openAppDetails() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + getPackageName()));
        try {
            startActivity(intent);
        } catch (Exception ex) {
            Toast.makeText(this, "Android app settings could not be opened.", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmResetPreferences() {
        new AlertDialog.Builder(this)
                .setTitle("Reset ordinary preferences?")
                .setMessage("This restores Mochi Hub's game-zone preferences to their defaults. It does not erase sign-in details, encrypted host credentials or Android permissions.")
                .setNegativeButton("Keep settings", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Reset", (dialog, which) -> {
                    SettingsStore.resetOrdinaryPreferences(this);
                    Toast.makeText(this, "Ordinary preferences restored.", Toast.LENGTH_SHORT).show();
                    navigator.goHome();
                    scrollPositions.clear();
                    render(navigator.current());
                })
                .show();
    }
}
