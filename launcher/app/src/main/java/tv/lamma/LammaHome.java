package tv.lamma;

import android.content.Context;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import tv.lamma.core.Scoreboard;

/** What Lamma adds to the card on Home: the next prayer, and who is making the tea this week. */
public final class LammaHome {

    private LammaHome() {
    }

    /** One or two short lines, or "" when there is nothing to say yet. */
    public static String extraLines(Context context) {
        boolean ar = Lamma.arabic(context);
        StringBuilder out = new StringBuilder();
        String prayer = Lamma.nextPrayerLine(context);
        if (prayer != null) out.append(ar ? "الصلاة القادمة: " : "Next prayer: ").append(prayer);
        ZoneId zone = Lamma.zone(Lamma.country(context));
        long today = LocalDate.now(zone == null ? ZoneId.systemDefault() : zone).toEpochDay();
        List<Scoreboard.Row> week = Scoreboard.week(Lamma.prefs(context).getString(Lamma.SCORES_KEY, ""), today);
        String tea = Scoreboard.teaMaker(week);
        if (tea != null) {
            if (out.length() > 0) out.append('\n');
            out.append(ar ? "☕ الچاي هالأسبوع على " : "☕ Tea this week is on ").append(tea);
        }
        return out.toString();
    }
}
