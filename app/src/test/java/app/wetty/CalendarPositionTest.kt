package app.wetty

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class CalendarPositionTest {
    private val today = LocalDate.of(2026, 12, 27)
    private val january = YearMonth.of(2027, 1)
    private val forecast = CalendarForecast(today.plusDays(3)..january.atDay(3), null)

    @Test fun crossYearPreviewDoesNotMoveWritableDay() {
        val page = CalendarPosition(today).openMonth(january, today).resolve(today, today, forecast)
        assertEquals(january.atDay(1), page.preview)
        assertEquals(today, page.selected)
        assertEquals(CalendarPosition(today), page.resolve(today, today, null))
        assertEquals(CalendarPosition(today.minusDays(1)), page.resolve(today.minusDays(1), today, forecast))
    }

    @Test fun monthNavigationSelectsFirstDayThenToday() {
        val past = CalendarPosition(today).openMonth(january.minusMonths(2), today)
        assertEquals(LocalDate.of(2026, 11, 1), past.selected)
        assertEquals(today, past.openMonth(YearMonth.from(today), today).selected)
    }
}
