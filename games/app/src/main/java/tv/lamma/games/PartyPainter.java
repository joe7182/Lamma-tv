package tv.lamma.games;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.List;

import tv.lamma.LammaFont;
import tv.lamma.core.GameRoom;
import tv.lamma.core.Mheibes;
import tv.lamma.core.Wheel;

/**
 * What the TV shows for the two games that are not dominoes: Mheibes (the hiding team's row of fists, the
 * score, who is hiding and who is hunting) and the decision wheel. Drawn on the same felt as the dominoes
 * by DominoTableView, in a 1080-line design scaled by {@code s}.
 */
final class PartyPainter {

    static final int GOLD = 0xFFE9B949, TEAL = 0xFF48C6D9, MUTED = 0xFFA9C4C0, INK = 0xFF2A1F05;
    private static final int[] WHEEL_COLOURS = {0xFFE9B949, 0xFF1F6F6B, 0xFFF6EFDC, 0xFFC8694A, 0xFF48C6D9, 0xFF7A4A8C};
    private static final int[] WHEEL_INK = {0xFF2A1F05, 0xFFFFFFFF, 0xFF1C1A17, 0xFFFFFFFF, 0xFF06262B, 0xFFFFFFFF};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Context context;
    private final boolean ar;

    PartyPainter(Context context, boolean arabic) {
        this.context = context;
        this.ar = arabic;
        text.setColor(Color.WHITE);
    }

    private String t(String arabic, String english) {
        return ar ? arabic : english;
    }

    static String teamName(int team, boolean arabic) {
        return team == 0 ? (arabic ? "الفريق الذهبي" : "Gold team") : (arabic ? "الفريق الأزرق" : "Blue team");
    }

    private void words(Canvas c, String s, float x, float y, float size, int colour, boolean bold, Paint.Align align) {
        text.setTypeface(bold ? LammaFont.bold(context) : LammaFont.regular(context));
        text.setTextSize(size);
        text.setColor(colour);
        text.setTextAlign(align);
        c.drawText(s, x, y, text);
    }

    private void pill(Canvas c, String label, float cx, float cy, float size, int background, int colour) {
        text.setTypeface(LammaFont.bold(context));
        text.setTextSize(size);
        float half = text.measureText(label) / 2 + size * 1.1f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(background);
        rect.set(cx - half, cy - size * 1.15f, cx + half, cy + size * 0.75f);
        c.drawRoundRect(rect, size * 0.95f, size * 0.95f, paint);
        words(c, label, cx, cy, size, colour, true, Paint.Align.CENTER);
    }

    // ---- Mheibes -----------------------------------------------------------------------------------

    void drawMheibes(Canvas c, float w, float h, float s, GameRoom room, String teaMaker) {
        Mheibes m = room.mheibes();
        List<GameRoom.Player> people = room.people();
        if (m == null) return;
        boolean over = room.phase() == GameRoom.Phase.MATCH_END;
        boolean reveal = m.stage() == Mheibes.Stage.REVEAL || m.stage() == Mheibes.Stage.OVER;

        words(c, t("محيبس", "Mheibes"), w / 2, 118 * s, 64 * s, Color.WHITE, true, Paint.Align.CENTER);
        words(c, t("الجولة " + m.round() + " · أول فريق يوصل " + m.target,
                "Round " + m.round() + " · first team to " + m.target), w / 2, 164 * s, 28 * s, MUTED, false,
                Paint.Align.CENTER);

        // The two teams, one at each side of the title. In Arabic the gold team sits on the right.
        for (int team = 0; team < 2; team++) {
            boolean right = (team == 0) == ar;
            float cx = right ? w - 330 * s : 330 * s;
            int colour = team == 0 ? GOLD : TEAL;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x66000000);
            rect.set(cx - 250 * s, 70 * s, cx + 250 * s, 250 * s);
            c.drawRoundRect(rect, 26 * s, 26 * s, paint);
            if (!over && team == m.hidingTeam()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5 * s);
                paint.setColor(colour);
                c.drawRoundRect(rect, 26 * s, 26 * s, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            words(c, teamName(team, ar), cx - 60 * s * (ar ? -1 : 1), 124 * s, 32 * s, colour, true,
                    Paint.Align.CENTER);
            words(c, String.valueOf(m.score(team)), cx + 170 * s * (ar ? -1 : 1), 150 * s, 76 * s, Color.WHITE, true,
                    Paint.Align.CENTER);
            words(c, team == m.hidingTeam() ? t("يخبّي المحبس", "hiding the ring") : t("يدوّر عليه", "hunting"),
                    cx - 60 * s * (ar ? -1 : 1), 164 * s, 24 * s, MUTED, false, Paint.Align.CENTER);
            StringBuilder names = new StringBuilder();
            for (int p : m.team(team)) {
                if (names.length() > 0) names.append(" · ");
                names.append(people.get(p).name);
            }
            text.setTypeface(LammaFont.regular(context));
            text.setTextSize(24 * s);
            String list = names.toString();
            while (text.measureText(list) > 460 * s && list.length() > 4) list = list.substring(0, list.length() - 2);
            words(c, list.equals(names.toString()) ? list : list + "…", cx, 220 * s, 24 * s, Color.WHITE, false,
                    Paint.Align.CENTER);
        }

        // The hiding team's fists: a column for each member, right hand then left.
        int members = m.hands() / 2;
        float areaL = 110 * s, areaR = w - 110 * s;
        float col = Math.min(300 * s, (areaR - areaL) / members);
        float fist = Math.min(128 * s, col * 0.40f);
        float startX = w / 2 - col * members / 2 + col / 2;
        float rowY = 520 * s;
        int teamColour = m.hidingTeam() == 0 ? GOLD : TEAL;
        for (int i = 0; i < members; i++) {
            // In Arabic the first member sits on the right, as the row would be read.
            float cx = ar ? w - (startX + col * i) : startX + col * i;
            String name = people.get(m.handOwner(i * 2)).name;
            words(c, name, cx, rowY - fist * 1.05f, Math.min(34 * s, col * 0.16f), Color.WHITE, true,
                    Paint.Align.CENTER);
            for (int side = 0; side < 2; side++) {
                int hand = i * 2 + side;
                // A person facing the room has their right hand on the viewer's left.
                float hx = cx + (side == 0 ? -1 : 1) * fist * 0.62f;
                boolean ring = reveal && hand == m.ringHand();
                boolean open = m.isOpen(hand) || (reveal && hand == m.lastHand());
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ring ? GOLD : teamColour);
                paint.setAlpha(ring ? 235 : open ? 26 : 64);
                c.drawCircle(hx, rowY, fist * 0.56f, paint);
                paint.setAlpha(255);
                if (hand == m.lastHand() && reveal) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(6 * s);
                    paint.setColor(ring ? Color.WHITE : 0xFFFF8A7A);
                    c.drawCircle(hx, rowY, fist * 0.56f, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                words(c, ring ? "💍" : open ? "🖐" : "✊", hx, rowY + fist * 0.26f, fist * 0.72f,
                        open && !ring ? 0x78FFFFFF : Color.WHITE, false, Paint.Align.CENTER);
                words(c, side == 0 ? t("يمين", "right") : t("يسار", "left"), hx, rowY + fist * 0.92f,
                        Math.min(24 * s, col * 0.11f), MUTED, false, Paint.Align.CENTER);
            }
        }

        String hider = people.get(m.hidingLeader()).name, hunter = people.get(m.guessingLeader()).name;
        String line, sub = "";
        int lineColour = Color.WHITE;
        switch (m.stage()) {
            case HIDING:
                line = t("دور " + hider + " بتخبية المحبس…", hider + " is hiding the ring…");
                sub = t(teamName(1 - m.hidingTeam(), true) + ": غمّضوا عيونكم!",
                        teamName(1 - m.hidingTeam(), false) + ": close your eyes!");
                break;
            case GUESSING:
                line = t("دور " + hunter + " بالتدوير على المحبس", hunter + " is hunting for the ring");
                sub = t("«طلّع» لليد الفارغة · «جيب» لليد اللي بيها المحبس", "\"Open\" an empty fist · \"Take\" the ring");
                break;
            default:
                String owner = m.ringHand() >= 0 ? people.get(m.handOwner(m.ringHand())).name : "";
                lineColour = GOLD;
                if (m.last() == Mheibes.Result.FOUND) {
                    line = t("انلگه المحبس! عاشت إيد " + hunter + " 💍", hunter + " found it! 💍");
                    sub = t("المحبس ينتقل إلى " + teamName(1 - m.hidingTeam(), true),
                            "The ring goes to the " + teamName(1 - m.hidingTeam(), false));
                } else if (m.last() == Mheibes.Result.BAT) {
                    line = t("بات! المحبس كان بيد " + owner, "Bat! " + owner + " had the ring");
                    sub = t("نقطة لـ " + teamName(m.hidingTeam(), true), "A point for the " + teamName(m.hidingTeam(), false));
                } else {
                    line = t("مو هنا! المحبس بيد " + owner, "Not there! " + owner + " has the ring");
                    sub = t("نقطة لـ " + teamName(m.hidingTeam(), true), "A point for the " + teamName(m.hidingTeam(), false));
                }
        }
        if (!over) {
            words(c, line, w / 2, 800 * s, 52 * s, lineColour, true, Paint.Align.CENTER);
            words(c, sub, w / 2, 860 * s, 32 * s, MUTED, false, Paint.Align.CENTER);
            return;
        }
        // The match is over.
        paint.setColor(0xF2000000);
        rect.set(w / 2 - 520 * s, 690 * s, w / 2 + 520 * s, 1010 * s);
        c.drawRoundRect(rect, 36 * s, 36 * s, paint);
        int winner = m.winner();
        words(c, t("🏆 فاز " + teamName(winner, true), "🏆 The " + teamName(winner, false) + " wins"), w / 2, 780 * s,
                60 * s, winner == 0 ? GOLD : TEAL, true, Paint.Align.CENTER);
        words(c, teaMaker != null ? t("الچاي على " + teaMaker + " ☕", "Tea is on " + teaMaker + " ☕")
                        : t("منو عليه الچاي؟ العبوا بعد حتى يبيّن", "Who makes the tea? Play more to find out"),
                w / 2, 850 * s, 40 * s, Color.WHITE, true, Paint.Align.CENTER);
        pill(c, t("اضغط OK للرجوع إلى الألعاب", "Press OK to go back to the games"), w / 2, 950 * s, 32 * s, GOLD, INK);
    }

    // ---- The decision wheel ------------------------------------------------------------------------

    /** The rotation that brings person {@code index} of {@code count} under the pointer at the top. */
    static float landingAngle(int index, int count) {
        float segment = 360f / count;
        return -90 - (index + 0.5f) * segment;
    }

    void drawWheel(Canvas c, float w, float h, float s, GameRoom room, float angle) {
        List<GameRoom.Player> people = room.people();
        int n = people.size();
        if (n == 0) return;
        boolean spinning = room.wheelSpinning();
        int winner = room.wheelWinner();
        // In Arabic the words are on the right and the wheel on the left; mirrored otherwise.
        float cx = ar ? 560 * s : w - 560 * s, cy = 560 * s, r = 380 * s;
        float tx = ar ? w - 520 * s : 520 * s;

        float segment = 360f / n;
        rect.set(cx - r, cy - r, cx + r, cy + r);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66000000);
        c.drawCircle(cx, cy + 12 * s, r + 16 * s, paint);
        paint.setColor(0xFF2B1A12);
        c.drawCircle(cx, cy, r + 16 * s, paint);
        c.save();
        c.rotate(angle, cx, cy);
        for (int i = 0; i < n; i++) {
            // With an odd number of names the last would match the first; give it the next colour.
            int colour = i == n - 1 && n % WHEEL_COLOURS.length == 1 ? 1 : i % WHEEL_COLOURS.length;
            paint.setColor(WHEEL_COLOURS[colour]);
            c.drawArc(rect, i * segment, segment, true, paint);
            c.save();
            c.rotate((i + 0.5f) * segment, cx, cy);
            String name = people.get(i).name;
            float size = Math.min(44 * s, r * 0.9f * (float) Math.sin(Math.toRadians(Math.min(90, segment / 2))) * 0.7f);
            size = Math.max(size, 20 * s);
            text.setTypeface(LammaFont.bold(context));
            text.setTextSize(size);
            while (text.measureText(name) > r * 0.62f && name.length() > 3) name = name.substring(0, name.length() - 1);
            words(c, name, cx + r * 0.58f, cy + size * 0.34f, size, WHEEL_INK[colour], true, Paint.Align.CENTER);
            c.restore();
        }
        c.restore();
        paint.setColor(0xFF2B1A12);
        c.drawCircle(cx, cy, 44 * s, paint);
        paint.setColor(GOLD);
        c.drawCircle(cx, cy, 26 * s, paint);
        // The pointer at the top.
        path.reset();
        path.moveTo(cx - 34 * s, cy - r - 44 * s);
        path.lineTo(cx + 34 * s, cy - r - 44 * s);
        path.lineTo(cx, cy - r + 30 * s);
        path.close();
        paint.setColor(Color.WHITE);
        c.drawPath(path, paint);

        words(c, t("دولاب القرار", "The decision wheel"), tx, 220 * s, 40 * s, MUTED, true, Paint.Align.CENTER);
        String question = Wheel.question(room.wheelQuestion(), ar);
        float size = 76 * s;
        text.setTypeface(LammaFont.bold(context));
        text.setTextSize(size);
        while (text.measureText(question) > 820 * s && size > 40 * s) {
            size -= 4 * s;
            text.setTextSize(size);
        }
        words(c, question, tx, 340 * s, size, Color.WHITE, true, Paint.Align.CENTER);
        if (spinning) {
            words(c, t("الدولاب يدور…", "The wheel is turning…"), tx, 560 * s, 48 * s, GOLD, true, Paint.Align.CENTER);
        } else if (winner >= 0 && winner < n) {
            paint.setColor(0x80000000);
            rect.set(tx - 400 * s, 440 * s, tx + 400 * s, 690 * s);
            c.drawRoundRect(rect, 34 * s, 34 * s, paint);
            words(c, t("طلعت على", "It landed on"), tx, 510 * s, 34 * s, MUTED, false, Paint.Align.CENTER);
            words(c, people.get(winner).name, tx, 630 * s, 110 * s, GOLD, true, Paint.Align.CENTER);
        } else {
            words(c, t(n + " أسماء بالدولاب", n + " names on the wheel"), tx, 560 * s, 40 * s, Color.WHITE, false,
                    Paint.Align.CENTER);
        }
        if (!spinning) {
            pill(c, t("اضغط OK للتدوير", "Press OK to spin"), tx, 820 * s, 36 * s, GOLD, INK);
            words(c, t("▲ ▼ لتغيير السؤال · أو دوّروه من الموبايل", "▲ ▼ change the question · or spin from a phone"),
                    tx, 900 * s, 28 * s, MUTED, false, Paint.Align.CENTER);
        }
    }
}
