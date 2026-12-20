package com.homehost.redmipad;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java Minesweeper model with deferred layout generation, a guaranteed
 * safe 3x3 opening, flood fill, flag counting, chording, win/loss and saves.
 */
public final class MinesweeperEngine {
    public static final int RESULT_NO_CHANGE = 0;
    public static final int RESULT_REVEALED = 1;
    public static final int RESULT_EXPLODED = 2;
    public static final int RESULT_WON = 3;
    private static final String SAVE_VERSION = "MNS1";

    private final String difficulty;
    private final int rows;
    private final int columns;
    private final int mineCount;
    private final long seed;
    private final boolean[] mines;
    private final boolean[] revealed;
    private final boolean[] flagged;

    private boolean initialized;
    private boolean gameOver;
    private boolean won;
    private int firstClick = -1;
    private int explodedIndex = -1;
    private int safeRevealed;
    private int flagCount;

    private MinesweeperEngine(String difficulty, int rows, int columns, int mineCount,
                              long seed, boolean[] mines, boolean[] revealed,
                              boolean[] flagged, boolean initialized, boolean gameOver,
                              boolean won, int firstClick, int explodedIndex,
                              int safeRevealed, int flagCount) {
        this.difficulty = difficulty;
        this.rows = rows;
        this.columns = columns;
        this.mineCount = mineCount;
        this.seed = seed;
        this.mines = mines.clone();
        this.revealed = revealed.clone();
        this.flagged = flagged.clone();
        this.initialized = initialized;
        this.gameOver = gameOver;
        this.won = won;
        this.firstClick = firstClick;
        this.explodedIndex = explodedIndex;
        this.safeRevealed = safeRevealed;
        this.flagCount = flagCount;
    }

    public static String normalizeDifficulty(String value) {
        if ("Intermediate".equalsIgnoreCase(value)) return "Intermediate";
        if ("Expert".equalsIgnoreCase(value)) return "Expert";
        return "Beginner";
    }

    public static int rowsForDifficulty(String difficulty) {
        return "Beginner".equals(normalizeDifficulty(difficulty)) ? 9 : 16;
    }

    public static int columnsForDifficulty(String difficulty) {
        switch (normalizeDifficulty(difficulty)) {
            case "Expert": return 30;
            case "Intermediate": return 16;
            default: return 9;
        }
    }

    public static int minesForDifficulty(String difficulty) {
        switch (normalizeDifficulty(difficulty)) {
            case "Expert": return 99;
            case "Intermediate": return 40;
            default: return 10;
        }
    }

    public static MinesweeperEngine newGame(String difficulty, Random random) {
        Random source = random == null ? new Random() : random;
        return create(difficulty, source.nextLong());
    }

    public static MinesweeperEngine create(String difficulty, long seed) {
        String normalized = normalizeDifficulty(difficulty);
        int rows = rowsForDifficulty(normalized);
        int columns = columnsForDifficulty(normalized);
        int count = minesForDifficulty(normalized);
        int cells = rows * columns;
        return new MinesweeperEngine(normalized, rows, columns, count, seed,
                new boolean[cells], new boolean[cells], new boolean[cells],
                false, false, false, -1, -1, 0, 0);
    }

    public String difficulty() { return difficulty; }
    public int rows() { return rows; }
    public int columns() { return columns; }
    public int mineCount() { return mineCount; }
    public long seed() { return seed; }
    public boolean isInitialized() { return initialized; }
    public boolean isGameOver() { return gameOver; }
    public boolean isWon() { return won; }
    public int firstClickIndex() { return firstClick; }
    public int explodedIndex() { return explodedIndex; }
    public int flagCount() { return flagCount; }
    public int remainingMines() { return mineCount - flagCount; }
    public int safeCellsRevealed() { return safeRevealed; }
    public int totalSafeCells() { return rows * columns - mineCount; }

    public boolean isRevealed(int row, int column) {
        int index = index(row, column);
        return index >= 0 && revealed[index];
    }

    public boolean isFlagged(int row, int column) {
        int index = index(row, column);
        return index >= 0 && flagged[index];
    }

    public boolean hasMineAt(int row, int column) {
        int index = index(row, column);
        return index >= 0 && initialized && mines[index];
    }

    public boolean isMineShown(int row, int column) {
        int index = index(row, column);
        return index >= 0 && initialized && mines[index]
                && (revealed[index] || gameOver);
    }

    public int adjacentMinesAt(int row, int column) {
        int index = index(row, column);
        if (index < 0 || !initialized || mines[index]) return 0;
        return adjacentMines(index);
    }

    public int reveal(int row, int column) {
        int index = index(row, column);
        if (index < 0 || gameOver || flagged[index]) return RESULT_NO_CHANGE;
        if (revealed[index]) return chord(index);
        if (!initialized) initializeBoard(index);
        return revealCells(Collections.singletonList(index));
    }

    /** Reveals neighbours when the number of adjacent flags matches the clue. */
    private int chord(int index) {
        int number = adjacentMines(index);
        if (number <= 0) return RESULT_NO_CHANGE;
        int flags = 0;
        List<Integer> neighbours = neighbours(index);
        for (int neighbour : neighbours) if (flagged[neighbour]) flags++;
        if (flags != number) return RESULT_NO_CHANGE;
        List<Integer> targets = new ArrayList<>();
        for (int neighbour : neighbours) {
            if (!revealed[neighbour] && !flagged[neighbour]) targets.add(neighbour);
        }
        return targets.isEmpty() ? RESULT_NO_CHANGE : revealCells(targets);
    }

    public boolean toggleFlag(int row, int column) {
        int index = index(row, column);
        if (index < 0 || gameOver || revealed[index]) return false;
        flagged[index] = !flagged[index];
        flagCount += flagged[index] ? 1 : -1;
        return true;
    }

    public void restart() {
        for (int index = 0; index < mines.length; index++) {
            mines[index] = false;
            revealed[index] = false;
            flagged[index] = false;
        }
        initialized = false;
        gameOver = false;
        won = false;
        firstClick = -1;
        explodedIndex = -1;
        safeRevealed = 0;
        flagCount = 0;
    }

    private void initializeBoard(int safeIndex) {
        firstClick = safeIndex;
        Random random = new Random(seed ^ (0x9E3779B97F4A7C15L * (safeIndex + 1L)));
        List<Integer> candidates = new ArrayList<>();
        int safeRow = safeIndex / columns;
        int safeColumn = safeIndex % columns;
        for (int index = 0; index < mines.length; index++) {
            int row = index / columns;
            int column = index % columns;
            if (Math.abs(row - safeRow) <= 1 && Math.abs(column - safeColumn) <= 1) {
                continue;
            }
            candidates.add(index);
        }
        if (candidates.size() < mineCount) {
            throw new IllegalStateException("Not enough cells for a safe first reveal.");
        }
        Collections.shuffle(candidates, random);
        for (int index = 0; index < mineCount; index++) mines[candidates.get(index)] = true;
        initialized = true;
    }

    private int revealCells(List<Integer> targets) {
        ArrayDeque<Integer> queue = new ArrayDeque<>(targets);
        boolean changed = false;
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
            if (index < 0 || revealed[index] || flagged[index]) continue;
            if (mines[index]) {
                explodedIndex = index;
                gameOver = true;
                revealAllMines();
                return RESULT_EXPLODED;
            }
            revealed[index] = true;
            safeRevealed++;
            changed = true;
            if (adjacentMines(index) == 0) {
                for (int neighbour : neighbours(index)) {
                    if (!revealed[neighbour] && !flagged[neighbour] && !mines[neighbour]) {
                        queue.addLast(neighbour);
                    }
                }
            }
        }
        if (safeRevealed == totalSafeCells()) {
            won = true;
            gameOver = true;
            return RESULT_WON;
        }
        return changed ? RESULT_REVEALED : RESULT_NO_CHANGE;
    }

    private void revealAllMines() {
        for (int index = 0; index < mines.length; index++) {
            if (mines[index]) revealed[index] = true;
        }
    }

    private int adjacentMines(int index) {
        int count = 0;
        for (int neighbour : neighbours(index)) if (mines[neighbour]) count++;
        return count;
    }

    private List<Integer> neighbours(int index) {
        int row = index / columns;
        int column = index % columns;
        List<Integer> result = new ArrayList<>(8);
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int r = row + dr;
                int c = column + dc;
                if (r >= 0 && r < rows && c >= 0 && c < columns) {
                    result.add(r * columns + c);
                }
            }
        }
        return result;
    }

    public String serialize() {
        return SAVE_VERSION + "|" + difficulty + "|" + seed + "|" + rows + "|"
                + columns + "|" + mineCount + "|" + (initialized ? "1" : "0") + "|"
                + (gameOver ? "1" : "0") + "|" + (won ? "1" : "0") + "|"
                + firstClick + "|" + explodedIndex + "|" + safeRevealed + "|"
                + encodeBits(mines) + "|" + encodeBits(revealed) + "|"
                + encodeBits(flagged);
    }

    public static MinesweeperEngine restore(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("Missing Minesweeper save data.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 15 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported Minesweeper save version.");
        }
        String difficulty = normalizeDifficulty(fields[1]);
        int rows = parseInt(fields[3]);
        int columns = parseInt(fields[4]);
        int mineCount = parseInt(fields[5]);
        if (rows != rowsForDifficulty(difficulty)
                || columns != columnsForDifficulty(difficulty)
                || mineCount != minesForDifficulty(difficulty)) {
            throw new IllegalArgumentException("Minesweeper board dimensions do not match preset.");
        }
        long seed;
        try {
            seed = Long.parseLong(fields[2]);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Minesweeper seed.", exception);
        }
        boolean initialized = bit(fields[6]);
        boolean gameOver = bit(fields[7]);
        boolean won = bit(fields[8]);
        int firstClick = parseInt(fields[9]);
        int explodedIndex = parseInt(fields[10]);
        int safeRevealed = parseInt(fields[11]);
        int cells = rows * columns;
        boolean[] mines = decodeBits(fields[12], cells);
        boolean[] revealed = decodeBits(fields[13], cells);
        boolean[] flagged = decodeBits(fields[14], cells);

        int actualMines = 0;
        int actualSafeRevealed = 0;
        int flags = 0;
        for (int index = 0; index < cells; index++) {
            if (mines[index]) actualMines++;
            if (revealed[index] && !mines[index]) actualSafeRevealed++;
            if (flagged[index]) flags++;
        }
        if (initialized) {
            if (actualMines != mineCount || firstClick < 0 || firstClick >= cells
                    || mines[firstClick] || !revealed[firstClick]) {
                throw new IllegalArgumentException("Invalid generated Minesweeper board.");
            }
        } else if (actualMines != 0 || firstClick != -1 || safeRevealed != 0
                || gameOver || won || explodedIndex != -1) {
            throw new IllegalArgumentException("Unstarted Minesweeper board contains game state.");
        }
        if (safeRevealed != actualSafeRevealed || safeRevealed < 0
                || safeRevealed > cells - mineCount || flags > cells - safeRevealed) {
            throw new IllegalArgumentException("Invalid Minesweeper counters.");
        }
        if (won && (!gameOver || explodedIndex != -1 || safeRevealed != cells - mineCount)) {
            throw new IllegalArgumentException("Invalid Minesweeper win state.");
        }
        if (explodedIndex >= 0 && (!gameOver || won || explodedIndex >= cells
                || !mines[explodedIndex] || !revealed[explodedIndex])) {
            throw new IllegalArgumentException("Invalid Minesweeper loss state.");
        }
        if (gameOver && !won && explodedIndex < 0) {
            throw new IllegalArgumentException("A lost board must contain an exploded mine.");
        }
        return new MinesweeperEngine(difficulty, rows, columns, mineCount, seed,
                mines, revealed, flagged, initialized, gameOver, won,
                firstClick, explodedIndex, safeRevealed, flags);
    }

    static MinesweeperEngine fixture(String difficulty, long seed,
                                     int firstClick, boolean[] mineLayout) {
        MinesweeperEngine base = create(difficulty, seed);
        if (mineLayout == null || mineLayout.length != base.mines.length
                || firstClick < 0 || firstClick >= mineLayout.length
                || mineLayout[firstClick]) {
            throw new IllegalArgumentException("Invalid Minesweeper fixture.");
        }
        int mines = 0;
        for (boolean mine : mineLayout) if (mine) mines++;
        if (mines != base.mineCount) throw new IllegalArgumentException("Fixture mine count mismatch.");
        return new MinesweeperEngine(base.difficulty, base.rows, base.columns,
                base.mineCount, seed, mineLayout, new boolean[base.mines.length],
                new boolean[base.mines.length], true, false, false,
                firstClick, -1, 0, 0);
    }

    private static String encodeBits(boolean[] values) {
        StringBuilder result = new StringBuilder(values.length);
        for (boolean value : values) result.append(value ? '1' : '0');
        return result.toString();
    }

    private static boolean[] decodeBits(String encoded, int expectedLength) {
        if (encoded.length() != expectedLength) {
            throw new IllegalArgumentException("Invalid Minesweeper bitset length.");
        }
        boolean[] result = new boolean[expectedLength];
        for (int index = 0; index < expectedLength; index++) {
            char value = encoded.charAt(index);
            if (value != '0' && value != '1') {
                throw new IllegalArgumentException("Invalid Minesweeper bitset.");
            }
            result[index] = value == '1';
        }
        return result;
    }

    private static boolean bit(String value) {
        if ("1".equals(value)) return true;
        if ("0".equals(value)) return false;
        throw new IllegalArgumentException("Invalid Minesweeper state bit.");
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Minesweeper counter.", exception);
        }
    }

    private int index(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column >= columns) return -1;
        return row * columns + column;
    }
}
