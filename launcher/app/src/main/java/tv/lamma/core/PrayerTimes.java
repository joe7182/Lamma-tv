package tv.lamma.core;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The five prayer times and sunrise for a place, computed offline from the sun's position (NOAA's
 * general solar equations, the same ones the launcher's sky backdrop uses). Accurate to about two
 * minutes, so every screen that shows these times labels them as estimates. Pure maths, no Android.
 */
public final class PrayerTimes {

    public static final int FAJR = 0, SUNRISE = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;

    /** A calculation convention: twilight angles for Fajr and Isha, or a fixed Isha delay after Maghrib. */
    public enum Method {
        MWL(18, 17, 0, 0.833),
        UMM_AL_QURA(18.5, 0, 90, 0.833),
        EGYPT(19.5, 17.5, 0, 0.833),
        GULF(19.5, 0, 90, 0.833),
        KUWAIT(18, 17.5, 0, 0.833),
        QATAR(18, 0, 90, 0.833),
        DUBAI(18.2, 18.2, 0, 0.833),
        JORDAN(18, 18, 0, 0.833),
        /** Maghrib when the sun is 4 degrees below the horizon. */
        JAFARI(16, 14, 0, 4);

        final double fajrAngle, ishaAngle, maghribAngle;
        final int ishaMinutes;

        Method(double fajrAngle, double ishaAngle, int ishaMinutes, double maghribAngle) {
            this.fajrAngle = fajrAngle;
            this.ishaAngle = ishaAngle;
            this.ishaMinutes = ishaMinutes;
            this.maghribAngle = maghribAngle;
        }
    }

    private PrayerTimes() {
    }

    /** The convention most mosques of a country follow; MWL when the country is not one of Lamma's ten. */
    public static Method methodFor(String country) {
        switch (country == null ? "" : country) {
            case "SA": return Method.UMM_AL_QURA;
            case "AE": return Method.DUBAI;
            case "OM":
            case "BH": return Method.GULF;
            case "KW": return Method.KUWAIT;
            case "QA": return Method.QATAR;
            case "JO": return Method.JORDAN;
            case "LB":
            case "SY": return Method.EGYPT;
            default: return Method.MWL;
        }
    }

    /**
     * Local minutes of the day for {@code {fajr, sunrise, dhuhr, asr, maghrib, isha}}, or null where the sun
     * does not reach one of the angles that day (high latitudes).
     */
    public static int[] minutes(LocalDate date, double latitude, double longitude, ZoneId zone, Method method) {
        double g = 2 * Math.PI / 365 * (date.getDayOfYear() - 1 + 0.5);
        double eqTime = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g)
                - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g)
                - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g)
                - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double lat = Math.toRadians(latitude);
        int offset = zone.getRules().getOffset(date.atTime(12, 0)).getTotalSeconds() / 60;
        double noon = 720 - 4 * longitude - eqTime + offset;

        double fajr = hourAngle(lat, decl, -method.fajrAngle);
        double rise = hourAngle(lat, decl, -0.833);
        double maghrib = hourAngle(lat, decl, -method.maghribAngle);
        // Asr (Shafi'i, Maliki, Hanbali and Jafari): a shadow as long as the object plus its noon shadow.
        double asrAltitude = Math.toDegrees(Math.atan(1 / (1 + Math.tan(Math.abs(lat - decl)))));
        double asr = hourAngle(lat, decl, asrAltitude);
        double isha = method.ishaMinutes > 0 ? 0 : hourAngle(lat, decl, -method.ishaAngle);
        if (Double.isNaN(fajr) || Double.isNaN(rise) || Double.isNaN(maghrib) || Double.isNaN(asr)
                || Double.isNaN(isha)) {
            return null;
        }
        int maghribMinute = (int) Math.round(noon + 4 * maghrib);
        return new int[]{
                (int) Math.round(noon - 4 * fajr),
                (int) Math.round(noon - 4 * rise),
                // One minute past the sun's highest point, the usual convention.
                (int) Math.round(noon) + 1,
                (int) Math.round(noon + 4 * asr),
                maghribMinute,
                method.ishaMinutes > 0 ? maghribMinute + method.ishaMinutes : (int) Math.round(noon + 4 * isha)};
    }

    /** Degrees of hour angle at which the sun stands at {@code altitude} degrees; NaN when it never does. */
    private static double hourAngle(double lat, double decl, double altitude) {
        double cos = (Math.sin(Math.toRadians(altitude)) - Math.sin(lat) * Math.sin(decl))
                / (Math.cos(lat) * Math.cos(decl));
        return cos > 1 || cos < -1 ? Double.NaN : Math.toDegrees(Math.acos(cos));
    }

    /** The index of the first prayer (sunrise skipped) at or after {@code nowMinute}, or -1 after Isha. */
    public static int next(int[] times, int nowMinute) {
        for (int i = 0; i < times.length; i++) {
            if (i != SUNRISE && times[i] >= nowMinute) return i;
        }
        return -1;
    }

    /** {@code 17:05} for minute 1025. */
    public static String clock(int minute) {
        int m = ((minute % 1440) + 1440) % 1440;
        return String.format(java.util.Locale.ROOT, "%d:%02d", m / 60, m % 60);
    }
}
