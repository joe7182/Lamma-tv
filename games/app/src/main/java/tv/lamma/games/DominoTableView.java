package tv.lamma.games;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import tv.lamma.core.Domino;
import tv.lamma.core.GameRoom;
import tv.lamma.core.Scoreboard;

/**
 * Everything the TV shows for a game, drawn by hand so it is sharp on any screen: the lobby with its QR
 * code and the family's weekly table, then the felt, the chain of bones, each seat and the score.
 * It only reads the room; GamesActivity owns the keys and the clock.
 */
final class DominoTableView extends View {

    private static final int WOOD = 0xFF2B1A12, WOOD_LIGHT = 0xFF4A2D1C, FELT = 0xFF0F3B3A, FELT_LIGHT = 0xFF1A5653;
    private static final int IVORY = 0xFFF6EFDC, IVORY_EDGE = 0xFFB9AD8F, INK = 0xFF1C1A17;
    private static final int GOLD = 0xFFE9B949, TEAL = 0xFF48C6D9, MUTED = 0xFFA9C4C0;
    /** Which of a half's nine cells carry a pip, for zero to six. */
    private static final int[][] PIPS = {{}, {4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final boolean ar;
    private GameRoom room;
    private String url = "";
    private BitMatrix qr;
    private List<Scoreboard.Row> week;
    private String teaMaker;
    private String toast = "";
    private boolean exitHint;
    private final PartyPainter party;
    private final WordGamesPainter wordGames;
    /** The wheel's rotation: where it started, where it will stop, and when the spin began (0: at rest). */
    private float wheelFrom, wheelTo, wheelAngle;
    private long wheelStart;
    static final long WHEEL_MILLIS = 5200;

    DominoTableView(Context context, boolean arabic) {
        super(context);
        this.ar = arabic;
        text.setColor(Color.WHITE);
        party = new PartyPainter(context, arabic);
        wordGames = new WordGamesPainter(context, arabic);
    }

    /** Sets the wheel turning: five full turns and on to the chosen name, slowing as it goes. */
    void spinWheel(int winner, int names) {
        wheelFrom = wheelAngle % 360;
        float target = PartyPainter.landingAngle(winner, names);
        float delta = ((target - wheelFrom) % 360 + 360) % 360;
        wheelTo = wheelFrom + 360 * 5 + delta;
        wheelStart = android.os.SystemClock.uptimeMillis();
        invalidate();
    }

    void setRoom(GameRoom room, String url) {
        this.room = room;
        this.url = url == null ? "" : url;
        qr = null;
        if (url != null) {
            try {
                Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
                hints.put(EncodeHintType.MARGIN, 2);
                qr = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0, hints);
            } catch (Exception e) {
                qr = null;
            }
        }
        invalidate();
    }

    void setWeek(List<Scoreboard.Row> week, String teaMaker) {
        this.week = week;
        this.teaMaker = teaMaker;
        invalidate();
    }

    void setToast(String toast) {
        this.toast = toast == null ? "" : toast;
        invalidate();
    }

    /** Debug builds only: a day to pretend it is, on a UAE TV (lamma_test_date). Null: the real day and zone. */
    private java.time.LocalDate testDate;

    void setTestDate(java.time.LocalDate date) {
        testDate = date;
        invalidate();
    }

    void setExitHint(boolean on) {
        exitHint = on;
        invalidate();
    }

    private String t(String arabic, String english) {
        return ar ? arabic : english;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float s = h / 1080f;
        // Wooden rail, then the felt with a soft light in the middle.
        c.drawColor(WOOD);
        paint.setShader(null);
        paint.setColor(WOOD_LIGHT);
        rect.set(14 * s, 14 * s, w - 14 * s, h - 14 * s);
        c.drawRoundRect(rect, 44 * s, 44 * s, paint);
        paint.setShader(new RadialGradient(w / 2, h / 2, w * 0.62f, FELT_LIGHT, FELT, Shader.TileMode.CLAMP));
        rect.set(40 * s, 40 * s, w - 40 * s, h - 40 * s);
        c.drawRoundRect(rect, 30 * s, 30 * s, paint);
        paint.setShader(null);
        if (room == null) return;

        GameRoom.Phase phase = room.phase();
        if (phase == GameRoom.Phase.LOBBY) {
            drawLobby(c, w, h, s);
        } else if (room.kind() == GameRoom.Kind.MHEIBES) {
            party.drawMheibes(c, w, h, s, room, teaMaker);
        } else if (room.kind() == GameRoom.Kind.CHARADES) {
            wordGames.drawCharades(c, w, h, s, room, teaMaker, System.currentTimeMillis());
        } else if (room.kind() == GameRoom.Kind.PROVERBS) {
            wordGames.drawQuiz(c, w, h, s, room, teaMaker, System.currentTimeMillis());
        } else if (room.kind() == GameRoom.Kind.WHEEL) {
            if (wheelStart != 0) {
                float f = Math.min(1f, (android.os.SystemClock.uptimeMillis() - wheelStart) / (float) WHEEL_MILLIS);
                float eased = 1 - (1 - f) * (1 - f) * (1 - f);
                wheelAngle = wheelFrom + (wheelTo - wheelFrom) * eased;
                if (f >= 1) wheelStart = 0; else postInvalidateOnAnimation();
            }
            party.drawWheel(c, w, h, s, room, wheelAngle);
        } else {
            drawTable(c, w, h, s, phase);
        }
        if (!toast.isEmpty()) pill(c, toast, w / 2, h - 262 * s, 34 * s, 0xE6000000, Color.WHITE);
        if (exitHint) {
            pill(c, t("اضغط «رجوع» مرة ثانية للرجوع إلى قائمة الألعاب", "Press Back again to return to the games"),
                    w / 2, 110 * s, 30 * s, 0xE6000000, Color.WHITE);
        }
    }

    // ---- Lobby -------------------------------------------------------------------------------------

    private void drawLobby(Canvas c, float w, float h, float s) {
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(Color.WHITE);
        text.setTextSize(76 * s);
        c.drawText(t("ألعاب لمّة", "Lamma Games"), w / 2, 150 * s, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        text.setTextSize(34 * s);
        java.time.LocalDate today = testDate != null ? testDate : java.time.LocalDate.now();
        String zone = testDate != null ? tv.lamma.core.NationalDay.UAE_ZONE : java.time.ZoneId.systemDefault().getId();
        if (tv.lamma.core.NationalDay.uae(today, zone)) {
            // Eid Al Etihad on a UAE TV: a gold greeting with the flag at the end of the line.
            int n = tv.lamma.core.NationalDay.number(today.getYear());
            String line = t("عيد الاتحاد الـ" + n + " سعيد يا أهل الإمارات", "Happy " + n + "th Eid Al Etihad, UAE");
            text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
            text.setColor(GOLD);
            float tw = text.measureText(line), fh = 30 * s, fw = fh * 2, gap = 18 * s;
            float cx = w / 2 + (ar ? (fw + gap) / 2 : -(fw + gap) / 2);
            c.drawText(line, cx, 210 * s, text);
            float fx = ar ? cx - tw / 2 - gap - fw : cx + tw / 2 + gap;
            paintUaeFlag(c, fx, 210 * s - fh * 0.85f, fw, fh);
        } else {
            text.setColor(MUTED);
            c.drawText(t("اللعبة على التلفزيون، وموبايلك بيدك", "The game is on the TV, your phone is in your hand"),
                    w / 2, 210 * s, text);
        }
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));

        // Three columns; in Arabic the QR sits on the right, where reading starts.
        float colW = (w - 200 * s) / 3f;
        float x0 = 100 * s;
        float qrX = ar ? x0 + 2 * colW : x0, scoreX = ar ? x0 : x0 + 2 * colW, midX = x0 + colW;
        float top = 270 * s;

        // The QR card.
        float side = Math.min(colW - 80 * s, 520 * s);
        float qx = qrX + (colW - side) / 2;
        paint.setColor(Color.WHITE);
        rect.set(qx, top, qx + side, top + side);
        c.drawRoundRect(rect, 26 * s, 26 * s, paint);
        if (qr != null) {
            int n = qr.getWidth();
            float cell = (side - 28 * s) / n, ox = qx + 14 * s, oy = top + 14 * s;
            paint.setColor(Color.BLACK);
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    // Half a pixel of overlap keeps hairlines from showing between modules.
                    if (qr.get(x, y)) c.drawRect(ox + x * cell, oy + y * cell, ox + (x + 1) * cell + 0.5f,
                            oy + (y + 1) * cell + 0.5f, paint);
                }
            }
        }
        text.setColor(Color.WHITE);
        text.setTextSize(32 * s);
        c.drawText(t("١. امسح الرمز بكاميرا الموبايل", "1. Scan with your phone camera"), qrX + colW / 2,
                top + side + 62 * s, text);
        text.setColor(MUTED);
        text.setTextSize(26 * s);
        c.drawText(url.isEmpty() ? t("التلفزيون غير متصل بالشبكة", "The TV is not on a network") : url,
                qrX + colW / 2, top + side + 106 * s, text);
        c.drawText(t("الموبايل والتلفزيون على نفس شبكة Wi‑Fi", "Phone and TV on the same Wi-Fi"), qrX + colW / 2,
                top + side + 146 * s, text);

        // Which game, and who is in.
        GameRoom.Kind kind = room.kind();
        List<GameRoom.Player> people = room.people();
        float mx = midX + colW / 2;
        text.setColor(Color.WHITE);
        text.setTextSize(34 * s);
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        c.drawText(t("٢. اختر اللعبة", "2. Pick the game"), mx, top + 40 * s, text);
        String name, about;
        switch (kind) {
            case MHEIBES:
                name = t("محيبس", "Mheibes");
                about = t("فريقان، ومحبس مخبّى بقبضة واحد منهم", "Two teams and a ring hidden in one fist");
                break;
            case WHEEL:
                name = t("دولاب القرار", "The decision wheel");
                about = t("منو يسوّي الچاي؟ الدولاب يقرر", "Who makes the tea? The wheel decides");
                break;
            case CHARADES:
                name = t("بدون كلام", "Without a word");
                about = t("مثّل الكلمة وخلّهم يخمّنون · دقيقة لكل دور", "Act the word, let them guess · a minute a turn");
                break;
            case PROVERBS:
                name = t("كمّل المثل", "Finish the proverb");
                about = t("أمثال عراقية وعربية · عشرة أمثال", "Iraqi and Arabic proverbs · ten a match");
                break;
            default:
                name = t("دومينو", "Dominoes");
                about = t("أحجارك على موبايلك · إلى 100 نقطة", "Your bones on your phone · to 100 points");
        }
        paint.setColor(0x66000000);
        rect.set(midX + 30 * s, top + 66 * s, midX + colW - 30 * s, top + 206 * s);
        c.drawRoundRect(rect, 24 * s, 24 * s, paint);
        text.setColor(GOLD);
        text.setTextSize(52 * s);
        c.drawText("◄   " + name + "   ►", mx, top + 132 * s, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        text.setColor(MUTED);
        text.setTextSize(25 * s);
        c.drawText(about, mx, top + 180 * s, text);

        float listTop = top + 236 * s;
        int mode = room.mode();
        if (kind == GameRoom.Kind.DOMINO) {
            for (int i = 0; i < mode; i++) {
                float y = listTop + i * 66 * s;
                boolean person = i < people.size();
                paint.setColor(person ? 0x66000000 : 0x33000000);
                rect.set(midX + 50 * s, y, midX + colW - 50 * s, y + 56 * s);
                c.drawRoundRect(rect, 16 * s, 16 * s, paint);
                text.setColor(person ? Color.WHITE : MUTED);
                text.setTextSize(28 * s);
                c.drawText(person ? people.get(i).name : t("مقعد فارغ · يلعبه التلفزيون", "Empty seat · the TV plays it"),
                        mx, y + 38 * s, text);
            }
            text.setColor(MUTED);
            text.setTextSize(26 * s);
            c.drawText("▲ ▼  " + (mode == 2 ? t("لاعبان", "Two players") : t("أربعة لاعبين", "Four players")),
                    mx, listTop + 4 * 66 * s + 26 * s, text);
        } else {
            text.setColor(MUTED);
            text.setTextSize(26 * s);
            c.drawText(people.isEmpty() ? t("بعد ما أحد دخل", "Nobody has joined yet")
                    : t("بالقعدة: " + people.size(), people.size() + " in the room"), mx, listTop + 26 * s, text);
            // Names in two columns, up to ten of them.
            for (int i = 0; i < people.size() && i < 10; i++) {
                float x = midX + colW * ((i % 2 == 0) == ar ? 0.72f : 0.28f);
                float y = listTop + 76 * s + (i / 2) * 46 * s;
                // Team games colour the names by team; charades has teams from four people up.
                boolean inTeams = kind == GameRoom.Kind.MHEIBES
                        || (kind == GameRoom.Kind.CHARADES && people.size() >= 4);
                boolean gold = inTeams && i % 2 == 0;
                text.setColor(!inTeams ? Color.WHITE : gold ? GOLD : TEAL);
                text.setTextSize(30 * s);
                c.drawText(people.get(i).name, x, y, text);
            }
            if (people.size() > 10) {
                text.setColor(MUTED);
                c.drawText("+" + (people.size() - 10), mx, listTop + 76 * s + 5 * 46 * s, text);
            }
            if (kind == GameRoom.Kind.CHARADES) {
                String section = room.categoryName();
                text.setColor(GOLD);
                text.setTextSize(28 * s);
                c.drawText("▲ ▼  " + t("القسم: ", "Section: ")
                                + (section.isEmpty() ? t("الكل", "all of them") : section), mx,
                        top + 520 * s, text);
            }
        }
        int needed = room.peopleNeeded();
        boolean tooMany = kind == GameRoom.Kind.DOMINO && people.size() > 4;
        boolean ready = people.size() >= needed && !tooMany;
        String startLabel = ready ? t("٣. اضغط OK بالريموت للبدء", "3. Press OK on the remote to start")
                : tooMany ? t("الدومينو لأربعة بالأكثر", "Dominoes seats four at most")
                : needed == 1 ? t("بانتظار أول لاعب…", "Waiting for the first player…")
                : t("تحتاج لاعبَين على الأقل", "Needs at least two people");
        pill(c, startLabel, mx, top + 590 * s, 32 * s, ready ? GOLD : 0x55000000, ready ? 0xFF2A1F05 : MUTED);

        drawWeek(c, scoreX, top, colW, s);
    }

    /**
     * The UAE flag, drawn (many TVs have no colour emoji font): a red band at the hoist, a quarter of the
     * width, then green, white and black stripes, with a thin light edge so the black shows on the felt.
     */
    private void paintUaeFlag(Canvas c, float left, float top, float fw, float fh) {
        float r = fh * 0.08f, band = fw / 4f, stripe = fh / 3f;
        int save = c.save();
        android.graphics.Path clip = new android.graphics.Path();
        rect.set(left, top, left + fw, top + fh);
        clip.addRoundRect(rect, r, r, android.graphics.Path.Direction.CW);
        c.clipPath(clip);
        paint.setShader(null);
        paint.setColor(0xFF009739);
        c.drawRect(left + band, top, left + fw, top + stripe, paint);
        paint.setColor(Color.WHITE);
        c.drawRect(left + band, top + stripe, left + fw, top + 2 * stripe, paint);
        paint.setColor(Color.BLACK);
        c.drawRect(left + band, top + 2 * stripe, left + fw, top + fh, paint);
        paint.setColor(0xFFEF3340);
        c.drawRect(left, top, left + band, top + fh, paint);
        c.restoreToCount(save);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, fh * 0.05f));
        paint.setColor(0x80FFFFFF);
        c.drawRoundRect(rect, r, r, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** The weekly table and who makes the tea. */
    private void drawWeek(Canvas c, float x, float top, float colW, float s) {
        paint.setColor(0x55000000);
        rect.set(x + 30 * s, top, x + colW - 30 * s, top + 560 * s);
        c.drawRoundRect(rect, 26 * s, 26 * s, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(GOLD);
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        text.setTextSize(44 * s);
        c.drawText(t("منو عليه الچاي؟", "Who makes the tea?"), x + colW / 2, top + 70 * s, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        text.setColor(MUTED);
        text.setTextSize(24 * s);
        c.drawText(t("نتائج هذا الأسبوع، من السبت", "This week, since Saturday"), x + colW / 2, top + 110 * s, text);
        if (week == null || week.isEmpty()) {
            text.setTextSize(30 * s);
            c.drawText(t("بعد ما أحد لعب هالأسبوع", "Nobody has played this week"), x + colW / 2, top + 240 * s, text);
            c.drawText(t("أول مباراة تفتح الجدول", "The first match opens the table"), x + colW / 2, top + 286 * s, text);
            return;
        }
        float left = x + 70 * s, right = x + colW - 70 * s;
        int rows = teaMaker != null ? 5 : 6;
        String teaList = teaMaker == null ? "" : " و " + teaMaker + " و ";
        for (int i = 0; i < week.size() && i < rows; i++) {
            Scoreboard.Row row = week.get(i);
            float y = top + 176 * s + i * 56 * s;
            boolean tea = teaList.contains(" و " + row.name + " و ");
            text.setColor(tea ? GOLD : Color.WHITE);
            text.setTextSize(32 * s);
            text.setTextAlign(ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText((i == 0 && row.wins > 0 ? "🏆 " : "") + row.name + (tea ? "  ☕" : ""), ar ? right : left, y, text);
            text.setTextAlign(ar ? Paint.Align.LEFT : Paint.Align.RIGHT);
            c.drawText(row.wins + " / " + row.played, ar ? left : right, y, text);
        }
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(MUTED);
        text.setTextSize(22 * s);
        c.drawText(t("فوز / مباريات", "wins / matches"), x + colW / 2, top + 176 * s + rows * 56 * s - 18 * s, text);
        if (teaMaker != null) {
            pill(c, t("الچاي على " + teaMaker + " ☕", "Tea is on " + teaMaker + " ☕"), x + colW / 2, top + 512 * s, 32 * s,
                    GOLD, 0xFF2A1F05);
        }
    }

    // ---- The table ---------------------------------------------------------------------------------

    private void drawTable(Canvas c, float w, float h, float s, GameRoom.Phase phase) {
        Domino g = room.game();
        GameRoom.Player[] seats = room.seats();
        if (g == null || seats.length == 0) return;
        int n = seats.length;
        boolean playing = phase == GameRoom.Phase.PLAYING;

        // Seats go anticlockwise from the bottom: bottom, right, top, left. Two players face each other.
        for (int i = 0; i < n; i++) {
            int place = n == 2 ? i * 2 : i;
            float cx, cy;
            switch (place) {
                case 0: cx = w / 2; cy = h - 120 * s; break;
                case 1: cx = w - 210 * s; cy = h / 2; break;
                case 2: cx = w / 2; cy = 120 * s; break;
                default: cx = 210 * s; cy = h / 2; break;
            }
            drawSeat(c, cx, cy, s, seats[i], g.hand(i).size(), g.score(i), playing && g.turn() == i,
                    place == 1 || place == 3);
        }

        // The chain, in the space the seats leave free.
        float areaL = (n == 4 ? 440 : 130) * s, areaR = w - areaL;
        float areaT = 235 * s, areaB = h - 235 * s;
        drawChain(c, g.chain(), areaL, areaT, areaR, areaB, s);

        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        if (g.chain().isEmpty() && playing) {
            text.setColor(MUTED);
            text.setTextSize(40 * s);
            c.drawText(t("يفتح اللعب: " + seats[g.turn()].name, seats[g.turn()].name + " opens"), w / 2, h / 2, text);
        }
        // Round number, target, and the boneyard when there is one.
        text.setColor(MUTED);
        text.setTextSize(26 * s);
        text.setTextAlign(ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
        float cornerX = ar ? w - 80 * s : 80 * s;
        c.drawText(t("الجولة " + g.round() + " · إلى " + g.target, "Round " + g.round() + " · to " + g.target),
                cornerX, 96 * s, text);
        if (n == 2) {
            c.drawText(t("المخزن: " + g.boneyardSize(), "Boneyard: " + g.boneyardSize()), cornerX, 134 * s, text);
        }
        text.setTextAlign(Paint.Align.CENTER);

        if (phase == GameRoom.Phase.ROUND_END || phase == GameRoom.Phase.MATCH_END) {
            drawResult(c, w, h, s, g, seats, phase == GameRoom.Phase.MATCH_END);
        }
    }

    private void drawSeat(Canvas c, float cx, float cy, float s, GameRoom.Player p, int bones, int score,
                          boolean turn, boolean side) {
        float bw = 330 * s, bh = 150 * s;
        rect.set(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(turn ? 0xAA000000 : 0x66000000);
        c.drawRoundRect(rect, 24 * s, 24 * s, paint);
        if (turn) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6 * s);
            paint.setColor(GOLD);
            c.drawRoundRect(rect, 24 * s, 24 * s, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        text.setColor(turn ? GOLD : Color.WHITE);
        text.setTextSize(34 * s);
        c.drawText(p.name, cx, cy - 28 * s, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        text.setColor(Color.WHITE);
        text.setTextSize(28 * s);
        c.drawText(t(score + " نقطة", score + " pts"), cx, cy + 12 * s, text);
        // The bones still in hand, face down.
        float tw = 22 * s, th = 34 * s, gap = 6 * s;
        int shown = Math.min(bones, 12);
        float x = cx - (shown * (tw + gap) - gap) / 2;
        for (int i = 0; i < shown; i++) {
            paint.setColor(IVORY);
            rect.set(x, cy + 26 * s, x + tw, cy + 26 * s + th);
            c.drawRoundRect(rect, 5 * s, 5 * s, paint);
            x += tw + gap;
        }
        if (bones > shown) {
            text.setTextSize(22 * s);
            text.setTextAlign(Paint.Align.LEFT);
            c.drawText("+" + (bones - shown), x + 2 * s, cy + 52 * s, text);
            text.setTextAlign(Paint.Align.CENTER);
        }
    }

    /**
     * Lays the chain out as a snake: left to right along a row, then back along the next. The bone size is
     * the largest that lets the whole chain fit the area, so a long game shrinks rather than runs off.
     */
    private void drawChain(Canvas c, List<Domino.Tile> chain, float l, float t, float r, float b, float s) {
        if (chain.isEmpty()) return;
        float u = 74 * s;
        float gap;
        int rows;
        while (true) {
            gap = u * 0.10f;
            rows = rowsNeeded(chain, r - l, u, gap);
            if (rows * u * 2.3f <= b - t || u < 24 * s) break;
            u -= 2 * s;
        }
        float rowH = u * 2.3f;
        float y0 = (t + b) / 2 - (rows - 1) * rowH / 2;
        int i = 0, row = 0;
        // Where the previous row stopped: the next one starts right under it, so the snake reads as one line.
        float turnX = 0;
        while (i < chain.size()) {
            // Measure this row.
            float used = 0;
            int end = i;
            while (end < chain.size()) {
                float len = (chain.get(end).isDouble() ? u : 2 * u) + gap;
                if (used + len - gap > r - l && end > i) break;
                used += len;
                end++;
            }
            used -= gap;
            boolean forward = row % 2 == 0;
            float x = row == 0 ? (l + r) / 2 - used / 2 : turnX;
            float cy = y0 + row * rowH;
            for (int k = i; k < end; k++) {
                Domino.Tile tile = chain.get(k);
                float len = tile.isDouble() ? u : 2 * u;
                float cx = forward ? x + len / 2 : x - len / 2;
                boolean horizontal = !tile.isDouble();
                // On a row that runs right to left the bone's left pip is drawn on the right.
                int first = forward ? tile.a : tile.b, second = forward ? tile.b : tile.a;
                drawBone(c, cx, cy, u, horizontal, first, second);
                if (k == 0) ring(c, cx, cy, u, horizontal, forward, GOLD, s);
                if (k == chain.size() - 1) ring(c, cx, cy, u, horizontal, !forward, TEAL, s);
                x += forward ? len + gap : -(len + gap);
            }
            turnX = forward ? x - gap : x + gap;
            i = end;
            row++;
        }
    }

    private static int rowsNeeded(List<Domino.Tile> chain, float width, float u, float gap) {
        int rows = 1;
        float used = 0;
        for (Domino.Tile tile : chain) {
            float len = (tile.isDouble() ? u : 2 * u) + gap;
            if (used + len - gap > width && used > 0) {
                rows++;
                used = 0;
            }
            used += len;
        }
        return rows;
    }

    /** One bone centred on (cx, cy): lying down, or standing when {@code horizontal} is false. */
    private void drawBone(Canvas c, float cx, float cy, float u, boolean horizontal, int first, int second) {
        float hw = horizontal ? u : u / 2, hh = horizontal ? u / 2 : u;
        float inset = u * 0.03f, radius = u * 0.14f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x55000000);
        rect.set(cx - hw + inset, cy - hh + inset + u * 0.07f, cx + hw - inset, cy + hh - inset + u * 0.07f);
        c.drawRoundRect(rect, radius, radius, paint);
        paint.setColor(IVORY);
        rect.set(cx - hw + inset, cy - hh + inset, cx + hw - inset, cy + hh - inset);
        c.drawRoundRect(rect, radius, radius, paint);
        paint.setColor(IVORY_EDGE);
        paint.setStrokeWidth(u * 0.035f);
        if (horizontal) {
            c.drawLine(cx, cy - hh * 0.72f, cx, cy + hh * 0.72f, paint);
            drawPips(c, cx - u / 2, cy, u, first);
            drawPips(c, cx + u / 2, cy, u, second);
        } else {
            c.drawLine(cx - hw * 0.72f, cy, cx + hw * 0.72f, cy, paint);
            drawPips(c, cx, cy - u / 2, u, first);
            drawPips(c, cx, cy + u / 2, u, second);
        }
    }

    private void drawPips(Canvas c, float cx, float cy, float u, int count) {
        paint.setColor(INK);
        float step = u * 0.27f, radius = u * 0.085f;
        for (int cell : PIPS[count]) {
            c.drawCircle(cx + (cell % 3 - 1) * step, cy + (cell / 3 - 1) * step, radius, paint);
        }
    }

    /** A coloured frame round the open half of an end bone, the colour the phones name the end by. */
    private void ring(Canvas c, float cx, float cy, float u, boolean horizontal, boolean leftHalf, int colour, float s) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(4 * s, u * 0.08f));
        paint.setColor(colour);
        if (horizontal) {
            float x = leftHalf ? cx - u : cx;
            rect.set(x, cy - u / 2, x + u, cy + u / 2);
        } else {
            // A standing double is open across its whole length; frame all of it, a little wider per colour.
            float grow = colour == GOLD ? 0 : u * 0.10f;
            rect.set(cx - u / 2 - grow, cy - u - grow, cx + u / 2 + grow, cy + u + grow);
        }
        c.drawRoundRect(rect, u * 0.16f, u * 0.16f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawResult(Canvas c, float w, float h, float s, Domino g, GameRoom.Player[] seats, boolean match) {
        paint.setColor(0xF2000000);
        float bw = 980 * s, bh = match ? 560 * s : 380 * s;
        rect.set(w / 2 - bw / 2, h / 2 - bh / 2, w / 2 + bw / 2, h / 2 + bh / 2);
        c.drawRoundRect(rect, 36 * s, 36 * s, paint);
        float y = h / 2 - bh / 2;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        text.setColor(GOLD);
        text.setTextSize(64 * s);
        int winner = match ? g.matchWinner() : g.roundWinner();
        String title;
        if (winner < 0) {
            title = t("تعادل، الطاولة انسدّت", "A tie, the table is blocked");
        } else if (match) {
            title = t("🏆 فاز " + seats[winner].name + " بالمباراة", "🏆 " + seats[winner].name + " wins the match");
        } else {
            title = t("الجولة لـ " + seats[winner].name, seats[winner].name + " takes the round");
        }
        c.drawText(title, w / 2, y + 110 * s, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
        text.setColor(Color.WHITE);
        text.setTextSize(36 * s);
        String detail = winner < 0 ? t("ما أحد أخذ نقاط", "Nobody scores")
                : t("+" + g.roundPoints() + " نقطة" + (g.blocked() ? " · الطاولة انسدّت" : ""),
                "+" + g.roundPoints() + " points" + (g.blocked() ? " · blocked" : ""));
        c.drawText(detail, w / 2, y + 170 * s, text);
        StringBuilder scores = new StringBuilder();
        for (int i = 0; i < seats.length; i++) {
            if (i > 0) scores.append("   ·   ");
            scores.append(seats[i].name).append(' ').append(g.score(i));
        }
        text.setColor(MUTED);
        text.setTextSize(32 * s);
        c.drawText(scores.toString(), w / 2, y + 232 * s, text);
        if (match) {
            text.setColor(Color.WHITE);
            text.setTextSize(46 * s);
            text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
            c.drawText(teaMaker != null ? t("الچاي على " + teaMaker + " ☕", "Tea is on " + teaMaker + " ☕")
                    : t("منو عليه الچاي؟ العبوا بعد حتى يبيّن", "Who makes the tea? Play more to find out"),
                    w / 2, y + 340 * s, text);
            text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
            pill(c, t("اضغط OK لمباراة جديدة", "Press OK for a new match"), w / 2, y + 450 * s, 34 * s, GOLD, 0xFF2A1F05);
        } else {
            text.setTextSize(28 * s);
            c.drawText(t("الجولة الجاية تبدأ بعد لحظات · OK للبدء الآن", "Next round in a moment · OK to start now"),
                    w / 2, y + 312 * s, text);
        }
    }

    private void pill(Canvas c, String label, float cx, float cy, float size, int background, int colour) {
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
        text.setTextSize(size);
        float half = text.measureText(label) / 2 + size * 1.1f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(background);
        rect.set(cx - half, cy - size * 1.15f, cx + half, cy + size * 0.75f);
        c.drawRoundRect(rect, size * 0.95f, size * 0.95f, paint);
        text.setColor(colour);
        c.drawText(label, cx, cy, text);
        text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
    }
}
