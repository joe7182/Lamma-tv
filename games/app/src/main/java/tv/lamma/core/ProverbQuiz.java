package tv.lamma.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * "Finish the proverb": the TV shows how a proverb begins and everyone picks its ending from four on their
 * phone. The three wrong endings are the endings of other proverbs. A right answer is worth ten points
 * plus up to five for speed. Ten proverbs a match; everyone plays for themselves.
 *
 * Time is passed in, never read from the clock, so the game can be tested.
 */
public final class ProverbQuiz {

    public static final class Proverb {
        public final String start, end, meaning, region;

        public Proverb(String start, String end, String meaning, String region) {
            this.start = start;
            this.end = end;
            this.meaning = meaning;
            this.region = region;
        }
    }

    public enum Stage { ASKING, REVEAL, OVER }

    public static final int QUESTIONS = 10, OPTIONS = 4;
    public static final long ASK_MILLIS = 20_000;

    public final int players;
    private final List<Proverb> picked = new ArrayList<>();
    private final List<String[]> options = new ArrayList<>();
    private final int[] right;
    private final int[] scores;
    private final int[] answers;
    private final int[] gained;
    private final long[] answeredAt;
    private int question;
    private Stage stage = Stage.ASKING;
    private long askedAt;

    public ProverbQuiz(int players, List<Proverb> pool, Random random, long now) {
        if (players < 1 || pool.size() < OPTIONS) throw new IllegalArgumentException("players or pool");
        this.players = players;
        List<Proverb> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        int count = Math.min(QUESTIONS, shuffled.size());
        right = new int[count];
        for (int q = 0; q < count; q++) {
            Proverb p = shuffled.get(q);
            picked.add(p);
            // Wrong endings come from other proverbs, never the same words as the right one.
            List<String> wrong = new ArrayList<>();
            List<Proverb> others = new ArrayList<>(pool);
            Collections.shuffle(others, random);
            for (Proverb o : others) {
                if (wrong.size() == OPTIONS - 1) break;
                if (!o.end.equals(p.end) && !wrong.contains(o.end)) wrong.add(o.end);
            }
            right[q] = random.nextInt(wrong.size() + 1);
            wrong.add(right[q], p.end);
            options.add(wrong.toArray(new String[0]));
        }
        scores = new int[players];
        answers = new int[players];
        gained = new int[players];
        answeredAt = new long[players];
        ask(now);
    }

    private void ask(long now) {
        java.util.Arrays.fill(answers, -1);
        java.util.Arrays.fill(gained, 0);
        askedAt = now;
        stage = Stage.ASKING;
    }

    public Stage stage() {
        return stage;
    }

    public int questions() {
        return picked.size();
    }

    /** The question on screen, counted from one. */
    public int number() {
        return Math.min(question + 1, picked.size());
    }

    public Proverb proverb() {
        return picked.get(Math.min(question, picked.size() - 1));
    }

    public String[] options() {
        return options.get(Math.min(question, picked.size() - 1)).clone();
    }

    /** The right option's index. For the reveal; a phone must not get it while people are answering. */
    public int rightOption() {
        return right[Math.min(question, picked.size() - 1)];
    }

    /** What this player chose for the question on screen, or -1. */
    public int answerOf(int player) {
        return answers[player];
    }

    public int gainedBy(int player) {
        return gained[player];
    }

    public int score(int player) {
        return scores[player];
    }

    public int answered() {
        int n = 0;
        for (int a : answers) if (a >= 0) n++;
        return n;
    }

    public long millisLeft(long now) {
        return stage == Stage.ASKING ? Math.max(0, askedAt + ASK_MILLIS - now) : 0;
    }

    /** One answer a player, a question. When everyone has answered the reveal comes at once. */
    public boolean answer(int player, int option, long now) {
        tick(now);
        if (stage != Stage.ASKING || player < 0 || player >= players || answers[player] >= 0
                || option < 0 || option >= options.get(question).length) {
            return false;
        }
        answers[player] = option;
        answeredAt[player] = now;
        if (answered() == players) reveal();
        return true;
    }

    /** Reveals when the time is up. True when that just happened. */
    public boolean tick(long now) {
        if (stage != Stage.ASKING || now < askedAt + ASK_MILLIS) return false;
        reveal();
        return true;
    }

    private void reveal() {
        for (int p = 0; p < players; p++) {
            if (answers[p] != right[question]) continue;
            long took = Math.max(0, Math.min(ASK_MILLIS, answeredAt[p] - askedAt));
            gained[p] = 10 + Math.round(5f * (ASK_MILLIS - took) / ASK_MILLIS);
            scores[p] += gained[p];
        }
        stage = Stage.REVEAL;
    }

    /** After the pause that shows the answer: the next proverb, or the end. */
    public void next(long now) {
        if (stage != Stage.REVEAL) return;
        question++;
        if (question >= picked.size()) {
            stage = Stage.OVER;
        } else {
            ask(now);
        }
    }

    /** The players with the highest score once the match is over; empty before, or when nobody scored. */
    public List<Integer> winners() {
        List<Integer> out = new ArrayList<>();
        if (stage != Stage.OVER) return out;
        int best = 0;
        for (int s : scores) best = Math.max(best, s);
        if (best == 0) return out;
        for (int p = 0; p < players; p++) if (scores[p] == best) out.add(p);
        return out;
    }
}
