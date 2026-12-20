package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.*;

public class SudokuEngineTest {
    @Test
    public void generatedPuzzleHasAValidUniqueSolutionAndKeepsItsSeed() {
        SudokuEngine first = SudokuEngine.create("Medium", 90210L);
        SudokuEngine second = SudokuEngine.create("Medium", 90210L);
        assertArrayEquals(first.solutionCopy(), second.solutionCopy());
        assertArrayEquals(first.cluesCopy(), second.cluesCopy());

        int[] clues = first.cluesCopy();
        assertEquals(1, SudokuEngine.countSolutions(clues, 2));
        assertTrue(first.remainingCells() > 0);
        assertTrue(first.remainingCells() < SudokuEngine.CELL_COUNT);
        assertTrue(SudokuEngine.targetClueCount(first.difficulty()) <= 81);
        assertValidSolution(first.solutionCopy());
    }

    @Test
    public void interruptedWorkerCancelsGenerationImmediately() {
        Thread.currentThread().interrupt();
        try {
            SudokuEngine.create("Expert", 33L);
            fail("An interrupted generator must stop before searching.");
        } catch (java.util.concurrent.CancellationException expected) {
            assertNotNull(expected.getMessage());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    public void fixedCluesCannotBeChangedAndDuplicateEntriesAreRejected() {
        SudokuEngine engine = SudokuEngine.create("Beginner", 14L);
        int fixed = firstGiven(engine);
        assertTrue(fixed >= 0);
        assertFalse(engine.setValue(fixed, 0));

        int editable = firstEditable(engine);
        assertTrue(editable >= 0);
        int row = editable / 9;
        int column = editable % 9;
        int conflictingDigit = 0;
        for (int c = 0; c < 9; c++) {
            int value = engine.valueAt(row, c);
            if (value != 0) { conflictingDigit = value; break; }
        }
        assertTrue(conflictingDigit > 0);
        assertFalse(engine.setValue(editable, conflictingDigit));
    }

    @Test
    public void notesUseOnlyCandidatesAndCanBeToggledOff() {
        SudokuEngine engine = SudokuEngine.create("Medium", 31L);
        int editable = firstEditable(engine);
        int correct = engine.solutionAt(editable);
        assertTrue((engine.candidateMaskAt(editable) & (1 << correct)) != 0);
        assertTrue(engine.toggleNote(editable, correct));
        assertTrue((engine.notesAt(editable) & (1 << correct)) != 0);
        assertTrue(engine.toggleNote(editable, correct));
        assertEquals(0, engine.notesAt(editable));
        assertFalse(engine.toggleNote(editable, 0));
    }

    @Test
    public void nonConflictingWrongEntryIsAcceptedAndMarkedAsMistake() {
        SudokuEngine engine = SudokuEngine.create("Hard", 77L);
        int editable = -1;
        int wrong = 0;
        for (int index = 0; index < SudokuEngine.CELL_COUNT && editable < 0; index++) {
            if (engine.isGiven(index)) continue;
            int solution = engine.solutionAt(index);
            int mask = engine.candidateMaskAt(index);
            for (int digit = 1; digit <= 9; digit++) {
                if (digit != solution && (mask & (1 << digit)) != 0) {
                    editable = index;
                    wrong = digit;
                    break;
                }
            }
        }
        assertTrue("Expected a blank with a legal but incorrect candidate", editable >= 0);
        assertTrue(engine.setValue(editable, wrong));
        assertTrue(engine.hasMistake(editable));
        assertEquals(1, engine.mistakeCount());
    }

    @Test
    public void hintFillsAnEmptyCellWithItsSolutionValue() {
        SudokuEngine engine = SudokuEngine.create("Medium", 78L);
        int hinted = engine.revealHint();
        assertTrue(hinted >= 0);
        assertEquals(engine.solutionAt(hinted), engine.valueAt(hinted));
        assertFalse(engine.hasMistake(hinted));
        assertEquals(0, engine.notesAt(hinted));
    }

    @Test
    public void saveRestorePreservesCluesValuesNotesAndRejectsCorruption() {
        SudokuEngine engine = SudokuEngine.create("Expert", 123456L);
        int editable = -1;
        for (int index = 0; index < SudokuEngine.CELL_COUNT; index++) {
            if (!engine.isGiven(index) && engine.solutionAt(index) == 9) {
                editable = index;
                break;
            }
        }
        assertTrue("Expected a cell where 9 is a candidate", editable >= 0);
        assertTrue(engine.toggleNote(editable, 9));
        String save = engine.serialize();
        SudokuEngine restored = SudokuEngine.restore(save);
        assertEquals(save, restored.serialize());
        assertArrayEquals(engine.valuesCopy(), restored.valuesCopy());
        assertArrayEquals(engine.solutionCopy(), restored.solutionCopy());

        try {
            SudokuEngine.restore(save.replaceFirst("SDK1", "SDK0"));
            fail("Unknown save version must be rejected");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void restartRestoresOriginalCluesAndClearsPlayerState() {
        SudokuEngine engine = SudokuEngine.create("Medium", 444L);
        int fixed = firstGiven(engine);
        int fixedValue = engine.valueAt(fixed);
        int editable = firstEditable(engine);
        assertTrue(engine.setValue(editable, engine.solutionAt(editable)));
        engine.restart();
        assertTrue(engine.isGiven(fixed));
        assertEquals(fixedValue, engine.valueAt(fixed));
        assertFalse(engine.isGiven(editable));
        assertEquals(0, engine.valueAt(editable));
        assertEquals(0, engine.notesAt(editable));
        assertFalse(engine.isSolved());
    }

    private static int firstEditable(SudokuEngine engine) {
        for (int index = 0; index < SudokuEngine.CELL_COUNT; index++) {
            if (!engine.isGiven(index)) return index;
        }
        return -1;
    }

    private static int firstGiven(SudokuEngine engine) {
        for (int index = 0; index < SudokuEngine.CELL_COUNT; index++) {
            if (engine.isGiven(index)) return index;
        }
        return -1;
    }


    private static void assertValidSolution(int[] board) {
        assertEquals(81, board.length);
        for (int row = 0; row < 9; row++) {
            boolean[] seen = new boolean[10];
            for (int column = 0; column < 9; column++) {
                int value = board[row * 9 + column];
                assertTrue(value >= 1 && value <= 9);
                assertFalse(seen[value]);
                seen[value] = true;
            }
        }
        for (int column = 0; column < 9; column++) {
            boolean[] seen = new boolean[10];
            for (int row = 0; row < 9; row++) {
                int value = board[row * 9 + column];
                assertFalse(seen[value]);
                seen[value] = true;
            }
        }
        for (int boxRow = 0; boxRow < 3; boxRow++) {
            for (int boxColumn = 0; boxColumn < 3; boxColumn++) {
                boolean[] seen = new boolean[10];
                for (int row = boxRow * 3; row < boxRow * 3 + 3; row++) {
                    for (int column = boxColumn * 3; column < boxColumn * 3 + 3; column++) {
                        int value = board[row * 9 + column];
                        assertFalse(seen[value]);
                        seen[value] = true;
                    }
                }
            }
        }
    }
}
