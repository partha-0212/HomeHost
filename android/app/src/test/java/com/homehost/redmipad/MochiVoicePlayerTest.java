package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.*;

public class MochiVoicePlayerTest {
    @Test
    public void stableDialogueIdsMapToThePackagedKikiAssetPath() {
        assertEquals("mochi_voice/kiki/game_sudoku_correct_entry_shared_02.ogg",
                MochiVoicePlayer.assetPath("game.sudoku.correct_entry.shared.02"));
        assertEquals("mochi_voice/kiki/home_mochi_042.ogg",
                MochiVoicePlayer.assetPath("home.mochi.042"));
    }

    @Test
    public void invalidIdsCannotEscapeTheVoiceAssetFolder() {
        assertNull(MochiVoicePlayer.assetPath(null));
        assertNull(MochiVoicePlayer.assetPath(""));
        assertNull(MochiVoicePlayer.assetPath("../secrets"));
        assertNull(MochiVoicePlayer.assetPath("line/with/slashes"));
        assertNull(MochiVoicePlayer.assetPath("line with spaces"));
    }
}
