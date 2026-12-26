package app.wetty

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TodayForecastTest {
    @Test fun linksToTheSameDatesUsedByTheMonthlyCalendar() {
        val lastStart = LocalDate.of(2026, 12, 4)
        val history = listOf(84L, 55L, 28L, 0L).map { offset ->
            val start = lastStart.minusDays(offset)
            Period(start, start.plusDays(4))
        }
        val forecast = checkNotNull(history.calendarForecast(lastStart.plusDays(21)))

        assertEquals(
            listOf(
                ForecastDateLink("с 31 декабря 2026", LocalDate.of(2026, 12, 31)),
                ForecastDateLink("по 6 января 2027", LocalDate.of(2027, 1, 6))
            ),
            forecast.period.forecastDateLinks()
        )
        assertEquals(
            listOf(ForecastDateLink("11–18 декабря 2026", LocalDate.of(2026, 12, 11))),
            checkNotNull(forecast.fertile).forecastDateLinks()
        )
    }

    @Test fun linksToEachMonthOrToASingleDate() {
        val start = LocalDate.of(2026, 1, 30)

        assertEquals(
            listOf(
                ForecastDateLink("с 30 января", start),
                ForecastDateLink("по 2 февраля 2026", LocalDate.of(2026, 2, 2))
            ),
            (start..start.plusDays(3)).forecastDateLinks()
        )
        assertEquals(listOf(ForecastDateLink("30 января 2026", start)), (start..start).forecastDateLinks())
    }
}
