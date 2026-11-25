package tv.lamma.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class ScoreboardTest {

    @Test
    public void weekStartsOnSaturday() {
        for (int i = 0; i < 30; i++) {
            long day = LocalDate.of(2026, 11, 1).plusDays(i).toEpochDay();
            LocalDate start = LocalDate.ofEpochDay(Scoreboard.weekStart(day));
            assertEquals(DayOfWeek.SATURDAY, start.getDayOfWeek());
            assertTrue(day - start.toEpochDay() >= 0 && day - start.toEpochDay() < 7);
        }
    }

    @Test
    public void lowestOfTheWeekMakesTheTea() {
        long sat = LocalDate.of(2026, 11, 21).toEpochDay();
        List<String> family = Arrays.asList("يوسف", "سارة", "علي");
        String s = "";
        s = Scoreboard.add(s, sat - 1, "علي", family);       // last week: not counted
        s = Scoreboard.add(s, sat, "يوسف", family);
        s = Scoreboard.add(s, sat + 1, "يوسف", family);
        s = Scoreboard.add(s, sat + 2, "سارة", family);
        s = Scoreboard.add(s, sat + 3, "", family);           // a bot won
        List<Scoreboard.Row> week = Scoreboard.week(s, sat + 4);
        assertEquals(3, week.size());
        assertEquals("يوسف", week.get(0).name);
        assertEquals(2, week.get(0).wins);
        assertEquals(4, week.get(0).played);
        assertEquals("علي", week.get(2).name);
        assertEquals(0, week.get(2).wins);
        assertEquals("علي", Scoreboard.teaMaker(week));
    }

    @Test
    public void nobodyIsBlamedOnATieOrAlone() {
        long day = LocalDate.of(2026, 11, 22).toEpochDay();
        assertNull(Scoreboard.teaMaker(Scoreboard.week("", day)));
        String s = Scoreboard.add("", day, "a", Arrays.asList("a"));
        assertNull(Scoreboard.teaMaker(Scoreboard.week(s, day)));
        s = Scoreboard.add("", day, "", Arrays.asList("a", "b"));
        assertNull(Scoreboard.teaMaker(Scoreboard.week(s, day)));
    }

    @Test
    public void namesAreCleaned() {
        assertEquals("ab", Scoreboard.cleanName(" a|\"<b>\n "));
        assertEquals(14, Scoreboard.cleanName("abcdefghijklmnopqrstuvwxyz").length());
        assertEquals("", Scoreboard.cleanName(null));
    }

    @Test
    public void roomPlaysAWholeMatchWithOnePersonAndBots() {
        GameRoom room = new GameRoom(new Random(3));
        assertNull("wrong code", room.join("xxxx", "يوسف"));
        GameRoom.Player me = room.join(room.code(), "يوسف");
        assertNotNull(me);
        assertFalse(room.play(me.token, 0, 0));
        room.setMode(4);
        assertTrue(room.start());
        assertNull("no joining mid-match", room.join(room.code(), "متأخر"));
        assertEquals(4, room.seats().length);
        assertTrue(room.phoneJson(me.token).contains("\"hand\":[{"));
        assertTrue(room.phoneJson("nope").contains("UNKNOWN"));
        int guard = 0;
        while (room.phase() != GameRoom.Phase.MATCH_END) {
            assertTrue(++guard < 20000);
            if (room.phase() == GameRoom.Phase.ROUND_END) {
                assertTrue(room.nextRound());
            } else if (room.botToMove()) {
                assertTrue(room.botStep());
            } else {
                // The person plays the first bone that fits.
                Domino g = room.game();
                boolean moved = false;
                for (Domino.Tile t : g.hand(0)) {
                    for (int side = 0; side < 2 && !moved; side++) {
                        if (g.canPlay(0, t, side)) moved = room.play(me.token, t.id(), side);
                    }
                    if (moved) break;
                }
                assertTrue("the person had a turn but no move", moved);
            }
        }
        assertTrue(room.game().score(room.game().matchWinner()) >= 100);
        assertEquals(Arrays.asList("يوسف"), room.peopleNames());
    }
}
