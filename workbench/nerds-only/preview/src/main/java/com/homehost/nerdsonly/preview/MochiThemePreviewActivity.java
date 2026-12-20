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

import com.homehost.nerdsonly.mochi.MochiComponents;
import com.homehost.nerdsonly.mochi.MochiIconView;
import com.homehost.nerdsonly.mochi.MochiMascotView;
import com.homehost.nerdsonly.mochi.MochiPalette;
import com.homehost.nerdsonly.mochi.MochiProgressView;

/**
 * Visual-only tour of the Mochi skin. Navigation changes sample layouts only;
 * no device, camera, or file operation is performed from this preview.
 */
public final class MochiThemePreviewActivity extends Activity {
    private enum Page { HOME, DEVICES, SHELF, CONNECT }

    private FrameLayout pageHost;
    private LinearLayout navigation;
    private Page page = Page.HOME;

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
        content.addView(MochiComponents.gap(this, 25));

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
                "The phones that make your home setup feel connected.");
        LinearLayout empty = MochiComponents.card(this, MochiPalette.SURFACE, 26, 17);
        empty.addView(new MochiMascotView(this, MochiMascotView.Scene.DEVICES),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(172)));
        TextView title = MochiComponents.displayText(
                this, "Your team is waiting", 21, MochiPalette.INK);
        title.setGravity(Gravity.CENTER);
        empty.addView(title, MochiComponents.matchWrap());
        TextView detail = MochiComponents.bodyText(this,
                "When another phone is linked, its connection and available tools will settle in here.",
                13, MochiPalette.MUTED);
        detail.setGravity(Gravity.CENTER);
        detail.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams detailParams = MochiComponents.matchWrap();
        detailParams.topMargin = dp(7);
        detailParams.leftMargin = dp(4);
        detailParams.rightMargin = dp(4);
        empty.addView(detail, detailParams);
        empty.addView(MochiComponents.gap(this, 16));
        empty.addView(MochiComponents.button(this, "Pair a device", true),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        content.addView(empty, MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 16));
        TextView helper = MochiComponents.bodyText(this,
                "Connection state, permissions and device details will use this same calm card language.",
                12, MochiPalette.SOFT_MUTED);
        helper.setGravity(Gravity.CENTER);
        helper.setLineSpacing(dp(3), 1f);
        content.addView(helper, MochiComponents.matchWrap());
    }

    private void buildShelf(LinearLayout content) {
        addPageHeading(content, "Shared shelf",
                "A tidy home for the things you move between devices.");

        content.addView(MochiComponents.displayText(
                this, "Your folders", 18, MochiPalette.INK), MochiComponents.matchWrap());
        LinearLayout folders = MochiComponents.row(this);
        LinearLayout.LayoutParams foldersParams = MochiComponents.matchWrap();
        foldersParams.topMargin = dp(10);
        content.addView(folders, foldersParams);
        folders.addView(buildFolderCard("Everyday", "8 items", MochiPalette.SURFACE_WARM),
                weightedCardParams());
        folders.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
        folders.addView(buildFolderCard("Study stuff", "12 items", MochiPalette.SURFACE_LILAC),
                weightedCardParams());

        TextView transferHeading = MochiComponents.displayText(
                this, "Recent transfer", 18, MochiPalette.INK);
        LinearLayout.LayoutParams transferHeadingParams = MochiComponents.matchWrap();
        transferHeadingParams.topMargin = dp(22);
        content.addView(transferHeading, transferHeadingParams);

        LinearLayout transfer = MochiComponents.card(this, MochiPalette.SURFACE, 22, 15);
        LinearLayout transferTop = MochiComponents.row(this);
        transfer.addView(transferTop, MochiComponents.matchWrap());
        FrameLayout fileTile = new FrameLayout(this);
        fileTile.setBackground(MochiComponents.surface(this, MochiPalette.SURFACE_ROSE, 14));
        MochiIconView fileIcon = new MochiIconView(
                this, MochiIconView.Kind.SHELF, MochiPalette.ROSE_DARK);
        fileTile.addView(fileIcon, new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER));
        transferTop.addView(fileTile, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout fileCopy = MochiComponents.column(this);
        LinearLayout.LayoutParams fileCopyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        fileCopyParams.leftMargin = dp(11);
        transferTop.addView(fileCopy, fileCopyParams);
        fileCopy.addView(MochiComponents.label(
                this, "Trip photos.zip", 14, MochiPalette.INK), MochiComponents.matchWrap());
        fileCopy.addView(MochiComponents.bodyText(
                this, "Sending to your other phone", 11, MochiPalette.MUTED),
                MochiComponents.matchWrap());
        transfer.addView(MochiComponents.gap(this, 14));

        LinearLayout progressLabels = MochiComponents.row(this);
        progressLabels.addView(MochiComponents.bodyText(
                this, "Almost there", 11, MochiPalette.MUTED),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        progressLabels.addView(MochiComponents.label(
                this, "68%", 11, MochiPalette.ROSE_DARK), MochiComponents.wrapWrap());
        transfer.addView(progressLabels, MochiComponents.matchWrap());
        MochiProgressView progress = new MochiProgressView(this, 0.68f);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(7));
        progressParams.topMargin = dp(7);
        transfer.addView(progress, progressParams);
        content.addView(transfer, MochiComponents.matchWrap());

        TextView recentHeading = MochiComponents.displayText(
                this, "On your shelf", 18, MochiPalette.INK);
        LinearLayout.LayoutParams recentHeadingParams = MochiComponents.matchWrap();
        recentHeadingParams.topMargin = dp(22);
        content.addView(recentHeading, recentHeadingParams);
        content.addView(buildFileRow("Class notes.pdf", "PDF  ·  2.4 MB",
                MochiPalette.SURFACE_LILAC), MochiComponents.matchWrap());
        content.addView(MochiComponents.gap(this, 8));
        content.addView(buildFileRow("Weekend moments", "12 photos",
                MochiPalette.SURFACE_MINT), MochiComponents.matchWrap());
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
                "Little ways to check in with your home.");

        LinearLayout camera = MochiComponents.card(this, MochiPalette.SURFACE_LILAC, 24, 16);
        LinearLayout cameraTop = MochiComponents.row(this);
        camera.addView(cameraTop, MochiComponents.matchWrap());
        FrameLayout cameraTile = new FrameLayout(this);
        cameraTile.setBackground(MochiComponents.surface(this, 0xFFE4DDF8, 14));
        MochiIconView cameraIcon = new MochiIconView(
                this, MochiIconView.Kind.CAMERA, MochiPalette.LILAC);
        cameraTile.addView(cameraIcon, new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER));
        cameraTop.addView(cameraTile, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout cameraCopy = MochiComponents.column(this);
        LinearLayout.LayoutParams cameraCopyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cameraCopyParams.leftMargin = dp(11);
        cameraTop.addView(cameraCopy, cameraCopyParams);
        cameraCopy.addView(MochiComponents.displayText(
                this, "Home watch", 18, MochiPalette.INK), MochiComponents.matchWrap());
        cameraCopy.addView(MochiComponents.chip(
                this, "PRIVATE BY DEFAULT", 0xFFE4DDF8, MochiPalette.LILAC),
                MochiComponents.wrapWrap());
        TextView cameraBody = MochiComponents.bodyText(this,
                "Your cameras stay quiet until you choose to view them.",
                12, MochiPalette.MUTED);
        cameraBody.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams cameraBodyParams = MochiComponents.matchWrap();
        cameraBodyParams.topMargin = dp(14);
        camera.addView(cameraBody, cameraBodyParams);
        camera.addView(MochiComponents.gap(this, 13));
        camera.addView(MochiComponents.button(this, "Open home watch", true),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        content.addView(camera, MochiComponents.matchWrap());

        LinearLayout connect = MochiComponents.card(this, MochiPalette.SURFACE, 24, 16);
        LinearLayout connectTop = MochiComponents.row(this);
        connect.addView(connectTop, MochiComponents.matchWrap());
        FrameLayout messageTile = new FrameLayout(this);
        messageTile.setBackground(MochiComponents.surface(this, MochiPalette.SURFACE_ROSE, 14));
        messageTile.addView(new MochiIconView(
                this, MochiIconView.Kind.MESSAGE, MochiPalette.ROSE_DARK),
                new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        connectTop.addView(messageTile, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout connectCopy = MochiComponents.column(this);
        LinearLayout.LayoutParams connectCopyParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        connectCopyParams.leftMargin = dp(11);
        connectTop.addView(connectCopy, connectCopyParams);
        connectCopy.addView(MochiComponents.displayText(
                this, "Messages & calls", 18, MochiPalette.INK), MochiComponents.matchWrap());
        connectCopy.addView(MochiComponents.bodyText(
                this, "Quick notes and voice check-ins between your phones.",
                12, MochiPalette.MUTED), MochiComponents.matchWrap());
        LinearLayout actions = MochiComponents.row(this);
        LinearLayout.LayoutParams actionsParams = MochiComponents.matchWrap();
        actionsParams.topMargin = dp(16);
        connect.addView(actions, actionsParams);
        actions.addView(MochiComponents.button(this, "Messages", false),
                new LinearLayout.LayoutParams(0, dp(48), 1f));
        actions.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
        actions.addView(MochiComponents.button(this, "Call", false),
                new LinearLayout.LayoutParams(0, dp(48), 1f));
        content.addView(MochiComponents.gap(this, 14));
        content.addView(connect, MochiComponents.matchWrap());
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
