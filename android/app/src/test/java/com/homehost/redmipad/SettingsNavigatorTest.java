package com.homehost.redmipad;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class SettingsNavigatorTest {
    @Test
    public void settingsHomeIsTheRootOfItsOwnBackStack() {
        SettingsNavigator navigator = new SettingsNavigator();
        assertEquals(SettingsNavigator.Page.HOME, navigator.current().page());
        assertFalse(navigator.goBack());
        assertEquals(0, navigator.historySize());
    }

    @Test
    public void categoryAndDetailNavigateBackInOrder() {
        SettingsNavigator navigator = new SettingsNavigator();
        navigator.navigate(SettingsNavigator.Route.category("sound"));
        navigator.navigate(SettingsNavigator.Route.detail("sound", "game_music"));

        assertEquals(SettingsNavigator.Page.DETAIL, navigator.current().page());
        assertEquals("game_music", navigator.current().itemId());
        assertTrue(navigator.goBack());
        assertEquals(SettingsNavigator.Page.CATEGORY, navigator.current().page());
        assertEquals("sound", navigator.current().categoryId());
        assertTrue(navigator.goBack());
        assertEquals(SettingsNavigator.Page.HOME, navigator.current().page());
        assertFalse(navigator.goBack());
    }

    @Test
    public void gamePreferencesKeepTheSelectedGame() {
        SettingsNavigator navigator = new SettingsNavigator();
        navigator.navigate(SettingsNavigator.Route.category("games"));
        navigator.navigate(SettingsNavigator.Route.game("minesweeper"));
        navigator.navigate(SettingsNavigator.Route.detail("game_minesweeper", "difficulty"));

        assertEquals("game_minesweeper", navigator.current().categoryId());
        assertEquals("difficulty", navigator.current().itemId());
        assertTrue(navigator.goBack());
        assertEquals(SettingsNavigator.Page.GAME, navigator.current().page());
        assertEquals("minesweeper", navigator.current().categoryId());
    }

    @Test
    public void currentRouteAndHistoryRestoreAfterRecreation() {
        SettingsNavigator first = new SettingsNavigator();
        first.navigate(SettingsNavigator.Route.category("display"));
        first.navigate(SettingsNavigator.Route.detail("display", "text_size"));

        SettingsNavigator restored = new SettingsNavigator();
        restored.restore(first.snapshotCurrent(), first.snapshotHistory());

        assertEquals(first.current(), restored.current());
        assertEquals(first.historySize(), restored.historySize());
        assertTrue(restored.goBack());
        assertEquals(SettingsNavigator.Page.CATEGORY, restored.current().page());
        assertTrue(restored.goBack());
        assertEquals(SettingsNavigator.Page.HOME, restored.current().page());
    }

    @Test
    public void nerdsOnlyIsAnInAppSettingsDestination() {
        SettingsNavigator navigator = new SettingsNavigator();
        navigator.navigate(SettingsNavigator.Route.category("support"));
        navigator.navigate(SettingsNavigator.Route.nerds());
        assertEquals(SettingsNavigator.Page.NERDS, navigator.current().page());
        assertTrue(navigator.goBack());
        assertEquals(SettingsNavigator.Page.CATEGORY, navigator.current().page());
    }

    @Test
    public void savedNerdsOnlyRouteRestoresToTheAccessPage() {
        SettingsNavigator navigator = new SettingsNavigator();
        navigator.restore("NERDS", Collections.emptyList());
        assertEquals(SettingsNavigator.Page.NERDS, navigator.current().page());
    }

    @Test
    public void goHomeClearsAllNestedHistory() {
        SettingsNavigator navigator = new SettingsNavigator();
        navigator.navigate(SettingsNavigator.Route.category("games"));
        navigator.navigate(SettingsNavigator.Route.game("snake"));
        navigator.goHome();

        assertEquals(SettingsNavigator.Page.HOME, navigator.current().page());
        assertEquals(0, navigator.historySize());
        assertFalse(navigator.goBack());
    }
}
