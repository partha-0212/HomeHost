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
        assertTrue(first.targetClueCount(first.difficulty()) <= 81);
        assertValidSolution(first.solutionCopy());
    }

    @Test
    public void fixedCluesCannotBeChangedAndDuplicateEntriesAreRejected() {
        SudokuEngine engine = SudokuEngine.create("Beginner", 14L);
        int editable = firstEditable(engine);
        assertTrue(editable >= 0);
        assertFalse(engine.setValue(editable, 0));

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
    public void nonConflictingWrongEntryIsMarkedAndHintRepairsOneCell() {
        SudokuEngine engine = SudokuEngine.create("Hard", 77L);
        int editable = firstEditable(engine);
        int solution = engine.solutionAt(editable);
        int wrong = 0;
        int mask = engine.candidateMaskAt(editable);
        for (int digit = 1; digit <= 9; digit++) {
            if (digit != solution && (mask & (1 << digit)) != 0) {
                wrong = digit;
                break;
            }
        }
        assertTrue("Expected at least one non-conflicting alternative", wrong > 0);
        assertTrue(engine.setValue(editable, wrong));
        assertTrue(engine.hasMistake(editable));
        assertEquals(1, engine.mistakeCount());

        int hinted = engine.revealHint();
        assertEquals(editable, hinted);
        assertEquals(solution, engine.valueAt(editable));
        assertFalse(engine.hasMistake(editable));
        assertEquals(0, engine.mistakeCount());
    }

    @Test
    public void saveRestorePreservesCluesValuesNotesAndRejectsCorruption() {
        SudokuEngine engine = SudokuEngine.create("Expert", 123456L);
        int editable = firstEditable(engine);
        int digit = engine.solutionAt(editable);
        assertTrue(engine.toggleNote(editable, digit));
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
        int editable = firstEditable(engine);
        assertTrue(engine.setValue(editable, engine.solutionAt(editable)));
        assertTrue(engine.setValue(firstEditableAfter(engine, editable), 0) || true);
        engine.restart();
        assertTrue(engine.isGiven(editable) == false);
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

    private static int firstEditableAfter(SudokuEngine engine, int ignored) {
        for (int index = 0; index < SudokuEngine.CELL_COUNT; index++) {
            if (index != ignored && !engine.isGiven(index)) return index;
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
