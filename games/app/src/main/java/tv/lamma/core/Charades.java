package tv.lamma.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * "Without a word": one person acts a word that only their own phone shows, and the others guess aloud.
 * The actor presses Got it for each word guessed, or Skip for one that will not come, until a minute is
 * up. A point for every word guessed.
 *
 * With four or more people there are two teams (even and odd in the order they joined), the turn passes
 * from team to team, and the next member acts each time. With two or three there are no teams: everyone
 * guesses and the points are the actor's. The match is a fixed number of turns, so both sides act the
 * same number of times; the higher score wins.
 *
 * Time is passed in, never read from the clock, so the game can be tested.
 */
public final class Charades {

    public enum Stage { READY, ACTING, TURN_END, OVER }

    public static final long TURN_MILLIS = 60_000;

    public final int players;
    public final boolean teams;
    public final int totalTurns;
    private final List<String> deck;
    private final Random random;
    private final int[] scores;
    private final List<String> got = new ArrayList<>(), skipped = new ArrayList<>();
    private int next;
    private int turn;
    private Stage stage = Stage.READY;
    private String word = "";
    private long deadline;

    public Charades(int players, List<String> words, Random random) {
        if (players < 2 || words.isEmpty()) throw new IllegalArgumentException("players or words");
        this.players = players;
        this.random = random;
        this.teams = players >= 4;
        this.deck = new ArrayList<>(words);
        Collections.shuffle(deck, random);
        if (teams) {
            // Each team acts at least three times, and often enough for its largest half to all have a go.
            totalTurns = 2 * Math.max(3, (players + 1) / 2);
            scores = new int[2];
        } else {
            totalTurns = players * 2;
            scores = new int[players];
        }
    }

    public Stage stage() {
        return stage;
    }

    /** The turn being played, counted from one. */
    public int turn() {
        return Math.min(turn + 1, totalTurns);
    }

    /** The player whose turn it is to act. */
    public int actor() {
        if (!teams) return turn % players;
        int team = turn % 2, size = team == 0 ? (players + 1) / 2 : players / 2;
        return ((turn / 2) % size) * 2 + team;
    }

    /** Whose score the actor is playing for: a team (0 or 1) with teams, else the actor. */
    public int side() {
        return teams ? turn % 2 : actor();
    }

    public int sideOf(int player) {
        return teams ? player % 2 : player;
    }

    public int sides() {
        return scores.length;
    }

    public int score(int side) {
        return scores[side];
    }

    /** The word being acted. Only the actor's phone may show it until the turn ends. */
    public String word() {
        return word;
    }

    public List<String> gotThisTurn() {
        return Collections.unmodifiableList(got);
    }

    public List<String> skippedThisTurn() {
        return Collections.unmodifiableList(skipped);
    }

    public long millisLeft(long now) {
        return stage == Stage.ACTING ? Math.max(0, deadline - now) : 0;
    }

    private String draw() {
        if (next >= deck.size()) {
            Collections.shuffle(deck, random);
            next = 0;
        }
        return deck.get(next++);
    }

    /** The actor is ready: the minute starts and the first word appears. */
    public boolean begin(int player, long now) {
        if (stage != Stage.READY || player != actor()) return false;
        got.clear();
        skipped.clear();
        word = draw();
        deadline = now + TURN_MILLIS;
        stage = Stage.ACTING;
        return true;
    }

    /** The others guessed it. */
    public boolean got(int player, long now) {
        if (!acting(player, now)) return false;
        got.add(word);
        scores[side()]++;
        word = draw();
        return true;
    }

    /** This one will not come; on to the next, with no penalty. */
    public boolean skip(int player, long now) {
        if (!acting(player, now)) return false;
        skipped.add(word);
        word = draw();
        return true;
    }

    private boolean acting(int player, long now) {
        tick(now);
        return stage == Stage.ACTING && player == actor();
    }

    /** Ends the turn when its minute is up. True when that just happened. */
    public boolean tick(long now) {
        if (stage != Stage.ACTING || now < deadline) return false;
        // The word on screen when time ran out was not guessed.
        skipped.add(word);
        stage = Stage.TURN_END;
        return true;
    }

    /** After the pause that shows the turn's words: the next actor, or the end. */
    public void next() {
        if (stage != Stage.TURN_END) return;
        turn++;
        word = "";
        stage = turn >= totalTurns ? Stage.OVER : Stage.READY;
    }

    /** The sides with the highest score once the match is over; empty before, or when nobody scored. */
    public List<Integer> winners() {
        List<Integer> out = new ArrayList<>();
        if (stage != Stage.OVER) return out;
        int best = 0;
        for (int s : scores) best = Math.max(best, s);
        if (best == 0) return out;
        for (int i = 0; i < scores.length; i++) if (scores[i] == best) out.add(i);
        return out;
    }
}
