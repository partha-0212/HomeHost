package com.homehost.redmipad;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class MochiHomeContentTest {
    @Test
    public void homeCommentBankContainsAroundOneHundredUniqueLines() {
        String[] comments = MochiHomeContent.commentsForTest();
        assertTrue(comments.length >= 90);
        assertTrue(comments.length <= 110);
        Set<String> unique = new HashSet<>();
        for (String comment : comments) unique.add(comment);
        assertEquals(comments.length, unique.size());
    }

    @Test
    public void selectedHomeLineHasStableIdSpeakerAndMoodMetadata() {
        MochiHomeContent.HomeLine line = MochiHomeContent.nextLine(nullSafeContext());
        assertTrue(line.id.startsWith("home.mochi."));
        assertEquals("mochi", line.speakerId);
        assertTrue(line.text.length() > 0);
        assertTrue(line.emotion != null);
    }

    private android.content.Context nullSafeContext() {
        throw new UnsupportedOperationException("HomeLine metadata is tested through pure selection only");
    }

    @Test
    public void selectionAvoidsTheThreeMostRecentComments() {
        int count = MochiHomeContent.commentCount();
        for (int first = 0; first < count; first++) {
            int second = (first + 1) % count;
            int third = (first + 2) % count;
            for (int seed = 0; seed < 100; seed++) {
                int selected = MochiHomeContent.chooseIndex(
                        count, new int[]{first, second, third}, new Random(seed));
                assertNotEquals(first, selected);
                assertNotEquals(second, selected);
                assertNotEquals(third, selected);
                assertTrue(selected >= 0 && selected < count);
            }
        }
    }

    @Test
    public void firstHomeCommentIsAlwaysValid() {
        int selected = MochiHomeContent.chooseIndex(
                MochiHomeContent.commentCount(), new int[]{-1, -1, -1}, new Random(2048));
        assertTrue(selected >= 0);
        assertTrue(selected < MochiHomeContent.commentCount());
    }

    @Test
    public void selectorFallsBackWhenEveryCommentIsExcluded() {
        int selected = MochiHomeContent.chooseIndex(1, new int[]{0, 0, 0}, new Random(1));
        assertEquals(0, selected);
    }
}
