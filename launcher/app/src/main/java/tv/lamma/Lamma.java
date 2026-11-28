package tv.lamma;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.Locale;

import tv.lamma.core.Cities;
import tv.lamma.core.PrayerTimes;
import tv.lamma.iftar.IftarActivity;

/**
 * The one door between the launcher and Lamma's own features: where the family lives, today's prayer
 * times there, and whether it is time to show the iftar screen. The launcher calls into this class and
 * nothing else under tv.lamma, so an upstream update has few places to conflict with.
 */
public final class Lamma {

    /** The launcher's own settings file and its country key (LauncherSettingsActivity.COUNTRY_KEY). */
    public static final String PREFS = "launcher_settings";
    public static final String COUNTRY_KEY = "lamma_country";
    public static final String CITY_KEY = "lamma_city";
    public static final String SCORES_KEY = "lamma_scores";
    /** "auto" (the country's usual convention) or a {@link PrayerTimes.Method} name such as JAFARI. */
    public static final String METHOD_KEY = "lamma_method";
    /** Minutes added to Fajr, Dhuhr, Asr, Maghrib and Isha, as "0,0,0,2,0", to match the local mosque. */
    public static final String OFFSETS_KEY = "lamma_offsets";
    /** -1, 0 or 1: the Hijri day against the Umm al-Qura table (see LammaOccasion). */
    public static final String HIJRI_KEY = "lamma_hijri_shift";
    /** "auto" (the default), "live" or "still": whether Home's backdrop moves. */
    public static final String BACKDROP_KEY = "lamma_backdrop";
    /** Below this much memory a TV gets the still backdrop unless its owner says otherwise. */
    public static final long LIVE_BACKDROP_MIN_BYTES = 1_600L * 1024 * 1024;
    private static final String IFTAR_SHOWN_KEY = "lamma_iftar_shown";

    /** How long before Maghrib the iftar screen takes over Home, and before Fajr the suhoor one. */
    public static final int IFTAR_LEAD_MINUTES = 10;
    public static final int SUHOOR_LEAD_MINUTES = 15;

    private static final String[] PRAYER_AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String[] PRAYER_EN = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};

    private Lamma() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String country(Context context) {
        return prefs(context).getString(COUNTRY_KEY, "");
    }

    /** The chosen city, or the first city of the chosen country, or null before a country is chosen. */
    public static Cities.City city(Context context) {
        return Cities.find(country(context), prefs(context).getString(CITY_KEY, ""));
    }

    public static ZoneId zone(String country) {
        switch (country) {
            case "IQ": return ZoneId.of("Asia/Baghdad");
            case "AE": return ZoneId.of("Asia/Dubai");
            case "OM": return ZoneId.of("Asia/Muscat");
            case "SA": return ZoneId.of("Asia/Riyadh");
            case "JO": return ZoneId.of("Asia/Amman");
            case "LB": return ZoneId.of("Asia/Beirut");
            case "SY": return ZoneId.of("Asia/Damascus");
            case "BH": return ZoneId.of("Asia/Bahrain");
            case "QA": return ZoneId.of("Asia/Qatar");
            case "KW": return ZoneId.of("Asia/Kuwait");
            default: return null;
        }
    }

    /**
     * Where a Home tile stands by default: Lamma's games first (dominoes, Mheibes, the wheel), every other
     * app after them in the launcher's usual order. The family can still move any tile where they like.
     */
    public static int tileRank(String activityClass) {
        if ("tv.lamma.games.Domino".equals(activityClass)) return 0;
        if ("tv.lamma.games.Mheibes".equals(activityClass)) return 1;
        if ("tv.lamma.games.Charades".equals(activityClass)) return 2;
        if ("tv.lamma.games.Proverbs".equals(activityClass)) return 3;
        if ("tv.lamma.games.Wheel".equals(activityClass)) return 4;
        return 9;
    }

    public static String backdropChoice(Context context) {
        String saved = prefs(context).getString(BACKDROP_KEY, "auto");
        return "live".equals(saved) || "still".equals(saved) ? saved : "auto";
    }

    /** What "auto" means on this TV: moving on a TV with memory to spare, still on a small one. */
    public static boolean autoBackdropIsLive(Context context) {
        android.app.ActivityManager am =
                (android.app.ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return false;
        android.app.ActivityManager.MemoryInfo info = new android.app.ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return !am.isLowRamDevice() && info.totalMem >= LIVE_BACKDROP_MIN_BYTES;
    }

    /** Whether Home's backdrop should animate, after the owner's choice and the TV's size. */
    public static boolean liveBackdrop(Context context) {
        String choice = backdropChoice(context);
        return "auto".equals(choice) ? autoBackdropIsLive(context) : "live".equals(choice);
    }

    public static boolean arabic(Context context) {
        return "ar".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    public static String prayerName(Context context, int index) {
        return (arabic(context) ? PRAYER_AR : PRAYER_EN)[index];
    }

    /** The owner's calculation method, or the country's usual one. */
    public static PrayerTimes.Method method(Context context, String country) {
        try {
            return PrayerTimes.Method.valueOf(prefs(context).getString(METHOD_KEY, "auto"));
        } catch (IllegalArgumentException e) {
            return PrayerTimes.methodFor(country);
        }
    }

    /** The five minute adjustments (Fajr, Dhuhr, Asr, Maghrib, Isha); zeros when unset or unreadable. */
    public static int[] offsets(Context context) {
        int[] out = new int[5];
        String[] parts = prefs(context).getString(OFFSETS_KEY, "").split(",");
        if (parts.length != 5) return out;
        try {
            for (int i = 0; i < 5; i++) out[i] = Math.max(-30, Math.min(30, Integer.parseInt(parts[i].trim())));
        } catch (NumberFormatException e) {
            return new int[5];
        }
        return out;
    }

    public static int hijriShift(Context context) {
        return Math.max(-1, Math.min(1, prefs(context).getInt(HIJRI_KEY, 0)));
    }

    /** A day's times in the chosen city with the owner's method and adjustments, or null. */
    public static int[] times(Context context, LocalDate date) {
        Cities.City city = city(context);
        if (city == null) return null;
        int[] times = PrayerTimes.minutes(date, city.latitude, city.longitude, zone(city.country),
                method(context, city.country));
        if (times == null) return null;
        int[] offsets = offsets(context);
        int[] which = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int i = 0; i < 5; i++) times[which[i]] += offsets[i];
        return times;
    }

    /** Today's times in the chosen city as local minutes of the day, or null before a country is chosen. */
    public static int[] todayTimes(Context context) {
        Cities.City city = city(context);
        return city == null ? null : times(context, LocalDate.now(zone(city.country)));
    }

    /** The next prayer's name and time, {@code {"Maghrib", "17:12"}}, or null before a country is chosen. */
    public static String[] nextPrayer(Context context) {
        Cities.City city = city(context);
        int[] times = todayTimes(context);
        if (city == null || times == null) return null;
        ZoneId zone = zone(city.country);
        int now = LocalTime.now(zone).toSecondOfDay() / 60;
        int next = PrayerTimes.next(times, now);
        int minute;
        if (next < 0) {
            // After Isha the next prayer is tomorrow's Fajr.
            int[] tomorrow = times(context, LocalDate.now(zone).plusDays(1));
            if (tomorrow == null) return null;
            next = PrayerTimes.FAJR;
            minute = tomorrow[PrayerTimes.FAJR];
        } else {
            minute = times[next];
        }
        return new String[]{prayerName(context, next), PrayerTimes.clock(minute)};
    }

    private static boolean debuggable(Context context) {
        return (context.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    /**
     * The minute of the day in the zone. A debug build can be told a minute to pretend it is
     * (lamma_test_minute), which is how the adhan and the iftar countdown are watched without waiting.
     */
    static int nowMinute(Context context, ZoneId zone) {
        int test = debuggable(context) ? prefs(context).getInt("lamma_test_minute", -1) : -1;
        return test >= 0 && test < 24 * 60 ? test : LocalTime.now(zone).toSecondOfDay() / 60;
    }

    /**
     * Today in the zone. A debug build can be told a day to pretend it is (lamma_test_date, yyyy-MM-dd),
     * which is how an occasion such as the UAE National Day is checked before it comes. Release ignores it.
     */
    static LocalDate today(Context context, ZoneId zone) {
        if (debuggable(context)) {
            String test = prefs(context).getString("lamma_test_date", "");
            try {
                if (!test.isEmpty()) return LocalDate.parse(test);
            } catch (RuntimeException ignored) {
                // a malformed test date means the real one
            }
        }
        return LocalDate.now(zone);
    }

    public static boolean ramadan(Context context, LocalDate date) {
        // Debug builds only: pretend it is Ramadan (lamma_test_ramadan).
        if (debuggable(context) && prefs(context).getBoolean("lamma_test_ramadan", false)) return true;
        try {
            return HijrahDate.from(date.plusDays(hijriShift(context))).get(ChronoField.MONTH_OF_YEAR) == 9;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Called by Home about once a minute while it is on screen. In Ramadan, ten minutes before Maghrib
     * (and a quarter of an hour before Fajr), opens the full-screen countdown, once for each of the two a day.
     */
    public static void onHomeTick(Activity home) {
        Cities.City city = city(home);
        if (city == null) return;
        ZoneId zone = zone(city.country);
        LocalDate today = LocalDate.now(zone);
        int now = nowMinute(home, zone);
        LammaAdhan.onTick(home, today, now);
        if (!ramadan(home, today)) return;
        int[] times = todayTimes(home);
        if (times == null) return;
        int kind;
        if (now >= times[PrayerTimes.MAGHRIB] - IFTAR_LEAD_MINUTES && now < times[PrayerTimes.MAGHRIB]) {
            kind = PrayerTimes.MAGHRIB;
        } else if (now >= times[PrayerTimes.FAJR] - SUHOOR_LEAD_MINUTES && now < times[PrayerTimes.FAJR]) {
            kind = PrayerTimes.FAJR;
        } else {
            return;
        }
        String mark = String.format(Locale.ROOT, "%s/%d", today, kind);
        SharedPreferences prefs = prefs(home);
        if (mark.equals(prefs.getString(IFTAR_SHOWN_KEY, ""))) return;
        prefs.edit().putString(IFTAR_SHOWN_KEY, mark).apply();
        home.startActivity(new Intent(home, IftarActivity.class).putExtra(IftarActivity.EXTRA_KIND, kind));
    }
}
