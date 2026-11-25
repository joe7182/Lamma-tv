package tv.lamma.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One table shared by the TV and the phones: who has joined, which game is on, and the game itself.
 * Every method is synchronized and every change bumps {@link #version()}, which a phone's waiting request
 * and the TV's redraw both watch. Pure Java; the HTTP side lives in tv.lamma.games.
 *
 * Five games use it: dominoes (seats, bots for the empty ones), Mheibes (two teams of people), charades
 * (a word on the actor's phone only), the proverb quiz (four endings on every phone) and the decision wheel
 * (the people's names, one spin at a time).
 */
public final class GameRoom {

    public enum Phase { LOBBY, PLAYING, ROUND_END, MATCH_END }

    public enum Kind { DOMINO, MHEIBES, CHARADES, PROVERBS, WHEEL }

    public static final class Player {
        public final String name, token;
        public final boolean bot;
        public int seat = -1;

        Player(String name, String token, boolean bot) {
            this.name = name;
            this.token = token;
            this.bot = bot;
        }
    }

    /** Dominoes seats four; Mheibes and the wheel welcome the whole room. */
    public static final int MAX_PEOPLE = 12;
    public static final int MHEIBES_TARGET = 5;
    private static final String[] BOT_NAMES = {"أبو جاسم", "أم علي", "حجّي"};

    private final Random random;
    private final String code;
    private final List<Player> people = new ArrayList<>();
    private Player[] seats = new Player[0];
    private Kind kind = Kind.DOMINO;
    private Domino game;
    private Mheibes mheibes;
    private Charades charades;
    private ProverbQuiz quiz;
    private java.util.Map<String, List<String>> words = new java.util.LinkedHashMap<>();
    private List<ProverbQuiz.Proverb> proverbs = new ArrayList<>();
    /** Which section of words charades plays from; -1 is all of them. */
    private int category = -1;
    private Phase phase = Phase.LOBBY;
    private int mode = 2;
    private long version = 1;
    private int wheelQuestion;
    private int wheelWinner = -1;
    private int wheelSpins;
    private boolean wheelSpinning;

    public GameRoom(Random random) {
        this.random = random;
        this.code = String.format(java.util.Locale.ROOT, "%04d", random.nextInt(10000));
    }

    /** Four digits shown on the TV and carried in the QR link, so only someone in the room can join. */
    public String code() {
        return code;
    }

    public synchronized long version() {
        return version;
    }

    public synchronized Phase phase() {
        return phase;
    }

    public synchronized Kind kind() {
        return kind;
    }

    public synchronized int mode() {
        return mode;
    }

    public synchronized Domino game() {
        return game;
    }

    public synchronized Mheibes mheibes() {
        return mheibes;
    }

    public synchronized Charades charades() {
        return charades;
    }

    public synchronized ProverbQuiz quiz() {
        return quiz;
    }

    /** The lists the word games play from (Content reads them from the app's text files). */
    public synchronized void setContent(java.util.Map<String, List<String>> words,
                                        List<ProverbQuiz.Proverb> proverbs) {
        this.words = new java.util.LinkedHashMap<>(words);
        this.proverbs = new ArrayList<>(proverbs);
    }

    /** The name of the section charades will play from, or "" for all of them. */
    public synchronized String categoryName() {
        if (category < 0 || category >= words.size()) return "";
        return new ArrayList<>(words.keySet()).get(category);
    }

    public synchronized List<Player> people() {
        return new ArrayList<>(people);
    }

    /** The player in each domino seat while a match is on; empty otherwise. */
    public synchronized Player[] seats() {
        return seats.clone();
    }

    private void changed() {
        version++;
        notifyAll();
    }

    /** Blocks until the room has changed since {@code known} or the wait runs out; returns the version. */
    public synchronized long awaitChange(long known, long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (version == known) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) break;
            wait(left);
        }
        return version;
    }

    // ---- The lobby ---------------------------------------------------------------------------------

    /** Steps to the next or the previous game. Only in the lobby. */
    public synchronized void cycleKind(int step) {
        if (phase != Phase.LOBBY) return;
        Kind[] all = Kind.values();
        kind = all[Math.floorMod(kind.ordinal() + step, all.length)];
        changed();
    }

    /** Shows this game in the lobby. Ignored once a game is on. */
    public synchronized void setKind(Kind wanted) {
        if (phase != Phase.LOBBY || wanted == null || kind == wanted) return;
        kind = wanted;
        changed();
    }

    /** How many people the chosen game needs before it can start. */
    public synchronized int peopleNeeded() {
        return kind == Kind.DOMINO || kind == Kind.PROVERBS ? 1 : 2;
    }

    /**
     * The up and down keys in the lobby: two or four seats for dominoes, the section of words for
     * charades (all, then each section in turn). The other games have nothing to choose.
     */
    public synchronized void option(int step) {
        if (phase != Phase.LOBBY) return;
        if (kind == Kind.DOMINO) {
            setMode(mode == 2 ? 4 : 2);
        } else if (kind == Kind.CHARADES && !words.isEmpty()) {
            category = Math.floorMod(category + 1 + step, words.size() + 1) - 1;
            changed();
        }
    }

    /** Dominoes: two or four seats; three or four people force four. Only in the lobby. */
    public synchronized void setMode(int players) {
        if (phase != Phase.LOBBY || (players != 2 && players != 4)) return;
        if (people.size() > 2) players = 4;
        if (mode != players) {
            mode = players;
            changed();
        }
    }

    /** Adds a person in the lobby. Null when the code is wrong, the name is empty, or the table is full or busy. */
    public synchronized Player join(String roomCode, String rawName) {
        String name = Scoreboard.cleanName(rawName);
        if (!code.equals(roomCode) || name.isEmpty() || phase != Phase.LOBBY || people.size() >= MAX_PEOPLE) {
            return null;
        }
        for (Player p : people) if (p.name.equals(name)) name = name + " ٢";
        Player player = new Player(name, Long.toHexString(random.nextLong()) + Long.toHexString(random.nextLong()),
                false);
        people.add(player);
        if (people.size() > 2) mode = 4;
        changed();
        return player;
    }

    public synchronized Player find(String token) {
        if (token == null || token.isEmpty()) return null;
        for (Player p : people) if (p.token.equals(token)) return p;
        return null;
    }

    private int indexOf(String token) {
        Player p = find(token);
        return p == null ? -1 : people.indexOf(p);
    }

    /** Starts the chosen game. False when too few people have joined (or, for dominoes, more than four). */
    public synchronized boolean start() {
        if (phase != Phase.LOBBY && phase != Phase.MATCH_END) return false;
        if (people.size() < peopleNeeded()) return false;
        switch (kind) {
            case MHEIBES:
                mheibes = new Mheibes(people.size(), MHEIBES_TARGET);
                break;
            case CHARADES: {
                List<String> pool = new ArrayList<>();
                String only = categoryName();
                for (java.util.Map.Entry<String, List<String>> section : words.entrySet()) {
                    if (only.isEmpty() || only.equals(section.getKey())) pool.addAll(section.getValue());
                }
                if (pool.isEmpty()) return false;
                charades = new Charades(people.size(), pool, random);
                break;
            }
            case PROVERBS:
                if (proverbs.size() < ProverbQuiz.OPTIONS) return false;
                quiz = new ProverbQuiz(people.size(), proverbs, random, System.currentTimeMillis());
                break;
            case WHEEL:
                wheelWinner = -1;
                wheelSpinning = false;
                break;
            default:
                if (people.size() > 4) return false;
                seats = new Player[mode];
                for (int i = 0; i < mode; i++) {
                    if (i < people.size()) {
                        seats[i] = people.get(i);
                    } else {
                        seats[i] = new Player(BOT_NAMES[(i - people.size()) % BOT_NAMES.length], "", true);
                    }
                    seats[i].seat = i;
                }
                game = new Domino(mode, 100, random);
                game.deal();
        }
        phase = Phase.PLAYING;
        changed();
        return true;
    }

    /** Back to the lobby with the same people, ready for another game. */
    public synchronized void backToLobby() {
        phase = Phase.LOBBY;
        game = null;
        mheibes = null;
        charades = null;
        quiz = null;
        wheelWinner = -1;
        wheelSpinning = false;
        seats = new Player[0];
        for (Player p : people) p.seat = -1;
        changed();
    }

    /** After the pause that follows a round: deal again, or hide again, or end the match. */
    public synchronized boolean nextRound() {
        if (phase != Phase.ROUND_END) return false;
        if (kind == Kind.MHEIBES) {
            mheibes.next();
            phase = mheibes.stage() == Mheibes.Stage.OVER ? Phase.MATCH_END : Phase.PLAYING;
        } else if (kind == Kind.CHARADES) {
            charades.next();
            phase = charades.stage() == Charades.Stage.OVER ? Phase.MATCH_END : Phase.PLAYING;
        } else if (kind == Kind.PROVERBS) {
            quiz.next(System.currentTimeMillis());
            phase = quiz.stage() == ProverbQuiz.Stage.OVER ? Phase.MATCH_END : Phase.PLAYING;
        } else {
            game.deal();
            phase = Phase.PLAYING;
        }
        changed();
        return true;
    }

    // ---- Dominoes ----------------------------------------------------------------------------------

    public synchronized boolean play(String token, int tileId, int side) {
        Player p = find(token);
        if (p == null || kind != Kind.DOMINO || phase != Phase.PLAYING || !game.play(p.seat, tileId, side)) {
            return false;
        }
        afterMove();
        return true;
    }

    public synchronized boolean draw(String token) {
        Player p = find(token);
        if (p == null || kind != Kind.DOMINO || phase != Phase.PLAYING || !game.draw(p.seat)) return false;
        afterMove();
        return true;
    }

    /** Lets the bot in the seat to move take its turn. False when a person is to move or nothing is being played. */
    public synchronized boolean botStep() {
        if (!botToMove() || !game.botMove(game.turn())) return false;
        afterMove();
        return true;
    }

    public synchronized boolean botToMove() {
        return kind == Kind.DOMINO && phase == Phase.PLAYING && seats[game.turn()].bot;
    }

    private void afterMove() {
        if (game.roundOver()) phase = game.matchOver() ? Phase.MATCH_END : Phase.ROUND_END;
        changed();
    }

    // ---- Mheibes and the wheel ---------------------------------------------------------------------

    /**
     * One move from a phone in Mheibes or on the wheel: {@code hide}, {@code open} or {@code take} with a
     * hand number, or {@code spin}. False when it is not that person's move.
     */
    public synchronized boolean act(String token, String action, int index) {
        return act(token, action, index, System.currentTimeMillis());
    }

    /** As above, at a given time: charades and the quiz run against the clock. */
    public synchronized boolean act(String token, String action, int index, long now) {
        int player = indexOf(token);
        if (player < 0 || phase != Phase.PLAYING || action == null) return false;
        if (kind == Kind.WHEEL) return "spin".equals(action) && spin();
        if (kind == Kind.CHARADES) {
            boolean done = "begin".equals(action) ? charades.begin(player, now)
                    : "got".equals(action) ? charades.got(player, now)
                    : "skip".equals(action) && charades.skip(player, now);
            if (charades.stage() == Charades.Stage.TURN_END) phase = Phase.ROUND_END;
            if (done || phase == Phase.ROUND_END) changed();
            return done;
        }
        if (kind == Kind.PROVERBS) {
            boolean done = "answer".equals(action) && quiz.answer(player, index, now);
            if (quiz.stage() == ProverbQuiz.Stage.REVEAL) phase = Phase.ROUND_END;
            if (done || phase == Phase.ROUND_END) changed();
            return done;
        }
        if (kind != Kind.MHEIBES) return false;
        boolean ok;
        switch (action) {
            case "hide": ok = mheibes.hide(player, index); break;
            case "open": ok = mheibes.open(player, index); break;
            case "take": ok = mheibes.take(player, index); break;
            default: ok = false;
        }
        if (!ok) return false;
        if (mheibes.stage() == Mheibes.Stage.REVEAL) phase = Phase.ROUND_END;
        changed();
        return true;
    }

    /** Lets the clock end a charades turn or a quiz question. The TV calls it several times a second. */
    public synchronized void tick(long now) {
        if (phase != Phase.PLAYING) return;
        boolean ended = (kind == Kind.CHARADES && charades.tick(now)) || (kind == Kind.PROVERBS && quiz.tick(now));
        if (ended) {
            phase = Phase.ROUND_END;
            changed();
        }
    }

    /** Sets the wheel turning towards a name chosen now. The TV calls {@link #wheelLanded} when it stops. */
    public synchronized boolean spin() {
        if (kind != Kind.WHEEL || phase != Phase.PLAYING || wheelSpinning || people.size() < 2) return false;
        wheelWinner = random.nextInt(people.size());
        wheelSpinning = true;
        wheelSpins++;
        changed();
        return true;
    }

    public synchronized void wheelLanded() {
        if (!wheelSpinning) return;
        wheelSpinning = false;
        changed();
    }

    public synchronized void wheelQuestion(int step) {
        if (kind != Kind.WHEEL || wheelSpinning) return;
        wheelQuestion = Math.floorMod(wheelQuestion + step, Wheel.count());
        wheelWinner = -1;
        changed();
    }

    public synchronized int wheelQuestion() {
        return wheelQuestion;
    }

    /** The person the wheel is turning to or has stopped on, as an index into {@link #people()}, or -1. */
    public synchronized int wheelWinner() {
        return wheelWinner;
    }

    public synchronized boolean wheelSpinning() {
        return wheelSpinning;
    }

    /** Grows by one with every spin, so the TV can tell a new spin from a redraw. */
    public synchronized int wheelSpins() {
        return wheelSpins;
    }

    // ---- For the scoreboard ------------------------------------------------------------------------

    public synchronized List<String> peopleNames() {
        List<String> names = new ArrayList<>();
        for (Player p : people) names.add(p.name);
        return names;
    }

    /** The people who won the match just ended: one for dominoes (none if a bot won), a team for Mheibes. */
    public synchronized List<String> matchWinnerNames() {
        List<String> names = new ArrayList<>();
        if (kind == Kind.MHEIBES && mheibes != null && mheibes.winner() >= 0) {
            for (int p : mheibes.team(mheibes.winner())) names.add(people.get(p).name);
        } else if (kind == Kind.CHARADES && charades != null) {
            List<Integer> sides = charades.winners();
            for (int p = 0; p < people.size(); p++) {
                if (sides.contains(charades.sideOf(p))) names.add(people.get(p).name);
            }
        } else if (kind == Kind.PROVERBS && quiz != null) {
            for (int p : quiz.winners()) names.add(people.get(p).name);
        } else if (kind == Kind.DOMINO && game != null && game.matchWinner() >= 0) {
            Player p = seats[game.matchWinner()];
            if (!p.bot) names.add(p.name);
        }
        return names;
    }

    // ---- What a phone sees -------------------------------------------------------------------------

    /** Everything one phone needs to draw its screen, as JSON. Secrets (a hand, the ring) go only to their owner. */
    public synchronized String phoneJson(String token) {
        Player me = find(token);
        StringBuilder j = new StringBuilder("{\"v\":").append(version);
        if (me == null) return j.append(",\"phase\":\"UNKNOWN\"}").toString();
        j.append(",\"phase\":\"").append(phase).append("\",\"game\":\"").append(kind)
                .append("\",\"name\":\"").append(me.name).append("\",\"mode\":").append(mode)
                .append(",\"needed\":").append(peopleNeeded()).append(",\"people\":[");
        for (int i = 0; i < people.size(); i++) {
            if (i > 0) j.append(',');
            j.append('"').append(people.get(i).name).append('"');
        }
        j.append(']');
        if (phase != Phase.LOBBY) {
            if (kind == Kind.DOMINO && game != null && me.seat >= 0) dominoJson(j, me);
            if (kind == Kind.MHEIBES && mheibes != null) mheibesJson(j, people.indexOf(me));
            if (kind == Kind.WHEEL) wheelJson(j);
            if (kind == Kind.CHARADES && charades != null) charadesJson(j, people.indexOf(me));
            if (kind == Kind.PROVERBS && quiz != null) quizJson(j, people.indexOf(me));
        }
        return j.append('}').toString();
    }

    private void dominoJson(StringBuilder j, Player me) {
        int seat = me.seat;
        j.append(",\"seat\":").append(seat).append(",\"turn\":").append(game.turn())
                .append(",\"yourTurn\":").append(phase == Phase.PLAYING && game.turn() == seat)
                .append(",\"mustDraw\":").append(phase == Phase.PLAYING && game.mustDraw(seat))
                .append(",\"left\":").append(game.leftEnd()).append(",\"right\":").append(game.rightEnd())
                .append(",\"boneyard\":").append(game.boneyardSize())
                .append(",\"target\":").append(game.target)
                .append(",\"blocked\":").append(game.blocked())
                .append(",\"roundWinner\":").append(game.roundWinner())
                .append(",\"roundPoints\":").append(game.roundPoints())
                .append(",\"matchWinner\":").append(game.matchWinner())
                .append(",\"hand\":[");
        List<Domino.Tile> hand = game.hand(seat);
        for (int i = 0; i < hand.size(); i++) {
            Domino.Tile t = hand.get(i);
            if (i > 0) j.append(',');
            j.append("{\"id\":").append(t.id()).append(",\"a\":").append(t.a).append(",\"b\":").append(t.b)
                    .append(",\"l\":").append(phase == Phase.PLAYING && game.canPlay(seat, t, Domino.LEFT))
                    .append(",\"r\":").append(phase == Phase.PLAYING && game.canPlay(seat, t, Domino.RIGHT))
                    .append('}');
        }
        j.append("],\"seats\":[");
        for (int i = 0; i < seats.length; i++) {
            if (i > 0) j.append(',');
            j.append("{\"name\":\"").append(seats[i].name).append("\",\"count\":").append(game.hand(i).size())
                    .append(",\"score\":").append(game.score(i)).append(",\"bot\":").append(seats[i].bot)
                    .append('}');
        }
        j.append(']');
    }

    private void mheibesJson(StringBuilder j, int me) {
        Mheibes m = mheibes;
        boolean shown = m.stage() == Mheibes.Stage.REVEAL || m.stage() == Mheibes.Stage.OVER;
        boolean onHidingTeam = m.teamOf(me) == m.hidingTeam();
        // Before the reveal only the leader who hid it and the person holding it know where the ring is.
        boolean iKnow = shown || (onHidingTeam && (me == m.hidingLeader()
                || (m.ringHand() >= 0 && m.handOwner(m.ringHand()) == me)));
        j.append(",\"m\":{\"stage\":\"").append(m.stage()).append("\",\"hiding\":").append(m.hidingTeam())
                .append(",\"myTeam\":").append(m.teamOf(me))
                .append(",\"scores\":[").append(m.score(0)).append(',').append(m.score(1)).append(']')
                .append(",\"target\":").append(m.target).append(",\"round\":").append(m.round())
                .append(",\"hider\":\"").append(people.get(m.hidingLeader()).name)
                .append("\",\"hunter\":\"").append(people.get(m.guessingLeader()).name)
                .append("\",\"iHide\":").append(m.stage() == Mheibes.Stage.HIDING && me == m.hidingLeader())
                .append(",\"iHunt\":").append(m.stage() == Mheibes.Stage.GUESSING && me == m.guessingLeader())
                .append(",\"last\":\"").append(m.last()).append("\",\"lastHand\":").append(m.lastHand())
                .append(",\"winner\":").append(m.winner())
                .append(",\"ring\":").append(iKnow ? m.ringHand() : -1)
                .append(",\"hands\":[");
        for (int h = 0; h < m.hands(); h++) {
            if (h > 0) j.append(',');
            int owner = m.handOwner(h);
            j.append("{\"name\":\"").append(people.get(owner).name).append("\",\"side\":").append(m.handSide(h))
                    .append(",\"open\":").append(m.isOpen(h)).append(",\"mine\":").append(owner == me).append('}');
        }
        j.append("],\"teams\":[");
        for (int t = 0; t < 2; t++) {
            if (t > 0) j.append(',');
            j.append('[');
            int[] members = m.team(t);
            for (int i = 0; i < members.length; i++) {
                if (i > 0) j.append(',');
                j.append('"').append(people.get(members[i]).name).append('"');
            }
            j.append(']');
        }
        j.append("]}");
    }

    private void charadesJson(StringBuilder j, int me) {
        Charades c = charades;
        boolean shown = c.stage() == Charades.Stage.TURN_END || c.stage() == Charades.Stage.OVER;
        boolean actor = me == c.actor();
        j.append(",\"c\":{\"stage\":\"").append(c.stage()).append("\",\"teams\":").append(c.teams)
                .append(",\"turn\":").append(c.turn()).append(",\"turns\":").append(c.totalTurns)
                .append(",\"actor\":\"").append(people.get(c.actor()).name)
                .append("\",\"iAct\":").append(actor && !shown)
                .append(",\"mySide\":").append(c.sideOf(me)).append(",\"side\":").append(c.side())
                .append(",\"ms\":").append(c.millisLeft(System.currentTimeMillis()))
                // Only the actor's phone gets the word while it is being acted.
                .append(",\"word\":\"").append(actor && c.stage() == Charades.Stage.ACTING ? c.word() : "")
                .append("\",\"category\":\"").append(categoryName()).append("\",\"scores\":[");
        for (int i = 0; i < c.sides(); i++) {
            if (i > 0) j.append(',');
            j.append(c.score(i));
        }
        j.append("],\"got\":[");
        for (int i = 0; i < c.gotThisTurn().size(); i++) {
            if (i > 0) j.append(',');
            j.append('"').append(c.gotThisTurn().get(i)).append('"');
        }
        j.append("],\"missed\":[");
        if (shown) {
            for (int i = 0; i < c.skippedThisTurn().size(); i++) {
                if (i > 0) j.append(',');
                j.append('"').append(c.skippedThisTurn().get(i)).append('"');
            }
        }
        j.append("],\"winners\":[");
        List<Integer> winners = c.winners();
        for (int i = 0; i < winners.size(); i++) {
            if (i > 0) j.append(',');
            j.append(winners.get(i));
        }
        j.append("]}");
    }

    private void quizJson(StringBuilder j, int me) {
        ProverbQuiz q = quiz;
        boolean shown = q.stage() != ProverbQuiz.Stage.ASKING;
        j.append(",\"q\":{\"stage\":\"").append(q.stage()).append("\",\"n\":").append(q.number())
                .append(",\"of\":").append(q.questions())
                .append(",\"start\":\"").append(q.proverb().start)
                .append("\",\"ms\":").append(q.millisLeft(System.currentTimeMillis()))
                .append(",\"mine\":").append(q.answerOf(me))
                // The right ending and the meaning reach the phones only after the answers are in.
                .append(",\"right\":").append(shown ? q.rightOption() : -1)
                .append(",\"meaning\":\"").append(shown ? q.proverb().meaning : "")
                .append("\",\"gained\":").append(q.gainedBy(me))
                .append(",\"score\":").append(q.score(me)).append(",\"options\":[");
        String[] options = q.options();
        for (int i = 0; i < options.length; i++) {
            if (i > 0) j.append(',');
            j.append('"').append(options[i]).append('"');
        }
        j.append("],\"winner\":").append(q.winners().contains(me)).append('}');
    }

    private void wheelJson(StringBuilder j) {
        j.append(",\"w\":{\"q\":\"").append(Wheel.question(wheelQuestion, true))
                .append("\",\"spinning\":").append(wheelSpinning)
                .append(",\"winner\":\"").append(wheelWinner >= 0 && !wheelSpinning ? people.get(wheelWinner).name : "")
                .append("\"}");
    }
}
