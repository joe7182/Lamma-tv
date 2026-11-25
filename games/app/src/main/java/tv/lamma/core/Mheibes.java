package tv.lamma.core;

/**
 * Mheibes, the ring game of Iraqi Ramadan nights, for two teams. One team hides a ring in one of its
 * members' fists; the other team's leader hunts for it. To every fist the hunter says either "open"
 * (I say it is empty) or "take" (I say the ring is here):
 *
 * <ul>
 * <li>open on an empty fist: it opens and the hunt goes on;</li>
 * <li>open on the ring: the hiders score a point and hide again;</li>
 * <li>take on an empty fist: the hiders score a point and hide again;</li>
 * <li>take on the ring: the hunters win the ring and become the hiders.</li>
 * </ul>
 *
 * First team to the target wins. Players are numbered in the order they joined; even numbers form
 * team 0 and odd numbers team 1. Each player has two fists, right then left, so a team of n has 2n hands
 * numbered player by player. Leaders rotate so everybody gets a turn to hide and to hunt.
 */
public final class Mheibes {

    public enum Stage { HIDING, GUESSING, REVEAL, OVER }

    public enum Result { NONE, BAT, WRONG_TAKE, FOUND }

    public final int target;
    private final int[][] teams;
    private final int[] scores = new int[2];
    private final int[] turns = new int[2];
    private int hiding;
    private int ring = -1;
    private boolean[] open;
    private Stage stage = Stage.HIDING;
    private Result last = Result.NONE;
    private int lastHand = -1;
    private int rounds = 1;

    public Mheibes(int players, int target) {
        if (players < 2) throw new IllegalArgumentException("players");
        this.target = target;
        teams = new int[][]{new int[(players + 1) / 2], new int[players / 2]};
        for (int p = 0; p < players; p++) teams[p % 2][p / 2] = p;
        open = new boolean[hands()];
    }

    public Stage stage() {
        return stage;
    }

    public int[] team(int team) {
        return teams[team].clone();
    }

    public int teamOf(int player) {
        return player % 2;
    }

    public int hidingTeam() {
        return hiding;
    }

    public int score(int team) {
        return scores[team];
    }

    public int round() {
        return rounds;
    }

    /** How many fists the hiding team shows. */
    public int hands() {
        return teams[hiding].length * 2;
    }

    /** The player a hand belongs to, and whether it is the right (0) or the left (1). */
    public int handOwner(int hand) {
        return teams[hiding][hand / 2];
    }

    public int handSide(int hand) {
        return hand % 2;
    }

    public boolean isOpen(int hand) {
        return open[hand];
    }

    /** The hand that holds the ring, or -1 before it is hidden. Secret until the reveal. */
    public int ringHand() {
        return ring;
    }

    public int hidingLeader() {
        int[] t = teams[hiding];
        return t[turns[hiding] % t.length];
    }

    public int guessingLeader() {
        int[] t = teams[1 - hiding];
        return t[turns[1 - hiding] % t.length];
    }

    public Result last() {
        return last;
    }

    public int lastHand() {
        return lastHand;
    }

    /** The team that reached the target, or -1. */
    public int winner() {
        return scores[0] >= target ? 0 : scores[1] >= target ? 1 : -1;
    }

    /** The hiding leader puts the ring in a hand of their team. */
    public boolean hide(int player, int hand) {
        if (stage != Stage.HIDING || player != hidingLeader() || hand < 0 || hand >= hands()) return false;
        ring = hand;
        stage = Stage.GUESSING;
        return true;
    }

    /** The hunter says this fist is empty. */
    public boolean open(int player, int hand) {
        if (!mayGuess(player, hand)) return false;
        lastHand = hand;
        if (hand == ring) {
            end(Result.BAT);
        } else {
            open[hand] = true;
        }
        return true;
    }

    /** The hunter says the ring is in this fist. */
    public boolean take(int player, int hand) {
        if (!mayGuess(player, hand)) return false;
        lastHand = hand;
        end(hand == ring ? Result.FOUND : Result.WRONG_TAKE);
        return true;
    }

    private boolean mayGuess(int player, int hand) {
        return stage == Stage.GUESSING && player == guessingLeader() && hand >= 0 && hand < hands() && !open[hand];
    }

    private void end(Result result) {
        last = result;
        if (result != Result.FOUND) scores[hiding]++;
        stage = Stage.REVEAL;
    }

    /** After the reveal: the next hiding, with the teams swapped if the ring was found, or the end. */
    public void next() {
        if (stage != Stage.REVEAL) return;
        if (winner() >= 0) {
            stage = Stage.OVER;
            return;
        }
        // Both leaders have had their go; the next member of each team steps up.
        turns[0]++;
        turns[1]++;
        if (last == Result.FOUND) hiding = 1 - hiding;
        ring = -1;
        open = new boolean[hands()];
        last = Result.NONE;
        lastHand = -1;
        rounds++;
        stage = Stage.HIDING;
    }
}
