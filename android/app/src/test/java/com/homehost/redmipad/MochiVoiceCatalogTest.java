package com.homehost.redmipad;

import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class MochiVoiceCatalogTest {
    @Test
    public void voiceCatalogContainsUniqueStableHomeAndGameLines() {
        java.util.List<MochiVoiceCatalog.Line> lines = MochiVoiceCatalog.allLines();
        assertTrue("Expected a substantial curated voice bank", lines.size() >= 300);
        Set<String> ids = new HashSet<>();
        for (MochiVoiceCatalog.Line line : lines) {
            assertTrue(line.id, ids.add(line.id));
            assertFalse(line.id, line.id.contains(" "));
            assertFalse(line.text, line.text.contains("{value}"));
            assertTrue(line.text.length() <= 500);
        }
        assertTrue(lines.stream().anyMatch(line -> line.id.startsWith("home.mochi.")));
        assertTrue(lines.stream().anyMatch(line -> line.id.startsWith("game.")));
        assertTrue(lines.stream().anyMatch(line -> line.id.startsWith("startup.mochi.")));
        assertTrue(MochiVoiceCatalog.startupIdFor(MochiWelcomePhrases.phrasesForTest()[0])
                .matches("startup\\.mochi\\.\\d{3}"));
    }

    @Test
    public void exportCatalogForDeveloperVoiceGeneration() throws Exception {
        Path root = findRepositoryRoot();
        Path output = root.resolve("android/app/build/generated/mochi-voice/voice-lines.json");
        Files.createDirectories(output.getParent());
        Files.write(output, MochiVoiceCatalog.toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(Files.size(output) > 1000L);
    }

    private static Path findRepositoryRoot() {
        Path current = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        while (current != null) {
            if (Files.exists(current.resolve("android/app/build.gradle.kts"))) return current;
            current = current.getParent();
        }
        throw new IllegalStateException("Could not find the HomeHost repository root from " + System.getProperty("user.dir"));
    }
}
