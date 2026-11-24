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

import tv.lamma.Lamma;
import tv.lamma.core.Domino;
import tv.lamma.core.GameRoom;
import tv.lamma.core.Scoreboard;

/**
 * Lamma Dominoes on the TV. The table is here; each player's bones are on their phone, which joins by
 * scanning the QR code in the lobby. This activity owns the room, the phone server (only while it is on
 * screen), the bots' pace and the remote: OK starts and continues, left and right pick two or four seats.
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
    private long botDue, roundDue, toastUntil, exitUntil;
    private boolean matchRecorded;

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
        view = new DominoTableView(this, Lamma.arabic(this));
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
        GameRoom.Phase phase = room.phase();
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
        long version = room.version();
        if (version != seenVersion) {
            seenVersion = version;
            Domino game = room.game();
            if (game != null && game.passCount() != seenPasses) {
                seenPasses = game.passCount();
                GameRoom.Player[] seats = room.seats();
                int seat = game.lastPassSeat();
                if (seat >= 0 && seat < seats.length && room.phase() == GameRoom.Phase.PLAYING) {
                    view.setToast(Lamma.arabic(this) ? seats[seat].name + " ما عنده حجر، راح دوره"
                            : seats[seat].name + " has no bone and passes");
                    toastUntil = now + TOAST_MILLIS;
                }
            }
            view.invalidate();
        }
    }

    private long today() {
        ZoneId zone = Lamma.zone(Lamma.country(this));
        return LocalDate.now(zone == null ? ZoneId.systemDefault() : zone).toEpochDay();
    }

    private void recordMatch() {
        SharedPreferences prefs = Lamma.prefs(this);
        String stored = Scoreboard.add(prefs.getString(Lamma.SCORES_KEY, ""), today(), room.matchWinnerName(),
                room.peopleNames());
        prefs.edit().putString(Lamma.SCORES_KEY, stored).apply();
        refreshWeek();
    }

    private void refreshWeek() {
        List<Scoreboard.Row> week = Scoreboard.week(Lamma.prefs(this).getString(Lamma.SCORES_KEY, ""), today());
        view.setWeek(week, Scoreboard.teaMaker(week));
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        GameRoom.Phase phase = room.phase();
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (phase == GameRoom.Phase.LOBBY) {
                    if (room.start()) {
                        matchRecorded = false;
                        seenPasses = 0;
                    }
                } else if (phase == GameRoom.Phase.ROUND_END) {
                    room.nextRound();
                } else if (phase == GameRoom.Phase.MATCH_END) {
                    room.backToLobby();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (phase == GameRoom.Phase.LOBBY) room.setMode(room.mode() == 2 ? 4 : 2);
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (phase == GameRoom.Phase.LOBBY || System.currentTimeMillis() < exitUntil) {
                    finish();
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
