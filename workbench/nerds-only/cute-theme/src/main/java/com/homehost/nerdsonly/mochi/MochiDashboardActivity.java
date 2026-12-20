package com.homehost.nerdsonly.mochi;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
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

import java.util.List;
import java.util.function.Function;

/** Mochi dashboard. Values come only from the shared read-only device-status contract. */
public final class MochiDashboardActivity extends Activity {
    private enum Page { HOME, DEVICES, SHELF, CONNECT }

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.HOME;
    private DeviceStatusSnapshot snapshot = DeviceStatusRegistry.currentSnapshot();
    private DeviceStatusSource.Subscription statusSubscription;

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

        renderPage();
    }

    @Override protected void onStart() {
        super.onStart();
        statusSubscription = DeviceStatusRegistry.observe(this::runOnUiThread, next -> {
            snapshot = next;
            if (!isFinishing() && pageHost != null) renderPage();
        });
    }

    @Override protected void onStop() {
        if (statusSubscription != null) {
            statusSubscription.close();
            statusSubscription = null;
        }
        super.onStop();
    }

    private View buildHeader() {
        LinearLayout header = MochiComponents.row(this);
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
                this, "a cozy little control room", 11, MochiPalette.MUTED),
                MochiComponents.matchWrap());

        FrameLayout bellHolder = new FrameLayout(this);
        bellHolder.setBackground(MochiComponents.surface(this, MochiPalette.SURFACE, 20));
        MochiIconView bell = new MochiIconView(this, MochiIconView.Kind.BELL,
                MochiPalette.MUTED);
        bellHolder.addView(bell, new FrameLayout.LayoutParams(
                dp(22), dp(22), Gravity.CENTER));
        header.addView(bellHolder, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return header;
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
            case HOME: buildHome(content); break;
            case DEVICES: buildDevices(content); break;
            case SHELF: buildShelf(content); break;
            case CONNECT: buildConnect(content); break;
        }
        pageHost.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        refreshNavigation();
    }

    private void buildHome(LinearLayout content) {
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
        cards.addView(buildSpaceCard("Devices", "Your phones,\ntogether",
                MochiPalette.SURFACE_LILAC, MochiPalette.LILAC,
                MochiIconView.Kind.DEVICES), weightedCardParams());
        cards.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        cards.addView(buildSpaceCard("Shared shelf", "Files in one\ntidy place",
                MochiPalette.SURFACE_MINT, MochiPalette.MINT,
                MochiIconView.Kind.SHELF), weightedCardParams());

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

    private View buildSpaceCard(String title, String subtitle, int background, int accent,
                                MochiIconView.Kind icon) {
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
        return card;
    }

    private void buildDevices(LinearLayout content) {
        addPageHeading(content, "Your little team",
                "Registered devices and their actual reported state.");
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

        private void buildShelf(LinearLayout content) {
        addPageHeading(content, "Shared shelf",
                "Real storage capacity and transfer activity from your registered hosts.");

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
                    content.addView(transferCard(device.getLastTransfer().getValue(), deviceName(device)),
                            MochiComponents.matchWrap());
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

        private View buildFolderCard(String title, String subtitle, int fill) {
        LinearLayout card = MochiComponents.column(this);
        card.setPadding(dp(12), dp(13), dp(10), dp(13));
        card.setBackground(MochiComponents.surface(this, fill, 20));
        MochiIconView icon = new MochiIconView(
                this, MochiIconView.Kind.SHELF, MochiPalette.COCOA);
        card.addView(icon, new LinearLayout.LayoutParams(dp(25), dp(25)));
        TextView name = MochiComponents.displayText(this, title, 15, MochiPalette.INK);
        LinearLayout.LayoutParams nameParams = MochiComponents.matchWrap();
        nameParams.topMargin = dp(11);
        card.addView(name, nameParams);
        TextView items = MochiComponents.bodyText(this, subtitle, 10, MochiPalette.MUTED);
        LinearLayout.LayoutParams itemsParams = MochiComponents.matchWrap();
        itemsParams.topMargin = dp(3);
        card.addView(items, itemsParams);
        return card;
    }

    private View buildFileRow(String title, String subtitle, int iconFill) {
        LinearLayout row = MochiComponents.row(this);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(MochiComponents.surface(this, MochiPalette.SURFACE, 17));
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(MochiComponents.surface(this, iconFill, 13));
        MochiIconView icon = new MochiIconView(
                this, MochiIconView.Kind.SHELF, MochiPalette.COCOA);
        tile.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        row.addView(tile, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout copy = MochiComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        copyParams.leftMargin = dp(10);
        row.addView(copy, copyParams);
        copy.addView(MochiComponents.label(this, title, 13, MochiPalette.INK),
                MochiComponents.matchWrap());
        copy.addView(MochiComponents.bodyText(this, subtitle, 10, MochiPalette.MUTED),
                MochiComponents.matchWrap());
        return row;
    }

    private void buildConnect(LinearLayout content) {
        addPageHeading(content, "Stay close, softly",
                "Permission and call readiness reported by each device. No camera or microphone starts here.");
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
                content.addView(transferCard(transfer, deviceName(device)), MochiComponents.matchWrap());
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

    private View transferCard(DeviceStatusSnapshot.Transfer transfer, String deviceLabel) {
        LinearLayout card = MochiComponents.card(this, MochiPalette.SURFACE, 20, 14);
        card.addView(MochiComponents.displayText(this,
                transfer.getFileName().isEmpty() ? "Unnamed file" : transfer.getFileName(),
                15, MochiPalette.INK), MochiComponents.matchWrap());
        addFactRow(card, "Device", deviceLabel);
        addFactRow(card, "Direction", transfer.getDirection().name());
        addFactRow(card, "State", transfer.getState().name());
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

    private void refreshNavigation() {
        navigation.removeAllViews();
        addNavItem(Page.HOME, "Home", MochiIconView.Kind.HOME);
        addNavItem(Page.DEVICES, "Devices", MochiIconView.Kind.DEVICES);
        addNavItem(Page.SHELF, "Shelf", MochiIconView.Kind.SHELF);
        addNavItem(Page.CONNECT, "Connect", MochiIconView.Kind.PHONE);
    }

    private void addNavItem(Page target, String label, MochiIconView.Kind icon) {
        boolean selected = page == target;
        LinearLayout item = MochiComponents.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (selected) {
            GradientDrawable active = new GradientDrawable();
            active.setColor(MochiPalette.SURFACE_ROSE);
            active.setCornerRadius(dp(18));
            item.setBackground(active);
        }
        item.addView(new MochiIconView(this, icon,
                selected ? MochiPalette.ROSE_DARK : MochiPalette.SOFT_MUTED),
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView text = MochiComponents.label(this, label, 10,
                selected ? MochiPalette.ROSE_DARK : MochiPalette.MUTED);
        LinearLayout.LayoutParams textParams = MochiComponents.wrapWrap();
        textParams.topMargin = dp(3);
        item.addView(text, textParams);
        item.setMinimumHeight(dp(48));
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(v -> {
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
