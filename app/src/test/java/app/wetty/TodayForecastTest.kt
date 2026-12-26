package app.wetty

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TodayForecastTest {
    @Test fun formatsTheSameRangesUsedByTheMonthlyCalendar() {
        val lastStart = LocalDate.of(2026, 12, 4)
        val history = listOf(84L, 55L, 28L, 0L).map { offset ->
            val start = lastStart.minusDays(offset)
            Period(start, start.plusDays(4))
        }
        val forecast = checkNotNull(history.calendarForecast(lastStart.plusDays(21)))

        assertEquals("31 декабря 2026 – 6 января 2027", forecast.period.formatForecastDates())
        assertEquals("11–18 декабря 2026", checkNotNull(forecast.fertile).formatForecastDates())
    }

    @Test fun formatsRangesAcrossMonthsAndSingleDates() {
        val start = LocalDate.of(2026, 1, 30)

        assertEquals("30 января – 2 февраля 2026", (start..start.plusDays(3)).formatForecastDates())
        assertEquals("30 января 2026", (start..start).formatForecastDates())
    }
}
