package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArcadeNavigatorTest {
    @Test
    public void homeIsTheUnpoppableRoot() {
        ArcadeNavigator navigator = new ArcadeNavigator(route -> { });

        assertEquals(ArcadeNavigator.Destination.HOME, navigator.current().destination());
        assertFalse(navigator.goBack());
        assertEquals(0, navigator.historySize());
    }

    @Test
    public void settingsReturnsToThePreviousScreen() {
        ArcadeNavigator navigator = new ArcadeNavigator(route -> { });
        navigator.navigate(ArcadeNavigator.Route.settings());

        assertEquals(ArcadeNavigator.Destination.SETTINGS, navigator.current().destination());
        assertTrue(navigator.goBack());
        assertEquals(ArcadeNavigator.Destination.HOME, navigator.current().destination());
    }

    @Test
    public void gameRoutesKeepTheirIdentityAcrossBackNavigation() {
        ArcadeNavigator navigator = new ArcadeNavigator(route -> { });
        navigator.navigate(ArcadeNavigator.Route.game(ArcadeNavigator.GameId.SNAKE));
        navigator.navigate(ArcadeNavigator.Route.game(ArcadeNavigator.GameId.SUDOKU));

        assertEquals(ArcadeNavigator.GameId.SUDOKU, navigator.current().game());
        assertTrue(navigator.goBack());
        assertEquals(ArcadeNavigator.GameId.SNAKE, navigator.current().game());
        assertTrue(navigator.goBack());
        assertEquals(ArcadeNavigator.Destination.HOME, navigator.current().destination());
    }

    @Test
    public void explicitReturnHomeClearsThePreviousStack() {
        ArcadeNavigator navigator = new ArcadeNavigator(route -> { });
        navigator.navigate(ArcadeNavigator.Route.game(ArcadeNavigator.GameId.SNAKE));
        navigator.navigate(ArcadeNavigator.Route.settings());
        navigator.goHome();

        assertEquals(ArcadeNavigator.Destination.HOME, navigator.current().destination());
        assertEquals(0, navigator.historySize());
        assertFalse(navigator.goBack());
    }

    @Test
    public void duplicateNavigationDoesNotCreateAnExtraHistoryEntry() {
        ArcadeNavigator navigator = new ArcadeNavigator(route -> { });
        navigator.navigate(ArcadeNavigator.Route.settings());
        navigator.navigate(ArcadeNavigator.Route.settings());

        assertEquals(1, navigator.historySize());
        assertTrue(navigator.goBack());
        assertFalse(navigator.goBack());
    }
}
