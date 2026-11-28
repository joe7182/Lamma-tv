package tv.lamma.core;

import java.time.LocalDate;
import org.junit.Test;
import static org.junit.Assert.*;

public class NationalDayTest {
    @Test public void celebratesTheTwoHolidayDaysOnUaeTvsOnly() {
        assertFalse(NationalDay.uae(LocalDate.of(2026, 12, 1), "Asia/Dubai"));
        assertTrue(NationalDay.uae(LocalDate.of(2026, 12, 2), "Asia/Dubai"));
        assertTrue(NationalDay.uae(LocalDate.of(2026, 12, 3), "Asia/Dubai"));
        assertFalse(NationalDay.uae(LocalDate.of(2026, 12, 4), "Asia/Dubai"));
        // Oman shares the clock but not the day; other zones never.
        assertFalse(NationalDay.uae(LocalDate.of(2026, 12, 2), "Asia/Muscat"));
        assertFalse(NationalDay.uae(LocalDate.of(2026, 12, 2), "Asia/Baghdad"));
    }

    @Test public void countsFrom1971() {
        assertEquals(55, NationalDay.number(2026));
        assertEquals(56, NationalDay.number(2027));
    }
}
