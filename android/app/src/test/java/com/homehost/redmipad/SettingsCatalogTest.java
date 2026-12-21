package com.homehost.redmipad;

import org.junit.Test;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class SettingsCatalogTest {
    @Test
    public void ordinarySettingsHaveTheRequiredTopLevelCategories() {
        Set<String> ids = new HashSet<>();
        for (SettingsCatalog.Category category : SettingsCatalog.categories()) ids.add(category.id);
        assertEquals(BuildConfig.MOCHI_CUTENESS_LAB ? 9 : 8, ids.size());
        assertEquals(BuildConfig.MOCHI_CUTENESS_LAB, ids.contains("companion"));
        assertEquals(BuildConfig.MOCHI_CUTENESS_LAB,
                SettingsCatalog.category("companion") != null);
        assertTrue(ids.contains("display"));
        assertTrue(ids.contains("accessibility"));
        assertTrue(ids.contains("sound"));
        assertTrue(ids.contains("games"));
        assertTrue(ids.contains("saves"));
        assertTrue(ids.contains("notifications"));
        assertTrue(ids.contains("assets"));
        assertTrue(ids.contains("support"));
    }

    @Test
    public void audioChannelsRemainIndependent() {
        Set<String> keys = new HashSet<>();
        for (SettingsCatalog.Entry entry : SettingsCatalog.entries("sound")) {
            if (entry.storageKey != null) keys.add(entry.storageKey);
        }
        assertTrue(keys.contains(SettingsStore.MASTER_MUTE));
        assertTrue(keys.contains(SettingsStore.UI_VOLUME));
        assertTrue(keys.contains(SettingsStore.GAME_MUSIC));
        assertTrue(keys.contains(SettingsStore.GAME_EFFECTS));
        assertEquals(!BuildConfig.MOCHI_CUTENESS_LAB,
                keys.contains(SettingsStore.NERDS_FEEDBACK));
        assertEquals(BuildConfig.MOCHI_CUTENESS_LAB ? 4 : 5, keys.size());
    }

    @Test
    public void allSixGamesHaveTheirOwnPreferenceSetAndDifficultyChoices() {
        assertEquals(6, SettingsCatalog.gameEntries().size());
        for (SettingsCatalog.Entry game : SettingsCatalog.gameEntries()) {
            assertEquals(SettingsCatalog.Kind.GAME, game.kind);
            assertEquals(5, SettingsCatalog.gamePreferences(game.id).size());
            assertTrue(SettingsCatalog.difficultyChoices(game.id).length >= 3);
            assertNotNull(SettingsCatalog.findEntry("game_" + game.id, "difficulty"));
            assertNotNull(SettingsCatalog.findEntry("game_" + game.id, "animations"));
        }
    }

    @Test
    public void puzzleGameSettingsMatchTheirActualDifficultyAndRecordModels() {
        assertArrayEquals(new String[]{"Beginner", "Medium", "Hard", "Expert"},
                SettingsCatalog.difficultyChoices("sudoku"));
        assertArrayEquals(new String[]{"Beginner", "Intermediate", "Expert"},
                SettingsCatalog.difficultyChoices("minesweeper"));

        SettingsCatalog.Entry sudokuRecords = SettingsCatalog.findEntry("game_sudoku", "scores");
        SettingsCatalog.Entry minesweeperRecords =
                SettingsCatalog.findEntry("game_minesweeper", "scores");
        assertNotNull(sudokuRecords);
        assertNotNull(minesweeperRecords);
        assertTrue(sudokuRecords.summary.contains("Fastest solve times"));
        assertTrue(sudokuRecords.information.contains("pencil notes"));
        assertTrue(minesweeperRecords.summary.contains("Fastest clear times"));
        assertTrue(minesweeperRecords.information.contains("mine layout"));
        assertTrue(minesweeperRecords.information.contains("total wins"));
    }

    @Test
    public void resetAndRecoveryAreVisibleButRemainWithinOrdinaryPreferences() {
        boolean foundReset = false;
        for (SettingsCatalog.Entry entry : SettingsCatalog.entries("support")) {
            if ("reset_preferences".equals(entry.id)) foundReset = true;
        }
        assertTrue(foundReset);
        assertNotNull(SettingsCatalog.findEntry("assets", "app_storage"));
        assertNotNull(SettingsCatalog.findEntry("notifications", "app_notifications"));
    }
}
