package com.homehost.redmipad;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class MazeEngineTest {
    @Test
    public void generatedBoardsAreSolvableAtEveryDifficulty() {
        for (String difficulty : new String[]{"Calm", "Standard", "Tricky"}) {
            MazeEngine engine = MazeEngine.create(difficulty, 1, 0x5EEDL);
            assertEquals(difficulty, MazeEngine.sizeForDifficulty(difficulty, 1) + ""
                    .equals("0") ? "" : difficulty);
            assertTrue(engine.initialArrowCount() >= 8);
            int cleared = 0;
            while (!engine.isSolved()) {
                int available = firstAvailable(engine);
                assertTrue("A generated board must always offer a legal move.", available >= 0);
                assertTrue(engine.clearArrow(available));
                cleared++;
                assertTrue("The move count must follow successful clears.", engine.moves() == cleared);
            }
            assertEquals(engine.initialArrowCount(), engine.moves());
        }
    }

    @Test
    public void blockedArrowReportsItsFirstBlockerAndCannotBeCleared() {
        MazeEngine engine = MazeEngine.create("Tricky", 2, 91L);
        int blocked = -1;
        for (int index = 0; index < engine.size() * engine.size(); index++) {
            if (engine.isArrowActive(index) && !engine.canClear(index)) {
                blocked = index;
                break;
            }
        }
        assertTrue("Generated puzzle should contain at least one blocked arrow.", blocked >= 0);
        int blocker = engine.firstBlocker(blocked);
        assertTrue(engine.isArrowActive(blocker));
        assertFalse(engine.clearArrow(blocked));
        assertEquals(0, engine.moves());
    }

    @Test
    public void clearingArrowIncreasesMovesAndNeverAllowsItToBeClearedTwice() {
        MazeEngine engine = MazeEngine.create("Standard", 1, 123L);
        int index = firstAvailable(engine);
        assertTrue(index >= 0);
        assertTrue(engine.clearArrow(index));
        assertFalse(engine.isArrowActive(index));
        assertEquals(1, engine.moves());
        assertFalse(engine.clearArrow(index));
        assertEquals(1, engine.moves());
    }

    @Test
    public void saveAndRestorePreserveTheExactPuzzleAndProgress() {
        MazeEngine engine = MazeEngine.create("Standard", 3, 7788L);
        int first = firstAvailable(engine);
        assertTrue(engine.clearArrow(first));
        String saved = engine.serialize();

        MazeEngine restored = MazeEngine.restore(saved);
        assertEquals(saved, restored.serialize());
        assertEquals(engine.remainingArrows(), restored.remainingArrows());
        assertEquals(engine.moves(), restored.moves());
        assertEquals(engine.seed(), restored.seed());
    }

    @Test
    public void restoreRejectsMalformedOrImpossibleStates() {
        String valid = MazeEngine.create("Calm", 1, 9L).serialize();
        String[] fields = valid.split("\\|", -1);
        fields[7] = fields[7].replace('1', '0');
        try {
            MazeEngine.restore(String.join("|", fields));
            fail("Move count and active board mismatch must be rejected.");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }

        try {
            MazeEngine.restore("MAZE1|Expert|1|5|1|0|UUUUU|11111");
            fail("Unknown difficulty must not create a save with mismatched size.");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void restartRestoresTheOriginalLayoutAndNextPuzzleIncrementsLevel() {
        MazeEngine engine = MazeEngine.create("Calm", 1, 456L);
        String initial = engine.serialize();
        assertTrue(engine.clearArrow(firstAvailable(engine)));
        engine.restart();
        assertEquals(initial, engine.serialize());

        MazeEngine next = engine.nextPuzzle(new Random(1234L));
        assertEquals(2, next.level());
        assertEquals(engine.difficulty(), next.difficulty());
        assertNotEquals(engine.seed(), next.seed());
    }

    @Test
    public void difficultyAndProgressionKeepBoardDimensionsBounded() {
        assertEquals(5, MazeEngine.sizeForDifficulty("Calm", 1));
        assertEquals(6, MazeEngine.sizeForDifficulty("Standard", 1));
        assertEquals(7, MazeEngine.sizeForDifficulty("Tricky", 1));
        assertEquals(6, MazeEngine.sizeForDifficulty("Calm", 5));
        assertEquals(9, MazeEngine.sizeForDifficulty("Tricky", 30));
        assertEquals(9, MazeEngine.sizeForDifficulty("Tricky", 100000));
    }

    @Test
    public void sameSeedProducesTheSameGeneratedPuzzle() {
        assertEquals(MazeEngine.create("Tricky", 4, 42L).serialize(),
                MazeEngine.create("Tricky", 4, 42L).serialize());
    }

    private static int firstAvailable(MazeEngine engine) {
        for (int index = 0; index < engine.size() * engine.size(); index++) {
            if (engine.canClear(index)) return index;
        }
        return -1;
    }
}
