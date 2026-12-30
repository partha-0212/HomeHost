package com.homehost.nerdsonly.jarvis;

import android.app.Activity;
import android.app.AlertDialog;
import android.media.AudioManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.homehost.nerdsonly.jarvis.HudPanel;
import com.homehost.nerdsonly.jarvis.JarvisComponents;
import com.homehost.nerdsonly.jarvis.JarvisCoreView;
import com.homehost.nerdsonly.jarvis.JarvisMeterView;
import com.homehost.nerdsonly.jarvis.JarvisNodeMapView;
import com.homehost.nerdsonly.jarvis.JarvisPalette;
import com.homehost.nerdsonly.status.DeviceStatusRegistry;
import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.DeviceStatusSource;
import com.homehost.nerdsonly.status.NoteEntry;
import com.homehost.nerdsonly.status.NotesAccessRegistry;
import com.homehost.nerdsonly.status.NotesSnapshot;
import com.homehost.nerdsonly.status.NotesSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** J.A.R.V.I.S. dashboard. All operational values arrive through the shared read-only status contract. */
public final class JarvisDashboardActivity extends Activity {
    private enum Page { CORE, NODES, DATA, NOTES, COMMS, SYSTEMS }
    private static final int REQUEST_NOTE_FOLDER = 4801;
    private JarvisThemeAudio themeAudio;

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.CORE;
    private JarvisCoreView activeCore;
    private DeviceStatusSnapshot snapshot = DeviceStatusRegistry.currentSnapshot();
    private DeviceStatusSource.Subscription statusSubscription;
    private NotesSnapshot notesSnapshot = NotesAccessRegistry.currentSnapshot();
    private NotesSource.Subscription notesSubscription;

    static final String EXTRA_OPEN_PAGE = "com.homehost.nerdsonly.jarvis.EXTRA_OPEN_PAGE";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = requestedPage(getIntent());
        getWindow().setStatusBarColor(JarvisPalette.CANVAS);
        getWindow().setNavigationBarColor(JarvisPalette.CANVAS);
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout root = JarvisComponents.column(this);
        root.setBackgroundColor(JarvisPalette.CANVAS);
        setContentView(root);
        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64)));

        TextView previewNotice = JarvisComponents.monoText(
                this, "NERDS ONLY  /  LIVE STATUS FEED  /  READ ONLY", 8, JarvisPalette.CYAN);
        previewNotice.setGravity(Gravity.CENTER);
        previewNotice.setLetterSpacing(0.12f);
        previewNotice.setBackgroundColor(0xFF101C28);
        root.addView(previewNotice, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22)));

        pageHost = new FrameLayout(this);
        root.addView(pageHost, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        navigation = JarvisComponents.row(this);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(dp(7), dp(6), dp(7), dp(6));
        navigation.setBackgroundColor(JarvisPalette.SURFACE);
        LinearLayout navContainer = JarvisComponents.column(this);
        navContainer.addView(JarvisComponents.divider(this),
                new LinearLayout.LayoutParams(-1, dp(1)));
        navContainer.addView(navigation, new LinearLayout.LayoutParams(-1, dp(62)));
        root.addView(navContainer, JarvisComponents.matchWrap());
        themeAudio = new JarvisThemeAudio(this);
        renderPage();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        page = requestedPage(intent);
        if (pageHost != null) renderPage();
    }

    private Page requestedPage(Intent intent) {
        if (intent == null) return Page.CORE;
        String requested = intent.getStringExtra(EXTRA_OPEN_PAGE);
        if (requested == null) return Page.CORE;
        try {
            return Page.valueOf(requested);
        } catch (IllegalArgumentException ignored) {
            return Page.CORE;
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (themeAudio != null) themeAudio.setActive(true);
        statusSubscription = DeviceStatusRegistry.observe(this::runOnUiThread, next -> {
            snapshot = next;
            if (!isFinishing() && pageHost != null) renderPage();
        });
        notesSubscription = NotesAccessRegistry.observe(this::runOnUiThread, next -> {
            notesSnapshot = next;
            if (!isFinishing() && pageHost != null && page == Page.NOTES) renderPage();
        });
    }

    @Override protected void onStop() {
        if (statusSubscription != null) {
            statusSubscription.close();
            statusSubscription = null;
        }
        if (notesSubscription != null) {
            notesSubscription.close();
            notesSubscription = null;
        }
        if (themeAudio != null) themeAudio.setActive(false);
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (themeAudio != null) {
            themeAudio.release();
            themeAudio = null;
        }
        super.onDestroy();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_NOTE_FOLDER || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
        try {
            NotesAccessRegistry.addFolderGrant(uri.toString(), flags);
            NotesAccessRegistry.refresh();
            page = Page.NOTES;
            renderPage();
        } catch (Exception error) {
            new AlertDialog.Builder(this)
                    .setTitle("Folder access not retained")
                    .setMessage(error.getMessage() == null
                            ? "Android did not retain read access to that folder." : error.getMessage())
                    .setPositiveButton("CLOSE", null).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        if (activeCore != null) activeCore.setMotionEnabled(
                android.animation.ValueAnimator.areAnimatorsEnabled());
    }

    @Override protected void onPause() {
        if (activeCore != null) activeCore.setMotionEnabled(false);
        super.onPause();
    }

    private View buildHeader() {
        LinearLayout header = JarvisComponents.row(this);
        header.setPadding(dp(15), dp(8), dp(15), dp(7));

        FrameLayout insignia = new FrameLayout(this);
        GradientDrawable insigniaBg = new GradientDrawable();
        insigniaBg.setColor(0xFF102A3B);
        insigniaBg.setCornerRadius(dp(5));
        insigniaBg.setStroke(dp(1), JarvisPalette.OUTLINE_BRIGHT);
        insignia.setBackground(insigniaBg);
        TextView mark = JarvisComponents.displayText(this, "J", 20, JarvisPalette.CYAN_BRIGHT);
        mark.setGravity(Gravity.CENTER);
        insignia.addView(mark, new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER));
        header.addView(insignia, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout identity = JarvisComponents.column(this);
        LinearLayout.LayoutParams identityParams = new LinearLayout.LayoutParams(0, -2, 1f);
        identityParams.leftMargin = dp(11);
        header.addView(identity, identityParams);
        identity.addView(JarvisComponents.displayText(this, "J.A.R.V.I.S.", 14, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        TextView subtitle = JarvisComponents.label(this, "MOCHI HUB  /  SYSTEM CONSOLE");
        subtitle.setTextSize(7.5f);
        identity.addView(subtitle, JarvisComponents.matchWrap());

        LinearLayout state = JarvisComponents.column(this);
        state.setGravity(Gravity.RIGHT);
        TextView local = JarvisComponents.monoText(this, "DEVICE STATUS", 8, JarvisPalette.MUTED);
        local.setGravity(Gravity.RIGHT);
        state.addView(local, JarvisComponents.matchWrap());
        LinearLayout stateRow = JarvisComponents.row(this);
        stateRow.setGravity(Gravity.RIGHT);
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setColor(snapshot.getDevices().isCurrent() ? JarvisPalette.CYAN : JarvisPalette.AMBER);
        dotBg.setShape(GradientDrawable.OVAL);
        stateRow.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(6)));
        TextView status = JarvisComponents.monoText(
                this, availabilityLabel(snapshot.getDevices()), 8,
                snapshot.getDevices().isCurrent() ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.AMBER);
        LinearLayout.LayoutParams statusParams = JarvisComponents.wrapWrap();
        statusParams.leftMargin = dp(5);
        stateRow.addView(status, statusParams);
        state.addView(stateRow, JarvisComponents.matchWrap());
        header.addView(state, JarvisComponents.wrapWrap());
        return header;
    }

    private void renderPage() {
        activeCore = null;
        pageHost.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(JarvisPalette.CANVAS);
        LinearLayout content = JarvisComponents.column(this);
        content.setPadding(dp(14), dp(13), dp(14), dp(22));
        scroll.addView(content);

        switch (page) {
            case CORE: buildCorePage(content); break;
            case NODES: buildNodesPage(content); break;
            case DATA: buildDataPage(content); break;
            case NOTES: buildNotesPage(content); break;
            case COMMS: buildCommsPage(content); break;
            case SYSTEMS: buildSystemsPage(content); break;
        }
        pageHost.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        refreshNavigation();
    }

    private void buildCorePage(LinearLayout content) {
        addPageHeading(content, "SYSTEM OVERVIEW",
                "A measured status picture of HomeHost devices and services that are actually reporting.");
        HudPanel hero = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        LinearLayout heroRow = JarvisComponents.row(this);
        hero.addView(heroRow, JarvisComponents.matchWrap());
        LinearLayout copy = JarvisComponents.column(this);
        heroRow.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        copy.addView(JarvisComponents.label(this, "J.A.R.V.I.S. / CONTROL LAYER"), JarvisComponents.matchWrap());
        TextView heading = JarvisComponents.displayText(this, "All systems.\nOne console.", 17, JarvisPalette.ICE);
        heading.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hp = JarvisComponents.matchWrap(); hp.topMargin = dp(10);
        copy.addView(heading, hp);
        TextView description = JarvisComponents.bodyText(this,
                "Live device telemetry, secure sessions and read-only data access.", 11, JarvisPalette.MUTED);
        description.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams dpv = JarvisComponents.matchWrap(); dpv.topMargin = dp(8);
        copy.addView(description, dpv);
        LinearLayout.LayoutParams chipParams = JarvisComponents.wrapWrap(); chipParams.topMargin = dp(11);
        copy.addView(JarvisComponents.chip(this, availabilityLabel(snapshot.getDevices()),
                snapshot.getDevices().hasValue() ? JarvisPalette.CYAN : JarvisPalette.AMBER), chipParams);
        JarvisCoreView core = new JarvisCoreView(this);
        core.setMotionEnabled(android.animation.ValueAnimator.areAnimatorsEnabled());
        activeCore = core;
        heroRow.addView(core, new LinearLayout.LayoutParams(dp(122), dp(122)));
        content.addView(hero, JarvisComponents.matchWrap());

        addGap(content, 10);
        content.addView(buildCompanionEntry(), JarvisComponents.matchWrap());

        addGap(content, 13);
        LinearLayout metrics = JarvisComponents.row(this);
        content.addView(metrics, JarvisComponents.matchWrap());
        metrics.addView(metricCard("NODES", deviceCount(), deviceCountCaption(), JarvisPalette.CYAN), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        metrics.addView(metricCard("SESSIONS", activeSessionCount(), sessionCountLabel(), JarvisPalette.BLUE), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        metrics.addView(metricCard("TRANSFERS", activeTransferCount(), transferCountLabel(), JarvisPalette.AMBER), weighted());

        addGap(content, 14);
        addSectionHeader(content, "FLEET READINESS", fleetSummaryLabel());
        content.addView(buildFleetReadinessPanel(), JarvisComponents.matchWrap());

        addGap(content, 16);
        addSectionHeader(content, "REGISTERED NODES", availabilityLabel(snapshot.getDevices()));
        addDeviceCards(content);

        addGap(content, 16);
        addSectionHeader(content, "QUICK ACCESS", "LIVE WORKSPACES");
        LinearLayout first = JarvisComponents.row(this);
        content.addView(first, JarvisComponents.matchWrap());
        first.addView(moduleTile(Page.NODES, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_network,
                "NODES", "DEVICE MESH", JarvisPalette.CYAN), weighted());
        first.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        first.addView(moduleTile(Page.DATA, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder,
                "DATA", "FILES / TRANSFER", JarvisPalette.BLUE), weighted());
        first.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        first.addView(moduleTile(Page.NOTES, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_message,
                "NOTES", "READ ONLY", JarvisPalette.GREEN), weighted());
        addGap(content, 8);
        LinearLayout second = JarvisComponents.row(this);
        content.addView(second, JarvisComponents.matchWrap());
        second.addView(moduleTile(Page.COMMS, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_phone,
                "COMMS", "CALLS / ACCESS", JarvisPalette.AMBER), weighted());
        second.addView(new View(this), new LinearLayout.LayoutParams(dp(7), 1));
        second.addView(moduleTile(Page.SYSTEMS, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_shield,
                "SYSTEMS", "DIAGNOSTICS", JarvisPalette.CYAN_BRIGHT), weighted());
    }


    private View buildCompanionEntry() {
        HudPanel panel = JarvisComponents.panel(this, JarvisPalette.SURFACE_BLUE);
        panel.setClickable(true);
        panel.setFocusable(true);
        panel.setContentDescription("Open the interactive J.A.R.V.I.S. companion with holographic animation, spoken responses and push-to-talk voice input.");

        LinearLayout row = JarvisComponents.row(this);
        panel.addView(row, JarvisComponents.matchWrap());

        FrameLayout insignia = new FrameLayout(this);
        GradientDrawable insigniaBackground = new GradientDrawable();
        insigniaBackground.setColor(0xFF0B2233);
        insigniaBackground.setCornerRadius(dp(5));
        insigniaBackground.setStroke(dp(1), JarvisPalette.OUTLINE_BRIGHT);
        insignia.setBackground(insigniaBackground);
        TextView mark = JarvisComponents.displayText(this, "J", 23, JarvisPalette.CYAN_BRIGHT);
        mark.setGravity(Gravity.CENTER);
        insignia.addView(mark, new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER));
        row.addView(insignia, new LinearLayout.LayoutParams(dp(52), dp(52)));

        LinearLayout copy = JarvisComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.leftMargin = dp(12);
        row.addView(copy, copyParams);
        copy.addView(JarvisComponents.label(this, "PERSONAL INTELLIGENCE"), JarvisComponents.matchWrap());
        TextView title = JarvisComponents.displayText(
                this, "Talk to J.A.R.V.I.S.", 12, JarvisPalette.ICE);
        LinearLayout.LayoutParams titleParams = JarvisComponents.matchWrap();
        titleParams.topMargin = dp(5);
        copy.addView(title, titleParams);
        TextView summary = JarvisComponents.bodyText(
                this, "A living holographic companion. Ask for a system summary or navigate by voice or text.",
                10.5f, JarvisPalette.MUTED);
        summary.setMaxLines(3);
        LinearLayout.LayoutParams summaryParams = JarvisComponents.matchWrap();
        summaryParams.topMargin = dp(5);
        copy.addView(summary, summaryParams);

        TextView open = JarvisComponents.monoText(
                this, "OPEN COMPANION  ›", 9, JarvisPalette.CYAN_BRIGHT);
        open.setGravity(Gravity.CENTER);
        open.setPadding(dp(8), 0, 0, 0);
        row.addView(open, JarvisComponents.wrapWrap());

        panel.setOnClickListener(v -> {
            playThemeSelect();
            startActivity(new Intent(this, JarvisCompanionActivity.class));
        });
        return panel;
    }

    private void buildNodesPage(LinearLayout content) {
        addPageHeading(content, "DEVICE MESH",
                "Identity, heartbeat freshness, active sessions and permission boundaries for each registered host.");
        addPartialFeedWarning(content);
        addDeviceCards(content);
        addGap(content, 16);
        addSectionHeader(content, "SESSION TOPOLOGY", "REPORTED WEBRTC LINKS");
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Topology not verified", availabilityDetail(snapshot.getDevices())),
                    JarvisComponents.matchWrap());
        } else {
            boolean any = false;
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                if (device.getActiveSessions().hasValue() && !device.getActiveSessions().getValue().isEmpty()) {
                    any = true;
                    HudPanel panel = JarvisComponents.panel(this, JarvisPalette.SURFACE);
                    panel.addView(JarvisComponents.bodyText(this, deviceName(device), 12, JarvisPalette.ICE),
                            JarvisComponents.matchWrap());
                    addSessionRows(panel, device);
                    content.addView(panel, JarvisComponents.matchWrap());
                    addGap(content, 8);
                }
            }
            if (!any) content.addView(statusPanel("No active browser sessions reported",
                    "A session appears only while a real WebRTC browser connection exists."),
                    JarvisComponents.matchWrap());
        }
        addGap(content, 14);
        addSectionHeader(content, "RELAY FALLBACK", availabilityLabel(snapshot.getDevices()));
        HudPanel relay = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            relay.addView(JarvisComponents.bodyText(this, availabilityDetail(snapshot.getDevices()),
                    12, JarvisPalette.MUTED), JarvisComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            relay.addView(JarvisComponents.bodyText(this, "No registered device reports relay status.",
                    12, JarvisPalette.MUTED), JarvisComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                relay.addView(JarvisComponents.bodyText(this, deviceName(device), 12, JarvisPalette.ICE),
                        JarvisComponents.matchWrap());
                addFactRow(relay, "TURN fallback", reportText(device.getTurnStatus(),
                        turn -> turn.isEnabled() ? "ENABLED" : "DISABLED"));
                addFactRow(relay, "Monthly egress", reportText(device.getTurnStatus(), turn ->
                        turn.getMonthEgressBytes() < 0L ? "USAGE NOT VERIFIED"
                                : formatBytes(turn.getMonthEgressBytes()) + " / " + formatBytes(turn.getCapBytes())));
                addFactRow(relay, "Report", reportText(device.getTurnStatus(), DeviceStatusSnapshot.TurnStatus::getDetail));
                addGap(relay, 9);
            }
        }
        content.addView(relay, JarvisComponents.matchWrap());
    }

    private void buildDataPage(LinearLayout content) {
        addPageHeading(content, "DATA & STORAGE",
                "Measured shared-storage capacity and actual WebRTC transfer telemetry. No sample file rows.");
        addPartialFeedWarning(content);
        addSectionHeader(content, "STORAGE VOLUMES", availabilityLabel(snapshot.getDevices()));
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Storage telemetry unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered devices", "No storage reports exist in this account."),
                    JarvisComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                addStorageCard(content, device);
                addGap(content, 8);
            }
        }
        addGap(content, 8);
        addSectionHeader(content, "ACTIVE TRANSFER PIPELINE", transferCountLabel());
        addTransferCards(content);
        addGap(content, 13);
        addSectionHeader(content, "LAST CONFIRMED TRANSFER", "HOST ACKNOWLEDGEMENT");
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Transfer history unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else {
            boolean shown = false;
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                if (device.getLastTransfer().hasValue()) {
                    content.addView(transferCard(device.getLastTransfer().getValue(),
                            deviceName(device), device.getLastTransfer().isStale()), JarvisComponents.matchWrap());
                    shown = true;
                }
            }
            if (!shown) content.addView(statusPanel("No confirmed transfer",
                    "This area populates only after the host confirms a real transfer outcome."),
                    JarvisComponents.matchWrap());
        }
        addGap(content, 13);
        content.addView(statusPanel("FILE ACCESS BOUNDARY",
                "The host exposes owner-approved shared storage over the encrypted WebRTC data channel. Android-protected app-private folders such as Android/data and Android/obb remain inaccessible."),
                JarvisComponents.matchWrap());
        content.addView(statusPanel("NOTES ARE SEPARATE",
                "Readable text notes appear in the Notes workspace after a user explicitly grants one or more folders through Android's document picker."),
                JarvisComponents.matchWrap());
    }

    private void buildCommsPage(LinearLayout content) {
        addPageHeading(content, "COMMS & ACCESS",
                "Actual call readiness, permission state and browser sessions. This page does not silently activate camera or microphone.");
        addPartialFeedWarning(content);
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Communication state unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered devices",
                    "There are no call or permission reports to display."), JarvisComponents.matchWrap());
            return;
        }
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
            LinearLayout title = JarvisComponents.row(this);
            title.addView(JarvisComponents.bodyText(this, deviceName(device), 13, JarvisPalette.ICE),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            title.addView(JarvisComponents.chip(this, reportText(device.getCallStandbyEnabled(),
                    value -> value ? "STANDBY READY" : "STANDBY OFF"),
                    reportAccent(device.getCallStandbyEnabled())), JarvisComponents.wrapWrap());
            card.addView(title, JarvisComponents.matchWrap());
            addFactRow(card, "Active call", reportText(device.getActiveCall(),
                    value -> value ? "ACTIVE" : "NONE REPORTED"));
            addFactRow(card, "Camera permission", reportText(device.getCameraPermission(),
                    value -> value ? "GRANTED" : "DENIED"));
            addFactRow(card, "Microphone permission", reportText(device.getMicrophonePermission(),
                    value -> value ? "GRANTED" : "DENIED"));
            addFactRow(card, "Notification access", reportText(device.getNotificationAccess(),
                    value -> value ? "GRANTED" : "NOT GRANTED"));
            addFactRow(card, "Live sessions", reportText(device.getActiveSessionCount(), String::valueOf));
            addSessionRows(card, device);
            content.addView(card, JarvisComponents.matchWrap());
            addGap(content, 8);
        }
        addSectionHeader(content, "MESSAGE SERVICE", "CAPABILITY STATUS");
        content.addView(statusPanel("MESSAGES NOT CONNECTED",
                "The current HomeHost build has notification-history access, but it does not yet have a standalone message database or send/receive messaging service. No message inbox or message count is fabricated."),
                JarvisComponents.matchWrap());
        content.addView(statusPanel("NOTIFICATION HISTORY",
                "When Android Notification Access is enabled, the existing third-device dashboard can retrieve the locally retained notification history from the host. This is notification history, not a full messaging API."),
                JarvisComponents.matchWrap());
    }

        private void buildNotesPage(LinearLayout content) {
        addPageHeading(content, "NOTES INTELLIGENCE",
                "Read-only text notes from owner-selected folders on this device. The index is shared with the third-device dashboard.");
        HudPanel access = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        access.addView(JarvisComponents.label(this, "OWNER-SELECTED SOURCES"), JarvisComponents.matchWrap());
        access.addView(JarvisComponents.displayText(this, "Read only.\nOwner controlled.", 15, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        addFactRow(access, "Selected folders", reportText(notesSnapshot.getSelectedSourceCount(), String::valueOf));
        addFactRow(access, "Indexed notes", reportText(notesSnapshot.getNotes(), items -> String.valueOf(items.size())));
        LinearLayout buttons = JarvisComponents.row(this);
        LinearLayout.LayoutParams bp = JarvisComponents.matchWrap(); bp.topMargin = dp(12);
        access.addView(buttons, bp);
        TextView add = JarvisComponents.action(this, "ADD FOLDER", true);
        add.setClickable(true); add.setFocusable(true);
        add.setOnClickListener(v -> { playThemeTap(); chooseNotesFolder(); });
        buttons.addView(add, new LinearLayout.LayoutParams(0, dp(48), 1f));
        buttons.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        TextView refresh = JarvisComponents.action(this, "REFRESH INDEX", false);
        refresh.setClickable(true); refresh.setFocusable(true);
        refresh.setOnClickListener(v -> { playThemeTap(); NotesAccessRegistry.refresh(); });
        buttons.addView(refresh, new LinearLayout.LayoutParams(0, dp(48), 1f));
        content.addView(access, JarvisComponents.matchWrap());

        addGap(content, 13);
        addSectionHeader(content, "ACCESSIBLE TEXT NOTES", availabilityLabel(notesSnapshot.getNotes()));
        DeviceStatusSnapshot.Report<List<NoteEntry>> report = notesSnapshot.getNotes();
        if (!report.hasValue()) {
            content.addView(statusPanel("NO VERIFIED NOTE INDEX",
                    report.getDetail().isEmpty()
                            ? "Choose a folder through Android's document picker. Only readable text notes are indexed."
                            : report.getDetail()), JarvisComponents.matchWrap());
        } else {
            if (report.isStale()) content.addView(statusPanel("PARTIAL NOTE INDEX", report.getDetail()),
                    JarvisComponents.matchWrap());
            if (report.getValue().isEmpty()) {
                content.addView(statusPanel("NO SUPPORTED NOTES FOUND",
                        "The selected folders were scanned successfully, but no supported text notes were found."),
                        JarvisComponents.matchWrap());
            } else {
                for (NoteEntry note : report.getValue()) {
                    content.addView(noteCard(note), JarvisComponents.matchWrap());
                    addGap(content, 8);
                }
            }
        }

        addGap(content, 12);
        addSectionHeader(content, "SUPPORTED SOURCE BOUNDARY", "ANDROID SAF");
        content.addView(statusPanel("WHAT CAN BE READ",
                "Plain text, Markdown, CSV, RTF and similarly exposed text documents inside folders you explicitly select. Built-in or third-party note apps work only when they expose readable documents or let you export/share text."),
                JarvisComponents.matchWrap());
        content.addView(statusPanel("WHAT CANNOT BE BYPASSED",
                "Android app-private databases, encrypted note stores and protected Android/data or Android/obb locations remain private. This feature does not root the device, bypass app sandboxing or decrypt another app's storage."),
                JarvisComponents.matchWrap());
        content.addView(statusPanel("NO WRITE PATH",
                "The Notes interface has no edit, create or delete operation. Opening a note reads its current contents on demand and leaves the original untouched."),
                JarvisComponents.matchWrap());
    }

    private View noteCard(NoteEntry note) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        LinearLayout top = JarvisComponents.row(this);
        LinearLayout copy = JarvisComponents.column(this);
        top.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        copy.addView(JarvisComponents.bodyText(this, note.getTitle(), 12, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        copy.addView(JarvisComponents.monoText(this, note.getSourceLabel(), 7.5f, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        TextView read = JarvisComponents.action(this, "READ", false);
        read.setClickable(true); read.setFocusable(true);
        read.setOnClickListener(v -> { playThemeTap(); openNote(note); });
        top.addView(read, new LinearLayout.LayoutParams(dp(76), dp(44)));
        card.addView(top, JarvisComponents.matchWrap());
        String size = note.getSizeBytes() < 0L ? "SIZE UNKNOWN" : formatBytes(note.getSizeBytes());
        String modified = note.getModifiedAtMillis() > 0L
                ? relativeTime(note.getModifiedAtMillis()) : "MODIFIED TIME UNKNOWN";
        addFactRow(card, "Format", note.getMimeType().isEmpty() ? "TEXT" : note.getMimeType());
        addFactRow(card, "Size / modified", size + " · " + modified);
        return card;
    }

    private void chooseNotesFolder() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(picker, REQUEST_NOTE_FOLDER);
        } catch (Exception error) {
            new AlertDialog.Builder(this).setTitle("Document picker unavailable")
                    .setMessage("Android could not open a folder picker on this device.")
                    .setPositiveButton("CLOSE", null).show();
        }
    }

    private void openNote(NoteEntry note) {
        NotesAccessRegistry.readNote(note.getId(), this::runOnUiThread, new NotesSource.ReadCallback() {
            @Override public void onRead(NoteEntry opened, String text) {
                TextView body = JarvisComponents.bodyText(JarvisDashboardActivity.this, text, 12, JarvisPalette.ICE);
                body.setTextIsSelectable(true);
                body.setGravity(Gravity.TOP | Gravity.LEFT);
                body.setPadding(dp(12), dp(12), dp(12), dp(12));
                ScrollView scroll = new ScrollView(JarvisDashboardActivity.this);
                scroll.setBackgroundColor(JarvisPalette.SURFACE);
                scroll.addView(body, JarvisComponents.matchWrap());
                new AlertDialog.Builder(JarvisDashboardActivity.this).setTitle(opened.getTitle())
                        .setView(scroll).setPositiveButton("CLOSE", null).show();
            }
            @Override public void onError(String detail) {
                new AlertDialog.Builder(JarvisDashboardActivity.this).setTitle("Could not read note")
                        .setMessage(detail).setPositiveButton("CLOSE", null).show();
            }
        });
    }

    private void playThemeTap() {
        if (themeAudio != null) themeAudio.playTap();
    }

    private void playThemeSelect() {
        if (themeAudio != null) themeAudio.playSelect();
    }

    private void buildSystemsPage(LinearLayout content) {
        addPageHeading(content, "SYSTEM DIAGNOSTICS",
                "A capability and permission matrix derived from actual host reports. Unsupported surfaces stay clearly marked.");
        addPartialFeedWarning(content);
        HudPanel setupCard = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        setupCard.addView(JarvisComponents.bodyText(this, "ACCOUNT & DEVICE SETUP", 12, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        TextView setupCopy = JarvisComponents.bodyText(this,
                "Connect this phone or tablet to your HomeHost account. Enter the Firebase Android app details once, sign in with the same account used on your other devices, then grant the Android permissions you choose. Hosting starts automatically after the required shared-storage access is approved.",
                10.5f, JarvisPalette.MUTED);
        setupCopy.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams setupCopyParams = JarvisComponents.matchWrap();
        setupCopyParams.topMargin = dp(5);
        setupCard.addView(setupCopy, setupCopyParams);
        TextView openSetup = JarvisComponents.action(this, "OPEN DEVICE SETUP", true);
        openSetup.setClickable(true);
        openSetup.setFocusable(true);
        openSetup.setContentDescription("Open HomeHost account and device setup");
        openSetup.setOnClickListener(v -> openDeviceSetup());
        LinearLayout.LayoutParams openSetupParams = JarvisComponents.matchWrap();
        openSetupParams.topMargin = dp(10);
        setupCard.addView(openSetup, openSetupParams);
        content.addView(setupCard, JarvisComponents.matchWrap());
        addGap(content, 10);
        addSectionHeader(content, "HOST CAPABILITIES", "REAL REPORTS ONLY");
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Diagnostics unavailable", availabilityDetail(snapshot.getDevices())),
                    JarvisComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered hosts", "There are no host diagnostics to display."),
                    JarvisComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
                card.addView(JarvisComponents.bodyText(this, deviceName(device), 13, JarvisPalette.ICE),
                        JarvisComponents.matchWrap());
                addFactRow(card, "Device ID", abbreviateId(device.getId()));
                addFactRow(card, "Manufacturer / model", joinNonEmpty(device.getManufacturer(), device.getModel()));
                addFactRow(card, "Android / app", joinNonEmpty(device.getOsVersion(), device.getAppVersion()));
                addFactRow(card, "Connection", connectionText(device));
                addFactRow(card, "Last heartbeat", reportText(device.getLastSeenMillis(), this::relativeTime));
                addFactRow(card, "Battery", batteryText(device));
                addFactRow(card, "Shared storage", reportText(device.getStorage(), storage ->
                        formatBytes(storage.getUsedBytes()) + " used / " + formatBytes(storage.getTotalBytes())));
                addFactRow(card, "File access", reportText(device.getSharedStorageAccess(),
                        value -> value ? "GRANTED" : "NOT GRANTED"));
                addFactRow(card, "Camera", reportText(device.getCameraPermission(), value -> value ? "GRANTED" : "DENIED"));
                addFactRow(card, "Microphone", reportText(device.getMicrophonePermission(), value -> value ? "GRANTED" : "DENIED"));
                addFactRow(card, "Notifications", reportText(device.getNotificationAccess(),
                        value -> value ? "GRANTED" : "NOT GRANTED"));
                addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                        value -> value ? "READY" : "OFF"));
                addFactRow(card, "TURN fallback", reportText(device.getTurnStatus(),
                        turn -> turn.isEnabled() ? "ENABLED" : "DISABLED"));
                addFactRow(card, "Relay egress", reportText(device.getTurnStatus(), turn ->
                        turn.getMonthEgressBytes() < 0L ? "UNVERIFIED"
                                : formatBytes(turn.getMonthEgressBytes()) + " / " + formatBytes(turn.getCapBytes())));
                content.addView(card, JarvisComponents.matchWrap());
                addGap(content, 9);
            }
        }

        addGap(content, 10);
        addSectionHeader(content, "CAPABILITY SURFACE", "SUPPORTED / REQUIRES ACCESS / NOT BUILT");
        HudPanel capabilities = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        addFactRow(capabilities, "File browse / transfer", capabilityForSharedStorage());
        addFactRow(capabilities, "Live camera / calls", capabilityForCalls());
        addFactRow(capabilities, "Notification history", capabilityForNotifications());
        addFactRow(capabilities, "Read-only Notes", notesCapability());
        addFactRow(capabilities, "Full messaging service", "NOT IMPLEMENTED");
        addFactRow(capabilities, "Screen sharing", "NOT IMPLEMENTED");
        addFactRow(capabilities, "Remote input control", "NOT IMPLEMENTED");
        content.addView(capabilities, JarvisComponents.matchWrap());

        addGap(content, 10);
        content.addView(statusPanel("SECURITY MODEL",
                "Firebase authenticates the owner and carries session signalling. File bytes, note text and call media travel through WebRTC. Folder grants and Android permissions remain enforced by the host. The six-digit Nerds Only code is a local convenience gate, not the security boundary."),
                JarvisComponents.matchWrap());
    }

    private void openDeviceSetup() {
        playThemeTap();
        try {
            Intent intent = new Intent().setClassName(this, "com.homehost.redmipad.MainActivity");
            startActivity(intent);
        } catch (Exception error) {
            new AlertDialog.Builder(this)
                    .setTitle("Device setup unavailable")
                    .setMessage("HomeHost could not open the account setup screen. Return to the main app and try again.")
                    .setPositiveButton("CLOSE", null)
                    .show();
        }
    }

    private void addDeviceCards(LinearLayout content) {
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Live device feed unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        List<DeviceStatusSnapshot.Device> devices = snapshot.getDevices().getValue();
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Device records incomplete",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        if (devices.isEmpty()) {
            content.addView(statusPanel("No registered HomeHost devices",
                    "The authenticated status provider returned an empty device list."), JarvisComponents.matchWrap());
            return;
        }
        for (DeviceStatusSnapshot.Device device : devices) {
            content.addView(deviceStatusCard(device), JarvisComponents.matchWrap());
            addGap(content, 9);
        }
    }

    private HudPanel deviceStatusCard(DeviceStatusSnapshot.Device device) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        LinearLayout heading = JarvisComponents.row(this);
        heading.addView(JarvisComponents.bodyText(this, deviceName(device), 13, JarvisPalette.ICE),
                new LinearLayout.LayoutParams(0, -2, 1f));
        heading.addView(JarvisComponents.chip(this, connectionText(device), connectionAccent(device)),
                JarvisComponents.wrapWrap());
        card.addView(heading, JarvisComponents.matchWrap());
        String meta = joinNonEmpty(device.getManufacturer(), device.getModel(), device.getPlatform(),
                device.getOsVersion(), "HomeHost " + emptyAsDash(device.getAppVersion()));
        if (!meta.isEmpty()) {
            TextView line = JarvisComponents.monoText(this, meta, 7.5f, JarvisPalette.MUTED);
            LinearLayout.LayoutParams mp = JarvisComponents.matchWrap(); mp.topMargin = dp(5);
            card.addView(line, mp);
        }
        addGap(card, 8);
        addFactRow(card, "Last seen", reportText(device.getLastSeenMillis(), this::relativeTime));
        addFactRow(card, "Battery", batteryText(device));
        addBatteryMeter(card, device);
        addFactRow(card, "Shared storage", reportText(device.getStorage(), storage ->
                formatBytes(storage.getUsedBytes()) + " / " + formatBytes(storage.getTotalBytes()) + " used"));
        addStorageMeter(card, device);
        addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                value -> value ? "READY" : "OFF"));
        addFactRow(card, "Camera / microphone",
                reportText(device.getCameraPermission(), value -> value ? "CAMERA GRANTED" : "CAMERA DENIED")
                        + " · " + reportText(device.getMicrophonePermission(),
                        value -> value ? "MIC GRANTED" : "MIC DENIED"));
        addFactRow(card, "Notification access", reportText(device.getNotificationAccess(),
                value -> value ? "GRANTED" : "NOT GRANTED"));
        addFactRow(card, "Shared file access", reportText(device.getSharedStorageAccess(),
                value -> value ? "GRANTED" : "NOT GRANTED"));
        addFactRow(card, "Active sessions", reportText(device.getActiveSessionCount(), String::valueOf));
        addSessionRows(card, device);
        return card;
    }

    private void addSessionRows(LinearLayout parent, DeviceStatusSnapshot.Device device) {
        addFactRow(parent, "Browser sessions", reportText(device.getActiveSessions(),
                sessions -> String.valueOf(sessions.size())));
        if (!device.getActiveSessions().hasValue()) return;
        for (DeviceStatusSnapshot.ActiveSession session : device.getActiveSessions().getValue()) {
            String client = session.getClientLabel();
            String kind = session.getKind().isEmpty() ? "SESSION" : session.getKind();
            String state = session.getConnectionState().isEmpty()
                    ? "UNKNOWN" : session.getConnectionState();
            if (device.getActiveSessions().isStale()) state += " · STALE";
            addFactRow(parent, kind + " · " + client, state);
            addFactRow(parent, "Session started",
                    relativeTime(session.getStartedAtMillis()));
        }
    }

    private HudPanel buildFleetReadinessPanel() {
        HudPanel panel = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            panel.addView(JarvisComponents.bodyText(this, availabilityDetail(snapshot.getDevices()),
                    12, JarvisPalette.MUTED), JarvisComponents.matchWrap());
            return panel;
        }
        int online = 0, callReady = 0, lowBattery = 0;
        int stale = snapshot.getDevices().isStale() ? 1 : 0;
        int unverified = 0;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            if (device.getConnection().isCurrent()
                    && device.getConnection().getValue() == DeviceStatusSnapshot.ConnectionState.ONLINE) online++;
            else if (!device.getConnection().hasValue() || device.getConnection().isStale()) unverified++;

            if (device.getCallStandbyEnabled().isCurrent() && device.getCallStandbyEnabled().getValue()) callReady++;
            else if (!device.getCallStandbyEnabled().hasValue() || device.getCallStandbyEnabled().isStale()) unverified++;

            if (device.getBatteryPercent().isCurrent() && device.getBatteryPercent().getValue() <= 20) lowBattery++;
            else if (!device.getBatteryPercent().hasValue() || device.getBatteryPercent().isStale()) unverified++;

            if (device.getConnection().isStale() || device.getCallStandbyEnabled().isStale()
                    || device.getBatteryPercent().isStale()) stale++;
        }
        LinearLayout row = JarvisComponents.row(this);
        panel.addView(row, JarvisComponents.matchWrap());
        row.addView(readinessStat("CONFIRMED ONLINE", String.valueOf(online), JarvisPalette.GREEN), weighted());
        row.addView(readinessStat("CALL READY", String.valueOf(callReady), JarvisPalette.CYAN), weighted());
        row.addView(readinessStat("BATTERY ≤20%", String.valueOf(lowBattery),
                lowBattery > 0 ? JarvisPalette.AMBER : JarvisPalette.MUTED), weighted());
        addGap(panel, 8);
        boolean partial = snapshot.getDevices().isStale() || unverified > 0 || stale > 0;
        String freshness = partial
                ? "STALE / UNVERIFIED REPORTS PRESENT"
                : "DEVICE REPORTS RECONCILED";
        panel.addView(JarvisComponents.monoText(this, freshness, 7.3f,
                partial ? JarvisPalette.AMBER : JarvisPalette.GREEN), JarvisComponents.matchWrap());
        return panel;
    }

    private View readinessStat(String title, String value, int accent) {
        LinearLayout box = JarvisComponents.column(this);
        box.addView(JarvisComponents.label(this, title), JarvisComponents.matchWrap());
        TextView number = JarvisComponents.displayText(this, value, 18, accent);
        LinearLayout.LayoutParams p = JarvisComponents.matchWrap(); p.topMargin = dp(5);
        box.addView(number, p);
        return box;
    }

    private String fleetSummaryLabel() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "PARTIAL / UNKNOWN";
        return onlineDeviceCount() + " CONFIRMED ONLINE / " + snapshot.getDevices().getValue().size() + " REGISTERED";
    }

    private String onlineDeviceCount() {
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) return "—";
        int count = 0;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            if (device.getConnection().isCurrent()
                    && device.getConnection().getValue() == DeviceStatusSnapshot.ConnectionState.ONLINE) count++;
        }
        return String.valueOf(count);
    }

    private String deviceCountCaption() {
        return snapshot.getDevices().isStale() ? "PARTIAL / STALE INVENTORY" : "ACCOUNT INVENTORY";
    }

    private void addStorageCard(LinearLayout content, DeviceStatusSnapshot.Device device) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        card.addView(JarvisComponents.bodyText(this, deviceName(device), 12, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        addFactRow(card, "Used", reportText(device.getStorage(), storage -> formatBytes(storage.getUsedBytes())));
        addFactRow(card, "Available", reportText(device.getStorage(), storage -> formatBytes(storage.getAvailableBytes())));
        addFactRow(card, "Total", reportText(device.getStorage(), storage -> formatBytes(storage.getTotalBytes())));
        addStorageMeter(card, device);
        addFactRow(card, "Access", reportText(device.getSharedStorageAccess(),
                value -> value ? "GRANTED" : "NOT GRANTED"));
        content.addView(card, JarvisComponents.matchWrap());
    }

    private void addStorageMeter(LinearLayout parent, DeviceStatusSnapshot.Device device) {
        if (!device.getStorage().hasValue()) return;
        int percent = device.getStorage().getValue().getUsedPercent().getAsInt();
        TextView label = JarvisComponents.monoText(this, "USED CAPACITY / " + percent + "%",
                7.5f, percent >= 90 ? JarvisPalette.AMBER : JarvisPalette.CYAN);
        LinearLayout.LayoutParams lp = JarvisComponents.matchWrap(); lp.topMargin = dp(8);
        parent.addView(label, lp);
        JarvisMeterView meter = new JarvisMeterView(this, percent / 100f);
        meter.setAccent(percent >= 90 ? JarvisPalette.AMBER : JarvisPalette.CYAN);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(6)); mp.topMargin = dp(6);
        parent.addView(meter, mp);
        if (device.getStorage().isStale()) parent.addView(JarvisComponents.monoText(this,
                "STORAGE REPORT STALE", 7, JarvisPalette.AMBER), JarvisComponents.matchWrap());
    }

    private void addBatteryMeter(LinearLayout parent, DeviceStatusSnapshot.Device device) {
        if (!device.getBatteryPercent().hasValue()) return;
        int percent = device.getBatteryPercent().getValue();
        JarvisMeterView meter = new JarvisMeterView(this, percent / 100f);
        meter.setAccent(percent <= 20 ? JarvisPalette.AMBER : JarvisPalette.GREEN);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(5)); p.topMargin = dp(5);
        parent.addView(meter, p);
        if (device.getBatteryPercent().isStale()) parent.addView(JarvisComponents.monoText(this,
                "BATTERY REPORT STALE", 7, JarvisPalette.AMBER), JarvisComponents.matchWrap());
    }

    private int reportAccent(DeviceStatusSnapshot.Report<?> report) {
        if (!report.hasValue() || report.isStale()) return JarvisPalette.AMBER;
        if (report.getValue() instanceof Boolean) return (Boolean) report.getValue()
                ? JarvisPalette.GREEN : JarvisPalette.MUTED;
        return JarvisPalette.CYAN;
    }

    private String capabilityForSharedStorage() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "INCOMPLETE";
        boolean granted = false, uncertain = false;
        for (DeviceStatusSnapshot.Device d : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> report = d.getSharedStorageAccess();
            if (!report.hasValue() || report.isStale()) { uncertain = true; continue; }
            if (report.getValue()) granted = true;
        }
        if (uncertain) return granted ? "GRANTED ON SOME / PARTIAL" : "STALE / UNKNOWN";
        return granted ? "AVAILABLE ON HOST" : "PERMISSION REQUIRED";
    }

    private String capabilityForCalls() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "INCOMPLETE";
        boolean ready = false, uncertain = false;
        for (DeviceStatusSnapshot.Device d : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> standby = d.getCallStandbyEnabled();
            DeviceStatusSnapshot.Report<Boolean> camera = d.getCameraPermission();
            DeviceStatusSnapshot.Report<Boolean> microphone = d.getMicrophonePermission();
            if (!standby.isCurrent() || !camera.isCurrent() || !microphone.isCurrent()) {
                uncertain = true;
                continue;
            }
            if (standby.getValue() && camera.getValue() && microphone.getValue()) ready = true;
        }
        if (ready && uncertain) return "READY ON SOME HOSTS / PARTIAL";
        if (ready) return "STANDBY READY ON HOST";
        return uncertain ? "STALE / UNKNOWN" : "PERMISSION OR STANDBY REQUIRED";
    }

    private String capabilityForNotifications() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        boolean unknown = false;
        for (DeviceStatusSnapshot.Device d : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> report = d.getNotificationAccess();
            if (!report.isCurrent()) { unknown = true; continue; }
            if (report.getValue()) return "AVAILABLE ON HOST";
        }
        return unknown ? "STALE / UNKNOWN" : "NOT ENABLED";
    }

    private String notesCapability() {
        if (!notesSnapshot.getSelectedSourceCount().hasValue()) return availabilityLabel(notesSnapshot.getNotes());
        int count = notesSnapshot.getSelectedSourceCount().getValue();
        if (count <= 0) return "NO FOLDER GRANTED";
        return reportText(notesSnapshot.getNotes(), notes -> notes.size() + " READABLE NOTES");
    }

    private String abbreviateId(String id) {
        if (id == null || id.isEmpty()) return "UNKNOWN";
        return id.length() <= 12 ? id : id.substring(0, 6) + "…" + id.substring(id.length() - 4);
    }



    private void addPartialFeedWarning(LinearLayout content) {
        if (snapshot.getDevices().hasValue() && snapshot.getDevices().isStale()
                && !snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("DEVICE LIST MAY BE INCOMPLETE",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        }
    }

    private HudPanel transferCard(DeviceStatusSnapshot.Transfer transfer, String deviceLabel,
                                  boolean telemetryStale) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        card.addView(JarvisComponents.bodyText(this,
                transfer.getFileName().isEmpty() ? "Unnamed file" : transfer.getFileName(),
                12, JarvisPalette.ICE), JarvisComponents.matchWrap());
        addFactRow(card, "Device", deviceLabel);
        addFactRow(card, "Direction", transfer.getDirection().name());
        addFactRow(card, "State", transfer.getState().name()
                + (telemetryStale ? " · STALE" : ""));
        addFactRow(card, "Progress updated", relativeTime(transfer.getUpdatedAtMillis()));
        addFactRow(card, "Progress", transfer.getProgressPercent().isPresent()
                ? transfer.getProgressPercent().getAsInt() + "%"
                : formatBytes(transfer.getBytesTransferred()) + " transferred · total unknown");
        if (transfer.getTotalBytes() > 0L) {
            addFactRow(card, "Transferred", formatBytes(transfer.getBytesTransferred())
                    + " / " + formatBytes(transfer.getTotalBytes()));
        }
        return card;
    }

    private void addTransferCards(LinearLayout content) {
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Transfer queue unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Transfer state incomplete",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        boolean reportUnknown = false;
        boolean any = false;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            if (!device.getActiveTransfers().hasValue()) {
                reportUnknown = true;
                continue;
            }
            for (DeviceStatusSnapshot.Transfer transfer : device.getActiveTransfers().getValue()) {
                content.addView(transferCard(transfer, deviceName(device),
                        device.getActiveTransfers().isStale()), JarvisComponents.matchWrap());
                addGap(content, 8);
                any = true;
            }
        }
        if (!any) {
            String detail = reportUnknown
                    ? "At least one device has not reported its transfer queue."
                    : "Every registered device reported an empty active-transfer queue.";
            content.addView(statusPanel(reportUnknown ? "Transfer state incomplete" : "No active transfers",
                    detail), JarvisComponents.matchWrap());
        }
    }

    private HudPanel statusPanel(String title, String detail) {
        HudPanel panel = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        panel.addView(JarvisComponents.bodyText(this, title, 12, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        TextView text = JarvisComponents.bodyText(this, detail, 10.5f, JarvisPalette.MUTED);
        text.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams params = JarvisComponents.matchWrap();
        params.topMargin = dp(5);
        panel.addView(text, params);
        return panel;
    }

    private void addFactRow(LinearLayout parent, String label, String value) {
        LinearLayout row = JarvisComponents.row(this);
        TextView key = JarvisComponents.monoText(this, label.toUpperCase(java.util.Locale.ROOT),
                7.5f, JarvisPalette.MUTED);
        row.addView(key, new LinearLayout.LayoutParams(0, -2, 0.85f));
        TextView val = JarvisComponents.bodyText(this, value, 10.5f, JarvisPalette.ICE);
        val.setGravity(Gravity.RIGHT);
        row.addView(val, new LinearLayout.LayoutParams(0, -2, 1.15f));
        LinearLayout.LayoutParams params = JarvisComponents.matchWrap();
        params.topMargin = dp(5);
        parent.addView(row, params);
    }

    private boolean deviceListIncomplete() {
        return snapshot.getDevices().hasValue() && snapshot.getDevices().isStale()
                && snapshot.getDevices().getValue().isEmpty();
    }

    private String deviceCount() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "INCOMPLETE";
        return snapshot.getDevices().getValue().size()
                + (snapshot.getDevices().isStale() ? " · STALE" : "");
    }

    private String activeSessionCount() {
        return countDeviceMetric(device -> device.getActiveSessionCount());
    }

    private String activeTransferCount() {
        return countDeviceMetric(device -> {
            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> report = device.getActiveTransfers();
            if (!report.hasValue()) return DeviceStatusSnapshot.Report.unknown(report.getDetail(), report.getSource());
            int size = report.getValue().size();
            return report.isStale()
                    ? DeviceStatusSnapshot.Report.stale(size, report.getObservedAtMillis(), report.getSource(), report.getDetail())
                    : DeviceStatusSnapshot.Report.current(size, report.getObservedAtMillis(), report.getSource());
        });
    }

    private String countDeviceMetric(Function<DeviceStatusSnapshot.Device,
            DeviceStatusSnapshot.Report<Integer>> getter) {
        if (!snapshot.getDevices().hasValue()) return "—";
        if (deviceListIncomplete()) return "INCOMPLETE";
        int total = 0;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Integer> report = getter.apply(device);
            if (!report.hasValue()) return "—";
            total += report.getValue();
        }
        return String.valueOf(total) + (snapshot.getDevices().isStale() ? " · STALE" : "");
    }

    private String sessionCountLabel() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        return deviceListIncomplete() ? "INCOMPLETE"
                : snapshot.getDevices().isStale() ? "PARTIAL / STALE" : "REPORTED TOTAL";
    }

    private String transferCountLabel() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "INCOMPLETE";
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            if (!device.getActiveTransfers().hasValue()) return "PARTIAL / UNKNOWN";
        }
        return "REPORTED ACTIVE";
    }

    private String batteryText(DeviceStatusSnapshot.Device device) {
        if (!device.getBatteryPercent().hasValue()) return availabilityLabel(device.getBatteryPercent());
        String value = device.getBatteryPercent().getValue() + "%";
        if (device.getCharging().hasValue() && device.getCharging().getValue()) value += " · CHARGING";
        else if (device.getCharging().hasValue()) value += " · NOT CHARGING";
        if (device.getBatteryPercent().isStale() || device.getCharging().isStale()) value += " · STALE";
        return value;
    }

    private String connectionText(DeviceStatusSnapshot.Device device) {
        return reportText(device.getConnection(), value -> value.name());
    }

    private int connectionAccent(DeviceStatusSnapshot.Device device) {
        if (!device.getConnection().hasValue() || device.getConnection().isStale()) return JarvisPalette.AMBER;
        return device.getConnection().getValue() == DeviceStatusSnapshot.ConnectionState.ONLINE
                ? JarvisPalette.GREEN : JarvisPalette.AMBER;
    }

    private String deviceName(DeviceStatusSnapshot.Device device) {
        if (!device.getName().isEmpty()) return device.getName();
        if (!device.getModel().isEmpty()) return device.getModel();
        return "Unknown device";
    }

    private String availabilityLabel(DeviceStatusSnapshot.Report<?> report) {
        switch (report.getAvailability()) {
            case CURRENT: return "LIVE";
            case STALE: return "STALE";
            case NOT_AUTHORIZED: return "SIGN IN";
            case ERROR: return "ERROR";
            case UNAVAILABLE: return "UNAVAILABLE";
            default: return "UNKNOWN";
        }
    }

    private String availabilityDetail(DeviceStatusSnapshot.Report<?> report) {
        if (!report.getDetail().isEmpty()) return report.getDetail();
        return availabilityLabel(report) + " · no current report.";
    }

    private <T> String reportText(DeviceStatusSnapshot.Report<T> report,
                                  Function<T, String> formatter) {
        if (!report.hasValue()) return availabilityLabel(report);
        String text = formatter.apply(report.getValue());
        return report.isStale() ? text + " · STALE" : text;
    }

    private String formatBytes(long bytes) {
        if (bytes < 0L) return "Unknown";
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        double value = bytes;
        int unit = 0;
        while (value >= 1024.0d && unit < units.length - 1) {
            value /= 1024.0d;
            unit++;
        }
        return unit == 0 ? String.format(java.util.Locale.ROOT, "%.0f %s", value, units[unit])
                : String.format(java.util.Locale.ROOT, "%.1f %s", value, units[unit]);
    }

    private String relativeTime(Long timestamp) {
        long age = Math.max(0L, System.currentTimeMillis() - timestamp);
        if (age < 60_000L) return "less than a minute ago";
        if (age < 3_600_000L) return (age / 60_000L) + " min ago";
        if (age < 86_400_000L) return (age / 3_600_000L) + " hr ago";
        return (age / 86_400_000L) + " days ago";
    }

    private String joinNonEmpty(String... values) {
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (value == null || value.trim().isEmpty() || "—".equals(value)) continue;
            if (result.length() > 0) result.append(" · ");
            result.append(value.trim());
        }
        return result.toString();
    }

    private String emptyAsDash(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value;
    }

    private View metricCard(String name, String value, String sub, int accent) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        card.setPadding(dp(10), dp(11), dp(10), dp(10));
        card.addView(JarvisComponents.label(this, name), JarvisComponents.matchWrap());
        TextView metric = JarvisComponents.displayText(this, value, 17, accent);
        LinearLayout.LayoutParams params = JarvisComponents.matchWrap();
        params.topMargin = dp(7);
        card.addView(metric, params);
        card.addView(JarvisComponents.monoText(this, sub, 7.5f, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        return card;
    }

    private View moduleTile(Page target, int icon, String name, String details, int accent) {
        HudPanel tile = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        tile.setPadding(dp(10), dp(10), dp(9), dp(10));
        tile.addView(JarvisComponents.icon(this, icon, accent),
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView title = JarvisComponents.monoText(this, name, 8.5f, JarvisPalette.ICE);
        LinearLayout.LayoutParams tp = JarvisComponents.matchWrap(); tp.topMargin = dp(8);
        tile.addView(title, tp);
        tile.addView(JarvisComponents.monoText(this, details, 6.8f, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        tile.setClickable(true); tile.setFocusable(true);
        tile.setContentDescription("Open " + name + " workspace");
        tile.setOnClickListener(v -> { playThemeSelect(); page = target; renderPage(); });
        return tile;
    }

    private void addPageHeading(LinearLayout content, String title, String subtitle) {
        content.addView(JarvisComponents.displayText(this, title, 15, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        TextView detail = JarvisComponents.bodyText(this, subtitle, 11, JarvisPalette.MUTED);
        LinearLayout.LayoutParams params = JarvisComponents.matchWrap();
        params.topMargin = dp(6);
        params.bottomMargin = dp(16);
        content.addView(detail, params);
    }

    private void addSectionHeader(LinearLayout content, String title, String right) {
        LinearLayout row = JarvisComponents.row(this);
        row.addView(JarvisComponents.label(this, title),
                new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(JarvisComponents.monoText(this, right, 7.5f, JarvisPalette.MUTED),
                JarvisComponents.wrapWrap());
        LinearLayout.LayoutParams params = JarvisComponents.matchWrap();
        params.bottomMargin = dp(8);
        content.addView(row, params);
    }

    private void refreshNavigation() {
        navigation.removeAllViews();
        addNavItem(Page.CORE, "CORE", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_activity);
        addNavItem(Page.NODES, "NODES", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_network);
        addNavItem(Page.DATA, "DATA", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder);
        addNavItem(Page.NOTES, "NOTES", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_message);
        addNavItem(Page.COMMS, "COMMS", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_phone);
        addNavItem(Page.SYSTEMS, "SYS", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_shield);
    }

    private void addNavItem(Page target, String label, int icon) {
        boolean selected = page == target;
        LinearLayout item = JarvisComponents.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(4), dp(2), dp(3));
        if (selected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x222A99B6);
            bg.setCornerRadius(dp(4));
            bg.setStroke(dp(1), 0x8840C7E4);
            item.setBackground(bg);
        }
        item.addView(JarvisComponents.icon(this, icon,
                selected ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.MUTED),
                new LinearLayout.LayoutParams(dp(17), dp(17)));
        TextView caption = JarvisComponents.monoText(this, label, 6.8f,
                selected ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.MUTED);
        caption.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cp = JarvisComponents.wrapWrap(); cp.topMargin = dp(3);
        item.addView(caption, cp);
        item.setMinimumHeight(dp(48));
        item.setClickable(true); item.setFocusable(true);
        item.setContentDescription("Open " + label + " workspace");
        item.setOnClickListener(v -> { playThemeSelect(); page = target; renderPage(); });
        navigation.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
    }

    private void addGap(LinearLayout parent, int height) {
        parent.addView(JarvisComponents.gap(this, height));
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    private int dp(float value) { return JarvisComponents.dp(this, value); }
}
