package com.homehost.redmipad;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/** A small, deterministic back stack for the nested Settings application. */
public final class SettingsNavigator {
    public enum Page { HOME, CATEGORY, DETAIL, GAME, NERDS }

    public static final class Route {
        private final Page page;
        private final String categoryId;
        private final String itemId;

        private Route(Page page, String categoryId, String itemId) {
            this.page = page;
            this.categoryId = categoryId;
            this.itemId = itemId;
        }

        public static Route home() { return new Route(Page.HOME, null, null); }
        public static Route category(String id) {
            return new Route(Page.CATEGORY, require(id), null);
        }
        public static Route detail(String categoryId, String itemId) {
            return new Route(Page.DETAIL, require(categoryId), require(itemId));
        }
        public static Route game(String gameId) {
            return new Route(Page.GAME, require(gameId), null);
        }
        public static Route nerds() { return new Route(Page.NERDS, null, null); }

        public Page page() { return page; }
        public String categoryId() { return categoryId; }
        public String itemId() { return itemId; }

        private String encode() {
            if (page == Page.CATEGORY || page == Page.GAME) return page.name() + ":" + categoryId;
            if (page == Page.DETAIL) return page.name() + ":" + categoryId + ":" + itemId;
            return page.name();
        }

        private static Route decode(String value) {
            if (value == null || value.trim().isEmpty()) return home();
            String[] parts = value.split(":", 3);
            try {
                Page page = Page.valueOf(parts[0]);
                if (page == Page.CATEGORY && parts.length == 2) return category(parts[1]);
                if (page == Page.GAME && parts.length == 2) return game(parts[1]);
                if (page == Page.NERDS && parts.length == 1) return nerds();
                if (page == Page.DETAIL && parts.length == 3) return detail(parts[1], parts[2]);
                return home();
            } catch (IllegalArgumentException ignored) {
                return home();
            }
        }

        private static String require(String value) {
            if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException("Route id is required");
            return value;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Route)) return false;
            Route route = (Route) other;
            return page == route.page && Objects.equals(categoryId, route.categoryId)
                    && Objects.equals(itemId, route.itemId);
        }

        @Override public int hashCode() { return Objects.hash(page, categoryId, itemId); }
        @Override public String toString() { return encode(); }
    }

    private final Deque<Route> history = new ArrayDeque<>();
    private Route current = Route.home();

    public Route current() { return current; }
    public int historySize() { return history.size(); }

    public void navigate(Route next) {
        Objects.requireNonNull(next, "next");
        if (current.equals(next)) return;
        history.push(current);
        current = next;
    }

    public boolean goBack() {
        if (history.isEmpty()) return false;
        current = history.pop();
        return true;
    }

    public void goHome() {
        history.clear();
        current = Route.home();
    }

    /** Head-first encoded history. Safe to store in an Android Bundle. */
    public List<String> snapshotHistory() {
        List<String> result = new ArrayList<>();
        for (Route route : history) result.add(route.encode());
        return result;
    }

    public String snapshotCurrent() { return current.encode(); }

    public void restore(String currentRoute, List<String> encodedHistory) {
        current = Route.decode(currentRoute);
        history.clear();
        if (encodedHistory != null) {
            for (int i = encodedHistory.size() - 1; i >= 0; i--) {
                history.push(Route.decode(encodedHistory.get(i)));
            }
        }
    }
}
