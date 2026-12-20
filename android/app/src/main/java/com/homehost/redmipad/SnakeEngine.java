package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic, UI-independent Snake rules with a validated resumable state.
 * The head is stored first; positions are row-major cells on a 20 x 22 board.
 */
public final class SnakeEngine {
    public static final int WIDTH = 20;
    public static final int HEIGHT = 22;
    public static final int CELL_COUNT = WIDTH * HEIGHT;

    public static final int UP = 0;
    public static final int RIGHT = 1;
    public static final int DOWN = 2;
    public static final int LEFT = 3;

    private static final String SAVE_VERSION = "SNAKE1";
    private static final int START_LENGTH = 4;
    private static final long ZERO_SEED_FALLBACK = 0x9E3779B97F4A7C15L;

    private final String difficulty;
    private long randomState;
    private final ArrayList<Integer> body = new ArrayList<>();

    private int direction = RIGHT;
    private int pendingDirection = -1;
    private int foodCell = -1;
    private long score;
    private int foodEaten;
    private int level = 1;
    private boolean paused;
    private boolean gameOver;
    private boolean won;

    // Per-tick signals are presentation-only and never enter the save format.
    private boolean lastAteFood;
    private boolean lastSpeedUp;
    private boolean lastWallCollision;
    private boolean lastSelfCollision;
    private boolean lastNearWall;

    public SnakeEngine(String difficulty, long seed) {
        this(normalizeDifficulty(difficulty), seed, true);
    }

    private SnakeEngine(String difficulty, long seed, boolean initialize) {
        this.difficulty = normalizeDifficulty(difficulty);
        this.randomState = seed == 0L ? ZERO_SEED_FALLBACK : seed;
        if (initialize) newGame();
    }

    public static String normalizeDifficulty(String value) {
        if ("Slow".equalsIgnoreCase(value)) return "Slow";
        if ("Fast".equalsIgnoreCase(value)) return "Fast";
        return "Standard";
    }

    /** Five snacks advance the level and make the snake faster. */
    public long stepDelayMs() {
        long base;
        long floor;
        switch (difficulty) {
            case "Slow":
                base = 190L;
                floor = 86L;
                break;
            case "Fast":
                base = 112L;
                floor = 46L;
                break;
            case "Standard":
            default:
                base = 148L;
                floor = 62L;
                break;
        }
        return Math.max(floor, base - (level - 1L) * 8L);
    }

    public void newGame() {
        body.clear();
        int x = WIDTH / 2;
        int y = HEIGHT / 2;
        int head = y * WIDTH + x;
        body.add(head);
        body.add(head - 1);
        body.add(head - 2);
        body.add(head - 3);
        direction = RIGHT;
        pendingDirection = -1;
        score = 0L;
        foodEaten = 0;
        level = 1;
        paused = false;
        gameOver = false;
        won = false;
        resetSignals();
        spawnFood();
    }

    /**
     * Queues one direction for the next grid step. An immediate reversal is
     * rejected against the queued direction as well as the current direction.
     */
    public boolean queueDirection(int nextDirection) {
        if (!canPlay() || !isDirection(nextDirection) || pendingDirection >= 0) return false;
        int reference = direction;
        if (nextDirection == opposite(reference)) return false;
        if (nextDirection == reference) return false;
        pendingDirection = nextDirection;
        return true;
    }

    /** Advances exactly one cell. Collision and food outcomes are deterministic. */
    public boolean tick() {
        resetSignals();
        if (!canPlay()) return false;

        if (pendingDirection >= 0) {
            direction = pendingDirection;
            pendingDirection = -1;
        }

        int head = body.get(0);
        int headX = head % WIDTH;
        int headY = head / WIDTH;
        int nextX = headX + deltaX(direction);
        int nextY = headY + deltaY(direction);

        if (nextX < 0 || nextX >= WIDTH || nextY < 0 || nextY >= HEIGHT) {
            gameOver = true;
            lastWallCollision = true;
            return true;
        }

        int nextCell = nextY * WIDTH + nextX;
        boolean eating = nextCell == foodCell;

        // The tail vacates its cell on an ordinary move, so entering that exact
        // cell is legal. When eating, the tail stays and remains an obstacle.
        int collisionLimit = body.size() - (eating ? 0 : 1);
        for (int index = 0; index < collisionLimit; index++) {
            if (body.get(index) == nextCell) {
                gameOver = true;
                lastSelfCollision = true;
                return true;
            }
        }

        body.add(0, nextCell);
        if (eating) {
            lastAteFood = true;
            int previousLevel = level;
            foodEaten++;
            score += 10L;
            level = foodEaten / 5 + 1;
            lastSpeedUp = level > previousLevel;
            if (body.size() == CELL_COUNT) {
                won = true;
                gameOver = true;
                foodCell = -1;
            } else {
                spawnFood();
            }
        } else {
            body.remove(body.size() - 1);
        }

        if (!gameOver && distanceAheadToWall() == 2) lastNearWall = true;
        return true;
    }

    public void pause() {
        if (!gameOver) paused = true;
    }

    public void resume() {
        if (!gameOver) paused = false;
    }

    private boolean canPlay() {
        return !paused && !gameOver;
    }

    private void spawnFood() {
        if (body.size() >= CELL_COUNT) {
            foodCell = -1;
            won = true;
            gameOver = true;
            return;
        }
        // Select a uniformly distributed rank among empty cells, then map it
        // to the board. This avoids unbounded retries as the board fills.
        int emptyCount = CELL_COUNT - body.size();
        int selected = nextRandomInt(emptyCount);
        Set<Integer> occupied = new HashSet<>(body);
        for (int cell = 0; cell < CELL_COUNT; cell++) {
            if (occupied.contains(cell)) continue;
            if (selected == 0) {
                foodCell = cell;
                return;
            }
            selected--;
        }
        throw new IllegalStateException("Snake food placement failed despite free cells.");
    }

    private long nextRandomLong() {
        long value = randomState;
        value ^= value << 13;
        value ^= value >>> 7;
        value ^= value << 17;
        randomState = value == 0L ? ZERO_SEED_FALLBACK : value;
        return randomState;
    }

    private int nextRandomInt(int bound) {
        // Xor-shift visits every non-zero 64-bit state. Subtract one to obtain
        // the 2^64-1 value range, then reject its short remainder tail so each
        // available board cell has the same selection probability.
        long remainder = Long.remainderUnsigned(-1L, bound);
        long limit = -1L - remainder;
        long value = nextRandomLong() - 1L;
        while (Long.compareUnsigned(value, limit) >= 0) {
            value = nextRandomLong() - 1L;
        }
        return (int) Long.remainderUnsigned(value, bound);
    }

    private void resetSignals() {
        lastAteFood = false;
        lastSpeedUp = false;
        lastWallCollision = false;
        lastSelfCollision = false;
        lastNearWall = false;
    }

    public int distanceAheadToWall() {
        if (body.isEmpty()) return 0;
        int head = body.get(0);
        int x = head % WIDTH;
        int y = head / WIDTH;
        switch (direction) {
            case UP: return y;
            case RIGHT: return WIDTH - 1 - x;
            case DOWN: return HEIGHT - 1 - y;
            case LEFT: return x;
            default: return 0;
        }
    }

    public static boolean isDirection(int value) {
        return value >= UP && value <= LEFT;
    }

    private static int opposite(int value) {
        return (value + 2) % 4;
    }

    private static int deltaX(int value) {
        return value == RIGHT ? 1 : value == LEFT ? -1 : 0;
    }

    private static int deltaY(int value) {
        return value == DOWN ? 1 : value == UP ? -1 : 0;
    }

    public int cellAt(int index) {
        if (index < 0 || index >= body.size()) {
            throw new IndexOutOfBoundsException("Snake body index out of range.");
        }
        return body.get(index);
    }

    public List<Integer> bodyCopy() {
        return new ArrayList<>(body);
    }

    public boolean containsCell(int cell) {
        return body.contains(cell);
    }

    public String serialize() {
        StringBuilder encodedBody = new StringBuilder();
        for (int i = 0; i < body.size(); i++) {
            if (i > 0) encodedBody.append(',');
            encodedBody.append(body.get(i));
        }
        return SAVE_VERSION + "|" + difficulty + "|" + score + "|" + foodEaten
                + "|" + level + "|" + direction + "|" + pendingDirection + "|"
                + paused + "|" + gameOver + "|" + won + "|" + encodedBody
                + "|" + foodCell + "|" + randomState;
    }

    public static SnakeEngine restore(String encoded) {
        if (encoded == null) throw new IllegalArgumentException("Missing Snake save.");
        String[] fields = encoded.split("\\|", -1);
        if (fields.length != 13 || !SAVE_VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unsupported Snake save format.");
        }

        String difficulty = normalizeDifficulty(fields[1]);
        if (!difficulty.equals(fields[1])) throw new IllegalArgumentException("Invalid Snake difficulty.");
        long score = parseNonNegativeLong(fields[2], "score");
        int foodEaten = parseNonNegativeInt(fields[3], "food count");
        int level = parseRange(fields[4], 1, 100000, "level");
        int direction = parseRange(fields[5], UP, LEFT, "direction");
        int pending = parseRange(fields[6], -1, LEFT, "queued direction");
        boolean paused = parseBoolean(fields[7]);
        boolean gameOver = parseBoolean(fields[8]);
        boolean won = parseBoolean(fields[9]);

        if (foodEaten > CELL_COUNT - START_LENGTH || score != foodEaten * 10L
                || level != foodEaten / 5 + 1) {
            throw new IllegalArgumentException("Snake score or level progression is invalid.");
        }
        if (pending >= 0 && pending == opposite(direction)) {
            throw new IllegalArgumentException("Snake save contains a reversed queued direction.");
        }
        if (paused && gameOver) throw new IllegalArgumentException("A finished Snake run cannot be paused.");

        if (fields[10].isEmpty()) throw new IllegalArgumentException("Snake body is missing.");
        String[] encodedCells = fields[10].split(",", -1);
        if (encodedCells.length < START_LENGTH || encodedCells.length > CELL_COUNT
                || encodedCells.length != START_LENGTH + foodEaten) {
            throw new IllegalArgumentException("Snake body length is inconsistent.");
        }

        ArrayList<Integer> restoredBody = new ArrayList<>();
        Set<Integer> occupied = new HashSet<>();
        for (String item : encodedCells) {
            int cell = parseRange(item, 0, CELL_COUNT - 1, "body cell");
            if (!occupied.add(cell)) throw new IllegalArgumentException("Snake body overlaps itself.");
            restoredBody.add(cell);
        }
        for (int i = 1; i < restoredBody.size(); i++) {
            int previous = restoredBody.get(i - 1);
            int current = restoredBody.get(i);
            int dx = Math.abs(previous % WIDTH - current % WIDTH);
            int dy = Math.abs(previous / WIDTH - current / WIDTH);
            if (dx + dy != 1) throw new IllegalArgumentException("Snake body is not contiguous.");
        }

        int head = restoredBody.get(0);
        int neck = restoredBody.get(1);
        int headDx = head % WIDTH - neck % WIDTH;
        int headDy = head / WIDTH - neck / WIDTH;
        if (headDx != deltaX(direction) || headDy != deltaY(direction)) {
            throw new IllegalArgumentException("Snake heading does not match its neck.");
        }

        int food = parseRange(fields[11], won ? -1 : 0, CELL_COUNT - 1, "food cell");
        if (won) {
            if (!gameOver || food != -1 || restoredBody.size() != CELL_COUNT) {
                throw new IllegalArgumentException("Snake victory state is inconsistent.");
            }
        } else if (food < 0 || occupied.contains(food)) {
            throw new IllegalArgumentException("Snake food overlaps the body.");
        }
        long randomState = parseLong(fields[12], "random state");
        if (randomState == 0L) throw new IllegalArgumentException("Snake random state cannot be zero.");

        SnakeEngine engine = new SnakeEngine(difficulty, randomState, false);
        engine.body.addAll(restoredBody);
        engine.score = score;
        engine.foodEaten = foodEaten;
        engine.level = level;
        engine.direction = direction;
        engine.pendingDirection = pending;
        engine.paused = paused;
        engine.gameOver = gameOver;
        engine.won = won;
        engine.foodCell = food;
        return engine;
    }

    private static int parseRange(String value, int min, int max, String label) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < min || parsed > max) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Snake " + label + ".");
        }
    }

    private static int parseNonNegativeInt(String value, String label) {
        return parseRange(value, 0, Integer.MAX_VALUE, label);
    }

    private static long parseNonNegativeLong(String value, String label) {
        long parsed = parseLong(value, label);
        if (parsed < 0L) throw new IllegalArgumentException("Invalid Snake " + label + ".");
        return parsed;
    }

    private static long parseLong(String value, String label) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid Snake " + label + ".");
        }
    }

    private static boolean parseBoolean(String value) {
        if ("true".equals(value)) return true;
        if ("false".equals(value)) return false;
        throw new IllegalArgumentException("Invalid Snake boolean.");
    }

    public String difficulty() { return difficulty; }
    public long score() { return score; }
    public int foodEaten() { return foodEaten; }
    public int level() { return level; }
    public int length() { return body.size(); }
    public int direction() { return direction; }
    public int pendingDirection() { return pendingDirection; }
    public int foodCell() { return foodCell; }
    public int headCell() { return body.get(0); }
    public boolean isPaused() { return paused; }
    public boolean isGameOver() { return gameOver; }
    public boolean hasWon() { return won; }
    public boolean lastAteFood() { return lastAteFood; }
    public boolean lastSpeedUp() { return lastSpeedUp; }
    public boolean lastWallCollision() { return lastWallCollision; }
    public boolean lastSelfCollision() { return lastSelfCollision; }
    public boolean lastNearWall() { return lastNearWall; }
}
