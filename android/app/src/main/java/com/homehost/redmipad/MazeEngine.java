package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java rules for Mochi Hub's arrow-clearance Maze puzzle.
 *
 * An arrow can leave the board only when every cell between its head and the
 * board edge is already empty. The generator builds a guaranteed-solvable
 * board by constructing a valid extraction order in reverse.
 */
public final class MazeEngine {
    private static final String SAVE_VERSION = "MAZE1";
    private static final int MIN_SIZE = 5;
    private static final int MAX_SIZE = 9;
    private static final int GENERATION_ATTEMPTS = 72;

    public enum Direction {
        UP('U', -1, 0),
        DOWN('D', 1, 0),
        LEFT('L', 0, -1),
        RIGHT('R', 0, 1);

        private final char code;
        private final int rowStep;
        private final int columnStep;

        Direction(char code, int rowStep, int columnStep) {
            this.code = code;
            this.rowStep = rowStep;
            this.columnStep = columnStep;
        }

        public char code() {
            return code;
        }

        static Direction fromCode(char code) {
            for (Direction direction : values()) {
                if (direction.code == code) return direction;
            }
            return null;
        }
    }

    private final String difficulty;
    private final int level;
    private final int size;
    private final long seed;
    private final Direction[] directions;
    private final boolean[] active;
    private int moves;
    private int lastRemovedIndex = -1;

    private MazeEngine(String difficulty, int level, int size, long seed,
                       Direction[] directions, boolean[] active, int moves) {
        this.difficulty = difficulty;
        this.level = level;
        this.size = size;
        this.seed = seed;
        this.directions = directions.clone();
        this.active = active.clone();
        this.moves = moves;
    }

    public static MazeEngine newPuzzle(String difficulty, int level, Random random) {
        Random source = random == null ? new Random() : random;
        String normalized = normalizeDifficulty(difficulty);
        int safeLevel = Math.max(1, Math.min(100000, level));
        return create(normalized, safeLevel, source.nextLong());
    }

    static MazeEngine create(String difficulty, int level, long seed) {
        String normalized = normalizeDifficulty(difficulty);
        int safeLevel = Math.max(1, Math.min(100000, level));
        int size = sizeForDifficulty(normalized, safeLevel);
        Direction[] directions = generateDirections(size, seed);
        boolean[] active = new boolean[directions.length];
        for (int index = 0; index < directions.length; index++) {
            active[index] = directions[index] != null;
        }
        return new MazeEngine(normalized, safeLevel, size, seed,
                directions, active, 0);
    }

    public static int sizeForDifficulty(String difficulty, int level) {
        int base;
        switch (normalizeDifficulty(difficulty)) {
            case "Calm": base = 5; break;
            case "Tricky": base = 7; break;
            case "Standard":
            default: base = 6; break;
        }
        int progression = Math.max(0, level - 1) / 4;
        return Math.min(MAX_SIZE, Math.max(MIN_SIZE, base + progression));
    }

    public String difficulty() { return difficulty; }
    public int level() { return level; }
    public int size() { return size; }
    public long seed() { return seed; }
    public int moves() { return moves; }
    public int lastRemovedIndex() { return lastRemovedIndex; }

    public int initialArrowCount() {
        int count = 0;
        for (Direction direction : directions) if (direction != null) count++;
        return count;
    }

    public int remainingArrows() {
        int count = 0;
        for (boolean value : active) if (value) count++;
        return count;
    }

    public boolean isSolved() {
        return remainingArrows() == 0;
    }

    public boolean isArrowActive(int index) {
        return index >= 0 && index < active.length && active[index];
    }

    public Direction directionAt(int index) {
        if (index < 0 || index >= directions.length) return null;
        return directions[index];
    }

    public Direction directionAt(int row, int column) {
        if (!isInside(row, column)) return null;
        return directionAt(row * size + column);
    }

    public boolean canClear(int index) {
        return isArrowActive(index) && firstBlocker(index) < 0;
    }

    /** Returns the first active arrow blocking this arrow, or -1 when unblocked. */
    public int firstBlocker(int index) {
        if (!isArrowActive(index)) return -1;
        return firstBlocker(index, active, directions, size);
    }

    /** Clears one arrow only when its full route to the edge is open. */
    public boolean clearArrow(int index) {
        if (!canClear(index)) return false;
        active[index] = false;
        moves++;
        lastRemovedIndex = index;
        return true;
    }

    public void restart() {
        for (int index = 0; index < active.length; index++) {
            active[index] = directions[index] != null;
        }
        moves = 0;
        lastRemovedIndex = -1;
    }

    public MazeEngine nextPuzzle(Random random) {
        return newPuzzle(difficulty, Math.min(100000, level + 1), random);
    }

    public String serialize() {
        StringBuilder directionCodes = new StringBuilder(directions.length);
        StringBuilder activeBits = new StringBuilder(active.length);
        for (int index = 0; index < directions.length; index++) {
            directionCodes.append(directions[index] == null ? '.' : directions[index].code());
            activeBits.append(active[index] ? '1' : '0');
        }
        return SAVE_VERSION + "|" + difficulty + "|" + level + "|" + size
                + "|" + seed + "|" + moves + "|" + directionCodes + "|" + activeBits;
    }

    public static MazeEngine restore(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("Missing Maze save data.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 8 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported Maze save format.");
        }

        String difficulty = normalizeDifficulty(fields[1]);
        int level = parseInt(fields[2], "level");
        int size = parseInt(fields[3], "size");
        long seed = parseLong(fields[4], "seed");
        int moves = parseInt(fields[5], "moves");
        if (level < 1 || level > 100000 || size != sizeForDifficulty(difficulty, level)
                || moves < 0 || moves > size * size) {
            throw new IllegalArgumentException("Invalid Maze save metadata.");
        }

        int cellCount = size * size;
        if (fields[6].length() != cellCount || fields[7].length() != cellCount) {
            throw new IllegalArgumentException("Maze save has an invalid board length.");
        }

        Direction[] directions = new Direction[cellCount];
        boolean[] active = new boolean[cellCount];
        int initialCount = 0;
        int removedCount = 0;
        for (int index = 0; index < cellCount; index++) {
            char code = fields[6].charAt(index);
            if (code != '.') {
                directions[index] = Direction.fromCode(code);
                if (directions[index] == null) {
                    throw new IllegalArgumentException("Maze save contains an invalid arrow.");
                }
                initialCount++;
            }
            char activeCode = fields[7].charAt(index);
            if (activeCode != '0' && activeCode != '1') {
                throw new IllegalArgumentException("Maze save contains an invalid active flag.");
            }
            active[index] = activeCode == '1';
            if (active[index] && directions[index] == null) {
                throw new IllegalArgumentException("An active Maze cell must contain an arrow.");
            }
            if (!active[index] && directions[index] != null) removedCount++;
        }
        if (initialCount == 0 || removedCount != moves
                || !canComplete(directions, active, size)) {
            throw new IllegalArgumentException("Maze save is inconsistent or unsolvable.");
        }

        return new MazeEngine(difficulty, level, size, seed,
                directions, active, moves);
    }

    private boolean isInside(int row, int column) {
        return row >= 0 && row < size && column >= 0 && column < size;
    }

    private static Direction[] generateDirections(int size, long seed) {
        int cellCount = size * size;
        Direction[] best = new Direction[cellCount];
        int bestCount = -1;
        int desiredCount = Math.max(8, Math.round(cellCount * 0.40f));

        for (int attempt = 0; attempt < GENERATION_ATTEMPTS; attempt++) {
            Random random = new Random(seed + (attempt * 0x9E3779B97F4A7C15L));
            int[] order = new int[cellCount];
            for (int index = 0; index < cellCount; index++) order[index] = index;
            for (int index = cellCount - 1; index > 0; index--) {
                int swap = random.nextInt(index + 1);
                int value = order[index];
                order[index] = order[swap];
                order[swap] = value;
            }

            Direction[] candidate = new Direction[cellCount];
            boolean[] occupied = new boolean[cellCount];
            boolean[] reservedByLaterArrow = new boolean[cellCount];

            // Insert later-to-be-cleared arrows first. Each new (earlier) arrow
            // must be outside every existing arrow's ray and must itself have
            // a clear ray through the arrows already placed.
            for (int cell : order) {
                if (reservedByLaterArrow[cell]) continue;
                List<Direction> clearDirections = new ArrayList<>(4);
                for (Direction direction : Direction.values()) {
                    if (rayHasNoArrows(cell, direction, occupied, size)) {
                        clearDirections.add(direction);
                    }
                }
                if (clearDirections.isEmpty()) continue;

                Direction chosen = clearDirections.get(random.nextInt(clearDirections.size()));
                candidate[cell] = chosen;
                occupied[cell] = true;
                reserveRay(cell, chosen, reservedByLaterArrow, size);
            }

            int count = 0;
            for (Direction direction : candidate) if (direction != null) count++;
            if (count > bestCount) {
                bestCount = count;
                best = candidate;
            }
            if (count >= desiredCount) break;
        }

        // Defensive deterministic fallback: independent alternating rows
        // guarantee a valid extraction path even if generation is changed later.
        if (bestCount < 4) {
            best = new Direction[cellCount];
            for (int row = 0; row < size; row++) {
                Direction direction = row % 2 == 0 ? Direction.RIGHT : Direction.LEFT;
                for (int column = 0; column < size; column++) {
                    best[row * size + column] = direction;
                }
            }
        }
        boolean[] allActive = new boolean[cellCount];
        for (int index = 0; index < cellCount; index++) allActive[index] = best[index] != null;
        if (!canComplete(best, allActive, size)) {
            throw new IllegalStateException("Maze generator produced an unsolvable board.");
        }
        return best;
    }

    private static boolean rayHasNoArrows(int index, Direction direction,
                                          boolean[] occupied, int size) {
        int row = index / size + direction.rowStep;
        int column = index % size + direction.columnStep;
        while (row >= 0 && row < size && column >= 0 && column < size) {
            if (occupied[row * size + column]) return false;
            row += direction.rowStep;
            column += direction.columnStep;
        }
        return true;
    }

    private static void reserveRay(int index, Direction direction,
                                   boolean[] reserved, int size) {
        int row = index / size + direction.rowStep;
        int column = index % size + direction.columnStep;
        while (row >= 0 && row < size && column >= 0 && column < size) {
            reserved[row * size + column] = true;
            row += direction.rowStep;
            column += direction.columnStep;
        }
    }

    private static int firstBlocker(int index, boolean[] active,
                                    Direction[] directions, int size) {
        Direction direction = directions[index];
        if (direction == null) return -1;
        int row = index / size + direction.rowStep;
        int column = index % size + direction.columnStep;
        while (row >= 0 && row < size && column >= 0 && column < size) {
            int next = row * size + column;
            if (active[next]) return next;
            row += direction.rowStep;
            column += direction.columnStep;
        }
        return -1;
    }

    private static boolean canComplete(Direction[] directions, boolean[] active, int size) {
        boolean[] remaining = active.clone();
        int left = 0;
        for (boolean value : remaining) if (value) left++;
        while (left > 0) {
            int clear = -1;
            for (int index = 0; index < remaining.length; index++) {
                if (remaining[index] && firstBlocker(index, remaining, directions, size) < 0) {
                    clear = index;
                    break;
                }
            }
            if (clear < 0) return false;
            remaining[clear] = false;
            left--;
        }
        return true;
    }

    private static String normalizeDifficulty(String value) {
        if ("Calm".equals(value)) return "Calm";
        if ("Tricky".equals(value)) return "Tricky";
        return "Standard";
    }

    private static int parseInt(String value, String name) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Maze " + name + ".", exception);
        }
    }

    private static long parseLong(String value, String name) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Maze " + name + ".", exception);
        }
    }
}
