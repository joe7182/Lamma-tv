package tv.lamma.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Block and draw dominoes for two or four players, each for themselves, to a target score. The rules are
 * the ones recorded in docs/BRAIN.md. Pure game state: no threads, no Android, no knowledge of who is a
 * person and who is a bot. Seats take turns in increasing order, which the table draws anticlockwise.
 */
public final class Domino {

    public static final int LEFT = 0, RIGHT = 1;

    /** One bone. In a hand {@code a <= b}; on the table {@code a} is the pip facing the chain's left. */
    public static final class Tile {
        public final int a, b;

        public Tile(int a, int b) {
            this.a = a;
            this.b = b;
        }

        public boolean isDouble() {
            return a == b;
        }

        public int pips() {
            return a + b;
        }

        public boolean has(int pip) {
            return a == pip || b == pip;
        }

        /** The same bone whichever way round it lies: 0 to 27. */
        public int id() {
            int low = Math.min(a, b), high = Math.max(a, b);
            return high * (high + 1) / 2 + low;
        }

        Tile flipped() {
            return new Tile(b, a);
        }

        @Override
        public String toString() {
            return a + "-" + b;
        }
    }

    public final int players;
    public final int target;
    private final Random random;
    private final List<List<Tile>> hands = new ArrayList<>();
    private final List<Tile> boneyard = new ArrayList<>();
    private final List<Tile> chain = new ArrayList<>();
    private final int[] scores;
    private int turn;
    private int starter = -1;
    private int passesInARow;
    private boolean roundOver = true;
    private boolean blocked;
    private int roundWinner = -1;
    private int roundPoints;
    private int round;
    /** In the first round the opener must lead this bone (the highest double, or the heaviest bone). */
    private int requiredLead = -1;
    private int lastPassSeat = -1;
    private int passCount;

    public Domino(int players, int target, Random random) {
        if (players != 2 && players != 4) throw new IllegalArgumentException("players");
        this.players = players;
        this.target = target;
        this.random = random;
        this.scores = new int[players];
        for (int i = 0; i < players; i++) hands.add(new ArrayList<>());
    }

    /** Shuffles and deals a new round. The first round opens with the highest double; later ones with the winner. */
    public void deal() {
        List<Tile> all = new ArrayList<>();
        for (int high = 0; high <= 6; high++) for (int low = 0; low <= high; low++) all.add(new Tile(low, high));
        Collections.shuffle(all, random);
        dealFrom(all);
    }

    /** Deals from a fixed order (seven bones a seat, the rest to the boneyard); for tests. */
    void dealFrom(List<Tile> order) {
        chain.clear();
        boneyard.clear();
        int next = 0;
        for (List<Tile> hand : hands) {
            hand.clear();
            for (int i = 0; i < 7; i++) hand.add(order.get(next++));
        }
        if (players == 2) boneyard.addAll(order.subList(next, order.size()));
        round++;
        roundOver = false;
        blocked = false;
        roundWinner = -1;
        roundPoints = 0;
        passesInARow = 0;
        lastPassSeat = -1;
        requiredLead = -1;
        if (starter < 0) {
            Tile lead = null;
            for (int seat = 0; seat < players; seat++) {
                for (Tile t : hands.get(seat)) {
                    if (beats(t, lead)) {
                        lead = t;
                        starter = seat;
                    }
                }
            }
            requiredLead = lead.id();
        }
        turn = starter;
    }

    /** A double beats any bone that is not one; between two of a kind the heavier wins. */
    private static boolean beats(Tile t, Tile best) {
        if (best == null) return true;
        if (t.isDouble() != best.isDouble()) return t.isDouble();
        return t.pips() > best.pips() || (t.pips() == best.pips() && Math.max(t.a, t.b) > Math.max(best.a, best.b));
    }

    public List<Tile> hand(int seat) {
        return Collections.unmodifiableList(hands.get(seat));
    }

    public List<Tile> chain() {
        return Collections.unmodifiableList(chain);
    }

    public int boneyardSize() {
        return boneyard.size();
    }

    public int score(int seat) {
        return scores[seat];
    }

    public int turn() {
        return turn;
    }

    public int round() {
        return round;
    }

    public boolean roundOver() {
        return roundOver;
    }

    public boolean blocked() {
        return blocked;
    }

    /** The seat that took the last round, or -1 while one is being played or after a tied block. */
    public int roundWinner() {
        return roundWinner;
    }

    public int roundPoints() {
        return roundPoints;
    }

    /** The seat whose turn was skipped most recently in this round, or -1. */
    public int lastPassSeat() {
        return lastPassSeat;
    }

    /** How many turns have been skipped since the match began; it grows by one with each pass. */
    public int passCount() {
        return passCount;
    }

    public boolean matchOver() {
        return matchWinner() >= 0;
    }

    public int matchWinner() {
        if (!roundOver) return -1;
        int best = -1;
        for (int seat = 0; seat < players; seat++) {
            if (scores[seat] >= target && (best < 0 || scores[seat] > scores[best])) best = seat;
        }
        return best;
    }

    public int leftEnd() {
        return chain.isEmpty() ? -1 : chain.get(0).a;
    }

    public int rightEnd() {
        return chain.isEmpty() ? -1 : chain.get(chain.size() - 1).b;
    }

    /** Whether {@code seat} may put this bone on {@code side} now. On an empty table the side is ignored. */
    public boolean canPlay(int seat, Tile tile, int side) {
        if (roundOver || seat != turn) return false;
        if (chain.isEmpty()) return requiredLead < 0 || tile.id() == requiredLead;
        return tile.has(side == LEFT ? leftEnd() : rightEnd());
    }

    public boolean canPlay(int seat, Tile tile) {
        return canPlay(seat, tile, LEFT) || canPlay(seat, tile, RIGHT);
    }

    public boolean hasMove(int seat) {
        for (Tile t : hands.get(seat)) if (canPlay(seat, t)) return true;
        return false;
    }

    /** Two players only: the seat to move holds nothing that fits and the boneyard still has bones. */
    public boolean mustDraw(int seat) {
        return !roundOver && seat == turn && !boneyard.isEmpty() && !hasMove(seat);
    }

    /** Plays the bone with this id from the seat's hand. False, and nothing changes, when the move is illegal. */
    public boolean play(int seat, int tileId, int side) {
        Tile tile = null;
        for (Tile t : hands.get(seat)) if (t.id() == tileId) tile = t;
        if (tile == null || !canPlay(seat, tile, side)) return false;
        hands.get(seat).remove(tile);
        if (chain.isEmpty()) {
            chain.add(tile);
        } else if (side == LEFT) {
            chain.add(0, tile.b == leftEnd() ? tile : tile.flipped());
        } else {
            chain.add(tile.a == rightEnd() ? tile : tile.flipped());
        }
        requiredLead = -1;
        passesInARow = 0;
        if (hands.get(seat).isEmpty()) {
            finish(seat);
        } else {
            advance();
        }
        return true;
    }

    /** Takes one bone from the boneyard. False when the seat is not obliged to draw. */
    public boolean draw(int seat) {
        if (!mustDraw(seat)) return false;
        hands.get(seat).add(boneyard.remove(boneyard.size() - 1));
        settle();
        return true;
    }

    private void advance() {
        turn = (turn + 1) % players;
        settle();
    }

    /** A seat with nothing to play and nothing to draw is skipped; when every seat is, the table is blocked. */
    private void settle() {
        while (!roundOver && !hasMove(turn) && boneyard.isEmpty()) {
            pass();
        }
    }

    private void pass() {
        lastPassSeat = turn;
        passCount++;
        passesInARow++;
        if (passesInARow >= players) {
            block();
            return;
        }
        turn = (turn + 1) % players;
    }

    private void finish(int winner) {
        int points = 0;
        for (int seat = 0; seat < players; seat++) if (seat != winner) points += pipsIn(seat);
        end(winner, points);
    }

    private void block() {
        blocked = true;
        int low = Integer.MAX_VALUE, winner = -1, total = 0;
        boolean tie = false;
        for (int seat = 0; seat < players; seat++) {
            int pips = pipsIn(seat);
            total += pips;
            if (pips < low) {
                low = pips;
                winner = seat;
                tie = false;
            } else if (pips == low) {
                tie = true;
            }
        }
        if (tie) {
            end(-1, 0);
        } else {
            end(winner, total - low);
        }
    }

    private void end(int winner, int points) {
        roundOver = true;
        roundWinner = winner;
        roundPoints = points;
        if (winner >= 0) {
            scores[winner] += points;
            starter = winner;
        }
    }

    public int pipsIn(int seat) {
        int sum = 0;
        for (Tile t : hands.get(seat)) sum += t.pips();
        return sum;
    }

    /**
     * What a simple bot does on its turn: draw when it must, else play its heaviest fitting bone, doubles
     * first. Returns false when it is not this seat's turn or the round is over.
     */
    public boolean botMove(int seat) {
        if (roundOver || seat != turn) return false;
        if (mustDraw(seat)) return draw(seat);
        Tile best = null;
        for (Tile t : hands.get(seat)) {
            if (canPlay(seat, t) && beats(t, best)) best = t;
        }
        if (best == null) return false;
        return play(seat, best.id(), canPlay(seat, best, RIGHT) ? RIGHT : LEFT);
    }
}
