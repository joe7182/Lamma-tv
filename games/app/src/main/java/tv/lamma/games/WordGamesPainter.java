package tv.lamma.games;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.List;

import tv.lamma.LammaFont;
import tv.lamma.core.Charades;
import tv.lamma.core.GameRoom;
import tv.lamma.core.ProverbQuiz;

/**
 * What the TV shows for the two word games. Charades: who is acting, the clock, the score, and the words
 * only once the turn is over (the word being acted is never drawn here). The proverb quiz: the beginning
 * of the proverb, the four endings, the clock, then the right ending and what the proverb means.
 * Drawn on the games' felt in a 1080-line design scaled by {@code s}.
 */
final class WordGamesPainter {

    private static final int GOLD = PartyPainter.GOLD, TEAL = PartyPainter.TEAL, MUTED = PartyPainter.MUTED;
    private static final int INK = PartyPainter.INK, GREEN = 0xFF6FCF97, RED = 0xFFFF8A7A;
    private static final String[] LETTERS_AR = {"أ", "ب", "ج", "د"}, LETTERS_EN = {"A", "B", "C", "D"};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Context context;
    private final boolean ar;

    WordGamesPainter(Context context, boolean arabic) {
        this.context = context;
        this.ar = arabic;
    }

    private String t(String arabic, String english) {
        return ar ? arabic : english;
    }

    private void words(Canvas c, String s, float x, float y, float size, int colour, boolean bold, Paint.Align align) {
        text.setTypeface(bold ? LammaFont.bold(context) : LammaFont.regular(context));
        text.setTextSize(size);
        text.setColor(colour);
        text.setTextAlign(align);
        c.drawText(s, x, y, text);
    }

    /** As {@link #words}, shrinking the type until the line fits {@code width}. */
    private void fitted(Canvas c, String s, float x, float y, float size, float width, int colour, boolean bold) {
        text.setTypeface(bold ? LammaFont.bold(context) : LammaFont.regular(context));
        text.setTextSize(size);
        while (text.measureText(s) > width && size > 18) {
            size -= 2;
            text.setTextSize(size);
        }
        words(c, s, x, y, size, colour, bold, Paint.Align.CENTER);
    }

    private void panel(Canvas c, float l, float t, float r, float b, float radius, int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, radius, radius, paint);
    }

    private void pill(Canvas c, String label, float cx, float cy, float size, int background, int colour) {
        text.setTypeface(LammaFont.bold(context));
        text.setTextSize(size);
        float half = text.measureText(label) / 2 + size * 1.1f;
        panel(c, cx - half, cy - size * 1.15f, cx + half, cy + size * 0.75f, size * 0.95f, background);
        words(c, label, cx, cy, size, colour, true, Paint.Align.CENTER);
    }

    /** A ring that empties as the time runs out. */
    private void clock(Canvas c, float cx, float cy, float r, float fraction, String label, float s) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(16 * s);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0x40000000);
        c.drawCircle(cx, cy, r, paint);
        paint.setColor(fraction < 0.2f ? RED : GOLD);
        rect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(rect, -90, 360 * Math.max(0, Math.min(1, fraction)), false, paint);
        paint.setStyle(Paint.Style.FILL);
        words(c, label, cx, cy + r * 0.28f, r * 0.8f, Color.WHITE, true, Paint.Align.CENTER);
    }

    // ---- Charades ----------------------------------------------------------------------------------

    void drawCharades(Canvas c, float w, float h, float s, GameRoom room, String teaMaker, long now) {
        Charades g = room.charades();
        List<GameRoom.Player> people = room.people();
        if (g == null) return;
        boolean over = room.phase() == GameRoom.Phase.MATCH_END;

        words(c, t("بدون كلام", "Without a word"), w / 2, 118 * s, 64 * s, Color.WHITE, true, Paint.Align.CENTER);
        String category = room.categoryName();
        words(c, t("الدور " + g.turn() + " من " + g.totalTurns + (category.isEmpty() ? "" : " · " + category),
                "Turn " + g.turn() + " of " + g.totalTurns + (category.isEmpty() ? "" : " · " + category)),
                w / 2, 164 * s, 28 * s, MUTED, false, Paint.Align.CENTER);

        // The score: two team panels, or a row of names when there are no teams.
        if (g.teams) {
            for (int team = 0; team < 2; team++) {
                boolean right = (team == 0) == ar;
                float cx = right ? w - 300 * s : 300 * s;
                int colour = team == 0 ? GOLD : TEAL;
                panel(c, cx - 220 * s, 70 * s, cx + 220 * s, 230 * s, 26 * s, 0x66000000);
                if (!over && g.side() == team) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(5 * s);
                    paint.setColor(colour);
                    c.drawRoundRect(rect, 26 * s, 26 * s, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                words(c, PartyPainter.teamName(team, ar), cx, 124 * s, 32 * s, colour, true, Paint.Align.CENTER);
                words(c, String.valueOf(g.score(team)), cx, 204 * s, 64 * s, Color.WHITE, true, Paint.Align.CENTER);
            }
        } else {
            float gap = Math.min(360 * s, (w - 400 * s) / g.players);
            float x0 = w / 2 - gap * (g.players - 1) / 2;
            for (int p = 0; p < g.players; p++) {
                float cx = x0 + gap * p;
                boolean acting = !over && g.actor() == p;
                panel(c, cx - gap * 0.44f, 196 * s, cx + gap * 0.44f, 286 * s, 22 * s, acting ? 0x99000000 : 0x55000000);
                fitted(c, people.get(p).name + "  " + g.score(p), cx, 254 * s, 34 * s, gap * 0.8f,
                        acting ? GOLD : Color.WHITE, true);
            }
        }

        String actor = people.get(g.actor()).name;
        float cy = 560 * s;
        switch (g.stage()) {
            case READY:
                words(c, t("دور " + actor + " بالتمثيل", actor + " acts next"), w / 2, cy - 60 * s, 76 * s, GOLD, true,
                        Paint.Align.CENTER);
                words(c, t("الكلمة تطلع على موبايل " + actor + " فقط", "The word shows on " + actor + "'s phone only"),
                        w / 2, cy + 20 * s, 36 * s, Color.WHITE, false, Paint.Align.CENTER);
                words(c, g.teams ? t(PartyPainter.teamName(g.side(), true) + " يخمّن · الفريق الثاني يسكت",
                                PartyPainter.teamName(g.side(), false) + " guesses · the other team stays quiet")
                                : t("الكل يخمّن · بدون أي كلمة من الممثل", "Everyone guesses · the actor says nothing"),
                        w / 2, cy + 84 * s, 30 * s, MUTED, false, Paint.Align.CENTER);
                pill(c, t("ننتظر " + actor + " يضغط «ابدأ» على موبايله", "Waiting for " + actor + " to press Start"),
                        w / 2, cy + 200 * s, 32 * s, 0x66000000, Color.WHITE);
                break;
            case ACTING:
                long left = g.millisLeft(now);
                clock(c, w / 2, cy - 30 * s, 190 * s, left / (float) Charades.TURN_MILLIS,
                        String.valueOf((left + 999) / 1000), s);
                words(c, t(actor + " يمثّل… خمّنوا!", actor + " is acting… guess!"), w / 2, cy + 250 * s, 48 * s,
                        Color.WHITE, true, Paint.Align.CENTER);
                words(c, t("انعرفت: " + g.gotThisTurn().size(), "Guessed: " + g.gotThisTurn().size()), w / 2,
                        cy + 320 * s, 40 * s, GOLD, true, Paint.Align.CENTER);
                break;
            default:
                if (over) break;
                words(c, t("خلص الوقت · انعرفت " + g.gotThisTurn().size(), "Time · " + g.gotThisTurn().size()
                        + " guessed"), w / 2, 370 * s, 56 * s, GOLD, true, Paint.Align.CENTER);
                drawList(c, g.gotThisTurn(), "✓", GREEN, w / 2 + (ar ? 280 : -280) * s, 450 * s, s);
                drawList(c, g.skippedThisTurn(), "✗", RED, w / 2 + (ar ? -280 : 280) * s, 450 * s, s);
        }
        if (!over) return;

        panel(c, w / 2 - 560 * s, 380 * s, w / 2 + 560 * s, 820 * s, 36 * s, 0xF2000000);
        List<Integer> winners = g.winners();
        String title;
        if (winners.isEmpty() || winners.size() == g.sides()) {
            title = t("تعادل!", "A tie!");
        } else if (g.teams) {
            title = t("🏆 فاز " + PartyPainter.teamName(winners.get(0), true),
                    "🏆 The " + PartyPainter.teamName(winners.get(0), false) + " wins");
        } else {
            StringBuilder names = new StringBuilder();
            for (int p : winners) names.append(names.length() > 0 ? t(" و ", " & ") : "").append(people.get(p).name);
            title = t("🏆 فاز " + names, "🏆 " + names + " wins");
        }
        fitted(c, title, w / 2, 500 * s, 68 * s, 1000 * s, GOLD, true);
        StringBuilder scores = new StringBuilder();
        for (int i = 0; i < g.sides(); i++) {
            if (i > 0) scores.append("   ·   ");
            scores.append(g.teams ? PartyPainter.teamName(i, ar) : people.get(i).name).append(' ').append(g.score(i));
        }
        fitted(c, scores.toString(), w / 2, 580 * s, 36 * s, 1000 * s, Color.WHITE, false);
        fitted(c, teaMaker != null ? t("الچاي على " + teaMaker + " ☕", "Tea is on " + teaMaker + " ☕")
                        : t("منو عليه الچاي؟ العبوا بعد حتى يبيّن", "Who makes the tea? Play more to find out"),
                w / 2, 660 * s, 40 * s, 1000 * s, Color.WHITE, true);
        pill(c, t("اضغط OK للرجوع إلى الألعاب", "Press OK to go back to the games"), w / 2, 760 * s, 32 * s, GOLD, INK);
    }

    private void drawList(Canvas c, List<String> items, String mark, int colour, float cx, float top, float s) {
        for (int i = 0; i < items.size() && i < 9; i++) {
            fitted(c, mark + "  " + items.get(i), cx, top + i * 52 * s, 34 * s, 520 * s, colour, false);
        }
        if (items.size() > 9) {
            words(c, "+" + (items.size() - 9), cx, top + 9 * 52 * s, 30 * s, MUTED, false, Paint.Align.CENTER);
        }
    }

    // ---- The proverb quiz --------------------------------------------------------------------------

    void drawQuiz(Canvas c, float w, float h, float s, GameRoom room, String teaMaker, long now) {
        ProverbQuiz q = room.quiz();
        List<GameRoom.Player> people = room.people();
        if (q == null) return;
        boolean over = room.phase() == GameRoom.Phase.MATCH_END;
        boolean reveal = q.stage() != ProverbQuiz.Stage.ASKING;

        words(c, t("كمّل المثل", "Finish the proverb"), w / 2, 112 * s, 56 * s, Color.WHITE, true, Paint.Align.CENTER);
        words(c, t("المثل " + q.number() + " من " + q.questions() + " · " + q.proverb().region,
                "Proverb " + q.number() + " of " + q.questions()), w / 2, 156 * s, 28 * s, MUTED, false,
                Paint.Align.CENTER);

        if (!over) {
            // The beginning of the proverb, with the gap the players fill.
            panel(c, 150 * s, 200 * s, w - 150 * s, 380 * s, 32 * s, 0x66000000);
            fitted(c, q.proverb().start + " …", w / 2, 312 * s, 78 * s, w - 400 * s, GOLD, true);

            String[] options = q.options();
            float ow = 760 * s, oh = 130 * s, gapX = 40 * s, gapY = 30 * s, top = 430 * s;
            for (int i = 0; i < options.length; i++) {
                // In Arabic the first option sits on the right.
                int col = i % 2, row = i / 2;
                float cx = w / 2 + ((col == 0) == ar ? 1 : -1) * (ow + gapX) / 2;
                float y = top + row * (oh + gapY);
                boolean right = reveal && i == q.rightOption();
                panel(c, cx - ow / 2, y, cx + ow / 2, y + oh, 26 * s, right ? GOLD : reveal ? 0x33000000 : 0x80000000);
                float lx = ar ? cx + ow / 2 - 60 * s : cx - ow / 2 + 60 * s;
                paint.setColor(right ? INK : GOLD);
                c.drawCircle(lx, y + oh / 2, 34 * s, paint);
                words(c, (ar ? LETTERS_AR : LETTERS_EN)[i], lx, y + oh / 2 + 14 * s, 38 * s, right ? GOLD : INK, true,
                        Paint.Align.CENTER);
                fitted(c, options[i], cx + (ar ? -40 : 40) * s, y + oh / 2 + 16 * s, 44 * s, ow - 190 * s,
                        right ? INK : reveal ? MUTED : Color.WHITE, right);
            }

            float by = top + 2 * oh + gapY + 70 * s;
            if (!reveal) {
                long left = q.millisLeft(now);
                float f = left / (float) ProverbQuiz.ASK_MILLIS;
                panel(c, 300 * s, by, w - 300 * s, by + 18 * s, 9 * s, 0x40000000);
                // The bar shrinks towards the reading side.
                float len = (w - 600 * s) * f;
                panel(c, ar ? w - 300 * s - len : 300 * s, by, ar ? w - 300 * s : 300 * s + len, by + 18 * s, 9 * s,
                        f < 0.25f ? RED : GOLD);
                words(c, t("جاوب " + q.answered() + " من " + q.players + " · اختاروا من موبايلاتكم",
                        q.answered() + " of " + q.players + " answered · pick on your phones"), w / 2, by + 80 * s,
                        34 * s, Color.WHITE, false, Paint.Align.CENTER);
            } else {
                fitted(c, t("المعنى: ", "Meaning: ") + q.proverb().meaning, w / 2, by + 20 * s, 38 * s, w - 400 * s,
                        Color.WHITE, false);
                StringBuilder who = new StringBuilder();
                for (int p = 0; p < q.players; p++) {
                    if (q.gainedBy(p) > 0) {
                        who.append(who.length() > 0 ? "   ·   " : "").append(people.get(p).name).append(" +")
                                .append(q.gainedBy(p));
                    }
                }
                fitted(c, who.length() == 0 ? t("ما أحد عرفها!", "Nobody got it!") : "✓ " + who, w / 2, by + 90 * s,
                        36 * s, w - 400 * s, who.length() == 0 ? RED : GREEN, true);
            }
            return;
        }

        // The match is over: everyone's score, highest first.
        Integer[] order = new Integer[q.players];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, (x, y) -> q.score(y) - q.score(x));
        panel(c, w / 2 - 560 * s, 200 * s, w / 2 + 560 * s, 980 * s, 36 * s, 0xF2000000);
        List<Integer> winners = q.winners();
        StringBuilder names = new StringBuilder();
        for (int p : winners) names.append(names.length() > 0 ? t(" و ", " & ") : "").append(people.get(p).name);
        fitted(c, winners.isEmpty() ? t("ما أحد جاوب صح!", "Nobody scored!") : t("🏆 أحفظكم للأمثال: " + names,
                "🏆 Knows the proverbs best: " + names), w / 2, 300 * s, 60 * s, 1000 * s, GOLD, true);
        for (int i = 0; i < order.length && i < 8; i++) {
            int p = order[i];
            float y = 390 * s + i * 56 * s;
            int colour = winners.contains(p) ? GOLD : Color.WHITE;
            words(c, people.get(p).name, ar ? w / 2 + 380 * s : w / 2 - 380 * s, y, 38 * s, colour, winners.contains(p),
                    ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
            words(c, String.valueOf(q.score(p)), ar ? w / 2 - 380 * s : w / 2 + 380 * s, y, 38 * s, colour, true,
                    ar ? Paint.Align.LEFT : Paint.Align.RIGHT);
        }
        fitted(c, teaMaker != null ? t("الچاي على " + teaMaker + " ☕", "Tea is on " + teaMaker + " ☕")
                        : t("منو عليه الچاي؟ العبوا بعد حتى يبيّن", "Who makes the tea? Play more to find out"),
                w / 2, 860 * s, 38 * s, 1000 * s, Color.WHITE, true);
        pill(c, t("اضغط OK للرجوع إلى الألعاب", "Press OK to go back to the games"), w / 2, 935 * s, 30 * s, GOLD, INK);
    }
}
