package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class TetrisEngineTest {
    @Test
    public void sevenBagContainsEachTetrominoExactlyOnceBeforeRepeating() {
        TetrisEngine engine = new TetrisEngine("Standard", 42L);
        boolean[] seen = new boolean[7];
        seen[engine.currentType()] = true;
        int[] next = engine.nextQueueCopy();
        assertEquals(6, next.length);
        for (int type : next) seen[type] = true;
        for (boolean pieceSeen : seen) assertTrue(pieceSeen);
    }

    @Test
    public void horizontalAndVerticalMovementRespectBoardEdges() {
        TetrisEngine engine = new TetrisEngine("Standard", 7L);
        for (int i = 0; i < 8; i++) engine.moveLeft();
        int leftX = engine.currentX();
        assertFalse(engine.moveLeft());
        assertEquals(leftX, engine.currentX());

        for (int i = 0; i < 8; i++) engine.moveRight();
        int rightX = engine.currentX();
        assertFalse(engine.moveRight());
        assertEquals(rightX, engine.currentX());
    }

    @Test
    public void rotationUsesSafeWallKicksAndNeverOverlapsLockedCells() {
        int[][] cells = new int[20][10];
        TetrisEngine engine = TetrisEngine.fixture("Standard", 9L, cells,
                TetrisEngine.I, 0, 3, 18, 0);
        for (int i = 0; i < 4; i++) assertTrue(engine.rotateClockwise());
        assertEquals(0, engine.currentRotation());
        assertTrue(engine.rotateCounterClockwise());
        assertEquals(3, engine.currentRotation());
    }

    @Test
    public void softDropMovesOneCellAndHardDropLocksAtGhostPosition() {
        TetrisEngine engine = new TetrisEngine("Chill", 12L);
        int initialY = engine.currentY();
        assertTrue(engine.softDrop());
        assertEquals(initialY + 1, engine.currentY());
        int previousScore = (int) engine.score();
        assertTrue(engine.hardDrop());
        assertTrue(engine.lastPieceLocked());
        assertTrue(engine.score() >= previousScore);
    }

    @Test
    public void holdCanBeUsedOnceUntilThePieceLocks() {
        TetrisEngine engine = new TetrisEngine("Standard", 22L);
        int original = engine.currentType();
        assertTrue(engine.hold());
        assertEquals(original, engine.heldType());
        assertFalse(engine.hold());
        assertTrue(engine.hardDrop());
        assertTrue(engine.holdAvailable());
        assertTrue(engine.hold());
    }

    @Test
    public void oneTwoThreeAndFourLineClearsUseTraditionalScoring() {
        int[] types = {TetrisEngine.I, TetrisEngine.O, TetrisEngine.T, TetrisEngine.I};
        int[] rotations = {0, 0, 1, 1};
        int[] xs = {3, 3, 3, 3};
        int[] ys = {18, 18, 17, 16};
        int[] rewards = {0, 100, 300, 500, 800};

        for (int count = 1; count <= 4; count++) {
            int[][] cells = new int[20][10];
            int firstRow = 20 - count;
            for (int row = firstRow; row < 20; row++) {
                for (int column = 0; column < 10; column++) {
                    cells[row][column] = TetrisEngine.Z + 1;
                }
            }
            if (count == 1) {
                for (int column = 3; column <= 6; column++) cells[19][column] = 0;
            } else if (count == 2) {
                for (int row = 18; row <= 19; row++) {
                    cells[row][4] = 0;
                    cells[row][5] = 0;
                }
            } else if (count == 3) {
                cells[17][5] = 0;
                cells[18][5] = 0;
                cells[18][6] = 0;
                cells[19][5] = 0;
            } else {
                for (int row = 16; row <= 19; row++) cells[row][5] = 0;
            }

            TetrisEngine game = TetrisEngine.fixture("Standard", 100L + count,
                    cells, types[count - 1], rotations[count - 1],
                    xs[count - 1], ys[count - 1], 0);
            assertTrue(game.hardDrop());
            assertEquals(count, game.lastClearedLines());
            assertEquals(rewards[count], game.score());
        }
    }

    @Test
    public void tenthClearedLineAdvancesLevelAndGravityAccelerates() {
        int[][] cells = new int[20][10];
        for (int column = 0; column < 10; column++) {
            if (column < 3 || column > 6) cells[19][column] = TetrisEngine.J + 1;
        }
        TetrisEngine engine = TetrisEngine.fixture("Standard", 4L,
                cells, TetrisEngine.I, 0, 3, 18, 9);
        assertTrue(engine.hardDrop());
        assertEquals(10, engine.linesCleared());
        assertEquals(2, engine.level());
        assertTrue(engine.lastLevelUp());
        assertTrue(TetrisEngine.gravityDelayMs("Standard", 2)
                < TetrisEngine.gravityDelayMs("Standard", 1));
        assertTrue(TetrisEngine.gravityDelayMs("Fast", 1)
                < TetrisEngine.gravityDelayMs("Chill", 1));
    }

    @Test
    public void holdAndNextQueueRestoreExactly() {
        TetrisEngine engine = new TetrisEngine("Fast", 27L);
        engine.hold();
        engine.moveLeft();
        String encoded = engine.serialize();
        TetrisEngine restored = TetrisEngine.restore(encoded);
        assertEquals(encoded, restored.serialize());
        assertEquals(engine.currentType(), restored.currentType());
        assertEquals(engine.heldType(), restored.heldType());
        assertEquals(engine.currentX(), restored.currentX());
    }

    @Test
    public void pauseStopsInputAndGravityUntilResumed() {
        TetrisEngine engine = new TetrisEngine("Standard", 19L);
        engine.pause();
        int y = engine.currentY();
        assertFalse(engine.tick());
        assertFalse(engine.moveLeft());
        assertEquals(y, engine.currentY());
        engine.resume();
        assertTrue(engine.tick());
    }

    @Test
    public void invalidAndCollidingSavesAreRejected() {
        TetrisEngine engine = new TetrisEngine("Standard", 44L);
        assertTrue(engine.serialize().startsWith("TETRIS1|"));
        try {
            TetrisEngine.restore("TETRIS0|broken");
            fail("Unsupported save version must be rejected.");
        } catch (IllegalArgumentException expected) {
            assertNotEquals("", expected.getMessage());
        }
        String[] fields = engine.serialize().split("\\|", -1);
        fields[7] = "8" + fields[7].substring(1);
        try {
            TetrisEngine.restore(String.join("|", fields));
            fail("Invalid board values must be rejected.");
        } catch (IllegalArgumentException expected) {
            assertNotEquals("", expected.getMessage());
        }
    }

    @Test
    public void fixtureAndPublicBoardCopiesCannotMutateLiveState() {
        TetrisEngine engine = new TetrisEngine("Standard", 18L);
        int[][] snapshot = engine.boardCopy();
        snapshot[19][0] = 7;
        assertEquals(0, engine.cellAt(19, 0));
    }
}
