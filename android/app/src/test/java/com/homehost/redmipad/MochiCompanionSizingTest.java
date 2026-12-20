package com.homehost.redmipad;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MochiCompanionSizingTest {
    @Test
    public void companionAvatarTracksOneQuarterOfTheBoardShortSide() {
        assertEquals(80, MochiCompanionSizing.avatarSizeDp(320));
        assertEquals(89, MochiCompanionSizing.avatarSizeDp(356));
        assertEquals(114, MochiCompanionSizing.avatarSizeDp(456));
    }

    @Test
    public void avatarSizingHasPracticalBoundsOnTinyAndLargeScreens() {
        assertEquals(MochiCompanionSizing.MIN_AVATAR_DP,
                MochiCompanionSizing.avatarSizeDp(220));
        assertEquals(MochiCompanionSizing.MAX_AVATAR_DP,
                MochiCompanionSizing.avatarSizeDp(900));
    }

    @Test
    public void sideRailIsUsedOnlyWhenItFitsWithoutShrinkingTheBoard() {
        assertTrue(MochiCompanionSizing.useSideRail(800, 620, 456));
        assertFalse(MochiCompanionSizing.useSideRail(600, 540, 456));
        assertFalse(MochiCompanionSizing.useSideRail(800, 550, 456));
    }
}
