package com.gathin.tvhome;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

final class LammaOccasion {
    enum Kind { YEAR_END, RAMADAN, FITR, ADHA }

    final Kind kind;
    final LocalDate date;

    private LammaOccasion(Kind kind, LocalDate date) {
        this.kind = kind;
        this.date = date;
    }

    static ZoneId zone(String country) {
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

    static LammaOccasion next(LocalDate today) {
        LammaOccasion best = new LammaOccasion(Kind.YEAR_END, LocalDate.of(today.getYear(), 12, 31));
        try {
            int year = HijrahDate.from(today).get(ChronoField.YEAR);
            for (int y = year; y <= year + 1; y++) {
                best = earlier(best, today, Kind.RAMADAN, y, 9, 1);
                best = earlier(best, today, Kind.FITR, y, 10, 1);
                best = earlier(best, today, Kind.ADHA, y, 12, 10);
            }
        } catch (DateTimeException ignored) {
            // The platform's Umm al-Qura table covers a finite range of years.
        }
        return best;
    }

    private static LammaOccasion earlier(LammaOccasion best, LocalDate today, Kind kind,
                                         int year, int month, int day) {
        LocalDate candidate = LocalDate.from(HijrahDate.of(year, month, day));
        return !candidate.isBefore(today) && candidate.isBefore(best.date)
                ? new LammaOccasion(kind, candidate) : best;
    }
}
