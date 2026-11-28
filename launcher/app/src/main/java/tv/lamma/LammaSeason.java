package tv.lamma;

import android.content.Context;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import tv.lamma.core.LammaOccasion;

/**
 * The seasonal backdrop. A theme may carry ramadan.jpg, eid.jpg and newyear.jpg among its pictures; while
 * that season lasts, Home shows that picture instead of the country's morning, evening and night ones, and
 * goes back to them by itself when the season ends. A theme without the file is left as it is.
 */
public final class LammaSeason {

    /** Debug aid: a season name here is used instead of the calendar's (launcher_settings). */
    public static final String TEST_KEY = "lamma_test_season";

    private LammaSeason() {
    }

    /**
     * The season's picture out of the theme's, or null when there is no season now, the theme has no
     * picture for it, or anything goes wrong: the backdrop must never depend on this.
     */
    public static List<File> pick(Context context, List<File> files) {
        try {
            String season = Lamma.prefs(context).getString(TEST_KEY, "");
            if (season.isEmpty()) season = LammaOccasion.season(LocalDate.now(), Lamma.hijriShift(context));
            if (season == null) return null;
            for (File file : files) {
                String name = file.getName();
                int dot = name.lastIndexOf('.');
                if (dot > 0 && name.substring(0, dot).equals(season)) return Collections.singletonList(file);
            }
        } catch (RuntimeException e) {
            // fall through
        }
        return null;
    }

    /**
     * The chosen country's pictures out of a theme that carries several countries, named iq-morning.jpg,
     * kw-night.jpg and so on. Changing the country in the launcher's settings then changes the backdrop by
     * itself. A theme with no picture for the country (or none named this way) is returned whole.
     */
    public static List<File> forCountry(Context context, List<File> files) {
        try {
            String country = Lamma.country(context);
            String prefix = country.toLowerCase(java.util.Locale.ROOT) + "-";
            if (prefix.length() != 3) return files;
            // A country's national-day pictures (ae-national-evening.jpg ...) take over from their first day
            // for good; before it, only the usual ones are in play.
            boolean national = LammaOccasion.nationalBackdrop(Lamma.today(context, java.time.ZoneId.systemDefault()), country);
            List<File> usual = new ArrayList<>();
            List<File> festive = new ArrayList<>();
            for (File file : files) {
                String name = file.getName();
                if (name.startsWith(prefix + NATIONAL)) festive.add(file);
                else if (name.startsWith(prefix)) usual.add(file);
            }
            if (national && !festive.isEmpty()) return festive;
            return usual.isEmpty() ? files : usual;
        } catch (RuntimeException e) {
            return files;
        }
    }

    /** The name part after the country prefix that marks a national-day picture. */
    static final String NATIONAL = "national-";

    /** The theme's pictures without the seasonal ones, for a theme that names no times of day. */
    public static List<File> everyday(List<File> files) {
        List<File> out = new ArrayList<>();
        for (File file : files) {
            String name = file.getName();
            int dot = name.lastIndexOf('.');
            String stem = dot > 0 ? name.substring(0, dot) : name;
            if (!stem.equals("ramadan") && !stem.equals("eid") && !stem.equals("newyear")) out.add(file);
        }
        return out.isEmpty() ? files : out;
    }
}
