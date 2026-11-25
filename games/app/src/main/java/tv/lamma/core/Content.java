package tv.lamma.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the plain-text lists the games play from (assets/lamma/words-ar.txt and proverbs-ar.txt), so a
 * family can add or correct a line without touching code. A section starts with its name in square
 * brackets; a line starting with # is a note; blank lines are skipped.
 */
public final class Content {

    private Content() {
    }

    /** Sections of words for charades, in the file's order. */
    public static Map<String, List<String>> words(String text) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        List<String> current = null;
        for (String raw : text.split("\n")) {
            String line = clean(raw);
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                String name = line.substring(1, line.length() - 1).trim();
                current = out.get(name);
                if (current == null) out.put(name, current = new ArrayList<>());
            } else if (current != null && !current.contains(line)) {
                current.add(line);
            }
        }
        return out;
    }

    /** Proverbs, each {@code start | ending | meaning}, tagged with the section they came from. */
    public static List<ProverbQuiz.Proverb> proverbs(String text) {
        List<ProverbQuiz.Proverb> out = new ArrayList<>();
        String region = "";
        for (String raw : text.split("\n")) {
            String line = clean(raw);
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                region = line.substring(1, line.length() - 1).trim();
                continue;
            }
            String[] parts = line.split("\\|");
            if (parts.length < 2) continue;
            String start = parts[0].trim(), end = parts[1].trim();
            if (start.isEmpty() || end.isEmpty()) continue;
            out.add(new ProverbQuiz.Proverb(start, end, parts.length > 2 ? parts[2].trim() : "", region));
        }
        return out;
    }

    /** Trimmed, without a byte-order mark or a carriage return, and safe to put inside the phones' JSON. */
    private static String clean(String raw) {
        return raw.replace("﻿", "").replace("\r", "").replace("\"", "").replace("\\", "").trim();
    }
}
