package com.homehost.redmipad;

import android.os.Bundle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Small, UI-toolkit-independent navigation stack for the public arcade shell.
 *
 * Each game and Settings own their own screens. The shell owns route identity,
 * history and system-back behaviour for all six playable game modules.
 */
public final class ArcadeNavigator {
    private static final String STATE_CURRENT = "arcade.navigation.current";
    private static final String STATE_HISTORY = "arcade.navigation.history";

    public enum Destination { HOME, SETTINGS, GAME }

    public enum GameId {
        GAME_4096("4096"),
        MAZE("Maze"),
        TETRIS("Tetris"),
        SNAKE("Snake"),
        SUDOKU("Sudoku"),
        MINESWEEPER("Minesweeper");

        private final String displayName;

        GameId(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    public static final class Route {
        private final Destination destination;
        private final GameId game;

        private Route(Destination destination, GameId game) {
            this.destination = destination;
            this.game = game;
        }

        public static Route home() {
            return new Route(Destination.HOME, null);
        }

        public static Route settings() {
            return new Route(Destination.SETTINGS, null);
        }

        public static Route game(GameId game) {
            return new Route(Destination.GAME, Objects.requireNonNull(game, "game"));
        }

        public Destination destination() {
            return destination;
        }

        public GameId game() {
            return game;
        }

        private String encode() {
            return destination.name() + (game == null ? "" : ":" + game.name());
        }

        private static Route decode(String encoded) {
            if (encoded == null || encoded.isEmpty()) return home();
            String[] parts = encoded.split(":", 2);
            try {
                Destination destination = Destination.valueOf(parts[0]);
                if (destination == Destination.SETTINGS) return settings();
                if (destination == Destination.GAME && parts.length == 2) {
                    return game(GameId.valueOf(parts[1]));
                }
                return home();
            } catch (IllegalArgumentException ignored) {
                return home();
            }
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Route)) return false;
            Route route = (Route) other;
            return destination == route.destination && game == route.game;
        }

        @Override
        public int hashCode() {
            return Objects.hash(destination, game);
        }

        @Override
        public String toString() {
            return encode();
        }
    }

    public interface Listener {
        void onRouteChanged(Route route);
    }

    private final Listener listener;
    private final Deque<Route> history = new ArrayDeque<>();
    private Route current = Route.home();

    public ArcadeNavigator(Listener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    public Route current() {
        return current;
    }

    public int historySize() {
        return history.size();
    }

    public void navigate(Route next) {
        Objects.requireNonNull(next, "next");
        if (current.equals(next)) return;
        history.push(current);
        current = next;
        listener.onRouteChanged(current);
    }

    /**
     * Pops one route. HOME is the root and is never pushed off the stack.
     *
     * @return true when a previous route was restored.
     */
    public boolean goBack() {
        if (history.isEmpty()) return false;
        current = history.pop();
        listener.onRouteChanged(current);
        return true;
    }

    /** Clears the stack and returns to HOME without making HOME a child route. */
    public void goHome() {
        if (current.destination == Destination.HOME && history.isEmpty()) return;
        history.clear();
        current = Route.home();
        listener.onRouteChanged(current);
    }

    public void saveState(Bundle outState) {
        outState.putString(STATE_CURRENT, current.encode());
        List<String> encodedHistory = new ArrayList<>();
        for (Route route : history) encodedHistory.add(route.encode());
        outState.putStringArrayList(STATE_HISTORY, new ArrayList<>(encodedHistory));
    }

    public void restoreState(Bundle savedState) {
        if (savedState == null) return;
        current = Route.decode(savedState.getString(STATE_CURRENT));
        history.clear();
        ArrayList<String> savedHistory = savedState.getStringArrayList(STATE_HISTORY);
        if (savedHistory != null) {
            // ArrayDeque iterates from its head (the next route to pop).
            for (int i = savedHistory.size() - 1; i >= 0; i--) {
                history.push(Route.decode(savedHistory.get(i)));
            }
        }
    }
}
