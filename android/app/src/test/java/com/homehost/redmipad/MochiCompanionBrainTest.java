package com.homehost.redmipad;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class MochiCompanionBrainTest {
    private static final Pattern PRIVATE_TOPIC = Pattern.compile(
            "\\b(camera|messages?|phone\\s+calls?|monitor(?:ing)?|nerds\\s+only)\\b",
            Pattern.CASE_INSENSITIVE);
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
        assertTrue(all.size() >= 350);
        for (String phrase : all) {
            String lower = phrase.toLowerCase();
            assertFalse(phrase, PRIVATE_TOPIC.matcher(phrase).find());
        }
    }

    @Test
    public void invitedAndUninvitedEntranceAndOutcomeDialogueDifferForEveryGame() {
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            String invitedEntrance = MochiCompanionBrain.chooseLine(game,
                    MochiCompanionBrain.Event.INVITED_ENTRANCE, 0L, new Random(3L), null, true);
            String uninvitedEntrance = MochiCompanionBrain.chooseLine(game,
                    MochiCompanionBrain.Event.UNINVITED_ENTRANCE, 0L, new Random(3L), null, false);
            assertNotEquals(game.name() + " entrance", invitedEntrance, uninvitedEntrance);

            MochiCompanionBrain.Event win = game == MochiCompanionBrain.Game.MAZE
                    ? MochiCompanionBrain.Event.EXIT_REACHED
                    : game == MochiCompanionBrain.Game.SUDOKU
                        ? MochiCompanionBrain.Event.SOLVED
                        : game == MochiCompanionBrain.Game.MINESWEEPER
                            ? MochiCompanionBrain.Event.CLEARED : MochiCompanionBrain.Event.WIN;
            MochiCompanionBrain.Event loss = game == MochiCompanionBrain.Game.MINESWEEPER
                    ? MochiCompanionBrain.Event.MINE_HIT : MochiCompanionBrain.Event.GAME_OVER;

            assertNotEquals(game.name() + " win",
                    MochiCompanionBrain.chooseLine(game, win, 0L, new Random(5L), null, true),
                    MochiCompanionBrain.chooseLine(game, win, 0L, new Random(5L), null, false));
            assertNotEquals(game.name() + " loss",
                    MochiCompanionBrain.chooseLine(game, loss, 0L, new Random(7L), null, true),
                    MochiCompanionBrain.chooseLine(game, loss, 0L, new Random(7L), null, false));
        }
    }

    @Test
    public void everyExistingEventPoolReceivesThreeAdditionalCastLines() {
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.GAME_START).length >= 6);
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.MAZE,
                MochiCompanionBrain.Event.PATH_FOUND).length >= 6);
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.TETRIS,
                MochiCompanionBrain.Event.LINE_CLEAR).length >= 6);
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.SNAKE,
                MochiCompanionBrain.Event.FOOD_EATEN).length >= 6);
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.SUDOKU,
                MochiCompanionBrain.Event.CORRECT_ENTRY).length >= 6);
        assertTrue(MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.MINESWEEPER,
                MochiCompanionBrain.Event.NUMBER_CLUE).length >= 6);
    }

    @Test
    public void contextualValueCanBeInsertedAndAdjacentLinesDoNotRepeat() {
        String milestone = MochiCompanionBrain.chooseLine(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.HIGH_TILE, 1024L, new Random(9L), null);
        assertTrue(milestone.contains("1024"));
        for (String option : MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.HIGH_TILE)) {
            assertTrue(option, option.contains("{value}"));
        }

        String[] options = MochiCompanionBrain.linesForTest(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.GAME_START);
        String next = MochiCompanionBrain.chooseLine(
                MochiCompanionBrain.Game.NUMBER_GARDEN,
                MochiCompanionBrain.Event.GAME_START, 0L, new Random(3L), options[0]);
        assertNotEquals(options[0], next);
    }
}
