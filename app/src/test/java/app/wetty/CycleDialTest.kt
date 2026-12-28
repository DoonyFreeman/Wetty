package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CycleDialTest {
    private val first = LocalDate.of(2026, 12, 4)
    private val today = first.plusDays(22)
    private val estimate = CalendarForecast(
        first.plusDays(27)..first.plusDays(34), first.plusDays(7)..first.plusDays(14)
    )
    private val periods = listOf(Period(first.minusDays(28), first.minusDays(24)), Period(first, first.plusDays(4)))

    @Test fun shortHistoriesKeepAFullDialWithoutInventingDates() {
        for (length in listOf(1, 3, 10, 28, 45, 60)) {
            val window = CycleDialWindow(first, first.plusDays(length - 1L))
            val ticks = window.tickDates()
            assertTrue(ticks.size >= 48)
            assertEquals(List(length) { first.plusDays(it.toLong()) }, ticks.filterNotNull())
            ticks.forEachIndexed { index, date ->
                if (date != null) assertEquals(date, window.dateAtAngle(360.0 * index / ticks.size))
            }
        }
    }

    @Test fun historicalRingEndsBeforeNextRecordedCycle() {
        val window = periods.cycleDialWindow(first.minusDays(2), today, estimate)!!
        assertEquals(first.minusDays(28), window.first)
        assertEquals(first.minusDays(1), window.last)
        assertNull(periods.cycleDialWindow(first.minusDays(29), today, estimate))
    }

    @Test fun currentRingUsesOnlyActualDaysAndVisibleForecastDates() {
        assertEquals(today, periods.cycleDialWindow(today, today, null)?.last)
        assertEquals(LocalDate.of(2027, 1, 7), periods.cycleDialWindow(today, today, estimate)?.last)
    }

    @Test fun rotationAndTouchMapFirstAndLastDates() {
        val window = CycleDialWindow(first, first.plusDays(27))
        assertEquals(first, window.dateAtAngle(-1.0))
        assertEquals(first.plusDays(7), window.dateAtAngle(90.0))
        assertEquals(window.last, window.dateAtAngle(window.angleOf(window.last).toDouble()))
        assertEquals(first, window.dateAtAngle(360.0))
        assertEquals(first, CycleDialWindow(first, first).dateAtAngle(180.0))
    }

    @Test fun recordedPeriodTakesPrecedenceOverAnEstimate() {
        val overlapping = CalendarForecast(first..first.plusDays(30), null)
        val day = periods.cycleDate(first.plusDays(1), overlapping)
        assertEquals(periods.last(), day.recorded)
        assertNull(day.estimate)
        assertEquals(CalendarEstimate.Period, periods.cycleDate(first.plusDays(8), overlapping).estimate)
        assertNull(periods.cycleDate(first.plusDays(8), null).estimate)
    }
}
