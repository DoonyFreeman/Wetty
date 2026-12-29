package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class TodayDialStateTest {
    private val today = LocalDate.of(2026, 12, 29)
    private val forecast = CalendarForecast(today.plusDays(2)..today.plusDays(6), null)
    private val start = today.minusDays(26)
    private val profile = Profile(null, listOf(Period(start, start.plusDays(4))))

    @Test fun countdownAndAccessibilityUseTheSameCrossYearInterval() {
        val dial = profile.todayDial(today, today, forecast)
        assertEquals("До месячных", dial.caption)
        assertEquals("≈ 2 дня", dial.value)
        assertEquals(forecast.period, dial.estimate)
        assertTrue(dial.description.contains("31 декабря 2026"))
        assertTrue(dial.description.contains("4 января 2027"))
        assertEquals(27L, dial.cycleDay)
    }

    @Test fun historicalDayHasNoCurrentCountdownOrForecastActions() {
        val dial = profile.todayDial(start.plusDays(1), today, forecast)
        assertEquals("День месячных", dial.caption)
        assertEquals("2", dial.value)
        assertNull(dial.estimate)
        assertFalse(dial.description.contains("До месячных"))
        assertEquals(start, dial.date.recorded?.start)
    }

    @Test fun missingHistoryAndDatesBeforeTheFirstPeriodStayDistinct() {
        val empty = Profile(null, emptyList()).todayDial(today, today, null)
        assertEquals("Дата начала не указана", empty.description)
        assertNull(empty.value)
        val earlier = profile.todayDial(start.minusDays(1), today, forecast)
        assertEquals("До отмеченного начала", earlier.description)
        assertNull(earlier.window)
        assertNull(earlier.value)
    }

    @Test fun forecastStartingTodayDoesNotShowZeroDays() {
        val now = CalendarForecast(today..today.plusDays(3), null)
        val dial = profile.todayDial(today, today, now)
        assertEquals("День цикла", dial.caption)
        assertEquals("27", dial.value)
        assertNull(dial.countdown)
        assertTrue(dial.description.contains("Прогноз месячных"))
    }
}
