package tv.lamma.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The family's weekly table: who won how many matches since Saturday, and who is making the tea. Kept as
 * plain text, one finished match a line ({@code epochDay|winner|player\tplayer...}), so it lives in a single
 * preference and needs no Android to test. Only people are recorded; a match a bot wins has an empty winner.
 */
public final class Scoreboard {

    private static final int KEEP = 300;

    public static final class Row {
        public final String name;
        public int wins, played;

        Row(String name) {
            this.name = name;
        }
    }

    private Scoreboard() {
    }

    /** A name safe to store and to show: no separators or control characters, at most 14 characters. */
    public static String cleanName(String raw) {
        StringBuilder out = new StringBuilder();
        if (raw != null) {
            for (int i = 0; i < raw.length() && out.length() < 14; i++) {
                char c = raw.charAt(i);
                if (c == '|' || c == '"' || c == '\\' || c == '<' || c == '>' || c == '&' || c < ' ') continue;
                out.append(c);
            }
        }
        return out.toString().trim();
    }

    /** The stored text with one more finished match, oldest lines dropped past a few hundred. */
    public static String add(String stored, long epochDay, String winner, List<String> people) {
        if (people.isEmpty()) return stored == null ? "" : stored;
        StringBuilder line = new StringBuilder().append(epochDay).append('|')
                .append(winner == null ? "" : winner).append('|');
        for (int i = 0; i < people.size(); i++) {
            if (i > 0) line.append('\t');
            line.append(people.get(i));
        }
        List<String> lines = new ArrayList<>();
        if (stored != null && !stored.isEmpty()) {
            for (String old : stored.split("\n")) lines.add(old);
        }
        lines.add(line.toString());
        while (lines.size() > KEEP) lines.remove(0);
        return String.join("\n", lines);
    }

    /** The Saturday that begins the week of {@code epochDay}. */
    public static long weekStart(long epochDay) {
        // 1 January 1970 (day 0) was a Thursday, so day 2 was a Saturday.
        return epochDay - Math.floorMod(epochDay - 2, 7);
    }

    /** This week's table, most wins first; between equals, whoever played more is lower. */
    public static List<Row> week(String stored, long todayEpochDay) {
        Map<String, Row> rows = new LinkedHashMap<>();
        long from = weekStart(todayEpochDay);
        if (stored != null) {
            for (String line : stored.split("\n")) {
                String[] parts = line.split("\\|", -1);
                if (parts.length != 3) continue;
                long day;
                try {
                    day = Long.parseLong(parts[0]);
                } catch (NumberFormatException e) {
                    continue;
                }
                if (day < from || day > todayEpochDay) continue;
                for (String name : parts[2].split("\t")) {
                    if (name.isEmpty()) continue;
                    Row row = rows.get(name);
                    if (row == null) rows.put(name, row = new Row(name));
                    row.played++;
                    if (name.equals(parts[1])) row.wins++;
                }
            }
        }
        List<Row> out = new ArrayList<>(rows.values());
        out.sort((x, y) -> x.wins != y.wins ? y.wins - x.wins : x.played - y.played);
        return out;
    }

    /**
     * Who makes the tea: the person at the bottom of this week's table. Null until two people have played,
     * and null while the bottom two are level in both wins and matches, so nobody is blamed on a tie.
     */
    public static String teaMaker(List<Row> week) {
        if (week.size() < 2) return null;
        Row last = week.get(week.size() - 1), above = week.get(week.size() - 2);
        if (last.wins == above.wins && last.played == above.played) return null;
        return last.name;
    }
}
