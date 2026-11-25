package tv.lamma.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class DominoTest {

    private static List<Domino.Tile> order(int[][] first) {
        List<Domino.Tile> out = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (int[] t : first) {
            Domino.Tile tile = new Domino.Tile(Math.min(t[0], t[1]), Math.max(t[0], t[1]));
            out.add(tile);
            assertTrue("duplicate " + tile, used.add(tile.id()));
        }
        for (int high = 0; high <= 6; high++) {
            for (int low = 0; low <= high; low++) {
                Domino.Tile tile = new Domino.Tile(low, high);
                if (used.add(tile.id())) out.add(tile);
            }
        }
        assertEquals(28, out.size());
        return out;
    }

    @Test
    public void tileIdsAreUnique() {
        Set<Integer> ids = new HashSet<>();
        for (int high = 0; high <= 6; high++) {
            for (int low = 0; low <= high; low++) ids.add(new Domino.Tile(low, high).id());
        }
        assertEquals(28, ids.size());
        assertEquals(new Domino.Tile(2, 5).id(), new Domino.Tile(5, 2).id());
    }

    @Test
    public void dealGivesSevenEachAndABoneyardForTwo() {
        Domino two = new Domino(2, 100, new Random(1));
        two.deal();
        assertEquals(7, two.hand(0).size());
        assertEquals(7, two.hand(1).size());
        assertEquals(14, two.boneyardSize());
        Domino four = new Domino(4, 100, new Random(1));
        four.deal();
        assertEquals(0, four.boneyardSize());
        for (int s = 0; s < 4; s++) assertEquals(7, four.hand(s).size());
    }

    @Test
    public void highestDoubleOpensAndMustBeLed() {
        Domino g = new Domino(4, 100, new Random(1));
        g.deal();
        int opener = g.turn();
        Domino.Tile sixes = null;
        for (Domino.Tile t : g.hand(opener)) if (t.a == 6 && t.b == 6) sixes = t;
        assertTrue("with four players all bones are dealt, so the opener holds 6-6", sixes != null);
        for (Domino.Tile t : g.hand(opener)) assertEquals(t == sixes, g.canPlay(opener, t));
        assertTrue(g.play(opener, sixes.id(), Domino.RIGHT));
        assertEquals(6, g.leftEnd());
        assertEquals(6, g.rightEnd());
        assertTrue(g.turn() != opener);
    }

    @Test
    public void bonesTurnToMatchTheEnd() {
        Domino g = new Domino(2, 100, new Random(1));
        g.dealFrom(order(new int[][]{
                {6, 6}, {6, 3}, {0, 0}, {0, 1}, {0, 2}, {1, 1}, {1, 2},
                {6, 1}, {3, 2}, {5, 5}, {5, 4}, {4, 4}, {4, 3}, {3, 3}}));
        assertEquals(0, g.turn());
        assertFalse("not the required lead", g.play(0, new Domino.Tile(3, 6).id(), Domino.LEFT));
        assertTrue(g.play(0, new Domino.Tile(6, 6).id(), Domino.LEFT));
        assertFalse("out of turn", g.play(0, new Domino.Tile(3, 6).id(), Domino.LEFT));
        assertFalse("5-5 does not fit a six", g.play(1, new Domino.Tile(5, 5).id(), Domino.LEFT));
        assertTrue(g.play(1, new Domino.Tile(1, 6).id(), Domino.LEFT));
        assertEquals(1, g.leftEnd());
        assertEquals(6, g.rightEnd());
        assertTrue(g.play(0, new Domino.Tile(3, 6).id(), Domino.RIGHT));
        assertEquals(3, g.rightEnd());
        assertEquals("1-6", g.chain().get(0).toString());
        assertEquals("6-3", g.chain().get(2).toString());
    }

    @Test
    public void twoPlayersDrawUntilTheyCanPlay() {
        Domino g = new Domino(2, 100, new Random(1));
        // Seat 1 holds no six. The boneyard is drawn from its end, where 6-5 waits third from last.
        List<Domino.Tile> o = order(new int[][]{
                {6, 6}, {0, 0}, {0, 1}, {0, 2}, {1, 1}, {1, 2}, {2, 2},
                {5, 5}, {5, 4}, {4, 4}, {4, 3}, {3, 3}, {3, 2}, {3, 1}});
        Domino.Tile sixFive = null;
        for (Domino.Tile t : o) if (t.a == 5 && t.b == 6) sixFive = t;
        o.remove(sixFive);
        o.add(o.size() - 2, sixFive);
        g.dealFrom(o);
        assertTrue(g.play(0, new Domino.Tile(6, 6).id(), Domino.LEFT));
        assertEquals(1, g.turn());
        assertTrue(g.mustDraw(1));
        assertFalse(g.hasMove(1));
        int drawn = 0;
        while (g.mustDraw(1)) {
            assertTrue(g.draw(1));
            drawn++;
        }
        assertTrue(drawn >= 1 && drawn <= 3);
        assertEquals(1, g.turn());
        assertTrue(g.hasMove(1));
        assertEquals(7 + drawn, g.hand(1).size());
        assertFalse("may not draw while holding a bone that fits", g.draw(1));
    }

    @Test
    public void goingOutScoresTheOthersPips() {
        Domino g = new Domino(4, 100, new Random(7));
        g.deal();
        playOut(g);
        assertTrue(g.roundOver());
        int winner = g.roundWinner();
        if (winner >= 0) {
            int expected = 0;
            for (int s = 0; s < 4; s++) if (s != winner) expected += g.pipsIn(s);
            assertEquals(expected, g.roundPoints());
            assertEquals(expected, g.score(winner));
            if (!g.blocked()) assertEquals(0, g.hand(winner).size());
        } else {
            assertTrue(g.blocked());
        }
    }

    @Test
    public void manyBotMatchesEndWithAWinnerAndNeverStall() {
        for (int seed = 0; seed < 300; seed++) {
            for (int players = 2; players <= 4; players += 2) {
                Domino g = new Domino(players, 100, new Random(seed));
                int rounds = 0;
                while (!g.matchOver()) {
                    g.deal();
                    playOut(g);
                    int bones = g.chain().size() + g.boneyardSize();
                    for (int s = 0; s < players; s++) bones += g.hand(s).size();
                    assertEquals("seed " + seed, 28, bones);
                    for (int i = 1; i < g.chain().size(); i++) {
                        assertEquals(g.chain().get(i - 1).b, g.chain().get(i).a);
                    }
                    assertTrue("seed " + seed + " never ends", ++rounds < 200);
                }
                assertTrue(g.score(g.matchWinner()) >= 100);
            }
        }
    }

    @Test
    public void blockedTableGoesToTheLightestHand() {
        boolean seenBlock = false, seenWinner = false;
        for (int seed = 0; seed < 400 && !(seenBlock && seenWinner); seed++) {
            Domino g = new Domino(4, 100, new Random(seed));
            g.deal();
            playOut(g);
            if (!g.blocked()) continue;
            seenBlock = true;
            int low = Integer.MAX_VALUE, total = 0;
            for (int s = 0; s < 4; s++) {
                low = Math.min(low, g.pipsIn(s));
                total += g.pipsIn(s);
            }
            if (g.roundWinner() >= 0) {
                seenWinner = true;
                assertEquals(low, g.pipsIn(g.roundWinner()));
                assertEquals(total - low, g.roundPoints());
            } else {
                assertEquals(0, g.roundPoints());
            }
        }
        assertTrue(seenBlock && seenWinner);
    }

    private static void playOut(Domino g) {
        int guard = 0;
        while (!g.roundOver()) {
            assertTrue("bot could not move", g.botMove(g.turn()));
            assertTrue(++guard < 500);
        }
    }
}
