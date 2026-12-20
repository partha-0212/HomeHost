package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java Tetris rules and complete resumable state.
 *
 * The seven-bag generator, SRS-inspired wall kicks, gravity, hold and line
 * scoring are independent from Android Views and are covered by JVM tests.
 */
public final class TetrisEngine {
    public static final int WIDTH = 10;
    public static final int HEIGHT = 20;
    public static final int PREVIEW_COUNT = 5;
    private static final String SAVE_VERSION = "TETRIS1";
    private static final int PIECE_COUNT = 7;
    private static final int SPAWN_X = 3;
    private static final int SPAWN_Y = -1;

    public static final int I = 0;
    public static final int O = 1;
    public static final int T = 2;
    public static final int S = 3;
    public static final int Z = 4;
    public static final int J = 5;
    public static final int L = 6;

    private static final String[][] BASE_SHAPES = {
            {"....", "1111", "....", "...."}, // I
            {".11.", ".11.", "....", "...."}, // O
            {".1..", "111.", "....", "...."}, // T
            {".11.", "11..", "....", "...."}, // S
            {"11..", ".11.", "....", "...."}, // Z
            {"1...", "111.", "....", "...."}, // J
            {"..1.", "111.", "....", "...."}  // L
    };

    private static final boolean[][][][] SHAPES = buildShapes();
    private static final int[][] WALL_KICKS = {
            {0, 0}, {0, -1}, {0, 1}, {-1, 0}, {0, -2}, {0, 2}, {1, 0}, {-2, 0}
    };
    private static final int[][] I_WALL_KICKS = {
            {0, 0}, {0, -1}, {0, 1}, {0, -2}, {0, 2}, {-1, 0}, {1, 0}, {-2, 0}
    };

    private final String difficulty;
    private long randomState;
    private int[][] board = new int[HEIGHT][WIDTH];
    private final ArrayList<Integer> nextQueue = new ArrayList<>();

    private int currentType;
    private int rotation;
    private int currentX;
    private int currentY;
    private int heldType = -1;
    private boolean holdAvailable = true;
    private long score;
    private int linesCleared;
    private int level = 1;
    private boolean gameOver;
    private boolean paused;

    // Transient signals for sound and Mochi reactions. They never alter saves.
    private int lastClearedLines;
    private boolean lastPieceLocked;
    private boolean lastLevelUp;
    private int lastHardDropDistance;

    public TetrisEngine(String difficulty, long seed) {
        this(normalizeDifficulty(difficulty), seed, true);
    }

    private TetrisEngine(String difficulty, long seed, boolean initialize) {
        this.difficulty = normalizeDifficulty(difficulty);
        this.randomState = seed == 0L ? 0x9E3779B97F4A7C15L : seed;
        if (initialize) newGame();
    }

    public static String normalizeDifficulty(String value) {
        if ("Chill".equalsIgnoreCase(value)) return "Chill";
        if ("Fast".equalsIgnoreCase(value)) return "Fast";
        return "Standard";
    }

    public static long gravityDelayMs(String difficulty, int level) {
        long base;
        switch (normalizeDifficulty(difficulty)) {
            case "Chill": base = 980L; break;
            case "Fast": base = 560L; break;
            case "Standard":
            default: base = 760L; break;
        }
        return Math.max(95L, base - Math.max(0, level - 1) * 48L);
    }

    private static boolean[][][][] buildShapes() {
        boolean[][][][] result = new boolean[PIECE_COUNT][4][4][4];
        for (int type = 0; type < PIECE_COUNT; type++) {
            for (int row = 0; row < 4; row++) {
                for (int column = 0; column < 4; column++) {
                    result[type][0][row][column] =
                            BASE_SHAPES[type][row].charAt(column) == '1';
                }
            }
            for (int rotation = 1; rotation < 4; rotation++) {
                for (int row = 0; row < 4; row++) {
                    for (int column = 0; column < 4; column++) {
                        result[type][rotation][row][column] =
                                result[type][rotation - 1][3 - column][row];
                    }
                }
            }
        }
        return result;
    }

    public void newGame() {
        board = new int[HEIGHT][WIDTH];
        nextQueue.clear();
        score = 0L;
        linesCleared = 0;
        level = 1;
        heldType = -1;
        holdAvailable = true;
        gameOver = false;
        paused = false;
        resetSignals();
        spawnNextPiece();
    }

    public boolean moveLeft() {
        resetSignals();
        if (!canAcceptInput() || !canPlace(currentType, rotation, currentX - 1, currentY)) {
            return false;
        }
        currentX--;
        return true;
    }

    public boolean moveRight() {
        resetSignals();
        if (!canAcceptInput() || !canPlace(currentType, rotation, currentX + 1, currentY)) {
            return false;
        }
        currentX++;
        return true;
    }

    /** Rotates clockwise with bounded wall kicks at the sides and floor. */
    public boolean rotateClockwise() {
        return rotate(1);
    }

    /** Rotates counter-clockwise with the same collision-safe kick policy. */
    public boolean rotateCounterClockwise() {
        return rotate(-1);
    }

    private boolean rotate(int direction) {
        resetSignals();
        if (!canAcceptInput() || currentType == O) return false;
        int nextRotation = (rotation + direction + 4) % 4;
        int[][] kicks = currentType == I ? I_WALL_KICKS : WALL_KICKS;
        for (int[] kick : kicks) {
            int nextX = currentX + kick[1];
            int nextY = currentY + kick[0];
            if (canPlace(currentType, nextRotation, nextX, nextY)) {
                currentX = nextX;
                currentY = nextY;
                rotation = nextRotation;
                return true;
            }
        }
        return false;
    }

    /** One-row soft drop; reaching the floor locks the current tetromino. */
    public boolean softDrop() {
        resetSignals();
        if (!canAcceptInput()) return false;
        if (canPlace(currentType, rotation, currentX, currentY + 1)) {
            currentY++;
            score++;
            return true;
        }
        lockCurrentPiece();
        return true;
    }

    /** Drops to the ghost position, awards two points per row and locks. */
    public boolean hardDrop() {
        resetSignals();
        if (!canAcceptInput()) return false;
        int distance = 0;
        while (canPlace(currentType, rotation, currentX, currentY + 1)) {
            currentY++;
            distance++;
        }
        lastHardDropDistance = distance;
        score += distance * 2L;
        lockCurrentPiece();
        return true;
    }

    /** Gravity step. A blocked downward step locks and spawns the next piece. */
    public boolean tick() {
        resetSignals();
        if (!canAcceptInput()) return false;
        if (canPlace(currentType, rotation, currentX, currentY + 1)) {
            currentY++;
        } else {
            lockCurrentPiece();
        }
        return true;
    }

    /** Holds one tetromino once per falling piece. */
    public boolean hold() {
        resetSignals();
        if (!canAcceptInput() || !holdAvailable) return false;
        int outgoing = currentType;
        if (heldType < 0) {
            heldType = outgoing;
            spawnNextPiece();
        } else {
            currentType = heldType;
            heldType = outgoing;
            rotation = 0;
            currentX = SPAWN_X;
            currentY = SPAWN_Y;
            if (!canPlace(currentType, rotation, currentX, currentY)) gameOver = true;
        }
        holdAvailable = false;
        return true;
    }

    public void pause() {
        if (!gameOver) paused = true;
    }

    public void resume() {
        if (!gameOver) paused = false;
    }

    private boolean canAcceptInput() {
        return !gameOver && !paused;
    }

    private void lockCurrentPiece() {
        boolean overflow = false;
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                if (!cell(currentType, rotation, row, column)) continue;
                int targetRow = currentY + row;
                int targetColumn = currentX + column;
                if (targetRow < 0) {
                    overflow = true;
                } else if (targetRow < HEIGHT && targetColumn >= 0 && targetColumn < WIDTH) {
                    board[targetRow][targetColumn] = currentType + 1;
                }
            }
        }
        lastPieceLocked = true;
        holdAvailable = true;

        if (overflow) {
            gameOver = true;
            return;
        }

        int previousLevel = level;
        int cleared = clearFullRows();
        lastClearedLines = cleared;
        if (cleared > 0) {
            int[] rewards = {0, 100, 300, 500, 800};
            score += (long) rewards[cleared] * level;
            linesCleared += cleared;
            level = linesCleared / 10 + 1;
            lastLevelUp = level > previousLevel;
        }
        spawnNextPiece();
    }

    private int clearFullRows() {
        int writeRow = HEIGHT - 1;
        int cleared = 0;
        for (int readRow = HEIGHT - 1; readRow >= 0; readRow--) {
            boolean full = true;
            for (int column = 0; column < WIDTH; column++) {
                if (board[readRow][column] == 0) {
                    full = false;
                    break;
                }
            }
            if (full) {
                cleared++;
                continue;
            }
            if (writeRow != readRow) {
                System.arraycopy(board[readRow], 0, board[writeRow], 0, WIDTH);
            }
            writeRow--;
        }
        while (writeRow >= 0) {
            for (int column = 0; column < WIDTH; column++) board[writeRow][column] = 0;
            writeRow--;
        }
        return cleared;
    }

    private void spawnNextPiece() {
        currentType = drawNextPiece();
        rotation = 0;
        currentX = SPAWN_X;
        currentY = SPAWN_Y;
        if (!canPlace(currentType, rotation, currentX, currentY)) {
            gameOver = true;
        }
    }

    private int drawNextPiece() {
        if (nextQueue.size() < PIECE_COUNT) addShuffledBag();
        return nextQueue.remove(0);
    }

    private void addShuffledBag() {
        ArrayList<Integer> bag = new ArrayList<>();
        for (int type = 0; type < PIECE_COUNT; type++) bag.add(type);
        for (int i = bag.size() - 1; i > 0; i--) {
            int j = nextRandomInt(i + 1);
            int swap = bag.get(i);
            bag.set(i, bag.get(j));
            bag.set(j, swap);
        }
        nextQueue.addAll(bag);
    }

    private long nextRandomLong() {
        long value = randomState;
        value ^= value << 13;
        value ^= value >>> 7;
        value ^= value << 17;
        randomState = value == 0L ? 0x9E3779B97F4A7C15L : value;
        return randomState;
    }

    private int nextRandomInt(int bound) {
        return (int) ((nextRandomLong() >>> 1) % bound);
    }

    private boolean canPlace(int type, int pieceRotation, int x, int y) {
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                if (!cell(type, pieceRotation, row, column)) continue;
                int targetX = x + column;
                int targetY = y + row;
                if (targetX < 0 || targetX >= WIDTH || targetY >= HEIGHT) return false;
                if (targetY >= 0 && board[targetY][targetX] != 0) return false;
            }
        }
        return true;
    }

    private static boolean cell(int type, int pieceRotation, int row, int column) {
        return type >= 0 && type < PIECE_COUNT
                && pieceRotation >= 0 && pieceRotation < 4
                && row >= 0 && row < 4 && column >= 0 && column < 4
                && SHAPES[type][pieceRotation][row][column];
    }

    public static boolean pieceCell(int type, int pieceRotation, int row, int column) {
        return cell(type, pieceRotation, row, column);
    }

    public int ghostY() {
        int ghost = currentY;
        if (gameOver) return ghost;
        while (canPlace(currentType, rotation, currentX, ghost + 1)) ghost++;
        return ghost;
    }

    private void resetSignals() {
        lastClearedLines = 0;
        lastPieceLocked = false;
        lastLevelUp = false;
        lastHardDropDistance = 0;
    }

    public int cellAt(int row, int column) {
        if (row < 0 || row >= HEIGHT || column < 0 || column >= WIDTH) {
            throw new IndexOutOfBoundsException("Tetris board coordinates out of range.");
        }
        return board[row][column];
    }

    public int[][] boardCopy() {
        int[][] copy = new int[HEIGHT][WIDTH];
        for (int row = 0; row < HEIGHT; row++) {
            System.arraycopy(board[row], 0, copy[row], 0, WIDTH);
        }
        return copy;
    }

    public int currentType() { return currentType; }
    public int currentRotation() { return rotation; }
    public int currentX() { return currentX; }
    public int currentY() { return currentY; }
    public int heldType() { return heldType; }
    public boolean holdAvailable() { return holdAvailable; }
    public long score() { return score; }
    public int linesCleared() { return linesCleared; }
    public int level() { return level; }
    public boolean isGameOver() { return gameOver; }
    public boolean isPaused() { return paused; }
    public String difficulty() { return difficulty; }
    public int lastClearedLines() { return lastClearedLines; }
    public boolean lastPieceLocked() { return lastPieceLocked; }
    public boolean lastLevelUp() { return lastLevelUp; }
    public int lastHardDropDistance() { return lastHardDropDistance; }

    public int stackHeight() {
        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {
                if (board[row][column] != 0) return HEIGHT - row;
            }
        }
        return 0;
    }

    public int[] nextPieces() {
        int count = Math.min(PREVIEW_COUNT, nextQueue.size());
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = nextQueue.get(i);
        return result;
    }

    /** Full immutable queue snapshot for deterministic rules tests. */
    int[] nextQueueCopy() {
        int[] result = new int[nextQueue.size()];
        for (int i = 0; i < nextQueue.size(); i++) result[i] = nextQueue.get(i);
        return result;
    }

    public String serialize() {
        StringBuilder encodedBoard = new StringBuilder(HEIGHT * WIDTH);
        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {
                encodedBoard.append((char) ('0' + board[row][column]));
            }
        }
        StringBuilder encodedQueue = new StringBuilder(nextQueue.size());
        for (int type : nextQueue) encodedQueue.append((char) ('0' + type));
        return SAVE_VERSION + "|" + difficulty + "|" + score + "|" + linesCleared
                + "|" + level + "|" + gameOver + "|" + paused + "|" + encodedBoard
                + "|" + currentType + "|" + rotation + "|" + currentX + "|" + currentY
                + "|" + heldType + "|" + holdAvailable + "|" + encodedQueue + "|" + randomState;
    }

    public static TetrisEngine restore(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("Missing Tetris save.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 16 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported Tetris save format.");
        }
        String difficulty = normalizeDifficulty(fields[1]);
        if (!difficulty.equals(fields[1])) throw new IllegalArgumentException("Invalid Tetris difficulty.");
        long score = parseNonNegativeLong(fields[2], "score");
        int lines = parseNonNegativeInt(fields[3], "lines");
        int level = parseNonNegativeInt(fields[4], "level");
        boolean gameOver = parseBoolean(fields[5]);
        boolean paused = parseBoolean(fields[6]);
        if (level != lines / 10 + 1 || level < 1 || level > 100000) {
            throw new IllegalArgumentException("Invalid Tetris level progression.");
        }
        if (fields[7].length() != HEIGHT * WIDTH) {
            throw new IllegalArgumentException("Invalid Tetris board length.");
        }
        int[][] board = new int[HEIGHT][WIDTH];
        for (int index = 0; index < fields[7].length(); index++) {
            char encodedCell = fields[7].charAt(index);
            if (encodedCell < '0' || encodedCell > '7') {
                throw new IllegalArgumentException("Invalid Tetris board cell.");
            }
            board[index / WIDTH][index % WIDTH] = encodedCell - '0';
        }

        int currentType = parseRange(fields[8], 0, PIECE_COUNT - 1, "current piece");
        int rotation = parseRange(fields[9], 0, 3, "rotation");
        int x = parseRange(fields[10], -3, WIDTH, "piece x");
        int y = parseRange(fields[11], -4, HEIGHT, "piece y");
        int heldType = parseRange(fields[12], -1, PIECE_COUNT - 1, "held piece");
        boolean holdAvailable = parseBoolean(fields[13]);
        if (fields[14].length() > 64) throw new IllegalArgumentException("Invalid Tetris next queue.");
        ArrayList<Integer> queue = new ArrayList<>();
        for (int i = 0; i < fields[14].length(); i++) {
            char value = fields[14].charAt(i);
            if (value < '0' || value >= '0' + PIECE_COUNT) {
                throw new IllegalArgumentException("Invalid Tetris next piece.");
            }
            queue.add(value - '0');
        }
        long randomState = parseLong(fields[15], "random state");
        if (randomState == 0L) randomState = 0x9E3779B97F4A7C15L;

        TetrisEngine engine = new TetrisEngine(difficulty, randomState, false);
        engine.board = board;
        engine.score = score;
        engine.linesCleared = lines;
        engine.level = level;
        engine.gameOver = gameOver;
        engine.paused = paused;
        engine.currentType = currentType;
        engine.rotation = rotation;
        engine.currentX = x;
        engine.currentY = y;
        engine.heldType = heldType;
        engine.holdAvailable = holdAvailable;
        engine.nextQueue.addAll(queue);
        if (!gameOver && !engine.canPlace(currentType, rotation, x, y)) {
            throw new IllegalArgumentException("Tetris save has a colliding active piece.");
        }
        return engine;
    }

    private static int parseRange(String value, int min, int max, String label) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < min || parsed > max) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Tetris " + label + ".");
        }
    }

    private static int parseNonNegativeInt(String value, String label) {
        return parseRange(value, 0, Integer.MAX_VALUE, label);
    }

    private static long parseNonNegativeLong(String value, String label) {
        long parsed = parseLong(value, label);
        if (parsed < 0L) throw new IllegalArgumentException("Invalid Tetris " + label + ".");
        return parsed;
    }

    private static long parseLong(String value, String label) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Tetris " + label + ".");
        }
    }

    private static boolean parseBoolean(String value) {
        if ("true".equals(value)) return true;
        if ("false".equals(value)) return false;
        throw new IllegalArgumentException("Invalid Tetris boolean.");
    }

    /** Package-private, validated fixture factory used by gameplay engine tests. */
    static TetrisEngine fixture(String difficulty, long seed, int[][] cells,
                                int activeType, int activeRotation, int x, int y,
                                int priorLines) {
        if (cells == null || cells.length != HEIGHT) {
            throw new IllegalArgumentException("Fixture needs 20 rows.");
        }
        TetrisEngine engine = new TetrisEngine(difficulty, seed);
        int[][] copy = new int[HEIGHT][WIDTH];
        for (int row = 0; row < HEIGHT; row++) {
            if (cells[row] == null || cells[row].length != WIDTH) {
                throw new IllegalArgumentException("Fixture row needs 10 columns.");
            }
            for (int column = 0; column < WIDTH; column++) {
                if (cells[row][column] < 0 || cells[row][column] > PIECE_COUNT) {
                    throw new IllegalArgumentException("Invalid fixture cell.");
                }
                copy[row][column] = cells[row][column];
            }
        }
        engine.board = copy;
        engine.currentType = parseRange(Integer.toString(activeType), 0, PIECE_COUNT - 1, "active piece");
        engine.rotation = parseRange(Integer.toString(activeRotation), 0, 3, "rotation");
        engine.currentX = x;
        engine.currentY = y;
        engine.linesCleared = Math.max(0, priorLines);
        engine.level = engine.linesCleared / 10 + 1;
        engine.score = 0L;
        engine.gameOver = false;
        engine.paused = false;
        engine.holdAvailable = true;
        engine.resetSignals();
        if (!engine.canPlace(activeType, activeRotation, x, y)) {
            throw new IllegalArgumentException("Fixture active piece collides.");
        }
        return engine;
    }
}

