package com.homehost.redmipad;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MochiCharacterCastTest {
    @Test
    public void castHasSevenDistinctCharactersAndIndividualRoles() {
        MochiCharacterCast.Profile[] profiles = MochiCharacterCast.profilesForTest();
        assertEquals(7, profiles.length);
        Set<String> names = new HashSet<>();
        Set<String> roles = new HashSet<>();
        for (MochiCharacterCast.Profile profile : profiles) {
            assertTrue(profile.name, names.add(profile.name));
            assertTrue(profile.role, roles.add(profile.role));
            assertTrue(profile.personality.length() > 20);
            assertTrue(profile.accessories.length >= 2);
        }
    }

    @Test
    public void entranceAndOutcomeEventsHaveIntentionalCharacterAssignments() {
        assertEquals(MochiCharacterCast.CharacterId.PIP,
                MochiCharacterCast.chooseCharacter(MochiCompanionBrain.Game.MAZE,
                        MochiCompanionBrain.Event.INVITED_ENTRANCE, true, new Random(1)));
        assertEquals(MochiCharacterCast.CharacterId.BERRY,
                MochiCharacterCast.chooseCharacter(MochiCompanionBrain.Game.MAZE,
                        MochiCompanionBrain.Event.UNINVITED_ENTRANCE, false, new Random(1)));
        assertEquals(MochiCharacterCast.CharacterId.SUNNY,
                MochiCharacterCast.chooseCharacter(MochiCompanionBrain.Game.NUMBER_GARDEN,
                        MochiCompanionBrain.Event.WIN, true, new Random(1)));
        assertEquals(MochiCharacterCast.CharacterId.NORI,
                MochiCharacterCast.chooseCharacter(MochiCompanionBrain.Game.MINESWEEPER,
                        MochiCompanionBrain.Event.MINE_HIT, true, new Random(1)));
    }

    @Test
    public void moodPalettesAreEmotionMatchedAndNotOneStaticColour() {
        Set<Integer> bubbleColours = new HashSet<>();
        for (MochiCharacterCast.Emotion emotion : MochiCharacterCast.Emotion.values()) {
            MochiCharacterCast.Palette palette = MochiCharacterCast.paletteFor(emotion);
            assertNotNull(palette);
            assertTrue(palette.bubble != 0);
            assertTrue(palette.outline != 0);
            assertTrue(palette.accent != 0);
            bubbleColours.add(palette.bubble);
        }
        assertTrue("Different emotions should have distinct coordinated palettes.",
                bubbleColours.size() >= 9);
        assertNotEquals(MochiCharacterCast.paletteFor(MochiCharacterCast.Emotion.DELIGHTED).bubble,
                MochiCharacterCast.paletteFor(MochiCharacterCast.Emotion.CONCERNED).bubble);
    }

    @Test
    public void winksAreReservedForFriendlyOrCelebratoryMoments() {
        assertTrue(MochiCompanionBrain.shouldWink(MochiCompanionBrain.Event.INVITED_ENTRANCE));
        assertTrue(MochiCompanionBrain.shouldWink(MochiCompanionBrain.Event.WIN));
        assertTrue(MochiCompanionBrain.shouldWink(MochiCompanionBrain.Event.FOUR_LINE_CLEAR));
        assertTrue(!MochiCompanionBrain.shouldWink(MochiCompanionBrain.Event.GAME_OVER));
        assertTrue(!MochiCompanionBrain.shouldWink(MochiCompanionBrain.Event.MINE_HIT));
    }

    @Test
    public void randomAccessoriesAlwaysBelongToTheChosenCharacter() {
        Random random = new Random(2048);
        for (MochiCharacterCast.Profile profile : MochiCharacterCast.profilesForTest()) {
            MochiCharacterCast.Accessory previous = null;
            for (int i = 0; i < 30; i++) {
                MochiCharacterCast.Accessory chosen =
                        MochiCharacterCast.chooseAccessory(profile, random, previous);
                boolean allowed = false;
                for (MochiCharacterCast.Accessory option : profile.accessories) {
                    if (option == chosen) allowed = true;
                }
                assertTrue(profile.name + " received an accessory outside its pool.", allowed);
                if (profile.accessories.length > 1 && previous != null) {
                    assertNotEquals(previous, chosen);
                }
                previous = chosen;
            }
        }
    }

    @Test
    public void selectedDialogueCarriesStableIdSpeakerAndPresentationState() {
        MochiCompanionBrain.DialogueSelection selection = MochiCompanionBrain.chooseDialogue(
                MochiCompanionBrain.Game.SUDOKU,
                MochiCompanionBrain.Event.CORRECT_ENTRY,
                0L, new Random(44), null, true, null);
        assertTrue(selection.id.startsWith("game.sudoku.correct_entry.shared."));
        assertTrue(selection.text.length() > 0);
        assertNotNull(selection.characterState);
        assertNotNull(selection.characterState.profile);
        assertNotNull(selection.characterState.emotion);
        assertNotNull(selection.characterState.palette);
        assertTrue(selection.characterState.profile.role.length() > 0);
    }

    @Test
    public void supportingCastIsNotSilentlyAssignedMochisVoice() {
        for (MochiCharacterCast.Profile profile : MochiCharacterCast.profilesForTest()) {
            if (profile.id == MochiCharacterCast.CharacterId.MOCHI) {
                assertEquals("existing-kiki-selection", MochiCharacterCast.voiceStatus(profile.id));
            } else {
                assertEquals("voice-pending", MochiCharacterCast.voiceStatus(profile.id));
            }
        }
    }
}