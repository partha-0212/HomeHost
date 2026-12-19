package com.homehost.redmipad;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class MochiWelcomePhrasesTest {
    private static final Pattern PRIVATE_AREA_TERMS = Pattern.compile(
            "\\b(messages?|chats?|calls?|camera|microphones?|devices?|files?|storage|"
                    + "notifications?|pair(?:ing)?|connect(?:ion|ed)?|remote|host|network|"
                    + "nerds?|monitor(?:ing)?|transfers?|accounts?|passwords?|security|"
                    + "recordings?)\\b",
            Pattern.CASE_INSENSITIVE);

    @Test
    public void phraseBankContainsBetweenTwoHundredAndThreeHundredUniqueLines() {
        String[] phrases = MochiWelcomePhrases.phrasesForTest();
        assertTrue(phrases.length >= 200);
        assertTrue(phrases.length <= 300);
        Set<String> unique = new HashSet<>();
        for (String phrase : phrases) unique.add(phrase);
        assertEquals(phrases.length, unique.size());
    }

    @Test
    public void greetingCopyDoesNotMentionPrivateAppCapabilities() {
        for (String phrase : MochiWelcomePhrases.phrasesForTest()) {
            assertFalse("Unsafe greeting phrase: " + phrase,
                    PRIVATE_AREA_TERMS.matcher(phrase).find());
        }
    }

    @Test
    public void nextLaunchNeverRepeatsTheImmediatelyPreviousPhrase() {
        int count = MochiWelcomePhrases.phrasesForTest().length;
        for (int previous = 0; previous < count; previous++) {
            for (int seed = 0; seed < 40; seed++) {
                int chosen = MochiWelcomePhrases.chooseIndex(
                        previous, count, new Random(seed));
                assertNotEquals(previous, chosen);
                assertTrue(chosen >= 0 && chosen < count);
            }
        }
    }

    @Test
    public void firstLaunchSelectsAValidPhrase() {
        int count = MochiWelcomePhrases.phrasesForTest().length;
        int selected = MochiWelcomePhrases.chooseIndex(-1, count, new Random(4096));
        assertTrue(selected >= 0 && selected < count);
    }
}
