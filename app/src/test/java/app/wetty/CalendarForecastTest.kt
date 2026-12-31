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

    @Test fun acceptsTheDocumentedRegularityBoundaryAndRejectsAnExtraDayOfVariation() {
        fun withLengths(vararg lengths: Long): List<Period> {
            var start = lastStart.minusDays(lengths.sum())
            return listOf(Period(start, start.plusDays(4))) + lengths.map { length ->
                start = start.plusDays(length)
                Period(start, start.plusDays(4))
            }
        }
        val today = lastStart.plusDays(10)
        assertNotNull(withLengths(21, 28, 25).calendarForecast(today))
        assertNull(withLengths(21, 29, 25).calendarForecast(today))
        assertNull(withLengths(20, 25, 25).calendarForecast(today))
        assertNotNull(withLengths(28, 35, 30).calendarForecast(today))
        assertNull(withLengths(29, 36, 30).calendarForecast(today))
    }

    @Test fun requiresThreeRecordedDurationsAndDoesNotTreatMissingEndsAsZero() {
        val today = lastStart.plusDays(10)
        val missingOneEnd = history.mapIndexed { index, period ->
            if (index == 0) period.copy(end = null) else period
        }
        assertEquals(history.calendarForecast(today), missingOneEnd.calendarForecast(today))
        assertNull(missingOneEnd.mapIndexed { index, period ->
            if (index == 1) period.copy(end = null) else period
        }.calendarForecast(today))
        assertNull((history.dropLast(1) + history.last().copy(end = today.plusDays(1)))
            .calendarForecast(today))
    }

    @Test fun usesOnlyTheSixMostRecentCompletedCycles() {
        val recent = (6L downTo 0L).map { offset ->
            val start = lastStart.minusDays(offset * 28)
            Period(start, start.plusDays(4))
        }
        val oldStart = recent.first().start.minusDays(50)
        val withOldIrregularCycle = listOf(Period(oldStart, oldStart.plusDays(9))) + recent
        val today = lastStart.plusDays(10)
        assertNotNull(recent.calendarForecast(today))
        assertEquals(recent.calendarForecast(today), withOldIrregularCycle.calendarForecast(today))
    }

    @Test fun clipsAtTodayAcrossLeapDayAndKeepsTheSameRangeForCalendarAndLinks() {
        val start = LocalDate.of(2028, 2, 1)
        val regular = (3L downTo 0L).map { offset ->
            val date = start.minusDays(offset * 28)
            Period(date, date.plusDays(4))
        }
        val leapDay = LocalDate.of(2028, 2, 29)
        val forecast = checkNotNull(regular.calendarForecast(leapDay))
        assertEquals(leapDay..LocalDate.of(2028, 3, 4), forecast.period)
        assertEquals(CalendarEstimate.Period, forecast.estimateOn(leapDay))
        assertEquals(CalendarEstimate.Period, forecast.estimateOn(forecast.period.endInclusive))
        assertNull(forecast.estimateOn(forecast.period.endInclusive.plusDays(1)))
        assertEquals(listOf(leapDay, LocalDate.of(2028, 3, 4)),
            forecast.period.forecastDateLinks().map { it.date })
        assertNull(regular.calendarForecast(leapDay.plusDays(1)))
    }

    @Test fun explainsEveryUnavailableStateUsingTheForecastRules() {
        fun reason(periods: List<Period>, today: LocalDate) =
            periods.calendarForecastResult(today) as CalendarForecastResult.Unavailable
        val today = lastStart.plusDays(10)
        assertEquals(CalendarForecastResult.Unavailable.MoreStarts, reason(emptyList(), today))
        assertEquals(CalendarForecastResult.Unavailable.MoreStarts, reason(history.drop(1), today))
        assertEquals(CalendarForecastResult.Unavailable.CurrentEnd,
            reason(history.dropLast(1) + history.last().copy(end = null), today))
        assertEquals(CalendarForecastResult.Unavailable.FutureEnd,
            reason(history.dropLast(1) + history.last().copy(end = today.plusDays(1)), today))
        val missingEnds = history.mapIndexed { i, period -> if (i < 2) period.copy(end = null) else period }
        assertEquals(CalendarForecastResult.Unavailable.MoreEnds, reason(missingEnds, today))
        assertEquals(CalendarForecastResult.Unavailable.BleedingDuration,
            reason(history.map { it.copy(end = it.start.plusDays(7)) }, today))
        assertEquals(CalendarForecastResult.Unavailable.Expired,
            reason(history, lastStart.plusDays(30)))
        val short = history.mapIndexed { i, period ->
            if (i == 0) Period(history[1].start.minusDays(20), history[1].start.minusDays(16)) else period
        }
        assertEquals(CalendarForecastResult.Unavailable.CycleLength, reason(short, today))
        val varied = listOf(88L, 53L, 28L, 0L).map { offset ->
            val start = lastStart.minusDays(offset)
            Period(start, start.plusDays(4))
        }
        assertEquals(CalendarForecastResult.Unavailable.CycleVariation, reason(varied, today))
        assertEquals(history.calendarForecast(today),
            (history.calendarForecastResult(today) as CalendarForecastResult.Available).forecast)
    }

    @Test fun explanationsUseTheSameRecentWindowAndDoNotCountMissingEnds() {
        val today = lastStart.plusDays(10)
        val regular = (6L downTo 0L).map { offset ->
            val start = lastStart.minusDays(offset * 28)
            Period(start, start.plusDays(4))
        }
        val old = regular.first().start.minusDays(60)
        assertEquals(regular.calendarForecastResult(today),
            (listOf(Period(old, old.plusDays(10))) + regular).calendarForecastResult(today))
        val missingOne = history.mapIndexed { i, period -> if (i == 0) period.copy(end = null) else period }
        assertTrue(missingOne.calendarForecastResult(today) is CalendarForecastResult.Available)
        assertTrue(missingOne.forecastUnavailable(today).isEmpty())
    }

}
