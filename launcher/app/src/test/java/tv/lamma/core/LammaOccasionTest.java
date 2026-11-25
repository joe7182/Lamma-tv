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
