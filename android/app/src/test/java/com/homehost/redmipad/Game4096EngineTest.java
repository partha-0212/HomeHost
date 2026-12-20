package com.homehost.redmipad;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class Game4096EngineTest {
    @Test
    public void newGameStartsWithTwoTilesAndZeroScore() {
        Game4096Engine game = new Game4096Engine(new Random(7L), 10);
        assertEquals(2, game.occupiedCellCount());
        assertEquals(0L, game.score());
        assertFalse(game.hasWon());
        assertFalse(game.isGameOver());
    }

    @Test
    public void fourEqualTilesMergeInPairsRatherThanCascadingIntoOneTile() {
        Game4096Engine game = board(new long[][]{
                {2, 2, 2, 2},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });

        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        assertEquals(4L, game.tileAt(0, 0));
        assertEquals(4L, game.tileAt(0, 1));
        assertEquals(8L, game.score());
    }

    @Test
    public void aNewlyMergedTileCannotMergeAgainInTheSameMove() {
        Game4096Engine game = board(new long[][]{
                {2, 2, 4, 4},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });

        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        assertEquals(4L, game.tileAt(0, 0));
        assertEquals(8L, game.tileAt(0, 1));
        assertEquals(12L, game.score());
    }

    @Test
    public void verticalMovementUsesTheSameMergeRules() {
        Game4096Engine game = board(new long[][]{
                {2, 0, 0, 0},
                {2, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });

        assertTrue(game.move(Game4096Engine.Direction.UP));
        assertEquals(4L, game.tileAt(0, 0));
        assertEquals(4L, game.score());
    }

    @Test
    public void noOpDoesNotSpawnOrCreateAnUndoPoint() {
        Game4096Engine game = board(new long[][]{
                {2, 4, 8, 16},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });
        String before = game.serialize();

        assertFalse(game.isGameOver());
        assertFalse(game.move(Game4096Engine.Direction.LEFT));
        assertFalse(game.canUndo());
        assertFalse(game.isGameOver());
        assertEquals(before, game.serialize());
    }

    @Test
    public void undoRestoresBoardAndScoreExactlyOnce() {
        Game4096Engine game = board(new long[][]{
                {2, 2, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });
        String before = game.serialize();

        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        assertEquals(4L, game.score());
        assertTrue(game.canUndo());
        assertTrue(game.undo());
        assertEquals(before, game.serialize());
        assertFalse(game.canUndo());
        assertFalse(game.undo());
    }

    @Test
    public void saveAndRestorePreserveBoardScoreAndUndo() {
        Game4096Engine game = board(new long[][]{
                {2, 2, 4, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });
        assertTrue(game.move(Game4096Engine.Direction.LEFT));

        Game4096Engine restored = Game4096Engine.restore(
                game.serialize(), new Random(99L), 5);
        assertEquals(game.serialize(), restored.serialize());
        assertEquals(game.score(), restored.score());
        assertTrue(restored.canUndo());
        assertTrue(restored.undo());
        assertEquals(0L, restored.score());
        assertEquals(2L, restored.tileAt(0, 0));
        assertEquals(2L, restored.tileAt(0, 1));
        assertEquals(4L, restored.tileAt(0, 2));
    }

    @Test
    public void reaching4096PausesUntilThePlayerChoosesToContinue() {
        Game4096Engine game = board(new long[][]{
                {2048, 2048, 8, 16},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });

        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        assertTrue(game.hasWon());
        assertFalse(game.isKeepingPlaying());
        assertFalse(game.move(Game4096Engine.Direction.RIGHT));
        assertTrue(game.continueAfterWin());
        assertTrue(game.isKeepingPlaying());
    }

    @Test
    public void aFullBoardWithoutAdjacentEqualsIsGameOver() {
        Game4096Engine game = board(new long[][]{
                {2, 4, 2, 4},
                {4, 2, 4, 2},
                {2, 4, 2, 4},
                {4, 2, 4, 2}
        });
        assertTrue(game.isGameOver());
    }

    @Test
    public void difficultyChangesTheFrequencyOfHelpfulFourTiles() {
        assertEquals(20, Game4096Engine.fourTileChanceForDifficulty("Relaxed"));
        assertEquals(10, Game4096Engine.fourTileChanceForDifficulty("Classic"));
        assertEquals(5, Game4096Engine.fourTileChanceForDifficulty("Challenge"));
        assertEquals(10, Game4096Engine.fourTileChanceForDifficulty("unknown"));
    }

    @Test
    public void restoreRejectsInvalidTileValues() {
        String invalid = "4096v1|0|false|false|false|3,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0|false|0|false|false|false|";
        try {
            Game4096Engine.restore(invalid, new Random(1L), 10);
            fail("Invalid tile value should not be accepted.");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("power"));
        }
    }

    @Test
    public void lastMoveExposesMergeAndSpawnSignalsForMochiWithoutChangingSaveData() {
        Game4096Engine game = Game4096Engine.fromBoard(new long[][]{
                {2, 2, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        }, 0L, new Random(123L), 100);

        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        assertEquals(4L, game.lastMergedValue());
        assertEquals(4L, game.lastSpawnedValue());
        assertEquals(4L, game.highestTile());
        assertTrue(game.serialize().startsWith("4096v1|"));
    }

    @Test
    public void transientCompanionSignalsResetOnUndoAndRestore() {
        Game4096Engine game = board(new long[][]{
                {2, 2, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        });
        assertTrue(game.move(Game4096Engine.Direction.LEFT));
        Game4096Engine restored = Game4096Engine.restore(
                game.serialize(), new Random(5L), 10);
        assertEquals(0L, restored.lastMergedValue());
        assertEquals(0L, restored.lastSpawnedValue());
        assertTrue(game.undo());
        assertEquals(0L, game.lastMergedValue());
        assertEquals(0L, game.lastSpawnedValue());
    }

    @Test
    public void restoreAndBoardFixturesDoNotConsumeRandomNumbersBeforePlay() {
        long[][] initial = {
                {2, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0},
                {0, 0, 0, 0}
        };
        Game4096Engine source = Game4096Engine.fromBoard(
                initial, 0L, new Random(7L), 10);
        String saved = source.serialize();

        CountingRandom restoreRandom = new CountingRandom();
        Game4096Engine restored = Game4096Engine.restore(saved, restoreRandom, 10);
        assertEquals(0, restoreRandom.calls);

        CountingRandom fixtureRandom = new CountingRandom();
        Game4096Engine fixture = Game4096Engine.fromBoard(
                initial, 0L, fixtureRandom, 10);
        assertEquals(0, fixtureRandom.calls);

        assertTrue(restored.move(Game4096Engine.Direction.RIGHT));
        assertTrue(fixture.move(Game4096Engine.Direction.RIGHT));
        assertTrue(restoreRandom.calls > 0);
        assertTrue(fixtureRandom.calls > 0);
    }

    private static final class CountingRandom extends Random {
        int calls;

        @Override
        public int nextInt(int bound) {
            calls++;
            return 0;
        }
    }

    private static Game4096Engine board(long[][] values) {
        return Game4096Engine.fromBoard(values, 0L, new Random(123L), 10);
    }
}
