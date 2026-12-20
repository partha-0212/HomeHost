package com.homehost.redmipad;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class MochiCompanionBrainTest {
    @Test
    public void everyGameHasAnOpeningLineAndGameSpecificProgressCopy() {
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            String[] start = MochiCompanionBrain.linesForTest(game,
                    MochiCompanionBrain.Event.GAME_START);
            String[] progress = MochiCompanionBrain.linesForTest(game,
                    MochiCompanionBrain.Event.PROGRESS);
            assertTrue(game.name(), start.length >= 2);
            assertTrue(game.name(), progress.length >= 2);
            for (String phrase : start) assertFalse(phrase.trim().isEmpty());
            for (String phrase : progress) assertFalse(phrase.trim().isEmpty());
        }
    }

    @Test
    public void everyPublishedCompanionLineAvoidsPrivateControlTopics() {
        Set<String> all = new HashSet<>();
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            for (MochiCompanionBrain.Event event : MochiCompanionBrain.Event.values()) {
                for (String phrase : MochiCompanionBrain.linesForTest(game, event)) all.add(phrase);
            }
        }
        assertTrue(all.size() >= 70);
        for (String phrase : all) {
            String lower = phrase.toLowerCase();
            assertFalse(phrase, lower.contains("camera"));
            assertFalse(phrase, lower.contains("message"));
            assertFalse(phrase, lower.contains("call"));
            assertFalse(phrase, lower.contains("monitor"));
            assertFalse(phrase, lower.contains("nerds only"));
        }
    }

    @Test
    public void contextualValueCanBeInsertedAndAdjacentLinesDoNotRepeat() {
        String milestone = MochiCompanionBrain.chooseLine(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.HIGH_TILE, 1024L, new Random(9L), null);
        assertTrue(milestone.contains("1024"));

        String[] options = MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.GAME_START);
        String next = MochiCompanionBrain.chooseLine(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.GAME_START, 0L, new Random(3L), options[0]);
        assertNotEquals(options[0], next);
    }
}
