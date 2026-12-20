package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class ReminderScheduleTest {
    @Test
    fun scheduleUsesWallClockAcrossDaylightSaving() {
        val now = ZonedDateTime.parse("2026-03-28T20:01:00+01:00[Europe/Berlin]")
        assertEquals(
            ZonedDateTime.parse("2026-03-29T20:00:00+02:00[Europe/Berlin]"),
            nextReminder(now, 20 * 60)
        )
    }

    @Test
    fun reminderRejectsStaleAndEarlyEvents() {
        val due = ZonedDateTime.parse("2026-12-20T20:00:00+03:00")
        assertTrue(isReminderDue(due.plusMinutes(15), 20 * 60, due.toInstant()))
        assertFalse(isReminderDue(due.minusMinutes(1), 20 * 60, due.toInstant()))
        assertFalse(isReminderDue(due.plusDays(1), 20 * 60, due.toInstant()))
        assertFalse(isReminderDue(due, 19 * 60, due.toInstant()))
    }
}
