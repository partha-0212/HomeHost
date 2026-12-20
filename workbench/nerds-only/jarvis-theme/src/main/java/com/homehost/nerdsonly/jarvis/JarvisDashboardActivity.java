package com.homehost.nerdsonly.jarvis;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** J.A.R.V.I.S. dashboard. All operational values arrive through the shared read-only status contract. */
public final class JarvisDashboardActivity extends Activity {
    private enum Page { CORE, NODES, DATA, COMMS }

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.CORE;
    private JarvisCoreView activeCore;
    private DeviceStatusSnapshot snapshot = DeviceStatusRegistry.currentSnapshot();
    private DeviceStatusSource.Subscription statusSubscription;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(JarvisPalette.CANVAS);
        getWindow().setNavigationBarColor(JarvisPalette.CANVAS);
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout root = JarvisComponents.column(this);
        root.setBackgroundColor(JarvisPalette.CANVAS);
        setContentView(root);
        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64)));

        TextView previewNotice = JarvisComponents.monoText(
                this, "LIVE TELEMETRY  /  READ ONLY", 8, JarvisPalette.CYAN);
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

    @Override protected void onResume() {
        super.onResume();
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
        dotBg.setColor(snapshot.getDevices().hasValue() ? JarvisPalette.CYAN : JarvisPalette.AMBER);
        dotBg.setShape(GradientDrawable.OVAL);
        stateRow.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(6)));
        TextView status = JarvisComponents.monoText(
                this, availabilityLabel(snapshot.getDevices()), 8,
                snapshot.getDevices().hasValue() ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.AMBER);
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
            case COMMS: buildCommsPage(content); break;
        }
        pageHost.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        refreshNavigation();
    }

    private void buildCorePage(LinearLayout content) {
        addPageHeading(content, "SYSTEM OVERVIEW",
                "One status feed, rendered through the J.A.R.V.I.S. interface.");

        HudPanel hero = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        LinearLayout heroRow = JarvisComponents.row(this);
        hero.addView(heroRow, JarvisComponents.matchWrap());
        LinearLayout copy = JarvisComponents.column(this);
        heroRow.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        copy.addView(JarvisComponents.label(this, "CONTROL LAYER"), JarvisComponents.matchWrap());
        TextView heading = JarvisComponents.displayText(
                this, "Device\nstatus.", 17, JarvisPalette.ICE);
        heading.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams headingParams = JarvisComponents.matchWrap();
        headingParams.topMargin = dp(10);
        copy.addView(heading, headingParams);
        TextView note = JarvisComponents.bodyText(this,
                "Telemetry is supplied by the authenticated HomeHost device layer.", 11, JarvisPalette.MUTED);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams = JarvisComponents.matchWrap();
        noteParams.topMargin = dp(8);
        copy.addView(note, noteParams);
        LinearLayout.LayoutParams chipParams = JarvisComponents.wrapWrap();
        chipParams.topMargin = dp(12);
        copy.addView(JarvisComponents.chip(this,
                availabilityLabel(snapshot.getDevices()), snapshot.getDevices().hasValue()
                        ? JarvisPalette.CYAN : JarvisPalette.AMBER), chipParams);
        JarvisCoreView core = new JarvisCoreView(this);
        core.setMotionEnabled(android.animation.ValueAnimator.areAnimatorsEnabled());
        activeCore = core;
        heroRow.addView(core, new LinearLayout.LayoutParams(dp(126), dp(126)));
        content.addView(hero, JarvisComponents.matchWrap());

        addGap(content, 13);
        LinearLayout metrics = JarvisComponents.row(this);
        content.addView(metrics, JarvisComponents.matchWrap());
        metrics.addView(metricCard("REGISTERED", deviceCount(), availabilityLabel(snapshot.getDevices()),
                JarvisPalette.CYAN), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        metrics.addView(metricCard("SESSIONS", activeSessionCount(), sessionCountLabel(),
                JarvisPalette.BLUE), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        metrics.addView(metricCard("TRANSFERS", activeTransferCount(), transferCountLabel(),
                JarvisPalette.AMBER), weighted());

        addGap(content, 17);
        addSectionHeader(content, "REGISTERED DEVICES", availabilityLabel(snapshot.getDevices()));
        addDeviceCards(content);

        addGap(content, 17);
        addSectionHeader(content, "OPEN AREAS", "NAVIGATION");
        LinearLayout quick = JarvisComponents.row(this);
        content.addView(quick, JarvisComponents.matchWrap());
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder, "DATA", "STORAGE",
                JarvisPalette.BLUE), weighted());
        quick.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_camera, "WATCH", "CALL VIDEO",
                JarvisPalette.AMBER), weighted());
        quick.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_phone, "CALLS", "STANDBY",
                JarvisPalette.CYAN), weighted());
    }

        private void buildNodesPage(LinearLayout content) {
        addPageHeading(content, "DEVICE MESH",
                "Registered HomeHost devices and their last reported state.");
        addDeviceCards(content);

        addGap(content, 16);
        addSectionHeader(content, "RELAY FALLBACK", "LIVE HOST REPORT");
        HudPanel network = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        if (!snapshot.getDevices().hasValue()) {
            network.addView(JarvisComponents.bodyText(this,
                    availabilityDetail(snapshot.getDevices()), 12, JarvisPalette.MUTED),
                    JarvisComponents.matchWrap());
        } else if (deviceListIncomplete()) {
            network.addView(JarvisComponents.bodyText(this,
                    availabilityDetail(snapshot.getDevices()), 12, JarvisPalette.MUTED),
                    JarvisComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            network.addView(JarvisComponents.bodyText(this,
                    "No registered devices have reported relay status.", 12, JarvisPalette.MUTED),
                    JarvisComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                network.addView(JarvisComponents.bodyText(this, deviceName(device), 12, JarvisPalette.ICE),
                        JarvisComponents.matchWrap());
                addFactRow(network, "TURN fallback",
                        reportText(device.getTurnStatus(), turn -> turn.isEnabled()
                                ? "ENABLED" : "DISABLED"));
                addFactRow(network, "Monthly relay egress",
                        reportText(device.getTurnStatus(), turn -> turn.getMonthEgressBytes() < 0L
                                ? "USAGE NOT VERIFIED"
                                : formatBytes(turn.getMonthEgressBytes()) + " / " + formatBytes(turn.getCapBytes())));
                addFactRow(network, "Relay report",
                        reportText(device.getTurnStatus(), turn -> turn.getDetail()));
                addGap(network, 8);
            }
        }
        content.addView(network, JarvisComponents.matchWrap());
    }

        private void buildDataPage(LinearLayout content) {
        addPageHeading(content, "DATA & STORAGE",
                "Capacity comes from shared storage telemetry. Files load only through an authenticated live session.");

        addSectionHeader(content, "STORAGE", availabilityLabel(snapshot.getDevices()));
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Storage telemetry unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else if (deviceListIncomplete()) {
            content.addView(statusPanel("Device records incomplete",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else if (snapshot.getDevices().getValue().isEmpty()) {
            content.addView(statusPanel("No registered devices",
                    "There are no device storage reports in this account yet."), JarvisComponents.matchWrap());
        } else {
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
                card.addView(JarvisComponents.bodyText(this, deviceName(device), 13, JarvisPalette.ICE),
                        JarvisComponents.matchWrap());
                addFactRow(card, "Shared storage", reportText(device.getStorage(), storage -> 
                        formatBytes(storage.getUsedBytes()) + " used / " + formatBytes(storage.getTotalBytes())));
                addFactRow(card, "Available", reportText(device.getStorage(), storage ->
                        formatBytes(storage.getAvailableBytes())));
                addFactRow(card, "File access", reportText(device.getSharedStorageAccess(),
                        value -> value ? "GRANTED" : "NOT GRANTED"));
                content.addView(card, JarvisComponents.matchWrap());
                addGap(content, 8);
            }
        }

        addGap(content, 12);
        addSectionHeader(content, "ACTIVE TRANSFERS", transferCountLabel());
        addTransferCards(content);

        addGap(content, 12);
        addSectionHeader(content, "LAST TRANSFER", "LATEST HOST CONFIRMATION");
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Transfer history unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else if (deviceListIncomplete()) {
            content.addView(statusPanel("Transfer history incomplete",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
        } else {
            boolean shown = false;
            for (DeviceStatusSnapshot.Device device : snapshot.getDevices().getValue()) {
                if (device.getLastTransfer().hasValue()) {
                    content.addView(transferCard(device.getLastTransfer().getValue(), deviceName(device)),
                            JarvisComponents.matchWrap());
                    shown = true;
                }
            }
            if (!shown) content.addView(statusPanel("No transfer confirmation reported",
                    "A last-transfer card appears only after the host confirms a real transfer."),
                    JarvisComponents.matchWrap());
        }

        addGap(content, 12);
        content.addView(statusPanel("Browse files",
                "A real file list is requested only after an authenticated WebRTC data channel is open. This screen does not invent folder contents."),
                JarvisComponents.matchWrap());
    }

        private void buildCommsPage(LinearLayout content) {
        addPageHeading(content, "CALLS & ACCESS",
                "Actual Android permission and call-session reports. No camera or microphone is opened by this dashboard.");
        if (!snapshot.getDevices().hasValue()) {
            content.addView(statusPanel("Device access status unavailable",
                    availabilityDetail(snapshot.getDevices())), JarvisComponents.matchWrap());
            return;
        }
        if (deviceListIncomplete()) {
            content.addView(statusPanel("Device records incomplete",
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
            card.addView(JarvisComponents.bodyText(this, deviceName(device), 13, JarvisPalette.ICE),
                    JarvisComponents.matchWrap());
            addFactRow(card, "Call standby", reportText(device.getCallStandbyEnabled(),
                    value -> value ? "READY" : "OFF"));
            addFactRow(card, "Active call", reportText(device.getActiveCall(),
                    value -> value ? "ACTIVE" : "NONE REPORTED"));
            addFactRow(card, "Camera permission", reportText(device.getCameraPermission(),
                    value -> value ? "GRANTED" : "DENIED"));
            addFactRow(card, "Microphone permission", reportText(device.getMicrophonePermission(),
                    value -> value ? "GRANTED" : "DENIED"));
            addFactRow(card, "Notification access", reportText(device.getNotificationAccess(),
                    value -> value ? "GRANTED" : "NOT GRANTED"));
            addFactRow(card, "Active sessions", reportText(device.getActiveSessionCount(),
                    value -> String.valueOf(value)));
            addSessionRows(card, device);
            content.addView(card, JarvisComponents.matchWrap());
            addGap(content, 8);
        }
        content.addView(statusPanel("Messages",
                "No message service or message history is connected to this status source. No message count is displayed."),
                JarvisComponents.matchWrap());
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
        heading.addView(JarvisComponents.chip(this, connectionText(device),
                connectionAccent(device)), JarvisComponents.wrapWrap());
        card.addView(heading, JarvisComponents.matchWrap());
        String deviceInfo = joinNonEmpty(device.getManufacturer(), device.getModel(),
                device.getPlatform(), device.getOsVersion(), "HomeHost " + emptyAsDash(device.getAppVersion()));
        if (!deviceInfo.isEmpty()) {
            TextView meta = JarvisComponents.monoText(this, deviceInfo, 7.5f, JarvisPalette.MUTED);
            LinearLayout.LayoutParams metaParams = JarvisComponents.matchWrap();
            metaParams.topMargin = dp(5);
            card.addView(meta, metaParams);
        }
        addGap(card, 9);
        addFactRow(card, "Last seen", reportText(device.getLastSeenMillis(), this::relativeTime));
        addFactRow(card, "Battery", batteryText(device));
        addFactRow(card, "Shared storage", reportText(device.getStorage(),
                storage -> formatBytes(storage.getUsedBytes()) + " / " + formatBytes(storage.getTotalBytes()) + " used"));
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

    private HudPanel transferCard(DeviceStatusSnapshot.Transfer transfer, String deviceLabel) {
        HudPanel card = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        card.addView(JarvisComponents.bodyText(this,
                transfer.getFileName().isEmpty() ? "Unnamed file" : transfer.getFileName(),
                12, JarvisPalette.ICE), JarvisComponents.matchWrap());
        addFactRow(card, "Device", deviceLabel);
        addFactRow(card, "Direction", transfer.getDirection().name());
        addFactRow(card, "State", transfer.getState().name());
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
                content.addView(transferCard(transfer, deviceName(device)), JarvisComponents.matchWrap());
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
            return report.hasValue() ? DeviceStatusSnapshot.Report.current(
                    report.getValue().size(), report.getObservedAtMillis(), report.getSource())
                    : DeviceStatusSnapshot.Report.unknown(report.getDetail(), report.getSource());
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

    private String turnValue(DeviceStatusSnapshot.TurnStatus turn) {
        if (!turn.isEnabled()) return "DISABLED";
        return "ENABLED";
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

    private View moduleTile(int icon, String name, String details, int accent) {
        HudPanel tile = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        tile.setPadding(dp(10), dp(11), dp(9), dp(10));
        tile.addView(JarvisComponents.icon(this, icon, accent),
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView title = JarvisComponents.monoText(this, name, 9, JarvisPalette.ICE);
        LinearLayout.LayoutParams titleParams = JarvisComponents.matchWrap();
        titleParams.topMargin = dp(9);
        tile.addView(title, titleParams);
        tile.addView(JarvisComponents.monoText(this, details, 7, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        return tile;
    }

    private View nodeRow(int icon, String name, String role, String status, int accent) {
        LinearLayout row = JarvisComponents.row(this);
        row.setPadding(0, dp(10), 0, dp(10));
        row.addView(JarvisComponents.iconTile(this, icon, accent, 0xFF10273A, 23),
                new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout copy = JarvisComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.leftMargin = dp(10);
        row.addView(copy, copyParams);
        copy.addView(JarvisComponents.bodyText(this, name, 12, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        copy.addView(JarvisComponents.label(this, role), JarvisComponents.matchWrap());
        TextView state = JarvisComponents.monoText(this, status, 7.5f, accent);
        state.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        row.addView(state, JarvisComponents.wrapWrap());
        return row;
    }

    private View deviceCard(String name, String role, String type, String status,
                            int samplePercent, int accent) {
        HudPanel panel = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        LinearLayout top = JarvisComponents.row(this);
        panel.addView(top, JarvisComponents.matchWrap());
        top.addView(JarvisComponents.iconTile(this, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_smartphone,
                accent, 0xFF10273A, 28), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout copy = JarvisComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.leftMargin = dp(11);
        top.addView(copy, copyParams);
        copy.addView(JarvisComponents.bodyText(this, name, 14, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        copy.addView(JarvisComponents.label(this, role), JarvisComponents.matchWrap());
        top.addView(JarvisComponents.chip(this, "SAMPLE", accent), JarvisComponents.wrapWrap());
        addGap(panel, 10);
        panel.addView(JarvisComponents.monoText(this, type, 8, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        panel.addView(JarvisComponents.monoText(this, status, 8, accent),
                JarvisComponents.matchWrap());
        addGap(panel, 10);
        JarvisMeterView meter = new JarvisMeterView(this, samplePercent / 100f);
        meter.setAccent(accent);
        panel.addView(meter, new LinearLayout.LayoutParams(-1, dp(5)));
        return panel;
    }

    private View statusLine(int icon, String title, String state, int accent) {
        LinearLayout row = JarvisComponents.row(this);
        row.setPadding(0, dp(9), 0, dp(9));
        row.addView(JarvisComponents.icon(this, icon, accent),
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout copy = JarvisComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.leftMargin = dp(11);
        row.addView(copy, copyParams);
        copy.addView(JarvisComponents.bodyText(this, title, 11, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        copy.addView(JarvisComponents.monoText(this, state, 7.5f, accent),
                JarvisComponents.matchWrap());
        return row;
    }

    private View storageRow(String label, String values, float value, int accent) {
        LinearLayout group = JarvisComponents.column(this);
        LinearLayout top = JarvisComponents.row(this);
        group.addView(top, JarvisComponents.matchWrap());
        top.addView(JarvisComponents.label(this, label),
                new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(JarvisComponents.monoText(this, values, 8, JarvisPalette.ICE),
                JarvisComponents.wrapWrap());
        JarvisMeterView meter = new JarvisMeterView(this, value);
        meter.setAccent(accent);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(5));
        params.topMargin = dp(8);
        group.addView(meter, params);
        return group;
    }

    private View fileRow(String name, String details) {
        LinearLayout row = JarvisComponents.row(this);
        row.setPadding(0, dp(9), 0, dp(9));
        row.addView(JarvisComponents.iconTile(this, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder,
                JarvisPalette.BLUE, 0xFF10273A, 21),
                new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout copy = JarvisComponents.column(this);
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.leftMargin = dp(10);
        row.addView(copy, copyParams);
        copy.addView(JarvisComponents.bodyText(this, name, 11, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        copy.addView(JarvisComponents.monoText(this, details, 7.5f, JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        row.addView(JarvisComponents.monoText(this, "›", 19, JarvisPalette.CYAN),
                JarvisComponents.wrapWrap());
        return row;
    }

    private View logRow(String time, String message, int accent) {
        LinearLayout row = JarvisComponents.row(this);
        View dot = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(accent);
        dot.setBackground(bg);
        row.addView(dot, new LinearLayout.LayoutParams(dp(5), dp(5)));
        TextView timestamp = JarvisComponents.monoText(this, time, 7.5f, JarvisPalette.MUTED);
        LinearLayout.LayoutParams timeParams = JarvisComponents.wrapWrap();
        timeParams.leftMargin = dp(8);
        row.addView(timestamp, timeParams);
        TextView text = JarvisComponents.bodyText(this, message, 10, JarvisPalette.ICE);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1f);
        textParams.leftMargin = dp(9);
        row.addView(text, textParams);
        return row;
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
        addNavItem(Page.COMMS, "COMMS", com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_message);
    }

    private void addNavItem(Page target, String label, int icon) {
        boolean selected = page == target;
        LinearLayout item = JarvisComponents.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(7), dp(5), dp(7), dp(4));
        if (selected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x222A99B6);
            bg.setCornerRadius(dp(4));
            bg.setStroke(dp(1), 0x8840C7E4);
            item.setBackground(bg);
        }
        item.addView(JarvisComponents.icon(this, icon,
                selected ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.MUTED),
                new LinearLayout.LayoutParams(dp(19), dp(19)));
        TextView caption = JarvisComponents.monoText(this, label, 7.5f,
                selected ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.MUTED);
        LinearLayout.LayoutParams captionParams = JarvisComponents.wrapWrap();
        captionParams.topMargin = dp(4);
        item.addView(caption, captionParams);
        item.setMinimumHeight(dp(48));
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(view -> { page = target; renderPage(); });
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
