package tv.lamma;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.gathin.tvhome.R;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import tv.lamma.core.Cities;
import tv.lamma.core.LammaOccasion;

/**
 * Lamma's part of the Home header, under the clock: a greeting to the family's city and three small
 * cards, each one gold icon and two lines. The next occasion, the next prayer, and who makes the tea.
 * Home calls {@link #bind} about once a minute; everything else about the header is the launcher's.
 */
public final class LammaHome {

    private LammaHome() {
    }

    /**
     * Home calls this with its clock. Whatever goes wrong in Lamma's part, Home itself carries on as the
     * plain launcher: the greeting and cards are hidden and nothing is thrown.
     */
    public static void bind(Activity home) {
        try {
            bindUnguarded(home);
        } catch (RuntimeException e) {
            try {
                View header = home.findViewById(R.id.lammaAgenda);
                if (header != null) header.setVisibility(View.GONE);
            } catch (RuntimeException ignored) {
                // nothing more to do
            }
        }
    }

    private static void bindUnguarded(Activity home) {
        mark(home);
        View header = home.findViewById(R.id.lammaAgenda);
        String country = Lamma.country(home);
        ZoneId zone = Lamma.zone(country);
        if (zone == null) {
            header.setVisibility(View.GONE);
            return;
        }
        boolean ar = Lamma.arabic(home);
        Cities.City city = Lamma.city(home);
        LocalDate today = Lamma.today(home, zone);
        mirror(home, ar);

        boolean nationalDay = LammaOccasion.nationalDay(today, country);
        TextView greetingView = home.findViewById(R.id.lammaGreeting);
        greetingView.setText(nationalDay ? nationalDayGreeting(ar, LammaOccasion.uaeNationalDayNumber(today.getYear()),
                city == null ? "" : city.name(ar))
                : greeting(ar, LocalTime.now(zone).getHour(), Lamma.ramadan(home, today), city == null ? "" : city.name(ar)));
        flag(greetingView, nationalDay, ar);

        LammaOccasion next = LammaOccasion.next(today, Lamma.hijriShift(home), country);
        int days = (int) ChronoUnit.DAYS.between(today, next.date);
        String name;
        switch (next.kind) {
            case RAMADAN: name = home.getString(R.string.lamma_ramadan); break;
            case FITR: name = home.getString(R.string.lamma_fitr); break;
            case ADHA: name = home.getString(R.string.lamma_adha); break;
            case NATIONAL_DAY:
                name = home.getString(R.string.lamma_national_day) + " "
                        + nth(ar, LammaOccasion.uaeNationalDayNumber(next.date.getYear()));
                break;
            default: name = home.getString(R.string.lamma_year_end); break;
        }
        // Hijri dates depend on the moon sighting; the fixed-date ones do not.
        if (next.kind != LammaOccasion.Kind.YEAR_END && next.kind != LammaOccasion.Kind.NATIONAL_DAY) {
            name += " · " + home.getString(R.string.lamma_estimate);
        }
        ((TextView) home.findViewById(R.id.lammaOccasionLabel)).setText(name);
        ((TextView) home.findViewById(R.id.lammaOccasionValue)).setText(inDays(ar, days));

        String[] prayer = Lamma.nextPrayer(home);
        View prayerChip = home.findViewById(R.id.lammaChipPrayer);
        prayerChip.setVisibility(prayer == null ? View.GONE : View.VISIBLE);
        if (prayer != null) {
            ((TextView) home.findViewById(R.id.lammaPrayerLabel)).setText(ar ? "الصلاة القادمة" : "Next prayer");
            ((TextView) home.findViewById(R.id.lammaPrayerValue)).setText(prayer[0] + "  " + prayer[1]);
        }

        String tea = teaMaker(home);
        View teaChip = home.findViewById(R.id.lammaChipTea);
        teaChip.setVisibility(tea == null ? View.GONE : View.VISIBLE);
        if (tea != null) {
            ((TextView) home.findViewById(R.id.lammaTeaLabel)).setText(ar ? "چاي هالأسبوع" : "This week's tea");
            ((TextView) home.findViewById(R.id.lammaTeaValue)).setText(ar ? "على " + tea : "is on " + tea);
        }
        header.setVisibility(View.VISIBLE);
        Lamma.onHomeTick(home);
    }

    /**
     * The big app name above the dock is set with letters pulled together, which suits Latin type. Arabic
     * letters join, and with that spacing Android measures the word narrower than it draws it and cuts the
     * end off with an ellipsis; an Arabic name gets normal spacing instead.
     */
    /** Lamma's mark in the corner, added once. */
    private static void mark(Activity home) {
        ViewGroup content = home.findViewById(android.R.id.content);
        if (content == null || content.findViewWithTag("lamma_mark") != null) return;
        LammaMarkView mark = new LammaMarkView(home, Lamma.arabic(home));
        mark.setTag("lamma_mark");
        content.addView(mark, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public static void spaceHeroName(TextView name, String label, float latinSpacing) {
        try {
            spaceHeroNameUnguarded(name, label, latinSpacing);
        } catch (RuntimeException e) {
            // The launcher's own spacing stays.
        }
    }

    private static void spaceHeroNameUnguarded(TextView name, String label, float latinSpacing) {
        boolean arabicScript = false;
        for (int i = 0; i < label.length() && !arabicScript; i++) {
            Character.UnicodeBlock block = Character.UnicodeBlock.of(label.charAt(i));
            arabicScript = block == Character.UnicodeBlock.ARABIC
                    || block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_A
                    || block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_B;
        }
        float wanted = arabicScript ? 0f : latinSpacing;
        if (name.getLetterSpacing() != wanted) name.setLetterSpacing(wanted);
    }

    static String greeting(boolean ar, int hour, boolean ramadan, String city) {
        String hello;
        if (ramadan) {
            hello = ar ? "رمضان كريم" : "Ramadan Kareem";
        } else if (hour >= 5 && hour < 12) {
            hello = ar ? "صباح الخير" : "Good morning";
        } else if (hour >= 12 && hour < 23) {
            hello = ar ? "مساء الخير" : (hour < 18 ? "Good afternoon" : "Good evening");
        } else {
            hello = ar ? "تصبحون على خير" : "Good night";
        }
        if (city.isEmpty()) return hello;
        return ar ? hello + " يا أهل " + city : hello + ", " + city;
    }

    /**
     * "كل عام والإمارات بخير يا أهل دبي": the UAE National Day greeting, in place of the time-of-day one. The
     * Arabic is the greeting people say on the day; which Eid Al Etihad it is stays on the occasion card below.
     */
    static String nationalDayGreeting(boolean ar, int number, String city) {
        String hello = ar ? "كل عام والإمارات بخير" : "Happy " + nth(false, number) + " Eid Al Etihad";
        if (city.isEmpty()) return hello;
        return ar ? hello + " يا أهل " + city : hello + ", " + city;
    }

    /** "الـ55" in Arabic, "55th" in English. */
    static String nth(boolean ar, int n) {
        if (ar) return "الـ" + n;
        int t = n % 100;
        String suffix = (t >= 11 && t <= 13) ? "th" : n % 10 == 1 ? "st" : n % 10 == 2 ? "nd" : n % 10 == 3 ? "rd" : "th";
        return n + suffix;
    }

    /**
     * The UAE flag beside the greeting on the National Day, at the end of the line (left in Arabic, which
     * reads right to left), and nothing on other days. Sized to the text.
     */
    private static void flag(TextView greeting, boolean show, boolean ar) {
        if (!show) {
            if (greeting.getTag() != null) {
                greeting.setCompoundDrawables(null, null, null, null);
                greeting.setTag(null);
            }
            return;
        }
        if (greeting.getTag() != null) return;
        int h = Math.round(greeting.getTextSize() * 0.9f);
        UaeFlag flag = new UaeFlag(h);
        flag.setBounds(0, 0, flag.getIntrinsicWidth(), flag.getIntrinsicHeight());
        greeting.setCompoundDrawablePadding(Math.round(h * 0.6f));
        if (ar) greeting.setCompoundDrawables(flag, null, null, null);
        else greeting.setCompoundDrawables(null, null, flag, null);
        greeting.setTag("uae_flag");
    }

    /** "Today", "Tomorrow", "In 39 days", with Arabic's own forms for two, a few and many. */
    static String inDays(boolean ar, int days) {
        if (days <= 0) return ar ? "اليوم" : "Today";
        if (days == 1) return ar ? "غدًا" : "Tomorrow";
        if (!ar) return "In " + days + " days";
        if (days == 2) return "بعد يومين";
        return "بعد " + days + (days <= 10 ? " أيام" : " يومًا");
    }

    /**
     * The launcher lays everything out left to right whatever the language (it declares no RTL support), so
     * for Arabic each card is turned round by hand, once: the icon to the right and the words aligned to it.
     */
    private static void mirror(Activity home, boolean ar) {
        ViewGroup chips = home.findViewById(R.id.lammaChips);
        Object done = chips.getTag();
        if (Boolean.valueOf(ar).equals(done)) return;
        chips.setTag(ar);
        for (int i = 0; i < chips.getChildCount(); i++) {
            LinearLayout chip = (LinearLayout) chips.getChildAt(i);
            View icon = chip.findViewWithTag("icon");
            LinearLayout words = chip.findViewWithTag("words");
            chip.removeView(icon);
            chip.addView(icon, ar ? chip.getChildCount() : 0);
            words.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
            for (int w = 0; w < words.getChildCount(); w++) {
                ((TextView) words.getChildAt(w)).setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
            }
        }
    }

    /**
     * Who makes the tea this week, asked of the games app (tv.lamma.games). Null when the games are not
     * installed, nobody has played, or anything at all goes wrong: Home never depends on the games.
     */
    private static String teaMaker(android.content.Context context) {
        try (android.database.Cursor c = context.getContentResolver().query(
                android.net.Uri.parse("content://tv.lamma.games.scores/tea"), null, null, null, null)) {
            return c != null && c.moveToFirst() ? c.getString(0) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
