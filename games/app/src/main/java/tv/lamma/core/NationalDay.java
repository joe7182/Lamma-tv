package tv.lamma.core;

import java.time.LocalDate;

/**
 * The UAE National Day, Eid Al Etihad, for the games' lobby. The games app has no country setting of its
 * own (that lives in the home screen), so it goes by the TV's time zone: a TV set to Asia/Dubai is in the
 * UAE. Shown on the two days of the official holiday, 2 and 3 December.
 */
public final class NationalDay {

    public static final String UAE_ZONE = "Asia/Dubai";

    private NationalDay() {
    }

    /** Whether the lobby celebrates today on a TV in this time zone. */
    public static boolean uae(LocalDate today, String zoneId) {
        return UAE_ZONE.equals(zoneId) && today.getMonthValue() == 12
                && (today.getDayOfMonth() == 2 || today.getDayOfMonth() == 3);
    }

    /** Which Eid Al Etihad a year's is: the union was declared on 2 December 1971, so 2026 is the 55th. */
    public static int number(int year) {
        return year - 1971;
    }
}
