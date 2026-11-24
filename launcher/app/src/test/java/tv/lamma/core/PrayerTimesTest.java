package tv.lamma.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;

public class PrayerTimesTest {

    private static final ZoneId BAGHDAD = ZoneId.of("Asia/Baghdad");

    @Test
    public void timesComeInOrder() {
        for (int month = 1; month <= 12; month++) {
            int[] t = PrayerTimes.minutes(LocalDate.of(2027, month, 15), 33.3152, 44.3661, BAGHDAD,
                    PrayerTimes.Method.MWL);
            assertNotNull(t);
            for (int i = 1; i < t.length; i++) assertTrue("month " + month + " index " + i, t[i] > t[i - 1]);
        }
    }

    /** Published sunset for Baghdad on the March equinox is close to 18:14 local time. */
    @Test
    public void baghdadEquinoxMaghrib() {
        int[] t = PrayerTimes.minutes(LocalDate.of(2027, 3, 20), 33.3152, 44.3661, BAGHDAD, PrayerTimes.Method.MWL);
        assertEquals(18 * 60 + 14, t[PrayerTimes.MAGHRIB], 4);
        assertEquals(12 * 60 + 10, t[PrayerTimes.DHUHR], 4);
    }

    /** Makkah in mid Ramadan 1448 (late February 2027): Maghrib near 18:23, Fajr near 05:30. */
    @Test
    public void makkahRamadan() {
        int[] t = PrayerTimes.minutes(LocalDate.of(2027, 2, 22), 21.3891, 39.8579, ZoneId.of("Asia/Riyadh"),
                PrayerTimes.Method.UMM_AL_QURA);
        assertEquals(18 * 60 + 23, t[PrayerTimes.MAGHRIB], 4);
        assertEquals(5 * 60 + 30, t[PrayerTimes.FAJR], 5);
        assertEquals(t[PrayerTimes.MAGHRIB] + 90, t[PrayerTimes.ISHA]);
    }

    @Test
    public void basraBreaksFastBeforeMosul() {
        LocalDate day = LocalDate.of(2027, 2, 20);
        int basra = PrayerTimes.minutes(day, 30.5085, 47.7804, BAGHDAD, PrayerTimes.Method.MWL)[PrayerTimes.MAGHRIB];
        int mosul = PrayerTimes.minutes(day, 36.3489, 43.1577, BAGHDAD, PrayerTimes.Method.MWL)[PrayerTimes.MAGHRIB];
        assertTrue(mosul - basra >= 8);
    }

    @Test
    public void jafariMaghribIsLater() {
        LocalDate day = LocalDate.of(2027, 2, 20);
        int sunset = PrayerTimes.minutes(day, 32.0, 44.335, BAGHDAD, PrayerTimes.Method.MWL)[PrayerTimes.MAGHRIB];
        int jafari = PrayerTimes.minutes(day, 32.0, 44.335, BAGHDAD, PrayerTimes.Method.JAFARI)[PrayerTimes.MAGHRIB];
        assertTrue(jafari - sunset >= 10 && jafari - sunset <= 20);
    }

    @Test
    public void nextSkipsSunriseAndEndsAfterIsha() {
        int[] t = {300, 380, 730, 930, 1080, 1170};
        assertEquals(PrayerTimes.FAJR, PrayerTimes.next(t, 0));
        assertEquals(PrayerTimes.DHUHR, PrayerTimes.next(t, 350));
        assertEquals(PrayerTimes.MAGHRIB, PrayerTimes.next(t, 1080));
        assertEquals(-1, PrayerTimes.next(t, 1171));
        assertEquals("17:05", PrayerTimes.clock(1025));
    }

    @Test
    public void everyCountryHasADefaultCity() {
        for (String c : new String[]{"IQ", "AE", "OM", "SA", "JO", "LB", "SY", "BH", "QA", "KW"}) {
            assertNotNull(c, Cities.find(c, ""));
            assertEquals(Cities.of(c).get(0).id, Cities.find(c, "nowhere").id);
        }
        assertEquals("basra", Cities.find("IQ", "basra").id);
    }
}
