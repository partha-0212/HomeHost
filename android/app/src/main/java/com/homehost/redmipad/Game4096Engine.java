package com.homehost.redmipad;

import java.util.Random;

/**
 * Pure-Java rules and state for Mochi Hub's 4096 game.
 *
 * A move compresses each line, merges equal neighbours once, then spawns one
 * tile. UI, Android storage and animation are deliberately kept elsewhere.
 */
public final class Game4096Engine {
    public static final int SIZE = 4;
    public static final long TARGET = 4096L;
    private static final String SAVE_VERSION = "4096v1";

    public enum Direction { LEFT, RIGHT, UP, DOWN }

    private final Random random;
    private long[][] board = new long[SIZE][SIZE];
    private long score;
    private boolean won;
    private boolean keepPlaying;
    private boolean gameOver;
    private Snapshot undoSnapshot;
    private int fourTileChancePercent;
    // Last-move signals are transient UI metadata and are deliberately not persisted.
    private long lastSpawnedValue;
    private long lastMergedValue;

    public Game4096Engine(Random random, int fourTileChancePercent) {
        this(random, fourTileChancePercent, true);
    }

    /**
     * Internal constructor for restore/test fixtures. It avoids generating a
     * disposable starting board and consuming random values before the loaded
     * state is installed.
     */
    private Game4096Engine(Random random, int fourTileChancePercent, boolean initializeNewGame) {
        this.random = random == null ? new Random() : random;
        setFourTileChancePercent(fourTileChancePercent);
        if (initializeNewGame) newGame();
    }

    public void setFourTileChancePercent(int percent) {
        fourTileChancePercent = Math.max(0, Math.min(100, percent));
    }

    public int fourTileChancePercent() {
        return fourTileChancePercent;
    }

    public static int fourTileChanceForDifficulty(String difficulty) {
        if ("Relaxed".equalsIgnoreCase(difficulty)) return 20;
        if ("Challenge".equalsIgnoreCase(difficulty)) return 5;
        return 10;
    }

    public void newGame() {
        board = new long[SIZE][SIZE];
        score = 0L;
        won = false;
        keepPlaying = false;
        gameOver = false;
        undoSnapshot = null;
        lastSpawnedValue = 0L;
        lastMergedValue = 0L;
        spawnTile();
        spawnTile();
        lastSpawnedValue = 0L;
    }

    /**
     * Applies one directional move. A no-op never spawns a tile and never
     * replaces the existing undo point.
     *
     * @return true only when at least one tile changed position or merged.
     */
    public boolean move(Direction direction) {
        if (direction == null || gameOver || (won && !keepPlaying)) return false;

        lastSpawnedValue = 0L;
        lastMergedValue = 0L;
        Snapshot before = snapshot();
        long gained = 0L;

        for (int line = 0; line < SIZE; line++) {
            long[] compact = new long[SIZE];
            boolean[] alreadyMerged = new boolean[SIZE];
            int write = 0;

            for (int step = 0; step < SIZE; step++) {
                int row = rowFor(direction, line, step);
                int column = columnFor(direction, line, step);
                long value = board[row][column];
                if (value == 0L) continue;

                if (write > 0 && compact[write - 1] == value
                        && !alreadyMerged[write - 1]) {
                    compact[write - 1] *= 2L;
                    long mergedValue = compact[write - 1];
                    gained += mergedValue;
                    lastMergedValue = Math.max(lastMergedValue, mergedValue);
                    alreadyMerged[write - 1] = true;
                } else {
                    compact[write] = value;
                    write++;
                }
            }

            for (int step = 0; step < SIZE; step++) {
                int row = rowFor(direction, line, step);
                int column = columnFor(direction, line, step);
                board[row][column] = compact[step];
            }
        }

        if (boardsEqual(before.board, board)) return false;

        score += gained;
        undoSnapshot = before;
        lastSpawnedValue = spawnTile();

        if (!won && containsTarget()) {
            won = true;
            keepPlaying = false;
        }
        updateGameOver();
        return true;
    }

    public boolean undo() {
        if (undoSnapshot == null) return false;
        board = copyBoard(undoSnapshot.board);
        score = undoSnapshot.score;
        won = undoSnapshot.won;
        keepPlaying = undoSnapshot.keepPlaying;
        gameOver = undoSnapshot.gameOver;
        undoSnapshot = null;
        lastSpawnedValue = 0L;
        lastMergedValue = 0L;
        return true;
    }

    /** Lets the player continue after first creating the 4096 target tile. */
    public boolean continueAfterWin() {
        if (!won || keepPlaying) return false;
        keepPlaying = true;
        updateGameOver();
        return true;
    }

    public long tileAt(int row, int column) {
        if (row < 0 || row >= SIZE || column < 0 || column >= SIZE) {
            throw new IndexOutOfBoundsException("Board coordinates must be 0..3.");
        }
        return board[row][column];
    }

    public long[][] boardCopy() {
        return copyBoard(board);
    }

    public long score() { return score; }
    public boolean hasWon() { return won; }
    public boolean isKeepingPlaying() { return keepPlaying; }
    public boolean isGameOver() { return gameOver; }
    public boolean canUndo() { return undoSnapshot != null; }
    public long lastSpawnedValue() { return lastSpawnedValue; }
    public long lastMergedValue() { return lastMergedValue; }

    public long highestTile() {
        long highest = 0L;
        for (long[] row : board) {
            for (long value : row) highest = Math.max(highest, value);
        }
        return highest;
    }

    public int occupiedCellCount() {
        int count = 0;
        for (long[] row : board) {
            for (long value : row) if (value != 0L) count++;
        }
        return count;
    }

    public String serialize() {
        Snapshot undo = undoSnapshot;
        return SAVE_VERSION + "|" + score
                + "|" + won
                + "|" + keepPlaying
                + "|" + gameOver
                + "|" + boardToString(board)
                + "|" + (undo != null)
                + "|" + (undo == null ? 0L : undo.score)
                + "|" + (undo != null && undo.won)
                + "|" + (undo != null && undo.keepPlaying)
                + "|" + (undo != null && undo.gameOver)
                + "|" + (undo == null ? "" : boardToString(undo.board));
    }

    public static Game4096Engine restore(String encoded, Random random, int fourTileChancePercent) {
        if (encoded == null) throw new IllegalArgumentException("Missing 4096 save data.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 12 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported 4096 save format.");
        }

        Game4096Engine restored = new Game4096Engine(random, fourTileChancePercent, false);
        restored.score = parseNonNegativeLong(fields[1], "score");
        restored.won = parseBoolean(fields[2]);
        restored.keepPlaying = parseBoolean(fields[3]);
        restored.gameOver = parseBoolean(fields[4]);
        restored.board = parseBoard(fields[5]);
        restored.lastSpawnedValue = 0L;
        restored.lastMergedValue = 0L;

        if (restored.keepPlaying && !restored.won) {
            throw new IllegalArgumentException("Invalid 4096 win state.");
        }

        if (parseBoolean(fields[6])) {
            long undoScore = parseNonNegativeLong(fields[7], "undo score");
            boolean undoWon = parseBoolean(fields[8]);
            boolean undoKeepPlaying = parseBoolean(fields[9]);
            boolean undoGameOver = parseBoolean(fields[10]);
            if (undoKeepPlaying && !undoWon) {
                throw new IllegalArgumentException("Invalid 4096 undo state.");
            }
            restored.undoSnapshot = new Snapshot(parseBoard(fields[11]), undoScore,
                    undoWon, undoKeepPlaying, undoGameOver);
        } else if (!fields[11].isEmpty()) {
            throw new IllegalArgumentException("Unexpected 4096 undo board.");
        }

        return restored;
    }

    static Game4096Engine fromBoard(long[][] board, long score, Random random,
                                    int fourTileChancePercent) {
        if (score < 0L) throw new IllegalArgumentException("Score cannot be negative.");
        Game4096Engine engine = new Game4096Engine(random, fourTileChancePercent, false);
        engine.board = copyAndValidateBoard(board);
        engine.score = score;
        engine.won = contains(engine.board, TARGET);
        engine.keepPlaying = false;
        engine.gameOver = false;
        engine.undoSnapshot = null;
        engine.lastSpawnedValue = 0L;
        engine.lastMergedValue = 0L;
        engine.updateGameOver();
        return engine;
    }

    private Snapshot snapshot() {
        return new Snapshot(copyBoard(board), score, won, keepPlaying, gameOver);
    }

    private long spawnTile() {
        int emptyCount = SIZE * SIZE - occupiedCellCount();
        if (emptyCount <= 0) return 0L;

        int targetIndex = random.nextInt(emptyCount);
        int seen = 0;
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                if (board[row][column] != 0L) continue;
                if (seen == targetIndex) {
                    long value = random.nextInt(100) < fourTileChancePercent ? 4L : 2L;
                    board[row][column] = value;
                    return value;
                }
                seen++;
            }
        }
        return 0L;
    }

    private void updateGameOver() {
        if (won && !keepPlaying) {
            gameOver = false;
            return;
        }

        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                long value = board[row][column];
                if (value == 0L) {
                    gameOver = false;
                    return;
                }
                if (row + 1 < SIZE && value == board[row + 1][column]) {
                    gameOver = false;
                    return;
                }
                if (column + 1 < SIZE && value == board[row][column + 1]) {
                    gameOver = false;
                    return;
                }
            }
        }
        gameOver = true;
    }

    private boolean containsTarget() {
        return contains(board, TARGET);
    }

    private static boolean contains(long[][] values, long target) {
        for (long[] row : values) {
            for (long value : row) if (value >= target) return true;
        }
        return false;
    }

    private static int rowFor(Direction direction, int line, int step) {
        switch (direction) {
            case UP: return step;
            case DOWN: return SIZE - 1 - step;
            default: return line;
        }
    }

    private static int columnFor(Direction direction, int line, int step) {
        switch (direction) {
            case LEFT: return step;
            case RIGHT: return SIZE - 1 - step;
            default: return line;
        }
    }

    private static String boardToString(long[][] values) {
        StringBuilder result = new StringBuilder();
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                if (result.length() > 0) result.append(',');
                result.append(values[row][column]);
            }
        }
        return result.toString();
    }

    private static long[][] parseBoard(String encoded) {
        String[] cells = encoded.split(",", -1);
        if (cells.length != SIZE * SIZE) {
            throw new IllegalArgumentException("A 4096 board must contain 16 cells.");
        }
        long[][] result = new long[SIZE][SIZE];
        for (int index = 0; index < cells.length; index++) {
            long value = parseNonNegativeLong(cells[index], "tile");
            if (value != 0L && (value & (value - 1L)) != 0L) {
                throw new IllegalArgumentException("Tile values must be powers of two.");
            }
            result[index / SIZE][index % SIZE] = value;
        }
        return result;
    }

    private static long parseNonNegativeLong(String encoded, String field) {
        try {
            long value = Long.parseLong(encoded);
            if (value < 0L) throw new NumberFormatException("negative");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid 4096 " + field + ".", exception);
        }
    }

    private static boolean parseBoolean(String encoded) {
        if ("true".equals(encoded)) return true;
        if ("false".equals(encoded)) return false;
        throw new IllegalArgumentException("Invalid 4096 boolean value.");
    }

    private static long[][] copyAndValidateBoard(long[][] source) {
        if (source == null || source.length != SIZE) {
            throw new IllegalArgumentException("A 4096 board must be 4 by 4.");
        }
        long[][] copy = new long[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            if (source[row] == null || source[row].length != SIZE) {
                throw new IllegalArgumentException("A 4096 board must be 4 by 4.");
            }
            for (int column = 0; column < SIZE; column++) {
                long value = source[row][column];
                if (value < 0L || (value != 0L && (value & (value - 1L)) != 0L)) {
                    throw new IllegalArgumentException("Tile values must be zero or powers of two.");
                }
                copy[row][column] = value;
            }
        }
        return copy;
    }

    private static long[][] copyBoard(long[][] source) {
        long[][] copy = new long[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            System.arraycopy(source[row], 0, copy[row], 0, SIZE);
        }
        return copy;
    }

    private static boolean boardsEqual(long[][] first, long[][] second) {
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                if (first[row][column] != second[row][column]) return false;
            }
        }
        return true;
    }

    private static final class Snapshot {
        final long[][] board;
        final long score;
        final boolean won;
        final boolean keepPlaying;
        final boolean gameOver;

        Snapshot(long[][] board, long score, boolean won,
                 boolean keepPlaying, boolean gameOver) {
            this.board = board;
            this.score = score;
            this.won = won;
            this.keepPlaying = keepPlaying;
            this.gameOver = gameOver;
        }
    }
}
