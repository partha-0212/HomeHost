package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.*;

public class MinesweeperEngineTest {
    @Test
    public void presetsMatchTheClassicBoardSizesAndMineCounts() {
        assertEquals(9, MinesweeperEngine.rowsForDifficulty("Beginner"));
        assertEquals(9, MinesweeperEngine.columnsForDifficulty("Beginner"));
        assertEquals(10, MinesweeperEngine.minesForDifficulty("Beginner"));
        assertEquals(16, MinesweeperEngine.rowsForDifficulty("Intermediate"));
        assertEquals(16, MinesweeperEngine.columnsForDifficulty("Intermediate"));
        assertEquals(40, MinesweeperEngine.minesForDifficulty("Intermediate"));
        assertEquals(16, MinesweeperEngine.rowsForDifficulty("Expert"));
        assertEquals(30, MinesweeperEngine.columnsForDifficulty("Expert"));
        assertEquals(99, MinesweeperEngine.minesForDifficulty("Expert"));
    }

    @Test
    public void firstRevealAlwaysHasAnEmptySafeThreeByThreeOpening() {
        MinesweeperEngine engine = MinesweeperEngine.create("Beginner", 120L);
        assertFalse(engine.isInitialized());
        int result = engine.reveal(4, 4);
        assertTrue(result == MinesweeperEngine.RESULT_REVEALED
                || result == MinesweeperEngine.RESULT_WON);
        assertTrue(engine.isInitialized());
        assertEquals(40, engine.firstClickIndex());
        assertTrue(engine.isRevealed(4, 4));
        assertEquals(0, engine.adjacentMinesAt(4, 4));
        for (int row = 3; row <= 5; row++) {
            for (int column = 3; column <= 5; column++) {
                assertFalse(engine.hasMineAt(row, column));
            }
        }
        assertEquals(10, countMines(engine));
    }

    @Test
    public void flagsCanBePlacedBeforeTheFirstRevealAndPersist() {
        MinesweeperEngine engine = MinesweeperEngine.create("Beginner", 55L);
        assertTrue(engine.toggleFlag(0, 0));
        assertEquals(9, engine.remainingMines());
        assertFalse(engine.isInitialized());
        MinesweeperEngine restored = MinesweeperEngine.restore(engine.serialize());
        assertTrue(restored.isFlagged(0, 0));
        assertEquals(9, restored.remainingMines());
        assertFalse(restored.isInitialized());
    }

    @Test
    public void floodFillRevealsAConnectedEmptyRegion() {
        MinesweeperEngine engine = MinesweeperEngine.create("Beginner", 120L);
        int result = engine.reveal(4, 4);
        assertTrue(result == MinesweeperEngine.RESULT_REVEALED
                || result == MinesweeperEngine.RESULT_WON);
        assertTrue(engine.safeCellsRevealed() >= 9);
    }

    @Test
    public void flagsAndActiveBoardSurviveVersionedSaveRestore() {
        MinesweeperEngine engine = MinesweeperEngine.create("Intermediate", 777L);
        engine.reveal(8, 8);
        int covered = firstCovered(engine);
        assertTrue(covered >= 0);
        assertTrue(engine.toggleFlag(covered / engine.columns(), covered % engine.columns()));
        String encoded = engine.serialize();
        MinesweeperEngine restored = MinesweeperEngine.restore(encoded);
        assertEquals(encoded, restored.serialize());
        assertEquals(engine.flagCount(), restored.flagCount());
        assertEquals(engine.safeCellsRevealed(), restored.safeCellsRevealed());
        assertEquals(engine.remainingMines(), restored.remainingMines());
    }

    @Test
    public void correctChordRevealsUnflaggedNeighbours() {
        boolean[] mines = new boolean[81];
        int[] mineLocations = {41, 0, 1, 2, 3, 4, 5, 6, 7, 8};
        for (int location : mineLocations) mines[location] = true;
        MinesweeperEngine engine = MinesweeperEngine.fixture("Beginner", 1L, 40, mines);
        assertEquals(MinesweeperEngine.RESULT_REVEALED, engine.reveal(4, 4));
        assertEquals(1, engine.adjacentMinesAt(4, 4));
        assertTrue(engine.toggleFlag(4, 5));
        int before = engine.safeCellsRevealed();
        int result = engine.reveal(4, 4);
        assertTrue(result == MinesweeperEngine.RESULT_REVEALED
                || result == MinesweeperEngine.RESULT_WON);
        assertTrue(engine.safeCellsRevealed() > before);
        assertFalse(engine.isGameOver() && !engine.isWon());
    }

    @Test
    public void mineHitEndsTheRoundRevealsMinesAndCanBeRestored() {
        boolean[] mines = new boolean[81];
        int[] mineLocations = {41, 0, 1, 2, 3, 4, 5, 6, 7, 8};
        for (int location : mineLocations) mines[location] = true;
        MinesweeperEngine engine = MinesweeperEngine.fixture("Beginner", 2L, 40, mines);
        assertEquals(MinesweeperEngine.RESULT_REVEALED, engine.reveal(4, 4));
        assertEquals(MinesweeperEngine.RESULT_EXPLODED, engine.reveal(4, 5));
        assertTrue(engine.isGameOver());
        assertFalse(engine.isWon());
        assertEquals(41, engine.explodedIndex());
        for (int location : mineLocations) {
            assertTrue(engine.isMineShown(location / 9, location % 9));
        }
        MinesweeperEngine restored = MinesweeperEngine.restore(engine.serialize());
        assertTrue(restored.isGameOver());
        assertEquals(41, restored.explodedIndex());
    }

    @Test
    public void clearingEverySafeCellWinsAndCanRestart() {
        boolean[] mines = new boolean[81];
        for (int index = 0; index < 10; index++) mines[index] = true;
        MinesweeperEngine engine = MinesweeperEngine.fixture("Beginner", 3L, 80, mines);
        int result = engine.reveal(8, 8);
        assertTrue(result == MinesweeperEngine.RESULT_WON
                || engine.isWon());
        for (int row = 0; row < 9 && !engine.isWon(); row++) {
            for (int column = 0; column < 9 && !engine.isWon(); column++) {
                if (!engine.hasMineAt(row, column)) engine.reveal(row, column);
            }
        }
        assertTrue(engine.isWon());
        assertEquals(71, engine.safeCellsRevealed());
        engine.restart();
        assertFalse(engine.isInitialized());
        assertFalse(engine.isGameOver());
        assertEquals(0, engine.flagCount());
    }

    @Test
    public void malformedBoardSaveIsRejected() {
        MinesweeperEngine engine = MinesweeperEngine.create("Beginner", 4L);
        String save = engine.serialize();
        try {
            MinesweeperEngine.restore(save.replaceFirst("MNS1", "MNS0"));
            fail("Unknown save version must be rejected");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private static int countMines(MinesweeperEngine engine) {
        int count = 0;
        for (int row = 0; row < engine.rows(); row++) {
            for (int column = 0; column < engine.columns(); column++) {
                if (engine.hasMineAt(row, column)) count++;
            }
        }
        return count;
    }

    private static int firstCovered(MinesweeperEngine engine) {
        for (int row = 0; row < engine.rows(); row++) {
            for (int column = 0; column < engine.columns(); column++) {
                if (!engine.isRevealed(row, column) && !engine.isFlagged(row, column)) {
                    return row * engine.columns() + column;
                }
            }
        }
        return -1;
    }
}
