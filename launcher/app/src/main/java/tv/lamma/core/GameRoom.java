package tv.lamma.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One domino table shared by the TV and the phones: who has joined, who sits where, and the game itself.
 * Every method is synchronized and every change bumps {@link #version()}, which a phone's waiting request
 * and the TV's redraw both watch. Pure Java; the HTTP side lives in tv.lamma.games.
 */
public final class GameRoom {

    public enum Phase { LOBBY, PLAYING, ROUND_END, MATCH_END }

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

    public static final int MAX_PEOPLE = 4;
    private static final String[] BOT_NAMES = {"أبو جاسم", "أم علي", "حجّي"};

    private final Random random;
    private final String code;
    private final List<Player> people = new ArrayList<>();
    private Player[] seats = new Player[0];
    private Domino game;
    private Phase phase = Phase.LOBBY;
    private int mode = 2;
    private long version = 1;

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

    public synchronized int mode() {
        return mode;
    }

    public synchronized Domino game() {
        return game;
    }

    public synchronized List<Player> people() {
        return new ArrayList<>(people);
    }

    /** The player in each seat while a match is on; empty in the lobby. */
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

    /** Two or four seats; three or four people force four. Only in the lobby. */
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
        if (token == null) return null;
        for (Player p : people) if (p.token.equals(token)) return p;
        return null;
    }

    /** Seats the people in the order they joined, fills the rest with bots, and deals. Needs one person. */
    public synchronized boolean start() {
        if (phase != Phase.LOBBY && phase != Phase.MATCH_END) return false;
        if (people.isEmpty()) return false;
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
        phase = Phase.PLAYING;
        changed();
        return true;
    }

    public synchronized boolean play(String token, int tileId, int side) {
        Player p = find(token);
        if (p == null || phase != Phase.PLAYING || !game.play(p.seat, tileId, side)) return false;
        afterMove();
        return true;
    }

    public synchronized boolean draw(String token) {
        Player p = find(token);
        if (p == null || phase != Phase.PLAYING || !game.draw(p.seat)) return false;
        afterMove();
        return true;
    }

    /** Lets the bot in the seat to move take its turn. False when a person is to move or nothing is being played. */
    public synchronized boolean botStep() {
        if (phase != Phase.PLAYING || !seats[game.turn()].bot || !game.botMove(game.turn())) return false;
        afterMove();
        return true;
    }

    public synchronized boolean botToMove() {
        return phase == Phase.PLAYING && seats[game.turn()].bot;
    }

    private void afterMove() {
        if (game.roundOver()) phase = game.matchOver() ? Phase.MATCH_END : Phase.ROUND_END;
        changed();
    }

    public synchronized boolean nextRound() {
        if (phase != Phase.ROUND_END) return false;
        game.deal();
        phase = Phase.PLAYING;
        changed();
        return true;
    }

    /** Back to the lobby with the same people, ready for another match. */
    public synchronized void backToLobby() {
        phase = Phase.LOBBY;
        game = null;
        seats = new Player[0];
        for (Player p : people) p.seat = -1;
        changed();
    }

    /** The names of the people (not bots) at the table, and the winner's name or "" when a bot won. */
    public synchronized List<String> peopleNames() {
        List<String> names = new ArrayList<>();
        for (Player p : people) names.add(p.name);
        return names;
    }

    public synchronized String matchWinnerName() {
        if (game == null || game.matchWinner() < 0) return "";
        Player p = seats[game.matchWinner()];
        return p.bot ? "" : p.name;
    }

    /** Everything one phone needs to draw its screen, as JSON. Only this player's own hand is in it. */
    public synchronized String phoneJson(String token) {
        Player me = find(token);
        StringBuilder j = new StringBuilder("{\"v\":").append(version);
        if (me == null) return j.append(",\"phase\":\"UNKNOWN\"}").toString();
        j.append(",\"phase\":\"").append(phase).append("\",\"name\":\"").append(me.name)
                .append("\",\"mode\":").append(mode).append(",\"people\":[");
        for (int i = 0; i < people.size(); i++) {
            if (i > 0) j.append(',');
            j.append('"').append(people.get(i).name).append('"');
        }
        j.append(']');
        if (game != null && me.seat >= 0) {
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
        return j.append('}').toString();
    }
}
