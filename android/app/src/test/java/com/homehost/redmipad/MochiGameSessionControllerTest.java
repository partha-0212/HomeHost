package com.homehost.redmipad;

import org.junit.Test;
import java.util.EnumSet;
import static org.junit.Assert.*;

public class MochiGameSessionControllerTest {
    @Test public void invitedSessionEntersImmediatelyAndOnlyOnce() {
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            MochiGameSessionController session = MochiGameSessionController.createForTest(game,true,2);
            assertEquals(MochiGameSessionController.OpenResult.ENTER_INVITED,session.onGameOpened());
            assertTrue(session.invited());
            assertTrue(session.entered());
            assertFalse(session.onFirstAcceptedMove());
            assertEquals(MochiGameSessionController.OpenResult.SHOW_RESTORED,session.onGameOpened());
        }
    }
    @Test public void uninvitedSessionWaitsUntilOneAcceptedMove() {
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            MochiGameSessionController session = MochiGameSessionController.createForTest(game,false,1);
            assertEquals(MochiGameSessionController.OpenResult.WAIT_FOR_FIRST_MOVE,session.onGameOpened());
            assertFalse(session.entered());
            assertTrue(session.onFirstAcceptedMove());
            assertTrue(session.entered());
            assertFalse(session.onFirstAcceptedMove());
            assertEquals(MochiGameSessionController.OpenResult.SHOW_RESTORED,session.onGameOpened());
        }
    }
    @Test public void snapshotPreservesInvitationToneAndEntranceProgress() {
        MochiGameSessionController original = MochiGameSessionController.createForTest(
                MochiCompanionBrain.Game.SNAKE,false,7);
        original.onGameOpened(); original.onFirstAcceptedMove();
        MochiGameSessionController restored = MochiGameSessionController.restore(
                MochiCompanionBrain.Game.SNAKE,original.serialize());
        assertNotNull(restored);
        assertFalse(restored.invited()); assertTrue(restored.entered());
        assertEquals(7,restored.variation());
        assertEquals(original.entranceStyle(),restored.entranceStyle());
        assertNull(MochiGameSessionController.restore(
                MochiCompanionBrain.Game.TETRIS,original.serialize()));
    }
    @Test public void allEighteenEntranceProfilesAreDistinct() {
        EnumSet<MochiEntranceMotion.Style> profiles=EnumSet.noneOf(MochiEntranceMotion.Style.class);
        for(int i=0;i<MochiGameSessionController.VARIATIONS_PER_TONE;i++){
            profiles.add(MochiEntranceMotion.style(true,i));
            profiles.add(MochiEntranceMotion.style(false,i));
        }
        assertEquals(18,MochiEntranceMotion.styleCountForTest());
        assertEquals(18,profiles.size());
    }
}
