package tv.lamma.core;

import java.time.Instant;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import org.junit.Test;
import static org.junit.Assert.*;

public class LammaOccasionTest {
    @Test public void hijriMilestonesAreInclusiveAndAdvanceAfterwards() {
        LocalDate ramadan = LocalDate.from(HijrahDate.of(1448, 9, 1));
        LocalDate fitr = LocalDate.from(HijrahDate.of(1448, 10, 1));
        LocalDate adha = LocalDate.from(HijrahDate.of(1448, 12, 10));
        assertEquals(ramadan, LammaOccasion.next(ramadan.minusDays(1)).date);
        assertEquals(LammaOccasion.Kind.RAMADAN, LammaOccasion.next(ramadan).kind);
        assertEquals(fitr, LammaOccasion.next(ramadan.plusDays(1)).date);
        assertEquals(LammaOccasion.Kind.FITR, LammaOccasion.next(fitr).kind);
        assertEquals(adha, LammaOccasion.next(fitr.plusDays(1)).date);
        assertEquals(LammaOccasion.Kind.ADHA, LammaOccasion.next(adha).kind);
    }

    @Test public void newYearChangesAtLocalMidnight() {
        Instant moment = Instant.parse("2026-12-31T20:30:00Z");
        LocalDate kuwait = moment.atZone(LammaOccasion.zone("KW")).toLocalDate();
        LocalDate dubai = moment.atZone(LammaOccasion.zone("AE")).toLocalDate();
        assertEquals(kuwait, LammaOccasion.next(kuwait).date);
        assertEquals(LammaOccasion.Kind.YEAR_END, LammaOccasion.next(kuwait).kind);
        assertEquals(LammaOccasion.Kind.RAMADAN, LammaOccasion.next(dubai).kind);
        assertNull(LammaOccasion.zone(""));
    }

    @Test public void seasonsStartAndEndOnTheirDays() {
        LocalDate ramadan = LocalDate.from(HijrahDate.of(1448, 9, 1));
        LocalDate fitr = LocalDate.from(HijrahDate.of(1448, 10, 1));
        LocalDate adha = LocalDate.from(HijrahDate.of(1448, 12, 10));
        assertNull(LammaOccasion.season(ramadan.minusDays(1)));
        assertEquals("ramadan", LammaOccasion.season(ramadan));
        assertEquals("ramadan", LammaOccasion.season(fitr.minusDays(1)));
        assertEquals("eid", LammaOccasion.season(fitr));
        assertEquals("eid", LammaOccasion.season(fitr.plusDays(2)));
        assertNull(LammaOccasion.season(fitr.plusDays(3)));
        assertNull(LammaOccasion.season(adha.minusDays(1)));
        assertEquals("eid", LammaOccasion.season(adha));
        assertEquals("eid", LammaOccasion.season(adha.plusDays(3)));
        assertNull(LammaOccasion.season(adha.plusDays(4)));
        assertEquals("newyear", LammaOccasion.season(LocalDate.of(2026, 12, 31)));
        assertEquals("newyear", LammaOccasion.season(LocalDate.of(2027, 1, 1)));
        assertNull(LammaOccasion.season(LocalDate.of(2027, 1, 2)));
        assertNull(LammaOccasion.season(LocalDate.of(2026, 11, 25)));
    }

    @Test public void uaeNationalDayIsTheNextOccasionOnlyInTheUae() {
        LocalDate before = LocalDate.of(2026, 11, 28);
        LammaOccasion uae = LammaOccasion.next(before, 0, "AE");
        assertEquals(LammaOccasion.Kind.NATIONAL_DAY, uae.kind);
        assertEquals(LocalDate.of(2026, 12, 2), uae.date);
        // Same day elsewhere: the shared calendar, unchanged.
        assertEquals(LammaOccasion.next(before, 0).kind, LammaOccasion.next(before, 0, "IQ").kind);
        assertNotEquals(LammaOccasion.Kind.NATIONAL_DAY, LammaOccasion.next(before, 0, "KW").kind);
        // On the day itself it is still the occasion ("today"); the day after, the next one takes over.
        assertEquals(LocalDate.of(2026, 12, 2), LammaOccasion.next(LocalDate.of(2026, 12, 2), 0, "AE").date);
        assertNotEquals(LammaOccasion.Kind.NATIONAL_DAY, LammaOccasion.next(LocalDate.of(2026, 12, 3), 0, "AE").kind);
    }

    @Test public void uaeNationalDayCountsFrom1971() {
        assertEquals(55, LammaOccasion.uaeNationalDayNumber(2026));
        assertEquals(56, LammaOccasion.uaeNationalDayNumber(2027));
    }

    @Test public void uaeNationalDayIsGreetedFromThe2ndToTheEndOfDecember() {
        assertFalse(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 1), "AE"));
        assertTrue(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 2), "AE"));
        assertTrue(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 3), "AE"));
        assertTrue(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 31), "AE"));
        assertFalse(LammaOccasion.nationalDay(LocalDate.of(2027, 1, 1), "AE"));
        assertTrue(LammaOccasion.nationalDay(LocalDate.of(2027, 12, 2), "AE"));
        assertFalse(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 2), "IQ"));
        assertFalse(LammaOccasion.nationalDay(LocalDate.of(2026, 12, 2), ""));
    }

    @Test public void uaeNationalBackdropStartsOn2December2026AndStays() {
        assertFalse(LammaOccasion.nationalBackdrop(LocalDate.of(2026, 12, 1), "AE"));
        assertTrue(LammaOccasion.nationalBackdrop(LocalDate.of(2026, 12, 2), "AE"));
        assertTrue(LammaOccasion.nationalBackdrop(LocalDate.of(2027, 1, 15), "AE"));
        assertTrue(LammaOccasion.nationalBackdrop(LocalDate.of(2028, 6, 1), "AE"));
        assertFalse(LammaOccasion.nationalBackdrop(LocalDate.of(2027, 1, 15), "IQ"));
    }

    @Test public void aShiftMovesHijriDaysButNotNewYear() {
        LocalDate ramadan = LocalDate.from(HijrahDate.of(1448, 9, 1));
        // The local month began a day later than the table: the eve is not Ramadan yet, and it is a day away.
        assertNull(LammaOccasion.season(ramadan, -1));
        assertEquals("ramadan", LammaOccasion.season(ramadan.plusDays(1), -1));
        assertEquals(ramadan.plusDays(1), LammaOccasion.next(ramadan, -1).date);
        // A day earlier than the table.
        assertEquals("ramadan", LammaOccasion.season(ramadan.minusDays(1), 1));
        assertEquals(ramadan.minusDays(1), LammaOccasion.next(ramadan.minusDays(2), 1).date);
        assertEquals("newyear", LammaOccasion.season(LocalDate.of(2026, 12, 31), 1));
        assertNull(LammaOccasion.season(LocalDate.of(2027, 1, 2), -1));
    }
}
