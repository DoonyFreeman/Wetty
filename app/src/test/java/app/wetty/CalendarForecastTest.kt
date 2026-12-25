package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CalendarForecastTest {
    private val lastStart = LocalDate.of(2026, 12, 4)
    private val history = listOf(84L, 55L, 28L, 0L).map { offset ->
        val start = lastStart.minusDays(offset)
        Period(start, start.plusDays(4))
    }

    @Test fun projectsOneCycleAcrossNewYearFromRecentConfirmedHistory() {
        val forecast = checkNotNull(history.calendarForecast(lastStart.plusDays(21)))
        assertEquals(LocalDate.of(2026, 12, 31)..LocalDate.of(2027, 1, 6), forecast.period)
        assertEquals(LocalDate.of(2026, 12, 11)..LocalDate.of(2026, 12, 18), forecast.fertile)
    }

    @Test fun estimateNeverMarksPastDaysAsPredictedBleedingAndExpiresAfterLatestExpectedStart() {
        val january1 = LocalDate.of(2027, 1, 1)
        assertEquals(january1..january1.plusDays(5), history.calendarForecast(january1)?.period)
        assertNull(history.calendarForecast(january1.plusDays(2)))
    }

    @Test fun noForecastWithShortOrIrregularHistoryOrUnconfirmedEnd() {
        val today = lastStart.plusDays(21)
        assertNull(history.drop(1).calendarForecast(today))
        assertNull((history.dropLast(1) + history.last().copy(end = null)).calendarForecast(today))
        assertNull((listOf(history.first().let { Period(it.start.minusDays(9), it.end!!.minusDays(9)) }) +
            history.drop(1)).calendarForecast(today))
        val variable = listOf(88L, 53L, 28L, 0L).map { offset ->
            val start = lastStart.minusDays(offset)
            Period(start, start.plusDays(4))
        }
        assertNull(variable.calendarForecast(today))
    }

    @Test fun aRecordedStartInvalidatesThePreviousEstimate() {
        val start = LocalDate.of(2026, 12, 31)
        assertEquals(CalendarEstimate.Period, history.calendarForecast(start)?.estimateOn(start))
        assertNull((history + Period(start)).calendarForecast(start))
    }

    @Test fun confirmedBleedingTakesPriorityAndCannotOverlapTheFertileEstimate() {
        val extended = history.dropLast(1) + history.last().copy(end = lastStart.plusDays(6))
        val forecast = checkNotNull(extended.calendarForecast(lastStart.plusDays(21)))
        assertNull(forecast.estimateOn(lastStart.plusDays(6)))
        assertEquals(CalendarEstimate.Fertile, forecast.estimateOn(lastStart.plusDays(7)))
    }
}
