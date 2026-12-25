package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CyclesTest {
    @Test fun recordedPeriodIsClippedAtWeekAndMonthBoundaries() {
        val start = LocalDate.of(2026, 12, 27)
        val end = LocalDate.of(2027, 1, 2)
        val period = Period(start, end)

        assertEquals(start..start, period.recordedDaysWithin(start.minusDays(6), start))
        val decemberEnd = LocalDate.of(2026, 12, 31)
        val januaryStart = LocalDate.of(2027, 1, 1)
        assertEquals(start.plusDays(1)..decemberEnd, period.recordedDaysWithin(start.plusDays(1), decemberEnd))
        assertEquals(januaryStart..end, period.recordedDaysWithin(januaryStart, end.plusDays(1)))
        assertNull(period.recordedDaysWithin(end.plusDays(1), end.plusDays(7)))
    }

    @Test fun missingEndMarksOnlyTheStart() {
        val leapDay = LocalDate.of(2024, 2, 29)
        val period = Period(leapDay)

        assertEquals(leapDay..leapDay, period.recordedDaysWithin(leapDay.minusDays(2), leapDay.plusDays(2)))
        assertNull(period.recordedDaysWithin(leapDay.plusDays(1), leapDay.plusDays(2)))
    }

    private val today = LocalDate.of(2026, 12, 19)

    @Test fun lengthsUseAdjacentStartsIncludingCyclesWithinTheSameMonth() {
        val periods = listOf("2026-09-18", "2026-10-19", "2026-11-18", "2026-11-30", "2026-12-18")
            .map { Period(LocalDate.parse(it)) }
        val cycles = periods.completedCycles(today, AnalyticsRange.Quarter)
        assertEquals(periods.subList(1, 4), cycles.map { it.period })
        assertEquals(listOf(30L, 12L, 18L), cycles.map { it.days })
        assertEquals(4, periods.completedCycles(today, AnalyticsRange.All).size)
        assertTrue(periods.take(1).completedCycles(today, AnalyticsRange.All).isEmpty())
    }

    @Test fun dayOfCycleUsesTheStartOnOrBeforeTheSelectedDate() {
        val lastYear = Period(LocalDate.of(2025, 12, 30))
        val next = Period(LocalDate.of(2026, 1, 28))
        val profile = Profile(null, listOf(lastYear, next))
        assertEquals(3L, profile.dayOn(LocalDate.of(2026, 1, 1)))
        assertEquals(1L, profile.dayOn(next.start))
        assertNull(profile.dayOn(lastYear.start.minusDays(1)))
    }

    @Test fun rejectsOverlappingDuplicateReversedOrFutureDates() {
        val start = today.minusDays(30)
        val period = Period(start, start.plusDays(4))
        val other = Period(today.minusDays(2))
        val history = listOf(period, other)
        assertEquals(5L, period.bleedingDays)
        assertNull(other.bleedingDays)
        assertNotNull(history.periodError(period, null, today))
        assertNotNull(history.periodError(Period(start.plusDays(3)), null, today))
        assertNotNull(history.periodError(period.copy(end = other.start), period, today))
        assertNotNull(history.periodError(Period(start, start.minusDays(1)), period, today))
        assertNotNull(history.periodError(Period(today.plusDays(1)), null, today))
        assertNull(history.periodError(period, period, today))
    }
}
