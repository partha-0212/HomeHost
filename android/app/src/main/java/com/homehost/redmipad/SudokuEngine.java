package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;

/**
 * Pure-Java Sudoku rules, deterministic puzzle generation and versioned saves.
 * Wrong-but-nonconflicting entries are permitted; duplicate row/column/box
 * entries are rejected. The complete solution stays local for hints/checks.
 */
public final class SudokuEngine {
    public static final int SIZE = 9;
    public static final int CELL_COUNT = 81;
    private static final String SAVE_VERSION = "SDK1";

    private final String difficulty;
    private final long seed;
    private final int[] solution;
    private final int[] values;
    private final boolean[] givens;
    private final int[] notes;

    private SudokuEngine(String difficulty, long seed, int[] solution,
                         boolean[] givens, int[] values, int[] notes) {
        this.difficulty = normalizeDifficulty(difficulty);
        this.seed = seed;
        this.solution = solution.clone();
        this.givens = givens.clone();
        this.values = values.clone();
        this.notes = notes.clone();
    }

    public static String normalizeDifficulty(String value) {
        if ("Easy".equalsIgnoreCase(value) || "Beginner".equalsIgnoreCase(value)) return "Beginner";
        if ("Hard".equalsIgnoreCase(value)) return "Hard";
        if ("Expert".equalsIgnoreCase(value)) return "Expert";
        return "Medium";
    }

    public static int targetClueCount(String difficulty) {
        switch (normalizeDifficulty(difficulty)) {
            case "Beginner": return 48;
            case "Hard": return 35;
            case "Expert": return 31;
            case "Medium":
            default: return 40;
        }
    }

    public static SudokuEngine newPuzzle(String difficulty, Random random) {
        Random source = random == null ? new Random() : random;
        return create(difficulty, source.nextLong());
    }

    /** Deterministic factory used by tests and reproducible save recovery. */
    public static SudokuEngine create(String difficulty, long seed) {
        checkGenerationCancelled();
        String normalized = normalizeDifficulty(difficulty);
        Random random = new Random(seed);
        int[] solution = new int[CELL_COUNT];
        if (!fillSolution(solution, random)) {
            throw new IllegalStateException("Unable to generate a complete Sudoku solution.");
        }

        int[] puzzle = solution.clone();
        List<Integer> order = new ArrayList<>();
        for (int index = 0; index < CELL_COUNT; index++) order.add(index);
        Collections.shuffle(order, random);

        int target = targetClueCount(normalized);
        int clues = CELL_COUNT;
        for (int index : order) {
            checkGenerationCancelled();
            if (clues <= target) break;
            int previous = puzzle[index];
            puzzle[index] = 0;
            if (countSolutions(puzzle, 2) == 1) {
                clues--;
            } else {
                puzzle[index] = previous;
            }
        }

        boolean[] givens = new boolean[CELL_COUNT];
        for (int index = 0; index < CELL_COUNT; index++) givens[index] = puzzle[index] != 0;
        return new SudokuEngine(normalized, seed, solution, givens,
                puzzle, new int[CELL_COUNT]);
    }

    private static boolean fillSolution(int[] board, Random random) {
        checkGenerationCancelled();
        int bestIndex = -1;
        int bestMask = 0;
        int bestCount = 10;
        for (int index = 0; index < CELL_COUNT; index++) {
            if (board[index] != 0) continue;
            int mask = candidateMask(board, index);
            int count = Integer.bitCount(mask);
            if (count == 0) return false;
            if (count < bestCount) {
                bestIndex = index;
                bestMask = mask;
                bestCount = count;
                if (count == 1) break;
            }
        }
        if (bestIndex < 0) return true;
        int[] candidates = digits(bestMask);
        shuffle(candidates, random);
        for (int digit : candidates) {
            board[bestIndex] = digit;
            if (fillSolution(board, random)) return true;
            board[bestIndex] = 0;
        }
        return false;
    }

    static int countSolutions(int[] board, int limit) {
        checkGenerationCancelled();
        if (limit <= 0) return 0;
        int bestIndex = -1;
        int bestMask = 0;
        int bestCount = 10;
        for (int index = 0; index < CELL_COUNT; index++) {
            if (board[index] != 0) continue;
            int mask = candidateMask(board, index);
            int count = Integer.bitCount(mask);
            if (count == 0) return 0;
            if (count < bestCount) {
                bestIndex = index;
                bestMask = mask;
                bestCount = count;
                if (count == 1) break;
            }
        }
        if (bestIndex < 0) return 1;

        int solutions = 0;
        for (int digit : digits(bestMask)) {
            board[bestIndex] = digit;
            solutions += countSolutions(board, limit - solutions);
            board[bestIndex] = 0;
            if (solutions >= limit) return solutions;
        }
        return solutions;
    }

    private static void checkGenerationCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Sudoku puzzle generation was cancelled.");
        }
    }

    private static int[] digits(int mask) {
        int[] result = new int[Integer.bitCount(mask)];
        int cursor = 0;
        for (int digit = 1; digit <= 9; digit++) {
            if ((mask & (1 << digit)) != 0) result[cursor++] = digit;
        }
        return result;
    }

    private static void shuffle(int[] values, Random random) {
        for (int index = values.length - 1; index > 0; index--) {
            int swap = random.nextInt(index + 1);
            int value = values[index];
            values[index] = values[swap];
            values[swap] = value;
        }
    }

    static int candidateMask(int[] board, int index) {
        int row = index / SIZE;
        int column = index % SIZE;
        int used = 0;
        for (int offset = 0; offset < SIZE; offset++) {
            used |= 1 << board[row * SIZE + offset];
            used |= 1 << board[offset * SIZE + column];
        }
        int firstRow = (row / 3) * 3;
        int firstColumn = (column / 3) * 3;
        for (int r = firstRow; r < firstRow + 3; r++) {
            for (int c = firstColumn; c < firstColumn + 3; c++) {
                used |= 1 << board[r * SIZE + c];
            }
        }
        return 0x3FE & ~used;
    }

    public String difficulty() { return difficulty; }
    public long seed() { return seed; }
    public int valueAt(int row, int column) { return valueAt(index(row, column)); }
    public int valueAt(int index) { return validIndex(index) ? values[index] : 0; }
    public int solutionAt(int index) { return validIndex(index) ? solution[index] : 0; }
    public boolean isGiven(int index) { return validIndex(index) && givens[index]; }
    public int notesAt(int index) { return validIndex(index) ? notes[index] : 0; }
    public int[] valuesCopy() { return values.clone(); }
    public int[] solutionCopy() { return solution.clone(); }

    /** Test hook returns only the original clues, never the hidden answer cells. */
    int[] cluesCopy() {
        int[] clues = new int[CELL_COUNT];
        for (int index = 0; index < CELL_COUNT; index++) {
            if (givens[index]) clues[index] = solution[index];
        }
        return clues;
    }

    public int remainingCells() {
        int remaining = 0;
        for (int value : values) if (value == 0) remaining++;
        return remaining;
    }

    public int mistakeCount() {
        int mistakes = 0;
        for (int index = 0; index < CELL_COUNT; index++) {
            if (!givens[index] && values[index] != 0 && values[index] != solution[index]) {
                mistakes++;
            }
        }
        return mistakes;
    }

    public boolean hasMistake(int index) {
        return validIndex(index) && !givens[index]
                && values[index] != 0 && values[index] != solution[index];
    }

    public boolean setValue(int index, int digit) {
        if (!validIndex(index) || givens[index] || digit < 0 || digit > 9) return false;
        if (digit != 0 && hasDuplicate(index, digit)) return false;
        values[index] = digit;
        notes[index] = 0;
        return true;
    }

    public boolean erase(int index) { return setValue(index, 0); }

    public boolean toggleNote(int index, int digit) {
        if (!validIndex(index) || givens[index] || values[index] != 0
                || digit < 1 || digit > 9) return false;
        int bit = 1 << digit;
        if ((candidateMask(values, index) & bit) == 0) return false;
        notes[index] ^= bit;
        return true;
    }

    public int candidateMaskAt(int index) {
        if (!validIndex(index) || values[index] != 0) return 0;
        return candidateMask(values, index);
    }

    private boolean hasDuplicate(int index, int digit) {
        int row = index / SIZE;
        int column = index % SIZE;
        for (int offset = 0; offset < SIZE; offset++) {
            int rowIndex = row * SIZE + offset;
            int columnIndex = offset * SIZE + column;
            if (rowIndex != index && values[rowIndex] == digit) return true;
            if (columnIndex != index && values[columnIndex] == digit) return true;
        }
        int firstRow = (row / 3) * 3;
        int firstColumn = (column / 3) * 3;
        for (int r = firstRow; r < firstRow + 3; r++) {
            for (int c = firstColumn; c < firstColumn + 3; c++) {
                int other = r * SIZE + c;
                if (other != index && values[other] == digit) return true;
            }
        }
        return false;
    }

    /** Fills the first empty or incorrect editable cell with its solution value. */
    public int revealHint() {
        for (int index = 0; index < CELL_COUNT; index++) {
            if (!givens[index] && values[index] != solution[index]) {
                values[index] = solution[index];
                notes[index] = 0;
                return index;
            }
        }
        return -1;
    }

    public boolean isComplete() {
        for (int value : values) if (value == 0) return false;
        return true;
    }

    public boolean isSolved() { return Arrays.equals(values, solution); }

    public void restart() {
        for (int index = 0; index < CELL_COUNT; index++) {
            values[index] = givens[index] ? solution[index] : 0;
            notes[index] = 0;
        }
    }

    public String serialize() {
        StringBuilder solutionText = new StringBuilder(CELL_COUNT);
        StringBuilder givenText = new StringBuilder(CELL_COUNT);
        StringBuilder valueText = new StringBuilder(CELL_COUNT);
        StringBuilder noteText = new StringBuilder(CELL_COUNT * 3);
        for (int index = 0; index < CELL_COUNT; index++) {
            solutionText.append(solution[index]);
            givenText.append(givens[index] ? '1' : '0');
            valueText.append(values[index]);
            noteText.append(String.format(java.util.Locale.ROOT, "%03x", notes[index]));
        }
        return SAVE_VERSION + "|" + difficulty + "|" + seed + "|"
                + solutionText + "|" + givenText + "|" + valueText + "|" + noteText;
    }

    public static SudokuEngine restore(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("Missing Sudoku save data.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 7 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported Sudoku save version.");
        }
        String difficulty = normalizeDifficulty(fields[1]);
        long seed;
        try {
            seed = Long.parseLong(fields[2]);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Sudoku seed.", exception);
        }
        if (fields[3].length() != CELL_COUNT || fields[4].length() != CELL_COUNT
                || fields[5].length() != CELL_COUNT || fields[6].length() != CELL_COUNT * 3) {
            throw new IllegalArgumentException("Invalid Sudoku save dimensions.");
        }

        int[] solution = new int[CELL_COUNT];
        int[] values = new int[CELL_COUNT];
        int[] notes = new int[CELL_COUNT];
        boolean[] givens = new boolean[CELL_COUNT];
        for (int index = 0; index < CELL_COUNT; index++) {
            solution[index] = digit(fields[3].charAt(index));
            values[index] = digit(fields[5].charAt(index));
            char given = fields[4].charAt(index);
            if (given != '0' && given != '1') {
                throw new IllegalArgumentException("Invalid Sudoku given mask.");
            }
            givens[index] = given == '1';
            if (solution[index] == 0 || (givens[index] && values[index] != solution[index])) {
                throw new IllegalArgumentException("Sudoku save changed a fixed clue.");
            }
            String note = fields[6].substring(index * 3, index * 3 + 3);
            try {
                notes[index] = Integer.parseInt(note, 16);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid Sudoku notes.", exception);
            }
            if (notes[index] < 0 || notes[index] > 0x3FE
                    || (notes[index] & 1) != 0
                    || (values[index] != 0 && notes[index] != 0)) {
                throw new IllegalArgumentException("Invalid Sudoku note state.");
            }
        }
        if (!isValidSolution(solution)) {
            throw new IllegalArgumentException("Invalid Sudoku solution in save data.");
        }
        int[] check = values.clone();
        for (int index = 0; index < CELL_COUNT; index++) {
            int value = check[index];
            if (value == 0) continue;
            check[index] = 0;
            if ((candidateMask(check, index) & (1 << value)) == 0) {
                throw new IllegalArgumentException("Conflicting Sudoku entries in save data.");
            }
            check[index] = value;
        }
        return new SudokuEngine(difficulty, seed, solution, givens, values, notes);
    }

    private static boolean isValidSolution(int[] board) {
        if (board.length != CELL_COUNT) return false;
        for (int index = 0; index < CELL_COUNT; index++) {
            int value = board[index];
            if (value < 1 || value > 9) return false;
            int[] copy = board.clone();
            copy[index] = 0;
            if ((candidateMask(copy, index) & (1 << value)) == 0) return false;
        }
        return true;
    }

    private static int digit(char value) {
        if (value < '0' || value > '9') {
            throw new IllegalArgumentException("Invalid Sudoku digit.");
        }
        return value - '0';
    }

    private static int index(int row, int column) {
        if (row < 0 || row >= SIZE || column < 0 || column >= SIZE) return -1;
        return row * SIZE + column;
    }

    private static boolean validIndex(int index) { return index >= 0 && index < CELL_COUNT; }
}
