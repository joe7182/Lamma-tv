package tv.lamma.core;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/**
 * The next occasion the family is waiting for (Ramadan, the two Eids, New Year's Eve, and in the UAE its
 * National Day), and the season a day
 * falls in. Hijri days come from the platform's Umm al-Qura table; where the moon is sighted locally the
 * month may begin a day earlier or later, so both take a shift in days: +1 when the local month began a
 * day earlier than the table says, -1 when it began a day later.
 */
public final class LammaOccasion {
    public enum Kind { YEAR_END, RAMADAN, FITR, ADHA, NATIONAL_DAY }

    public final Kind kind;
    public final LocalDate date;

    private LammaOccasion(Kind kind, LocalDate date) {
        this.kind = kind;
        this.date = date;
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

    /** The Hijri date of a day, after the shift. */
    public static HijrahDate hijri(LocalDate day, int shift) {
        return HijrahDate.from(day.plusDays(shift));
    }

    public static LammaOccasion next(LocalDate today) {
        return next(today, 0);
    }

    public static LammaOccasion next(LocalDate today, int shift) {
        LammaOccasion best = new LammaOccasion(Kind.YEAR_END, LocalDate.of(today.getYear(), 12, 31));
        try {
            int year = hijri(today, shift).get(ChronoField.YEAR);
            for (int y = year; y <= year + 1; y++) {
                best = earlier(best, today, Kind.RAMADAN, y, 9, 1, shift);
                best = earlier(best, today, Kind.FITR, y, 10, 1, shift);
                best = earlier(best, today, Kind.ADHA, y, 12, 10, shift);
            }
        } catch (DateTimeException ignored) {
            // The platform's Umm al-Qura table covers a finite range of years.
        }
        return best;
    }

    /**
     * The next occasion for a family in {@code country}: the shared ones above, and for the UAE also
     * Eid Al Etihad, the National Day on 2 December.
     */
    public static LammaOccasion next(LocalDate today, int shift, String country) {
        LammaOccasion best = next(today, shift);
        if ("AE".equals(country)) {
            LocalDate day = LocalDate.of(today.getYear(), 12, 2);
            if (day.isBefore(today)) day = day.plusYears(1);
            if (day.isBefore(best.date)) best = new LammaOccasion(Kind.NATIONAL_DAY, day);
        }
        return best;
    }

    /** Which Eid Al Etihad a year's 2 December is: the union was declared on 2 December 1971, so 2026 is the 55th. */
    public static int uaeNationalDayNumber(int year) {
        return year - 1971;
    }

    /**
     * Whether today is a national-day celebration for the family's country. For the UAE: Eid Al Etihad,
     * greeted from 2 December to the end of the month (Yousif's choice: the whole month, not only the two
     * holiday days). No other country has one yet.
     */
    public static boolean nationalDay(LocalDate today, String country) {
        return "AE".equals(country) && today.getMonthValue() == 12 && today.getDayOfMonth() >= 2;
    }

    /** The first day of the UAE's Eid Al Etihad backdrop. From then on it is the UAE's backdrop for good. */
    public static final LocalDate UAE_BACKDROP_FROM = LocalDate.of(2026, 12, 2);

    /** Whether the family's country shows its national backdrop (theme pictures ae-national-*.jpg) today. */
    public static boolean nationalBackdrop(LocalDate today, String country) {
        return "AE".equals(country) && !today.isBefore(UAE_BACKDROP_FROM);
    }

    public static String season(LocalDate today) {
        return season(today, 0);
    }

    /**
     * The season the day falls in, for the seasonal backdrop: "ramadan" for the whole month, "eid" for the
     * three days of Fitr and the four of Adha, "newyear" on the last day of the year and the first of the
     * next, otherwise null.
     */
    public static String season(LocalDate today, int shift) {
        if ((today.getMonthValue() == 12 && today.getDayOfMonth() == 31)
                || (today.getMonthValue() == 1 && today.getDayOfMonth() == 1)) {
            return "newyear";
        }
        try {
            HijrahDate hijri = hijri(today, shift);
            int month = hijri.get(ChronoField.MONTH_OF_YEAR), day = hijri.get(ChronoField.DAY_OF_MONTH);
            if (month == 9) return "ramadan";
            if (month == 10 && day <= 3) return "eid";
            if (month == 12 && day >= 10 && day <= 13) return "eid";
        } catch (DateTimeException ignored) {
            // Outside the table's years: no season.
        }
        return null;
    }

    private static LammaOccasion earlier(LammaOccasion best, LocalDate today, Kind kind,
                                         int year, int month, int day, int shift) {
        LocalDate candidate = LocalDate.from(HijrahDate.of(year, month, day)).minusDays(shift);
        return !candidate.isBefore(today) && candidate.isBefore(best.date)
                ? new LammaOccasion(kind, candidate) : best;
    }
}
