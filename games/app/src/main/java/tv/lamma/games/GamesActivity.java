package tv.lamma.games;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.WindowManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import tv.lamma.core.Domino;
import tv.lamma.core.GameRoom;
import tv.lamma.core.Scoreboard;

/**
 * Lamma's games on the TV: dominoes, Mheibes and the decision wheel. The game is here; each player's part
 * of it is on their phone, which joins by scanning the QR code in the lobby. This activity owns the room,
 * the phone server (only while it is on screen), the pace of bots and pauses, and the remote: left and
 * right pick the game, OK starts and continues, Back returns to the lobby.
 */
public final class GamesActivity extends Activity {

    private static final long TICK_MILLIS = 200;
    private static final long BOT_THINK_MILLIS = 1400;
    private static final long ROUND_PAUSE_MILLIS = 7000;
    private static final long TOAST_MILLIS = 2600;
    private static final long EXIT_WINDOW_MILLIS = 2500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private GameRoom room;
    private PhoneServer server;
    private DominoTableView view;
    private long seenVersion = -1;
    private int seenPasses;
    private long botDue, roundDue, toastUntil, exitUntil, wheelLandAt;
    private boolean matchRecorded;
    private int seenSpins;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
            handler.postDelayed(this, TICK_MILLIS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        room = new GameRoom(new SecureRandom());
        room.setKind(kindOf(getIntent()));
        try {
            room.setContent(
                    tv.lamma.core.Content.words(new String(asset("lamma/words-ar.txt"), "UTF-8")),
                    tv.lamma.core.Content.proverbs(new String(asset("lamma/proverbs-ar.txt"), "UTF-8")));
        } catch (IOException e) {
            // Without the lists the two word games refuse to start; the others are unaffected.
        }
        view = new DominoTableView(this, Games.arabic(this));
        setContentView(view);
        refreshWeek();
    }

    @Override
    protected void onStart() {
        super.onStart();
        String address = PhoneServer.localAddress();
        String url = null;
        try {
            server = new PhoneServer(room, asset("lamma/phone.html"));
            server.start();
            if (address != null) url = "http://" + address + ":" + PhoneServer.PORT + "/?c=" + room.code();
            // Debug builds only: an emulator sits behind its own network, so a test may name the address
            // phones should use instead (the computer's, with a port it relays to the emulator).
            String testHost = getIntent().getStringExtra("lamma_test_host");
            boolean debuggable = (getApplicationInfo().flags
                    & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            if (debuggable && testHost != null && testHost.matches("[0-9a-zA-Z.:-]{3,60}")) {
                url = "http://" + testHost + "/?c=" + room.code();
            }
            // Debug builds only: pretend it is this day on a UAE TV (lamma_test_date, yyyy-MM-dd), to see an
            // occasion such as Eid Al Etihad before it comes.
            String testDate = getIntent().getStringExtra("lamma_test_date");
            if (debuggable && testDate != null) {
                try {
                    view.setTestDate(java.time.LocalDate.parse(testDate));
                } catch (RuntimeException ignored) {
                    // a malformed test date means the real one
                }
            }
        } catch (IOException e) {
            server = null;
        }
        view.setRoom(room, url);
        handler.post(tick);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(tick);
        if (server != null) server.stop();
        server = null;
    }

    /** The game whose Home tile opened this screen (the tiles are aliases named after the games), or null. */
    private static GameRoom.Kind kindOf(android.content.Intent intent) {
        String name = intent == null || intent.getComponent() == null ? "" : intent.getComponent().getClassName();
        if (name.endsWith(".Mheibes")) return GameRoom.Kind.MHEIBES;
        if (name.endsWith(".Wheel")) return GameRoom.Kind.WHEEL;
        if (name.endsWith(".Domino")) return GameRoom.Kind.DOMINO;
        if (name.endsWith(".Charades")) return GameRoom.Kind.CHARADES;
        if (name.endsWith(".Proverbs")) return GameRoom.Kind.PROVERBS;
        return null;
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // Another game's tile while the lobby is open switches to it; a game in progress is left alone.
        room.setKind(kindOf(intent));
    }

    private byte[] asset(String name) throws IOException {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    /** Runs five times a second: paces the bots, moves on after a round, and redraws when the room changed. */
    private void step() {
        long now = System.currentTimeMillis();
        room.tick(now);
        GameRoom.Phase phase = room.phase();
        // The word games run against a clock, so their screen is redrawn on every tick while they play.
        GameRoom.Kind playing = room.kind();
        if (phase == GameRoom.Phase.PLAYING
                && (playing == GameRoom.Kind.CHARADES || playing == GameRoom.Kind.PROVERBS)) {
            view.invalidate();
        }
        if (phase == GameRoom.Phase.PLAYING && room.botToMove()) {
            if (botDue == 0) {
                botDue = now + BOT_THINK_MILLIS;
            } else if (now >= botDue) {
                botDue = 0;
                room.botStep();
            }
        } else {
            botDue = 0;
        }
        if (phase == GameRoom.Phase.ROUND_END) {
            if (roundDue == 0) {
                roundDue = now + ROUND_PAUSE_MILLIS;
            } else if (now >= roundDue) {
                roundDue = 0;
                room.nextRound();
            }
        } else {
            roundDue = 0;
        }
        if (phase == GameRoom.Phase.MATCH_END && !matchRecorded) {
            matchRecorded = true;
            recordMatch();
        }
        if (toastUntil != 0 && now >= toastUntil) {
            toastUntil = 0;
            view.setToast("");
        }
        if (exitUntil != 0 && now >= exitUntil) {
            exitUntil = 0;
            view.setExitHint(false);
        }
        if (room.wheelSpins() != seenSpins) {
            seenSpins = room.wheelSpins();
            view.spinWheel(room.wheelWinner(), room.people().size());
            wheelLandAt = now + DominoTableView.WHEEL_MILLIS + 150;
        }
        if (wheelLandAt != 0 && now >= wheelLandAt) {
            wheelLandAt = 0;
            room.wheelLanded();
        }
        long version = room.version();
        if (version != seenVersion) {
            seenVersion = version;
            Domino game = room.kind() == GameRoom.Kind.DOMINO ? room.game() : null;
            if (game != null && game.passCount() != seenPasses) {
                seenPasses = game.passCount();
                GameRoom.Player[] seats = room.seats();
                int seat = game.lastPassSeat();
                if (seat >= 0 && seat < seats.length && room.phase() == GameRoom.Phase.PLAYING) {
                    view.setToast(Games.arabic(this) ? seats[seat].name + " ما عنده حجر، راح دوره"
                            : seats[seat].name + " has no bone and passes");
                    toastUntil = now + TOAST_MILLIS;
                }
            }
            view.invalidate();
        }
    }

    private long today() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone == null ? ZoneId.systemDefault() : zone).toEpochDay();
    }

    private void recordMatch() {
        SharedPreferences prefs = Games.prefs(this);
        String stored = Scoreboard.add(prefs.getString(Games.SCORES_KEY, ""), today(), room.matchWinnerNames(),
                room.peopleNames());
        prefs.edit().putString(Games.SCORES_KEY, stored).apply();
        refreshWeek();
    }

    private void refreshWeek() {
        List<Scoreboard.Row> week = Scoreboard.week(Games.prefs(this).getString(Games.SCORES_KEY, ""), today());
        view.setWeek(week, Scoreboard.teaMaker(week));
    }

    private void say(String arabic, String english) {
        view.setToast(Games.arabic(this) ? arabic : english);
        toastUntil = System.currentTimeMillis() + TOAST_MILLIS;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        GameRoom.Phase phase = room.phase();
        GameRoom.Kind kind = room.kind();
        boolean wheel = kind == GameRoom.Kind.WHEEL && phase == GameRoom.Phase.PLAYING;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (phase == GameRoom.Phase.LOBBY) {
                    if (room.start()) {
                        matchRecorded = false;
                        seenPasses = 0;
                    } else if (room.people().size() >= room.peopleNeeded()
                            && (kind == GameRoom.Kind.CHARADES || kind == GameRoom.Kind.PROVERBS)) {
                        say("قائمة الكلمات ما انقرت. أعد تثبيت لمّة", "The word list could not be read");
                    } else if (kind == GameRoom.Kind.DOMINO && room.people().size() > 4) {
                        say("الدومينو لأربعة بالأكثر. اختاروا المحيبس", "Dominoes seats four. Try Mheibes");
                    } else {
                        say("امسحوا الرمز بالموبايل وادخلوا أول", "Scan the code with a phone and join first");
                    }
                } else if (wheel) {
                    room.spin();
                } else if (phase == GameRoom.Phase.ROUND_END) {
                    room.nextRound();
                } else if (phase == GameRoom.Phase.MATCH_END) {
                    room.backToLobby();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                // The arrows are drawn left and right of the game's name; in Arabic "next" is to the left.
                if (phase == GameRoom.Phase.LOBBY) {
                    boolean forward = (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) != Games.arabic(this);
                    room.cycleKind(forward ? 1 : -1);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (phase == GameRoom.Phase.LOBBY) {
                    room.option(keyCode == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
                } else if (wheel) {
                    room.wheelQuestion(keyCode == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (phase == GameRoom.Phase.LOBBY) {
                    finish();
                } else if (wheel || phase == GameRoom.Phase.MATCH_END || System.currentTimeMillis() < exitUntil) {
                    // Out of a game means back to the lobby, with everyone still in the room.
                    exitUntil = 0;
                    view.setExitHint(false);
                    room.backToLobby();
                } else {
                    exitUntil = System.currentTimeMillis() + EXIT_WINDOW_MILLIS;
                    view.setExitHint(true);
                }
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }
}
