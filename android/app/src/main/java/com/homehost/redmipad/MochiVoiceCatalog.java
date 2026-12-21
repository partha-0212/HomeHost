package com.homehost.redmipad;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Developer-side export of the authored lines; no model or synthesis code runs in Android. */
final class MochiVoiceCatalog {
    static final class Line {
        final String id;
        final String text;
        final String source;

        Line(String id, String text, String source) {
            this.id = id;
            this.text = text;
            this.source = source;
        }
    }

    private MochiVoiceCatalog() { }

    static List<Line> allLines() {
        Map<String, Line> byId = new LinkedHashMap<>();
        for (MochiCompanionBrain.Game game : MochiCompanionBrain.Game.values()) {
            for (MochiCompanionBrain.Event event : MochiCompanionBrain.Event.values()) {
                for (boolean invited : new boolean[]{true, false}) {
                    String[] lines = MochiCompanionBrain.linesForTest(game, event, invited);
                    String tone = MochiCompanionBrain.toneForVoiceExport(game, event, invited);
                    String gameId = game.name().toLowerCase(java.util.Locale.ROOT);
                    String eventId = event.name().toLowerCase(java.util.Locale.ROOT);
                    for (int i = 0; i < lines.length; i++) {
                        String line = lines[i];
                        if (line == null || line.trim().isEmpty() || line.contains("{value}")) continue;
                        String id = "game." + gameId + "." + eventId + "." + tone + "."
                                + String.format(java.util.Locale.ROOT, "%02d", i + 1);
                        putUnique(byId, new Line(id, line, "game"));
                    }
                }
            }
        }
        for (int i = 0; i < MochiHomeContent.commentCount(); i++) {
            MochiHomeContent.HomeLine line = MochiHomeContent.lineForTest(i);
            if ("mochi".equals(line.speakerId)) {
                putUnique(byId, new Line(line.id, line.text, "home"));
            }
        }
        String[] startup = MochiWelcomePhrases.phrasesForTest();
        for (int i = 0; i < startup.length; i++) {
            String id = startupId(i);
            putUnique(byId, new Line(id, startup[i], "startup"));
        }
        return new ArrayList<>(byId.values());
    }

    static String startupIdFor(String phrase) {
        if (phrase == null) return null;
        String[] phrases = MochiWelcomePhrases.phrasesForTest();
        for (int i = 0; i < phrases.length; i++) {
            if (phrase.equals(phrases[i])) return startupId(i);
        }
        return null;
    }

    private static String startupId(int index) {
        return "startup.mochi." + String.format(java.util.Locale.ROOT, "%03d", index + 1);
    }

    private static void putUnique(Map<String, Line> target, Line line) {
        Line old = target.get(line.id);
        if (old == null) target.put(line.id, line);
        else if (!old.text.equals(line.text)) {
            throw new IllegalStateException("Voice line ID maps to multiple texts: " + line.id);
        }
    }

    static String toJson() {
        StringBuilder out = new StringBuilder();
        out.append("{\n  \"voice\": \"Kiki\",\n  \"voice_id\": \"expr-voice-5-f\",\n")
                .append("  \"model\": \"KittenML/kitten-tts-mini-0.8\",\n  \"lines\": [\n");
        List<Line> lines = allLines();
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            out.append("    {\"id\": \"").append(escape(line.id))
                    .append("\", \"source\": \"").append(escape(line.source))
                    .append("\", \"text\": \"").append(escape(line.text)).append("\"}");
            if (i + 1 < lines.size()) out.append(',');
            out.append('\n');
        }
        return out.append("  ]\n}\n").toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
