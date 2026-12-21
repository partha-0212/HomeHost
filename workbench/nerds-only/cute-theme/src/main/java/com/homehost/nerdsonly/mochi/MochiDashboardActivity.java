package com.homehost.nerdsonly.mochi;

import android.app.Activity;
import android.app.AlertDialog;
import android.media.AudioManager;
import android.content.Intent;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.homehost.nerdsonly.mochi.MochiComponents;
import com.homehost.nerdsonly.mochi.MochiIconView;
import com.homehost.nerdsonly.mochi.MochiMascotView;
import com.homehost.nerdsonly.mochi.MochiPalette;
import com.homehost.nerdsonly.mochi.MochiProgressView;
import com.homehost.nerdsonly.status.DeviceStatusRegistry;
import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.DeviceStatusSource;
import com.homehost.nerdsonly.status.NoteEntry;
import com.homehost.nerdsonly.status.NotesAccessRegistry;
import com.homehost.nerdsonly.status.NotesSnapshot;
import com.homehost.nerdsonly.status.NotesSource;

import java.util.List;
import java.util.function.Function;

/** Mochi dashboard. Values come only from the shared read-only device-status contract. */
public final class MochiDashboardActivity extends Activity {
    private enum Page { CORE, NODES, DATA, NOTES, COMMS, SYSTEMS }
    private static final int REQUEST_NOTE_FOLDER = 4802;
    private MochiThemeAudio themeAudio;

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.CORE;
    private DeviceStatusSnapshot snapshot = DeviceStatusRegistry.currentSnapshot();
    private DeviceStatusSource.Subscription statusSubscription;
    private NotesSnapshot notesSnapshot = NotesAccessRegistry.currentSnapshot();
    private NotesSource.Subscription notesSubscription;
    private TextView statusIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(MochiPalette.CANVAS);
        getWindow().setNavigationBarColor(MochiPalette.CANVAS);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout root = MochiComponents.column(this);
        root.setBackgroundColor(MochiPalette.CANVAS);
        setContentView(root);

        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(70)));

        pageHost = new FrameLayout(this);
        root.addView(pageHost, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        navigation = MochiComponents.row(this);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(dp(12), dp(7), dp(12), dp(7));
        navigation.setBackgroundColor(MochiPalette.SURFACE);
        View divider = new View(this);
        divider.setBackgroundColor(MochiPalette.OUTLINE);
        LinearLayout navWrapper = MochiComponents.column(this);
        navWrapper.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        navWrapper.addView(navigation, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(62)));
        root.addView(navWrapper, MochiComponents.matchWrap());

        themeAudio = new MochiThemeAudio(this);
        renderPage();
    }

    @Override protected void onResume() {
        super.onResume();
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
    }

    @Override protected void onStart() {
        super.onStart();
        if (themeAudio != null) themeAudio.setActive(true);
        statusSubscription = DeviceStatusRegistry.observe(this::runOnUiThread, next -> {
            snapshot = next;
            updateHeaderStatus();
            if (!isFinishing() && pageHost != null) renderPage();
        });
        notesSubscription = NotesAccessRegistry.observe(this::runOnUiThread, next -> {
            notesSnapshot = next;
            if (!isFinishing() && pageHost != null && page == Page.NOTES) renderPage();
        });
        updateHeaderStatus();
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

    private View buildHeader() {
        LinearLayout header = MochiComponents.row(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(9), dp(18), dp(7));

        FrameLayout mascotHolder = new FrameLayout(this);
        mascotHolder.setBackground(MochiComponents.surface(this, MochiPalette.SURFACE_ROSE, 18));
        MochiMascotView mascot = new MochiMascotView(this, MochiMascotView.Scene.MARK);
        mascotHolder.addView(mascot, new FrameLayout.LayoutParams(dp(46), dp(46)));
        header.addView(mascotHolder, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout brand = MochiComponents.column(this);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        brandParams.leftMargin = dp(11);
        header.addView(brand, brandParams);
        brand.addView(MochiComponents.displayText(
                this, "Mochi Hub", 20, MochiPalette.INK), MochiComponents.matchWrap());
        brand.addView(MochiComponents.bodyText(
                this, "your cozy control room", 11, MochiPalette.MUTED),
                MochiComponents.matchWrap());

        LinearLayout status = MochiComponents.column(this);
        status.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        TextView caption = MochiComponents.label(this, "DEVICE FEED", 8, MochiPalette.SOFT_MUTED);
        caption.setGravity(Gravity.RIGHT);
        status.addView(caption, MochiComponents.matchWrap());
        statusIndicator = MochiComponents.bodyText(this, availabilityLabel(snapshot.getDevices()),
                10, snapshot.getDevices().isCurrent() ? MochiPalette.MINT : MochiPalette.ROSE_DARK);
        statusIndicator.setGravity(Gravity.RIGHT);
        statusIndicator.setContentDescription("Device report status: " + availabilityLabel(snapshot.getDevices()));
        status.addView(statusIndicator, MochiComponents.matchWrap());
        header.addView(status, MochiComponents.wrapWrap());
        return header;
    }

    private void updateHeaderStatus() {
        if (statusIndicator == null) return;
        String label = availabilityLabel(snapshot.getDevices());
        statusIndicator.setText(label);
        statusIndicator.setTextColor(snapshot.getDevices().isCurrent()
                ? MochiPalette.MINT : MochiPalette.ROSE_DARK);
        statusIndicator.setContentDescription("Device report status: " + label);
    }

    private void renderPage() {
        pageHost.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(MochiPalette.CANVAS);
        LinearLayout content = MochiComponents.column(this);
        content.setPadding(dp(18), dp(10), dp(18), dp(24));
        scroll.addView(content);
        switch (page) {
            case CORE: buildCore(content); break;
            case NODES: buildNodes(content); break;
            case DATA: buildData(content); break;
            case NOTES: buildNotes(content); break;
            case COMMS: buildComms(content); break;
            case SYSTEMS: buildSystems(content); break;
        }
        pageHost.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        refreshNavigation();
    }

    private void buildCore(LinearLayout content) {
        content.addView(buildWelcomeCard(), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 14));
        addOverviewMetrics(content);
        content.addView(MochiComponents.gap(this, 22));

        content.addView(MochiComponents.displayText(
                this, "Your little spaces", 22, MochiPalette.INK),
                MochiComponents.matchWrap());
        TextView supporting = MochiComponents.bodyText(
                this, "All the useful bits, in one happy place.", 13, MochiPalette.MUTED);
        LinearLayout.LayoutParams supportingParams = MochiComponents.matchWrap();
        supportingParams.topMargin = dp(4);
        supportingParams.bottomMargin = dp(14);
        content.addView(supporting, supportingParams);

        LinearLayout cards = MochiComponents.row(this);
        content.addView(cards, MochiComponents.matchWrap());
        cards.addView(buildSpaceCard(Page.NODES, "Devices", "Your phones,\ntogether",
                MochiPalette.SURFACE_LILAC, MochiPalette.LILAC,
                MochiIconView.Kind.DEVICES), weightedCardParams());
        cards.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        cards.addView(buildSpaceCard(Page.DATA, "Shared shelf", "Files in one\ntidy place",
                MochiPalette.SURFACE_MINT, MochiPalette.MINT,
                MochiIconView.Kind.SHELF), weightedCardParams());

        LinearLayout secondRow = MochiComponents.row(this);
        LinearLayout.LayoutParams secondRowParams = MochiComponents.matchWrap();
        secondRowParams.topMargin = dp(10);
        content.addView(secondRow, secondRowParams);
        secondRow.addView(buildSpaceCard(Page.NOTES, "Notes", "Lists and readable\ntext notes",
                MochiPalette.SURFACE_ROSE, MochiPalette.ROSE_DARK,
                MochiIconView.Kind.MESSAGE), weightedCardParams());
        secondRow.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        secondRow.addView(buildSpaceCard(Page.COMMS, "Connect", "Calls and device\nreadiness",
                MochiPalette.SURFACE_PEACH, MochiPalette.COCOA,
                MochiIconView.Kind.PHONE), weightedCardParams());

    }

    private void addOverviewMetrics(LinearLayout content) {
        LinearLayout firstRow = MochiComponents.row(this);
        content.addView(firstRow, MochiComponents.matchWrap());
        firstRow.addView(overviewMetric("Registered devices",
                deviceCountText(),
                "Account inventory", MochiPalette.SURFACE_LILAC), weightedCardParams());
        firstRow.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
        firstRow.addView(overviewMetric("Active sessions",
                aggregateCount(device -> device.getActiveSessionCount()),
                "Current browser links", MochiPalette.SURFACE_MINT), weightedCardParams());

        LinearLayout.LayoutParams secondParams = MochiComponents.matchWrap();
        secondParams.topMargin = dp(9);
        content.addView(overviewMetric("Active transfers",
                activeTransferCountText(),
                "Live file activity", MochiPalette.SURFACE_PEACH), secondParams);
    }

    private View overviewMetric(String title, String value, String subtitle, int fill) {
        LinearLayout card = MochiComponents.card(this, fill, 19, 12);
        card.addView(MochiComponents.label(this, title, 10, MochiPalette.SOFT_MUTED),
                MochiComponents.matchWrap());
        TextView amount = MochiComponents.displayText(this, value, 19, MochiPalette.INK);
        LinearLayout.LayoutParams amountParams = MochiComponents.matchWrap();
        amountParams.topMargin = dp(5);
        card.addView(amount, amountParams);
        TextView note = MochiComponents.bodyText(this, subtitle, 10, MochiPalette.MUTED);
        LinearLayout.LayoutParams noteParams = MochiComponents.matchWrap();
        noteParams.topMargin = dp(2);
        card.addView(note, noteParams);
        return card;
    }

    private String deviceCountText() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "Incomplete";
        return snapshot.getDevices().getValue().size()
                + (snapshot.getDevices().isStale() ? " · stale" : "");
    }

    private boolean deviceListIncomplete() {
        return snapshot.getDevices().hasValue() && snapshot.getDevices().isStale()
                && snapshot.getDevices().getValue().isEmpty();
    }

    private String aggregateCount(
            Function<DeviceStatusSnapshot.Device, DeviceStatusSnapshot.Report<Integer>> selector) {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "Incomplete";
        int total = 0;
        boolean stale = snapshot.getDevices().isStale();
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Integer> report = selector.apply(device);
            if (!report.hasValue()) return availabilityLabel(report);
            total += report.getValue();
            stale |= report.isStale();
        }
        return total + (stale ? " · stale" : "");
    }

    private String activeTransferCountText() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "Incomplete";
        int count = 0;
        boolean stale = snapshot.getDevices().isStale();
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> report =
                    device.getActiveTransfers();
            if (!report.hasValue()) return availabilityLabel(report);
            count += report.getValue().size();
            stale |= report.isStale();
        }
        return count + (stale ? " · stale" : "");
    }

    private View buildWelcomeCard() {
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(MochiComponents.gradient(
                this, MochiPalette.SURFACE_PEACH, MochiPalette.SURFACE_ROSE, 28));
        hero.setMinimumHeight(dp(205));
        hero.setPadding(dp(18), dp(17), dp(18), dp(15));

        LinearLayout words = MochiComponents.column(this);
        FrameLayout.LayoutParams wordsParams = new FrameLayout.LayoutParams(
                dp(188), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        wordsParams.leftMargin = dp(1);
        wordsParams.topMargin = dp(1);
        hero.addView(words, wordsParams);

        TextView eyebrow = MochiComponents.label(
                this, "YOUR COZY CORNER", 9, MochiPalette.ROSE_DARK);
        eyebrow.setLetterSpacing(0.10f);
        words.addView(eyebrow, MochiComponents.matchWrap());
        TextView heading = MochiComponents.displayText(
                this, "A little home for everything.", 24, MochiPalette.INK);
        heading.setLineSpacing(0, 0.96f);
        LinearLayout.LayoutParams headingParams = MochiComponents.matchWrap();
        headingParams.topMargin = dp(9);
        words.addView(heading, headingParams);
        TextView sub = MochiComponents.bodyText(this,
                "Your devices, files and spaces — all tucked in.", 12, MochiPalette.MUTED);
        sub.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams subParams = MochiComponents.matchWrap();
        subParams.topMargin = dp(8);
        words.addView(sub, subParams);

        MochiMascotView friends = new MochiMascotView(this, MochiMascotView.Scene.WELCOME);
        FrameLayout.LayoutParams friendsParams = new FrameLayout.LayoutParams(
                dp(138), dp(150), Gravity.RIGHT | Gravity.BOTTOM);
        hero.addView(friends, friendsParams);
        return hero;
    }

    private View buildSpaceCard(Page destination, String title, String subtitle,
                                int background, int accent, MochiIconView.Kind icon) {
        LinearLayout card = MochiComponents.column(this);
        card.setPadding(dp(13), dp(14), dp(12), dp(14));
        card.setBackground(MochiComponents.surface(this, background, 22));
        card.setMinimumHeight(dp(153));

        FrameLayout iconTile = new FrameLayout(this);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setColor(background == MochiPalette.SURFACE_LILAC
                ? 0xFFE5DFFC : 0xFFDDEEDD);
        tileBg.setCornerRadius(dp(16));
        iconTile.setBackground(tileBg);
        MochiIconView iconView = new MochiIconView(this, icon, accent);
        iconTile.addView(iconView, new FrameLayout.LayoutParams(
                dp(25), dp(25), Gravity.CENTER));
        card.addView(iconTile, new LinearLayout.LayoutParams(dp(46), dp(46)));

        TextView titleView = MochiComponents.displayText(this, title, 17, MochiPalette.INK);
        LinearLayout.LayoutParams titleParams = MochiComponents.matchWrap();
        titleParams.topMargin = dp(11);
        card.addView(titleView, titleParams);
        TextView body = MochiComponents.bodyText(this, subtitle, 11, MochiPalette.MUTED);
        body.setLineSpacing(dp(1), 1f);
        LinearLayout.LayoutParams bodyParams = MochiComponents.matchWrap();
        bodyParams.topMargin = dp(3);
        card.addView(body, bodyParams);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription("Open " + title + " workspace. " + subtitle.replace('\n', ' '));
        card.setForeground(new RippleDrawable(ColorStateList.valueOf(0x226C527F), null, null));
        card.setOnClickListener(v -> {
            playThemeTap();
            page = destination;
            renderPage();
        });
        return card;
    }

    private void buildNodes(LinearLayout content) {
        addPageHeading(content, "Your little team",
                "Registered devices and their actual reported state.");
        addPartialFeedWarning(content);
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Device status is unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        List<DeviceStatusSnapshot.Device> devices = snapshot.getDevices().getValue();
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Device records incomplete",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        if (devices.isEmpty()) {
            LinearLayout empty = MochiComponents.card(this, MochiPalette.SURFACE, 26, 17);
            empty.addView(new MochiMascotView(this, MochiMascotView.Scene.DEVICES),
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dp(150)));
            TextView title = MochiComponents.displayText(
                    this, "No devices registered yet", 20, MochiPalette.INK);
            title.setGravity(Gravity.CENTER);
            empty.addView(title, MochiComponents.matchWrap());
            TextView detail = MochiComponents.bodyText(this,
                    "The account's device-status provider returned an empty list.", 12, MochiPalette.MUTED);
            detail.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams detailParams = MochiComponents.matchWrap();
            detailParams.topMargin = dp(7);
            empty.addView(detail, detailParams);
            content.addView(empty, MochiComponents.matchWrap());
            return;
        }
        for (DeviceStatusSnapshot.Device device : devices) {
            content.addView(deviceCard(device), MochiComponents.matchWrap());
            content.addView(MochiComponents.gap(this, 10));
        }
    }

        private void buildData(LinearLayout content) {
        addPageHeading(content, "Shared shelf",
                "Real storage capacity and transfer activity from your registered hosts.");
        addPartialFeedWarning(content);

        content.addView(MochiComponents.displayText(
                this, "Storage", 18, MochiPalette.INK), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 10));
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Storage telemetry unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        } else if (deviceListIncomplete()) {
            content.addView(statusPanel("Storage records incomplete",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No storage reports",
                    "No registered device has published shared-storage capacity."), MochiComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 21, 14);
                card.addView(MochiComponents.label(this, deviceName(device), 13, MochiPalette.INK),
                        MochiComponents.matchWrap());
                addFactRow(card, "Shared storage", reportText(device.getStorage(), storage ->
                        formatBytes(storage.getUsedBytes()) + " used / " + formatBytes(storage.getTotalBytes())));
                addFactRow(card, "Available", reportText(device.getStorage(), storage ->
                        formatBytes(storage.getAvailableBytes())));
                addFactRow(card, "File access", reportText(device.getSharedStorageAccess(),
                        value -> value ? "Available" : "Not granted"));
                content.addView(card, MochiComponents.matchWrap());
                content.addView(MochiComponents.gap(this, 8));
            }
        }

        content.addView(MochiComponents.displayText(
                this, "Active transfers", 18, MochiPalette.INK), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 10));
        addTransferCards(content);

        content.addView(MochiComponents.displayText(
                this, "Latest confirmed transfer", 18, MochiPalette.INK), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 10));
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Transfer history unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        } else if (deviceListIncomplete()) {
            content.addView(statusPanel("Transfer history incomplete",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        } else {
            boolean shown = false;
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                if (device.getLastTransfer().hasValue()) {
                    content.addView(transferCard(device.getLastTransfer().getValue(), deviceName(device),
                            device.getLastTransfer().isStale()), MochiComponents.matchWrap());
                    shown = true;
                }
            }
            if (!shown) {
                content.addView(statusPanel("No confirmed transfer yet",
                        "This card appears only after the host confirms a real file transfer."),
                        MochiComponents.matchWrap());
            }
        }

        content.addView(MochiComponents.gap(this, 10));
        content.addView(statusPanel("Browse files",
                "File and folder names appear only after an authenticated live file-list response. This screen does not use sample files."),
                MochiComponents.matchWrap());
    }

    private void buildComms(LinearLayout content) {
        addPageHeading(content, "Stay close, softly",
                "Permission and call readiness reported by each device. No camera or microphone starts here.");
        addPartialFeedWarning(content);
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Connection status unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Device records incomplete",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered devices",
                    "There are no permission or call reports to show."), MochiComponents.matchWrap());
            return;
        }
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE_LILAC, 24, 16);
            card.addView(MochiComponents.displayText(this, deviceName(device), 17, MochiPalette.INK),
                    MochiComponents.matchWrap());
            addFactRow(card, "Connection", reportText(device.getConnection(),
                    value -> value.name()));
            addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                    value -> value ? "Ready" : "Off"));
            addFactRow(card, "Active call", reportText(device.getActiveCall(),
                    value -> value ? "In progress" : "None reported"));
            addFactRow(card, "Camera permission", reportText(device.getCameraPermission(),
                    value -> value ? "Granted" : "Not granted"));
            addFactRow(card, "Microphone permission", reportText(device.getMicrophonePermission(),
                    value -> value ? "Granted" : "Not granted"));
            addFactRow(card, "Notification access", reportText(device.getNotificationAccess(),
                    value -> value ? "Granted" : "Not granted"));
            addFactRow(card, "Active browser sessions", reportText(device.getActiveSessions(),
                    sessions -> String.valueOf(sessions.size())));
            if (device.getActiveSessions().hasValue()) {
                for (DeviceStatusSnapshot.ActiveSession session : device.getActiveSessions().getValue()) {
                    String client = session.getClientLabel();
                    String type = session.getKind().isEmpty() ? "Session" : session.getKind();
                    String state = session.getConnectionState().isEmpty()
                            ? "Unknown" : session.getConnectionState();
                    if (device.getActiveSessions().isStale()) state += " · stale";
                    addFactRow(card, type + " · " + client, state);
                    addFactRow(card, "Session started",
                            relativeTime(session.getStartedAtMillis()));
                }
            }
            content.addView(card, MochiComponents.matchWrap());
            content.addView(MochiComponents.gap(this, 10));
        }
        content.addView(statusPanel("Messages",
                "A messaging service and message history are not part of this live-status feed, so no message cards or counts are shown."),
                MochiComponents.matchWrap());
    }

        private View deviceCard(DeviceStatusSnapshot.Device device) {
        LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 22, 15);
        LinearLayout top = MochiComponents.row(this);
        top.addView(new MochiIconView(this, MochiIconView.Kind.DEVICES, MochiPalette.LILAC),
                new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout title = MochiComponents.column(this);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(10);
        top.addView(title, titleParams);
        title.addView(MochiComponents.displayText(this, deviceName(device), 16, MochiPalette.INK),
                MochiComponents.matchWrap());
        title.addView(MochiComponents.bodyText(this, connectionText(device), 11, MochiPalette.MUTED),
                MochiComponents.matchWrap());
        card.addView(top, MochiComponents.matchWrap());
        addFactRow(card, "Manufacturer / model",
                joinNonEmpty(device.getManufacturer(), device.getModel()));
        addFactRow(card, "Android / app",
                joinNonEmpty(device.getOsVersion(), device.getAppVersion()));
        addFactRow(card, "Last seen", reportText(device.getLastSeenMillis(), this::relativeTime));
        addFactRow(card, "Battery", batteryText(device));
        addFactRow(card, "Storage used", reportText(device.getStorage(), storage ->
                formatBytes(storage.getUsedBytes()) + " / " + formatBytes(storage.getTotalBytes())));
        addFactRow(card, "HomeHost version",
                device.getAppVersion().isEmpty() ? "Unknown" : device.getAppVersion());
        addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                value -> value ? "Ready" : "Off"));
        return card;
    }

    private void addTransferCards(LinearLayout content) {
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Transfer queue unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Transfer queue incomplete",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
            return;
        }
        boolean unknown = false;
        boolean any = false;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            if (!device.getActiveTransfers().hasValue()) {
                unknown = true;
                continue;
            }
            for (DeviceStatusSnapshot.Transfer transfer : device.getActiveTransfers().getValue()) {
                content.addView(transferCard(transfer, deviceName(device),
                        device.getActiveTransfers().isStale()), MochiComponents.matchWrap());
                content.addView(MochiComponents.gap(this, 8));
                any = true;
            }
        }
        if (!any) {
            content.addView(statusPanel(unknown ? "Transfer state incomplete" : "No active transfers",
                    unknown ? "At least one registered device has not reported its active-transfer state."
                            : "Every registered device reported an empty active-transfer queue."),
                    MochiComponents.matchWrap());
        }
    }

    private void addPartialFeedWarning(LinearLayout content) {
        if (snapshot.getDevices().hasValue() && snapshot.getDevices().isStale()
                && !snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("Some device records may be missing",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        }
    }

    private View transferCard(DeviceStatusSnapshot.Transfer transfer, String deviceLabel,
                              boolean telemetryStale) {
        LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 20, 14);
        card.addView(MochiComponents.displayText(this,
                transfer.getFileName().isEmpty() ? "Unnamed file" : transfer.getFileName(),
                15, MochiPalette.INK), MochiComponents.matchWrap());
        addFactRow(card, "Device", deviceLabel);
        addFactRow(card, "Direction", transfer.getDirection().name());
        addFactRow(card, "State", transfer.getState().name()
                + (telemetryStale ? " · stale" : ""));
        addFactRow(card, "Progress updated", relativeTime(transfer.getUpdatedAtMillis()));
        addFactRow(card, "Progress", transfer.getProgressPercent().isPresent()
                ? transfer.getProgressPercent().getAsInt() + "%"
                : formatBytes(transfer.getBytesTransferred()) + " transferred · total unknown");
        if (transfer.getTotalBytes() > 0L) addFactRow(card, "Total size", formatBytes(transfer.getTotalBytes()));
        return card;
    }

    private View statusPanel(String title, String detail) {
        LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 21, 15);
        card.addView(MochiComponents.displayText(this, title, 16, MochiPalette.INK),
                MochiComponents.matchWrap());
        TextView copy = MochiComponents.bodyText(this, detail, 12, MochiPalette.MUTED);
        copy.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams params = MochiComponents.matchWrap();
        params.topMargin = dp(5);
        card.addView(copy, params);
        return card;
    }

    private void addFactRow(LinearLayout parent, String label, String value) {
        LinearLayout row = MochiComponents.row(this);
        TextView key = MochiComponents.label(this, label, 10, MochiPalette.SOFT_MUTED);
        row.addView(key, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView val = MochiComponents.bodyText(this, value, 11, MochiPalette.INK);
        val.setGravity(Gravity.RIGHT);
        row.addView(val, new LinearLayout.LayoutParams(0, -2, 1.2f));
        LinearLayout.LayoutParams params = MochiComponents.matchWrap();
        params.topMargin = dp(7);
        parent.addView(row, params);
    }

    private String availabilityLabel(DeviceStatusSnapshot.Report<?> report) {
        switch (report.getAvailability()) {
            case CURRENT: return "Live";
            case STALE: return "Stale";
            case NOT_AUTHORIZED: return "Sign in required";
            case ERROR: return "Error";
            case UNAVAILABLE: return "Unavailable";
            default: return "Unknown";
        }
    }

    private String availabilityDetail(DeviceStatusSnapshot.Report<?> report) {
        return report.getDetail().isEmpty() ? availabilityLabel(report) : report.getDetail();
    }

    private <T> String reportText(DeviceStatusSnapshot.Report<T> report,
                                  Function<T, String> formatter) {
        if (!report.hasValue()) return availabilityLabel(report);
        String value = formatter.apply(report.getValue());
        return report.isStale() ? value + " · stale" : value;
    }

    private String deviceName(DeviceStatusSnapshot.Device device) {
        if (!device.getName().isEmpty()) return device.getName();
        if (!device.getModel().isEmpty()) return device.getModel();
        return "Unknown device";
    }

    private String connectionText(DeviceStatusSnapshot.Device device) {
        return reportText(device.getConnection(), value -> value.name());
    }

    private String batteryText(DeviceStatusSnapshot.Device device) {
        if (!device.getBatteryPercent().hasValue()) return availabilityLabel(device.getBatteryPercent());
        String text = device.getBatteryPercent().getValue() + "%";
        if (device.getCharging().hasValue() && device.getCharging().getValue()) text += " · charging";
        else if (device.getCharging().hasValue()) text += " · not charging";
        if (device.getBatteryPercent().isStale() || device.getCharging().isStale()) text += " · stale";
        return text;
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

    private void addPageHeading(LinearLayout content, String title, String subtitle) {
        content.addView(MochiComponents.displayText(this, title, 27, MochiPalette.INK),
                MochiComponents.matchWrap());
        TextView detail = MochiComponents.bodyText(this, subtitle, 13, MochiPalette.MUTED);
        detail.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams params = MochiComponents.matchWrap();
        params.topMargin = dp(4);
        params.bottomMargin = dp(18);
        content.addView(detail, params);
    }

    private void buildNotes(LinearLayout content) {
        addPageHeading(content, "Notes",
                "Your lists and readable text notes, available here and on the third-device dashboard.");
        LinearLayout access = MochiComponents.card(this, MochiPalette.SURFACE_ROSE, 23, 16);
        access.addView(MochiComponents.label(this, "OWNER-SELECTED SOURCES", 10, MochiPalette.ROSE_DARK),
                MochiComponents.matchWrap());
        access.addView(MochiComponents.displayText(this, "Read only.\nAlways yours.", 19, MochiPalette.INK),
                MochiComponents.matchWrap());
        addFactRow(access, "Selected folders",
                reportText(notesSnapshot.getSelectedSourceCount(), String::valueOf));
        addFactRow(access, "Readable notes",
                reportText(notesSnapshot.getNotes(), notes -> String.valueOf(notes.size())));
        LinearLayout actions = MochiComponents.row(this);
        LinearLayout.LayoutParams actionsParams = MochiComponents.matchWrap();
        actionsParams.topMargin = dp(12);
        access.addView(actions, actionsParams);
        actions.addView(actionButton("ADD FOLDER", true), new LinearLayout.LayoutParams(0, dp(48), 1f));
        actions.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        actions.addView(actionButton("REFRESH", false), new LinearLayout.LayoutParams(0, dp(48), 1f));
        ((View) actions.getChildAt(0)).setOnClickListener(v -> { playThemeTap(); chooseNotesFolder(); });
        ((View) actions.getChildAt(2)).setOnClickListener(v -> { playThemeTap(); NotesAccessRegistry.refresh(); });
        content.addView(access, MochiComponents.matchWrap());

        content.addView(MochiComponents.gap(this, 16));
        content.addView(MochiComponents.displayText(
                this, "Accessible text notes", 19, MochiPalette.INK), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        DeviceStatusSnapshot.Report<List<NoteEntry>> report = notesSnapshot.getNotes();
        if (!report.hasValue()) {
            content.addView(statusPanel("Notes are not available yet",
                    report.getDetail().isEmpty()
                            ? "Choose a folder with Android's document picker. Only readable text documents are indexed."
                            : report.getDetail()), MochiComponents.matchWrap());
        } else {
            if (report.isStale()) {
                content.addView(statusPanel("Some notes could not be verified",
                        availabilityDetail(report)), MochiComponents.matchWrap());
            }
            if (report.getValue().isEmpty()) {
                content.addView(statusPanel("No supported notes found",
                        "The selected folders were scanned, but they contain no supported readable text documents."),
                        MochiComponents.matchWrap());
            } else {
                for (NoteEntry note : report.getValue()) {
                    content.addView(noteCard(note), MochiComponents.matchWrap());
                    content.addView(MochiComponents.gap(this, 8));
                }
            }
        }

        content.addView(MochiComponents.gap(this, 12));
        content.addView(statusPanel("What can be read",
                "Plain text, Markdown, CSV, RTF and similarly exposed text documents in folders you explicitly choose. Built-in and third-party Notes apps work only when they expose documents or allow text export."),
                MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        content.addView(statusPanel("What stays private",
                "Android app-private databases, encrypted note stores and protected Android/data or Android/obb locations cannot be bypassed or decrypted by HomeHost."),
                MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        content.addView(statusPanel("Read-only boundary",
                "Note contents are read on demand. This workspace has no create, edit or delete path."),
                MochiComponents.matchWrap());
    }

    private View noteCard(NoteEntry note) {
        LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 20, 14);
        LinearLayout top = MochiComponents.row(this);
        LinearLayout identity = MochiComponents.column(this);
        top.addView(identity, new LinearLayout.LayoutParams(0, -2, 1f));
        identity.addView(MochiComponents.displayText(this, note.getTitle(), 15, MochiPalette.INK),
                MochiComponents.matchWrap());
        identity.addView(MochiComponents.bodyText(this,
                note.getSourceLabel(), 10, MochiPalette.MUTED), MochiComponents.matchWrap());
        TextView read = actionButton("READ", false);
        read.setMinWidth(dp(62));
        read.setOnClickListener(v -> { playThemeTap(); openNote(note); });
        top.addView(read, new LinearLayout.LayoutParams(dp(76), dp(48)));
        card.addView(top, MochiComponents.matchWrap());
        addFactRow(card, "Format", note.getMimeType().isEmpty() ? "Text" : note.getMimeType());
        String size = note.getSizeBytes() < 0L ? "Unknown" : formatBytes(note.getSizeBytes());
        String modified = note.getModifiedAtMillis() > 0L
                ? relativeTime(note.getModifiedAtMillis()) : "Unknown";
        addFactRow(card, "Size / modified", size + " · " + modified);
        return card;
    }

    private TextView actionButton(String label, boolean primary) {
        TextView button = MochiComponents.bodyText(this, label, 10,
                primary ? 0xFFFFFFFF : MochiPalette.ROSE_DARK);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        button.setMinHeight(dp(48));
        button.setPadding(dp(8), dp(6), dp(8), dp(6));
        button.setBackground(MochiComponents.surface(this,
                primary ? MochiPalette.ROSE_DARK : MochiPalette.SURFACE_ROSE, 13));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(label);
        return button;
    }

    private void chooseNotesFolder() {
        if (!NotesAccessRegistry.currentSnapshot().getSelectedSourceCount().hasValue()) {
            new AlertDialog.Builder(this)
                    .setTitle("Notes access comes from HomeHost")
                    .setMessage("Open the HomeHost games app, sign in, and grant a folder there. This companion only reads the host-approved Notes feed; the cross-app bridge is not connected yet.")
                    .setPositiveButton("OPEN HOMEHOST", (dialog, which) -> openDeviceSetup())
                    .setNegativeButton("CLOSE", null)
                    .show();
            return;
        }
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(picker, REQUEST_NOTE_FOLDER);
        } catch (Exception error) {
            new AlertDialog.Builder(this)
                    .setTitle("Document picker unavailable")
                    .setMessage("Android could not open a folder picker on this device.")
                    .setPositiveButton("CLOSE", null).show();
        }
    }
    private void openNote(NoteEntry note) {
        NotesAccessRegistry.readNote(note.getId(), this::runOnUiThread, new NotesSource.ReadCallback() {
            @Override public void onRead(NoteEntry opened, String text) {
                TextView body = MochiComponents.bodyText(MochiDashboardActivity.this,
                        text, 13, MochiPalette.INK);
                body.setTextIsSelectable(true);
                body.setGravity(Gravity.TOP | Gravity.LEFT);
                body.setPadding(dp(14), dp(14), dp(14), dp(14));
                ScrollView scroll = new ScrollView(MochiDashboardActivity.this);
                scroll.setBackgroundColor(MochiPalette.SURFACE);
                scroll.addView(body, MochiComponents.matchWrap());
                new AlertDialog.Builder(MochiDashboardActivity.this)
                        .setTitle(opened.getTitle())
                        .setView(scroll)
                        .setPositiveButton("CLOSE", null).show();
            }

            @Override public void onError(String detail) {
                new AlertDialog.Builder(MochiDashboardActivity.this)
                        .setTitle("Could not read note")
                        .setMessage(detail)
                        .setPositiveButton("CLOSE", null).show();
            }
        });
    }

    private void playThemeTap() {
        if (themeAudio != null) themeAudio.playTap();
    }

    private void buildSystems(LinearLayout content) {
        addPageHeading(content, "Systems & privacy",
                "A clear view of what your devices have actually reported, and which capabilities are still unavailable.");
        addPartialFeedWarning(content);
        LinearLayout setupCard = MochiComponents.card(this, MochiPalette.SURFACE_ROSE, 21, 15);
        setupCard.addView(MochiComponents.displayText(this, "Set up this device", 18, MochiPalette.INK),
                MochiComponents.matchWrap());
        TextView setupCopy = MochiComponents.bodyText(this,
                "Connect this phone or tablet to your HomeHost account. Enter the Firebase Android app details once, sign in with the same account used on your other devices, then approve the Android permissions you choose. Hosting starts after shared-storage access is granted.",
                12, MochiPalette.MUTED);
        setupCopy.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams setupCopyParams = MochiComponents.matchWrap();
        setupCopyParams.topMargin = dp(5);
        setupCard.addView(setupCopy, setupCopyParams);
        TextView openSetup = actionButton("SET UP THIS DEVICE", true);
        openSetup.setOnClickListener(v -> openDeviceSetup());
        LinearLayout.LayoutParams openSetupParams = MochiComponents.matchWrap();
        openSetupParams.topMargin = dp(10);
        setupCard.addView(openSetup, openSetupParams);
        content.addView(setupCard, MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 10));
        if (!snapshot.getDevices().hasValue() || deviceListIncomplete()) {
            content.addView(statusPanel("Device diagnostics unavailable",
                    availabilityDetail(snapshot.getDevices())), MochiComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered devices",
                    "There are no host reports to inspect yet."), MochiComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 21, 15);
                card.addView(MochiComponents.displayText(this, deviceName(device), 16, MochiPalette.INK),
                        MochiComponents.matchWrap());
                addFactRow(card, "Device ID", abbreviateId(device.getId()));
                addFactRow(card, "Manufacturer / model",
                        joinNonEmpty(device.getManufacturer(), device.getModel()));
                addFactRow(card, "Android / app",
                        joinNonEmpty(device.getOsVersion(), device.getAppVersion()));
                addFactRow(card, "Connection", reportText(device.getConnection(), value -> value.name()));
                addFactRow(card, "Last heartbeat",
                        reportText(device.getLastSeenMillis(), this::relativeTime));
                addFactRow(card, "Battery", batteryText(device));
                addFactRow(card, "Shared storage", reportText(device.getStorage(), storage ->
                        formatBytes(storage.getUsedBytes()) + " used / " + formatBytes(storage.getTotalBytes())));
                addFactRow(card, "File access", reportText(device.getSharedStorageAccess(),
                        value -> value ? "Granted" : "Not granted"));
                addFactRow(card, "Camera permission", reportText(device.getCameraPermission(),
                        value -> value ? "Granted" : "Not granted"));
                addFactRow(card, "Microphone permission", reportText(device.getMicrophonePermission(),
                        value -> value ? "Granted" : "Not granted"));
                addFactRow(card, "Notification access", reportText(device.getNotificationAccess(),
                        value -> value ? "Granted" : "Not granted"));
                addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                        value -> value ? "Ready" : "Off"));
                addFactRow(card, "TURN fallback", reportText(device.getTurnStatus(),
                        turn -> turn.isEnabled() ? "Enabled" : "Disabled"));
                content.addView(card, MochiComponents.matchWrap());
                content.addView(MochiComponents.gap(this, 9));
            }
        }

        content.addView(MochiComponents.displayText(this, "Capability status", 19, MochiPalette.INK),
                MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        LinearLayout capabilities = MochiComponents.card(this, MochiPalette.SURFACE_LILAC, 21, 15);
        addFactRow(capabilities, "File browse / transfer", capabilityForSharedStorage());
        addFactRow(capabilities, "Camera / calls", capabilityForCalls());
        addFactRow(capabilities, "Notification access", capabilityForNotifications());
        addFactRow(capabilities, "Read-only Notes", notesCapability());
        addFactRow(capabilities, "Full messaging", "Not implemented");
        addFactRow(capabilities, "Screen sharing", "Not implemented");
        addFactRow(capabilities, "Remote input", "Not implemented");
        content.addView(capabilities, MochiComponents.matchWrap());

        content.addView(MochiComponents.gap(this, 10));
        content.addView(statusPanel("Local permission boundary",
                "The host device's Android permissions and services decide whether a capability can operate. This dashboard only displays reported state; it does not grant permissions or silently start sensors."),
                MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        content.addView(statusPanel("Account boundary",
                "Device telemetry is scoped to the signed-in HomeHost account. Signing out clears the active shared status and Notes feeds."),
                MochiComponents.matchWrap());
    }

    private void openDeviceSetup() {
        playThemeTap();
        try {
            Intent intent = getPackageManager().getLaunchIntentForPackage("com.homehost.redmipad");
            if (intent == null) throw new IllegalStateException("HomeHost launcher activity is unavailable.");
            startActivity(intent);
        } catch (Exception error) {
            new AlertDialog.Builder(this)
                    .setTitle("HomeHost isn't available")
                    .setMessage("Install the HomeHost games app, then reopen this companion to continue device setup.")
                    .setPositiveButton("CLOSE", null)
                    .show();
        }
    }

    private String capabilityForSharedStorage() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "Incomplete";
        boolean granted = false, uncertain = false;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> report = device.getSharedStorageAccess();
            if (!report.isCurrent()) { uncertain = true; continue; }
            if (report.getValue()) granted = true;
        }
        if (uncertain) return granted ? "Partial" : "Stale / unknown";
        return granted ? "Available on host" : "Permission required";
    }

    private String capabilityForCalls() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        if (deviceListIncomplete()) return "Incomplete";
        boolean ready = false, uncertain = false;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> standby = device.getCallStandbyEnabled();
            DeviceStatusSnapshot.Report<Boolean> camera = device.getCameraPermission();
            DeviceStatusSnapshot.Report<Boolean> microphone = device.getMicrophonePermission();
            if (!standby.isCurrent() || !camera.isCurrent() || !microphone.isCurrent()) {
                uncertain = true;
                continue;
            }
            if (standby.getValue() && camera.getValue() && microphone.getValue()) ready = true;
        }
        if (ready && uncertain) return "Ready on some devices";
        if (ready) return "Standby ready";
        return uncertain ? "Stale / unknown" : "Permissions or standby required";
    }

    private String capabilityForNotifications() {
        if (!snapshot.getDevices().hasValue()) return availabilityLabel(snapshot.getDevices());
        boolean uncertain = false;
        for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
            DeviceStatusSnapshot.Report<Boolean> report = device.getNotificationAccess();
            if (!report.isCurrent()) { uncertain = true; continue; }
            if (report.getValue()) return "Available on host";
        }
        return uncertain ? "Stale / unknown" : "Not enabled";
    }

    private String notesCapability() {
        if (!notesSnapshot.getSelectedSourceCount().hasValue()) return availabilityLabel(notesSnapshot.getNotes());
        int count = notesSnapshot.getSelectedSourceCount().getValue();
        if (count <= 0) return "No folder granted";
        return reportText(notesSnapshot.getNotes(), notes -> notes.size() + " readable notes");
    }

    private String abbreviateId(String id) {
        if (id == null || id.isEmpty()) return "Unknown";
        return id.length() <= 12 ? id : id.substring(0, 6) + "…" + id.substring(id.length() - 4);
    }

    private String joinNonEmpty(String... values) {
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (value == null || value.trim().isEmpty() || "—".equals(value)) continue;
            if (result.length() > 0) result.append(" · ");
            result.append(value.trim());
        }
        return result.length() == 0 ? "Unknown" : result.toString();
    }

    private void refreshNavigation() {
        navigation.removeAllViews();
        addNavItem(Page.CORE, "Core", MochiIconView.Kind.HOME);
        addNavItem(Page.NODES, "Nodes", MochiIconView.Kind.DEVICES);
        addNavItem(Page.DATA, "Data", MochiIconView.Kind.SHELF);
        addNavItem(Page.NOTES, "Notes", MochiIconView.Kind.MESSAGE);
        addNavItem(Page.COMMS, "Comms", MochiIconView.Kind.PHONE);
        addNavItem(Page.SYSTEMS, "Sys", MochiIconView.Kind.MORE);
    }

    private void addNavItem(Page target, String label, MochiIconView.Kind icon) {
        boolean selected = page == target;
        LinearLayout item = MochiComponents.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(4), dp(2), dp(4));
        if (selected) {
            GradientDrawable active = new GradientDrawable();
            active.setColor(MochiPalette.SURFACE_ROSE);
            active.setCornerRadius(dp(14));
            item.setBackground(active);
        }
        item.addView(new MochiIconView(this, icon,
                selected ? MochiPalette.ROSE_DARK : MochiPalette.SOFT_MUTED),
                new LinearLayout.LayoutParams(dp(19), dp(19)));
        TextView text = MochiComponents.label(this, label, 8.5f,
                selected ? MochiPalette.ROSE_DARK : MochiPalette.MUTED);
        LinearLayout.LayoutParams textParams = MochiComponents.wrapWrap();
        textParams.topMargin = dp(2);
        item.addView(text, textParams);
        item.setMinimumHeight(dp(48));
        item.setClickable(true);
        item.setFocusable(true);
        item.setContentDescription("Open " + label + " workspace");
        item.setOnClickListener(v -> {
            playThemeTap();
            page = target;
            renderPage();
        });
        navigation.addView(item, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
    }

    private LinearLayout.LayoutParams weightedCardParams() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    private int dp(float value) {
        return MochiComponents.dp(this, value);
    }
}
