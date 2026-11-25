package tv.lamma.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class MheibesTest {

    @Test
    public void teamsAlternateAndEveryoneHasTwoHands() {
        Mheibes m = new Mheibes(5, 5);
        assertEquals("[0, 2, 4]", Arrays.toString(m.team(0)));
        assertEquals("[1, 3]", Arrays.toString(m.team(1)));
        assertEquals(0, m.hidingTeam());
        assertEquals(6, m.hands());
        assertEquals(2, m.handOwner(2));
        assertEquals(1, m.handSide(3));
        assertEquals(0, m.hidingLeader());
        assertEquals(1, m.guessingLeader());
    }

    @Test
    public void onlyTheLeadersMayMoveAndOnlyInTheirStage() {
        Mheibes m = new Mheibes(4, 5);
        assertFalse("the hunter cannot hide", m.hide(1, 0));
        assertFalse("nothing to open before the ring is hidden", m.open(1, 0));
        assertFalse("a hand that does not exist", m.hide(0, 4));
        assertTrue(m.hide(0, 3));
        assertEquals(Mheibes.Stage.GUESSING, m.stage());
        assertFalse("already hidden", m.hide(0, 1));
        assertFalse("a hider cannot hunt", m.open(2, 0));
        assertFalse("the hunter's teammate is not the leader", m.open(3, 0));
        assertTrue(m.open(1, 0));
        assertTrue(m.isOpen(0));
        assertFalse("an open hand cannot be chosen again", m.take(1, 0));
        assertEquals(Mheibes.Stage.GUESSING, m.stage());
    }

    @Test
    public void openingTheRingGivesTheHidersAPointAndTheyHideAgain() {
        Mheibes m = new Mheibes(4, 5);
        m.hide(0, 2);
        assertTrue(m.open(1, 2));
        assertEquals(Mheibes.Result.BAT, m.last());
        assertEquals(Mheibes.Stage.REVEAL, m.stage());
        assertEquals(1, m.score(0));
        m.next();
        assertEquals(Mheibes.Stage.HIDING, m.stage());
        assertEquals("the same team hides", 0, m.hidingTeam());
        assertEquals("the next member leads", 2, m.hidingLeader());
        assertEquals(3, m.guessingLeader());
        assertEquals(-1, m.ringHand());
        assertFalse(m.isOpen(2));
    }

    @Test
    public void aWrongTakeScoresForTheHidersAndARightOneSwapsTheTeams() {
        Mheibes m = new Mheibes(4, 5);
        m.hide(0, 1);
        assertTrue(m.take(1, 0));
        assertEquals(Mheibes.Result.WRONG_TAKE, m.last());
        assertEquals(1, m.score(0));
        m.next();
        m.hide(m.hidingLeader(), 3);
        assertTrue(m.open(m.guessingLeader(), 0));
        assertTrue(m.take(m.guessingLeader(), 3));
        assertEquals(Mheibes.Result.FOUND, m.last());
        assertEquals("finding the ring scores nothing", 1, m.score(0));
        assertEquals(0, m.score(1));
        m.next();
        assertEquals("the finders hide now", 1, m.hidingTeam());
        assertEquals(4, m.hands());
        assertEquals(1, m.teamOf(m.hidingLeader()));
        assertEquals(0, m.teamOf(m.guessingLeader()));
    }

    @Test
    public void theFirstTeamToTheTargetWins() {
        Mheibes m = new Mheibes(2, 3);
        for (int i = 0; i < 3; i++) {
            assertEquals(Mheibes.Stage.HIDING, m.stage());
            m.hide(0, 0);
            m.take(1, 1);
            m.next();
        }
        assertEquals(Mheibes.Stage.OVER, m.stage());
        assertEquals(0, m.winner());
        assertEquals(3, m.score(0));
        m.next();
        assertEquals(Mheibes.Stage.OVER, m.stage());
    }

    @Test
    public void randomGamesAlwaysEnd() {
        Random r = new Random(5);
        for (int players = 2; players <= 9; players++) {
            Mheibes m = new Mheibes(players, 5);
            int guard = 0;
            while (m.stage() != Mheibes.Stage.OVER) {
                assertTrue(++guard < 5000);
                switch (m.stage()) {
                    case HIDING:
                        assertTrue(m.hide(m.hidingLeader(), r.nextInt(m.hands())));
                        break;
                    case GUESSING:
                        int hand = r.nextInt(m.hands());
                        if (m.isOpen(hand)) break;
                        assertTrue(r.nextBoolean() ? m.open(m.guessingLeader(), hand) : m.take(m.guessingLeader(), hand));
                        break;
                    default:
                        m.next();
                }
            }
            assertTrue(m.winner() >= 0);
        }
    }

    @Test
    public void roomRunsMheibesAndKeepsTheRingSecret() {
        GameRoom room = new GameRoom(new Random(9));
        GameRoom.Player a = room.join(room.code(), "علي"), b = room.join(room.code(), "سارة");
        GameRoom.Player c = room.join(room.code(), "حسن"), d = room.join(room.code(), "نور");
        assertNotNull(d);
        room.cycleKind(1);
        assertEquals(GameRoom.Kind.MHEIBES, room.kind());
        assertTrue(room.start());
        assertFalse("the hunter cannot hide", room.act(b.token, "hide", 0));
        assertTrue(room.act(a.token, "hide", 3));
        // Team 0 is علي and حسن; hand 3 is حسن's left. Only علي (who hid it) and حسن (who holds it) know.
        assertTrue(room.phoneJson(a.token).contains("\"ring\":3"));
        assertTrue(room.phoneJson(c.token).contains("\"ring\":3"));
        assertTrue(room.phoneJson(b.token).contains("\"ring\":-1"));
        assertTrue(room.phoneJson(d.token).contains("\"ring\":-1"));
        assertTrue(room.phoneJson(b.token).contains("\"iHunt\":true"));
        assertTrue(room.act(b.token, "open", 0));
        assertEquals(GameRoom.Phase.PLAYING, room.phase());
        assertTrue(room.act(b.token, "take", 1));
        assertEquals(GameRoom.Phase.ROUND_END, room.phase());
        assertTrue("everyone sees it at the reveal", room.phoneJson(d.token).contains("\"ring\":3"));
        assertTrue(room.nextRound());
        assertEquals(GameRoom.Phase.PLAYING, room.phase());
        while (room.phase() != GameRoom.Phase.MATCH_END) {
            Mheibes m = room.mheibes();
            List<GameRoom.Player> people = room.people();
            assertTrue(room.act(people.get(m.hidingLeader()).token, "hide", 0));
            assertTrue(room.act(people.get(m.guessingLeader()).token, "take", 1));
            assertTrue(room.nextRound());
        }
        assertEquals(Arrays.asList("علي", "حسن"), room.matchWinnerNames());
        String stored = Scoreboard.add("", 20000, room.matchWinnerNames(), room.peopleNames());
        List<Scoreboard.Row> week = Scoreboard.week(stored, 20000);
        assertEquals(4, week.size());
        assertEquals(1, week.get(0).wins);
        assertEquals(1, week.get(1).wins);
        assertEquals(0, week.get(3).wins);
        assertEquals("the losing team shares the tea", "سارة و نور", Scoreboard.teaMaker(week));
    }

    @Test
    public void roomSpinsTheWheelOnceAtATime() {
        GameRoom room = new GameRoom(new Random(4));
        GameRoom.Player a = room.join(room.code(), "علي");
        room.cycleKind(-1);
        assertEquals(GameRoom.Kind.WHEEL, room.kind());
        assertFalse("one name is no draw", room.start());
        room.join(room.code(), "سارة");
        room.join(room.code(), "حسن");
        assertTrue(room.start());
        assertEquals(-1, room.wheelWinner());
        assertTrue(room.act(a.token, "spin", 0));
        assertTrue(room.wheelSpinning());
        assertFalse("already turning", room.spin());
        assertTrue("no name while it turns", room.phoneJson(a.token).contains("\"winner\":\"\""));
        int winner = room.wheelWinner();
        assertTrue(winner >= 0 && winner < 3);
        room.wheelLanded();
        assertFalse(room.wheelSpinning());
        assertTrue(room.phoneJson(a.token).contains("\"winner\":\"" + room.people().get(winner).name + "\""));
        room.wheelQuestion(1);
        assertEquals(1, room.wheelQuestion());
        assertEquals(-1, room.wheelWinner());
        assertEquals(Wheel.question(0, true), Wheel.question(Wheel.count(), true));
    }
}
