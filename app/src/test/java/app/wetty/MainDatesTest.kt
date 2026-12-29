package app.wetty

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MainDatesTest {
    @Test fun previewKeepsWritableDateAndTodayFollowsMidnight() {
        val today = LocalDate.of(2026, 12, 31)
        val tomorrow = today.plusDays(1)
        val yesterday = today.minusDays(1)
        val preview = MainDates().select(yesterday, today).openCalendar(tomorrow, today)
        assertEquals(yesterday, preview.selected(today))
        assertEquals(tomorrow, preview.calendarPreview)
        val current = preview.select(today, today)
        assertNull(current.calendarPreview)
        assertEquals(tomorrow, current.selected(tomorrow))
    }
}
