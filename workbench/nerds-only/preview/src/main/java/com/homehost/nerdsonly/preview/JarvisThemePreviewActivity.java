package com.homehost.nerdsonly.preview;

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

/** Visual-only tour of the J.A.R.V.I.S. skin. All displayed values are samples. */
public final class JarvisThemePreviewActivity extends Activity {
    private enum Page { CORE, NODES, DATA, COMMS }

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.CORE;
    private JarvisCoreView activeCore;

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
                this, "DESIGN PREVIEW  /  SAMPLE DATA ONLY", 8, JarvisPalette.AMBER);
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
        TextView local = JarvisComponents.monoText(this, "LOCAL NODE", 8, JarvisPalette.MUTED);
        local.setGravity(Gravity.RIGHT);
        state.addView(local, JarvisComponents.matchWrap());
        LinearLayout stateRow = JarvisComponents.row(this);
        stateRow.setGravity(Gravity.RIGHT);
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setColor(JarvisPalette.CYAN);
        dotBg.setShape(GradientDrawable.OVAL);
        stateRow.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(6)));
        TextView status = JarvisComponents.monoText(this, "PREVIEW", 8, JarvisPalette.CYAN_BRIGHT);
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
                "A single view of the connected workspace.");

        HudPanel hero = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        LinearLayout heroRow = JarvisComponents.row(this);
        hero.addView(heroRow, JarvisComponents.matchWrap());
        LinearLayout copy = JarvisComponents.column(this);
        heroRow.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        copy.addView(JarvisComponents.label(this, "CONTROL LAYER"), JarvisComponents.matchWrap());
        TextView heading = JarvisComponents.displayText(
                this, "Systems\nin formation.", 17, JarvisPalette.ICE);
        heading.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams headingParams = JarvisComponents.matchWrap();
        headingParams.topMargin = dp(10);
        copy.addView(heading, headingParams);
        TextView note = JarvisComponents.bodyText(this,
                "The workspace, organised around your devices.", 11, JarvisPalette.MUTED);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams = JarvisComponents.matchWrap();
        noteParams.topMargin = dp(8);
        copy.addView(note, noteParams);
        LinearLayout.LayoutParams chipParams = JarvisComponents.wrapWrap();
        chipParams.topMargin = dp(12);
        copy.addView(JarvisComponents.chip(this, "VISUAL MODEL", JarvisPalette.CYAN), chipParams);
        JarvisCoreView core = new JarvisCoreView(this);
        core.setMotionEnabled(android.animation.ValueAnimator.areAnimatorsEnabled());
        activeCore = core;
        heroRow.addView(core, new LinearLayout.LayoutParams(dp(126), dp(126)));
        content.addView(hero, JarvisComponents.matchWrap());

        addGap(content, 13);
        LinearLayout metrics = JarvisComponents.row(this);
        content.addView(metrics, JarvisComponents.matchWrap());
        metrics.addView(metricCard("NODES", "02", "SAMPLE", JarvisPalette.CYAN), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        metrics.addView(metricCard("TRANSFER", "68%", "SAMPLE", JarvisPalette.BLUE), weighted());
        metrics.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        metrics.addView(metricCard("MODULES", "04", "DEFINED", JarvisPalette.AMBER), weighted());

        addGap(content, 17);
        addSectionHeader(content, "CONNECTED NODES", "02 / MOCK");
        HudPanel nodes = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        nodes.addView(nodeRow(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_smartphone,
                "Galaxy M06 5G", "PRIMARY DEVICE", "LINKED · SAMPLE", JarvisPalette.GREEN),
                JarvisComponents.matchWrap());
        nodes.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        nodes.addView(nodeRow(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_smartphone,
                "Redmi Pad", "SECONDARY DEVICE", "LINKED · SAMPLE", JarvisPalette.GREEN),
                JarvisComponents.matchWrap());
        content.addView(nodes, JarvisComponents.matchWrap());

        addGap(content, 17);
        addSectionHeader(content, "QUICK SYSTEMS", "PRESENTATION ONLY");
        LinearLayout quick = JarvisComponents.row(this);
        content.addView(quick, JarvisComponents.matchWrap());
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder, "DATA", "FILES",
                JarvisPalette.BLUE), weighted());
        quick.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_camera, "WATCH", "CAMERAS",
                JarvisPalette.AMBER), weighted());
        quick.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        quick.addView(moduleTile(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_message, "COMMS", "VOICE",
                JarvisPalette.CYAN), weighted());

        addGap(content, 17);
        HudPanel log = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        log.addView(JarvisComponents.label(this, "SYSTEM LOG  /  SAMPLE"),
                JarvisComponents.matchWrap());
        addGap(log, 8);
        log.addView(logRow("08:42:16", "Workspace profile loaded", JarvisPalette.GREEN),
                JarvisComponents.matchWrap());
        log.addView(logRow("08:42:10", "Local node map initialised", JarvisPalette.CYAN),
                JarvisComponents.matchWrap());
        content.addView(log, JarvisComponents.matchWrap());
    }

    private void buildNodesPage(LinearLayout content) {
        addPageHeading(content, "DEVICE MESH", "A clear view of the devices in your workspace.");
        HudPanel topology = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        topology.addView(JarvisComponents.label(this, "LOCAL TOPOLOGY / SAMPLE"),
                JarvisComponents.matchWrap());
        topology.addView(new JarvisNodeMapView(this),
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(142)));
        content.addView(topology, JarvisComponents.matchWrap());
        addGap(content, 12);
        content.addView(deviceCard("Galaxy M06 5G", "PRIMARY NODE", "ANDROID PHONE",
                "LOCAL LINK / SAMPLE", 82, JarvisPalette.CYAN), JarvisComponents.matchWrap());
        addGap(content, 10);
        content.addView(deviceCard("Redmi Pad", "SECONDARY NODE", "ANDROID TABLET",
                "LOCAL LINK / SAMPLE", 64, JarvisPalette.BLUE), JarvisComponents.matchWrap());
        addGap(content, 16);

        HudPanel security = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        security.addView(JarvisComponents.label(this, "TRUST & PERMISSIONS"),
                JarvisComponents.matchWrap());
        addGap(security, 10);
        security.addView(statusLine(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_shield,
                "Access boundary", "APP-LOCAL / SAMPLE", JarvisPalette.GREEN),
                JarvisComponents.matchWrap());
        security.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        security.addView(statusLine(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_network,
                "Network path", "NOT CONNECTED IN PREVIEW", JarvisPalette.AMBER),
                JarvisComponents.matchWrap());
        security.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        security.addView(statusLine(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_activity,
                "Device services", "AWAITING LIVE STATE", JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        content.addView(security, JarvisComponents.matchWrap());
        addGap(content, 14);
        TextView note = JarvisComponents.bodyText(this,
                "The finished UI will render the actual pairing, authorisation and permission state supplied by the device layer.",
                11, JarvisPalette.MUTED);
        note.setLineSpacing(dp(3), 1f);
        content.addView(note, JarvisComponents.matchWrap());
    }

    private void buildDataPage(LinearLayout content) {
        addPageHeading(content, "DATA TRANSFER", "Files and movement, without visual clutter.");
        HudPanel transfer = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        LinearLayout top = JarvisComponents.row(this);
        transfer.addView(top, JarvisComponents.matchWrap());
        top.addView(JarvisComponents.iconTile(this, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_folder,
                JarvisPalette.CYAN, 0xFF102B3C, 42), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout fileInfo = JarvisComponents.column(this);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(0, -2, 1f);
        infoParams.leftMargin = dp(10);
        top.addView(fileInfo, infoParams);
        fileInfo.addView(JarvisComponents.bodyText(this, "Trip photos.zip", 13, JarvisPalette.ICE),
                JarvisComponents.matchWrap());
        fileInfo.addView(JarvisComponents.label(this, "OUTGOING · MOCK"),
                JarvisComponents.matchWrap());
        top.addView(JarvisComponents.chip(this, "68%", JarvisPalette.CYAN),
                JarvisComponents.wrapWrap());
        addGap(transfer, 14);
        LinearLayout progressLabels = JarvisComponents.row(this);
        progressLabels.addView(JarvisComponents.monoText(
                this, "TRANSFER PROGRESS", 8, JarvisPalette.MUTED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        progressLabels.addView(JarvisComponents.monoText(
                this, "68 / 100", 8, JarvisPalette.CYAN_BRIGHT), JarvisComponents.wrapWrap());
        transfer.addView(progressLabels, JarvisComponents.matchWrap());
        JarvisMeterView progress = new JarvisMeterView(this, 0.68f);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(7));
        progressParams.topMargin = dp(8);
        transfer.addView(progress, progressParams);
        content.addView(transfer, JarvisComponents.matchWrap());

        addGap(content, 17);
        addSectionHeader(content, "STORAGE ALLOCATION", "ILLUSTRATIVE VALUES");
        HudPanel storage = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        storage.addView(storageRow("PHONE STORAGE", "64.2 GB / 128 GB", 0.50f,
                JarvisPalette.CYAN), JarvisComponents.matchWrap());
        addGap(storage, 13);
        storage.addView(storageRow("TABLET STORAGE", "81.0 GB / 128 GB", 0.63f,
                JarvisPalette.BLUE), JarvisComponents.matchWrap());
        content.addView(storage, JarvisComponents.matchWrap());

        addGap(content, 17);
        addSectionHeader(content, "RECENT FILE INDEX", "SAMPLE DATA");
        HudPanel files = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        files.addView(fileRow("Class notes.pdf", "PDF · 2.4 MB"), JarvisComponents.matchWrap());
        files.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        files.addView(fileRow("Weekend moments", "12 IMAGES · 38 MB"),
                JarvisComponents.matchWrap());
        files.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        files.addView(fileRow("Project archive", "ZIP · 610 MB"), JarvisComponents.matchWrap());
        content.addView(files, JarvisComponents.matchWrap());
    }

    private void buildCommsPage(LinearLayout content) {
        addPageHeading(content, "COMMUNICATIONS", "A private line between your devices.");
        HudPanel watch = JarvisComponents.panel(this, JarvisPalette.SURFACE_RAISED);
        watch.addView(JarvisComponents.label(this, "HOME WATCH"), JarvisComponents.matchWrap());
        addGap(watch, 12);
        LinearLayout watchRow = JarvisComponents.row(this);
        watch.addView(watchRow, JarvisComponents.matchWrap());
        watchRow.addView(JarvisComponents.iconTile(this, com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_camera,
                JarvisPalette.BLUE, 0xFF10273A, 46), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout watchCopy = JarvisComponents.column(this);
        LinearLayout.LayoutParams watchCopyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        watchCopyParams.leftMargin = dp(11);
        watchRow.addView(watchCopy, watchCopyParams);
        watchCopy.addView(JarvisComponents.bodyText(
                this, "Camera access", 13, JarvisPalette.ICE), JarvisComponents.matchWrap());
        watchCopy.addView(JarvisComponents.monoText(
                this, "PRIVATE BY DEFAULT", 8, JarvisPalette.MUTED), JarvisComponents.matchWrap());
        watchRow.addView(JarvisComponents.chip(this, "OFF / MOCK", JarvisPalette.AMBER),
                JarvisComponents.wrapWrap());
        addGap(watch, 12);
        TextView watchText = JarvisComponents.bodyText(this,
                "A deliberate, permission-led entry point. No camera is accessed by this preview.",
                11, JarvisPalette.MUTED);
        watchText.setLineSpacing(dp(3), 1f);
        watch.addView(watchText, JarvisComponents.matchWrap());
        addGap(watch, 12);
        watch.addView(JarvisComponents.action(this, "OPEN HOME WATCH", true),
                JarvisComponents.matchWrap());
        content.addView(watch, JarvisComponents.matchWrap());

        addGap(content, 12);
        HudPanel comms = JarvisComponents.panel(this, JarvisPalette.SURFACE);
        comms.addView(JarvisComponents.label(this, "MESSAGES & CALLS"),
                JarvisComponents.matchWrap());
        addGap(comms, 12);
        comms.addView(statusLine(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_message,
                "Secure messages", "READY FOR SERVICE WIRING", JarvisPalette.CYAN),
                JarvisComponents.matchWrap());
        comms.addView(JarvisComponents.divider(this), new LinearLayout.LayoutParams(-1, dp(1)));
        comms.addView(statusLine(com.homehost.nerdsonly.jarvis.R.drawable.ic_jarvis_phone,
                "Voice call", "NO ACTIVE SESSION", JarvisPalette.MUTED),
                JarvisComponents.matchWrap());
        addGap(comms, 12);
        LinearLayout actions = JarvisComponents.row(this);
        actions.addView(JarvisComponents.action(this, "MESSAGES", false),
                new LinearLayout.LayoutParams(0, dp(44), 1f));
        actions.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
        actions.addView(JarvisComponents.action(this, "CALL", false),
                new LinearLayout.LayoutParams(0, dp(44), 1f));
        comms.addView(actions, JarvisComponents.matchWrap());
        content.addView(comms, JarvisComponents.matchWrap());

        addGap(content, 15);
        TextView foot = JarvisComponents.bodyText(this,
                "The live app will show the real account, device, permission and call-session state here.",
                11, JarvisPalette.MUTED);
        foot.setLineSpacing(dp(3), 1f);
        content.addView(foot, JarvisComponents.matchWrap());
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
