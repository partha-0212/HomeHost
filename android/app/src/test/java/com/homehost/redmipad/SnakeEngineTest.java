package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.*;

public class SnakeEngineTest {

    @Test
    public void newRunHasFourConnectedSegmentsAndFoodOnAnEmptyCell() {
        SnakeEngine first = new SnakeEngine("Standard", 12345L);
        SnakeEngine second = new SnakeEngine("Standard", 12345L);

        assertEquals(4, first.length());
        assertEquals(SnakeEngine.RIGHT, first.direction());
        assertFalse(first.containsCell(first.foodCell()));
        assertEquals(first.foodCell(), second.foodCell());
        assertEquals(first.bodyCopy(), second.bodyCopy());
    }

    @Test
    public void directionQueueRejectsImmediateReverseAndOnlyAcceptsOneTurnPerStep() {
        SnakeEngine engine = new SnakeEngine("Standard", 10L);
        assertFalse(engine.queueDirection(SnakeEngine.LEFT));
        assertTrue(engine.queueDirection(SnakeEngine.UP));
        assertFalse(engine.queueDirection(SnakeEngine.LEFT));
        assertEquals(SnakeEngine.UP, engine.pendingDirection());
        assertTrue(engine.tick());
        assertEquals(SnakeEngine.UP, engine.direction());
    }

    @Test
    public void eatingFoodAddsTenPointsAndOneSegment() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 0, 0, SnakeEngine.RIGHT, -1, false, false, false,
                new int[]{230, 229, 228, 227}, 231, 99L));

        assertTrue(engine.tick());

        assertTrue(engine.lastAteFood());
        assertEquals(10L, engine.score());
        assertEquals(1, engine.foodEaten());
        assertEquals(5, engine.length());
        assertEquals(1, engine.level());
        assertFalse(engine.containsCell(engine.foodCell()));
    }

    @Test
    public void everyFifthSnackRaisesLevelAndReducesStepDelay() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 40, 4, SnakeEngine.RIGHT, -1, false, false, false,
                new int[]{230, 229, 228, 227, 226, 225, 224, 223}, 231, 123L));
        long previousDelay = engine.stepDelayMs();

        engine.tick();

        assertTrue(engine.lastAteFood());
        assertTrue(engine.lastSpeedUp());
        assertEquals(2, engine.level());
        assertEquals(previousDelay - 8L, engine.stepDelayMs());
        assertEquals(9, engine.length());
    }

    @Test
    public void ordinaryMoveMayEnterTheTailCellBecauseItVacatesThatStep() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 20, 2, SnakeEngine.RIGHT, -1, false, false, false,
                new int[]{42, 41, 61, 62, 63, 43}, 100, 456L));

        engine.tick();

        assertFalse(engine.isGameOver());
        assertEquals(43, engine.headCell());
        assertEquals(6, engine.length());
        assertEquals(43, engine.cellAt(0));
        assertEquals(63, engine.cellAt(5));
    }

    @Test
    public void wallCollisionEndsRunAndRaisesOnlyWallSignal() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 0, 0, SnakeEngine.RIGHT, -1, false, false, false,
                new int[]{219, 218, 217, 216}, 100, 789L));

        engine.tick();

        assertTrue(engine.isGameOver());
        assertTrue(engine.lastWallCollision());
        assertFalse(engine.lastSelfCollision());
        assertEquals(219, engine.headCell());
    }

    @Test
    public void selfCollisionEndsRunWithoutMisreportingAWallHit() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 30, 3, SnakeEngine.UP, -1, false, false, false,
                new int[]{42, 62, 61, 41, 21, 22, 23}, 100, 789L));

        engine.tick();

        assertTrue(engine.isGameOver());
        assertTrue(engine.lastSelfCollision());
        assertFalse(engine.lastWallCollision());
        assertEquals(42, engine.headCell());
    }

    @Test
    public void pauseStopsTicksAndSurvivesSerialization() {
        SnakeEngine engine = new SnakeEngine("Slow", 98L);
        engine.pause();
        String saved = engine.serialize();
        SnakeEngine restored = SnakeEngine.restore(saved);

        assertTrue(restored.isPaused());
        int head = restored.headCell();
        assertFalse(restored.tick());
        assertEquals(head, restored.headCell());
        restored.resume();
        assertTrue(restored.tick());
    }

    @Test
    public void savedRandomStateContinuesTheSameFoodSequence() {
        SnakeEngine original = new SnakeEngine("Fast", 0x12345678L);
        SnakeEngine restored = SnakeEngine.restore(original.serialize());

        for (int i = 0; i < 30; i++) {
            assertEquals(original.foodCell(), restored.foodCell());
            assertEquals(original.bodyCopy(), restored.bodyCopy());
            assertEquals(original.tick(), restored.tick());
            if (original.isGameOver()) break;
            assertEquals(original.foodCell(), restored.foodCell());
            assertEquals(original.bodyCopy(), restored.bodyCopy());
        }
    }

    @Test
    public void difficultyControlsRealStepSpeed() {
        assertTrue(new SnakeEngine("Fast", 1L).stepDelayMs()
                < new SnakeEngine("Standard", 1L).stepDelayMs());
        assertTrue(new SnakeEngine("Standard", 1L).stepDelayMs()
                < new SnakeEngine("Slow", 1L).stepDelayMs());
    }

    @Test
    public void nearWallWarningFiresAtTwoCellsAndNotOnEveryStep() {
        SnakeEngine engine = SnakeEngine.restore(state(
                "Standard", 0, 0, SnakeEngine.RIGHT, -1, false, false, false,
                new int[]{236, 235, 234, 233}, 100, 78L));

        engine.tick();

        assertTrue(engine.lastNearWall());
        assertEquals(2, engine.distanceAheadToWall());
    }

    @Test
    public void fillingTheLastCellWinsWithoutSpawningMoreFood() {
        int[] body = new int[SnakeEngine.CELL_COUNT - 1];
        int index = 0;
        for (int row = 0; row < SnakeEngine.HEIGHT; row++) {
            if (row == 0) {
                for (int x = 1; x < SnakeEngine.WIDTH; x++) body[index++] = x;
            } else if (row % 2 == 1) {
                for (int x = SnakeEngine.WIDTH - 1; x >= 0; x--) {
                    body[index++] = row * SnakeEngine.WIDTH + x;
                }
            } else {
                for (int x = 0; x < SnakeEngine.WIDTH; x++) {
                    body[index++] = row * SnakeEngine.WIDTH + x;
                }
            }
        }
        assertEquals(SnakeEngine.CELL_COUNT - 1, index);
        SnakeEngine engine = SnakeEngine.restore(state(
                "Fast", 4350, 435, SnakeEngine.LEFT, -1, false, false, false,
                body, 0, 891L));

        engine.tick();

        assertTrue(engine.hasWon());
        assertTrue(engine.isGameOver());
        assertEquals(SnakeEngine.CELL_COUNT, engine.length());
        assertEquals(-1, engine.foodCell());
        assertEquals(4360L, engine.score());
    }

    @Test
    public void malformedOrInconsistentSavesAreRejected() {
        assertRejected(null);
        assertRejected("TETRIS1|bad");
        assertRejected(state("Standard", 10, 1, SnakeEngine.RIGHT, -1,
                false, false, false, new int[]{230, 229, 228, 227}, 231, 99L));
        assertRejected(state("Standard", 0, 0, SnakeEngine.RIGHT, -1,
                false, false, false, new int[]{230, 229, 230, 227}, 231, 99L));
        assertRejected(state("Standard", 0, 0, SnakeEngine.RIGHT, -1,
                false, false, false, new int[]{230, 209, 228, 227}, 231, 99L));
        assertRejected(state("Standard", 0, 0, SnakeEngine.RIGHT, -1,
                false, false, false, new int[]{230, 229, 228, 227}, 229, 99L));
    }

    private static void assertRejected(String encoded) {
        try {
            SnakeEngine.restore(encoded);
            fail("Expected invalid Snake save to be rejected.");
        } catch (IllegalArgumentException expected) {
            // Expected: the save parser fails closed.
        }
    }

    private static String state(String difficulty, long score, int foodEaten,
                                int direction, int pendingDirection, boolean paused,
                                boolean gameOver, boolean won, int[] body, int foodCell,
                                long randomState) {
        StringBuilder encodedBody = new StringBuilder();
        for (int i = 0; i < body.length; i++) {
            if (i > 0) encodedBody.append(',');
            encodedBody.append(body[i]);
        }
        return "SNAKE1|" + difficulty + "|" + score + "|" + foodEaten + "|"
                + (foodEaten / 5 + 1) + "|" + direction + "|" + pendingDirection + "|"
                + paused + "|" + gameOver + "|" + won + "|" + encodedBody + "|"
                + foodCell + "|" + randomState;
    }
}
