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

    /** Today's times in the chosen city as local minutes of the day, or null before a country is chosen. */
    public static int[] todayTimes(Context context) {
        Cities.City city = city(context);
        if (city == null) return null;
        ZoneId zone = zone(city.country);
        return PrayerTimes.minutes(LocalDate.now(zone), city.latitude, city.longitude, zone,
                PrayerTimes.methodFor(city.country));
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
            int[] tomorrow = PrayerTimes.minutes(LocalDate.now(zone).plusDays(1), city.latitude, city.longitude,
                    zone, PrayerTimes.methodFor(city.country));
            if (tomorrow == null) return null;
            next = PrayerTimes.FAJR;
            minute = tomorrow[PrayerTimes.FAJR];
        } else {
            minute = times[next];
        }
        return new String[]{prayerName(context, next), PrayerTimes.clock(minute)};
    }

    public static boolean ramadan(LocalDate date) {
        try {
            return HijrahDate.from(date).get(ChronoField.MONTH_OF_YEAR) == 9;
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
        if (!ramadan(today)) return;
        int[] times = todayTimes(home);
        if (times == null) return;
        int now = LocalTime.now(zone).toSecondOfDay() / 60;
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
