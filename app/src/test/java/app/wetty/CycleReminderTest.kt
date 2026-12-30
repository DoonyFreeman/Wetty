package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class CycleReminderTest {
    private val last = LocalDate.of(2026, 12, 1)
    private val history = (3 downTo 0).map { offset ->
        val start = last.minusDays(offset * 28L)
        Period(start, start.plusDays(4))
    }
    private val profile = Profile(null, history, WettyPreferences(
        calendarForecast = true, cycleReminders = CycleReminder.entries.toSet()
    ))

    @Test fun eventsUseStableCalendarDatesAcrossDaysAndMonthBoundary() {
        val dates = cycleReminderDates(profile)
        assertEquals(last.plusDays(26), dates[CycleReminder.BeforePeriod])
        assertEquals(last.plusDays(28), dates[CycleReminder.PeriodStart])
        assertEquals(last.plusDays(29), dates[CycleReminder.MissingPeriod])
        assertEquals(last.plusDays(8), dates[CycleReminder.FertileWindow])
        val now = ZonedDateTime.parse("2026-12-27T19:00:00+03:00")
        assertEquals(now.withHour(20), nextCycleReminder(profile, CycleReminder.BeforePeriod, now))
        assertNull(nextCycleReminder(profile, CycleReminder.BeforePeriod, now.plusDays(1)))
    }

    @Test fun disabledForecastAndSparseHistoryNeverScheduleEstimates() {
        val disabled = cycleReminderDates(profile.copy(preferences = profile.preferences.copy(calendarForecast = false)))
        assertFalse(CycleReminder.PeriodStart in disabled)
        assertFalse(CycleReminder.FertileWindow in disabled)
        assertFalse(CycleReminder.PeriodStart in cycleReminderDates(profile.copy(periods = history.takeLast(2))))
        assertNull(nextCycleReminder(profile.copy(preferences = profile.preferences.copy(cycleReminders = emptySet())),
            CycleReminder.PeriodStart, ZonedDateTime.parse("2026-12-20T19:00:00+03:00")))
    }

    @Test fun confirmedNewStartCancelsPreviousExpectedEvents() {
        val updated = profile.copy(periods = history + Period(last.plusDays(28)))
        assertFalse(CycleReminder.PeriodStart in cycleReminderDates(updated))
        assertFalse(CycleReminder.MissingPeriod in cycleReminderDates(updated))
    }

    @Test fun dueValidationRejectsChangedTimeOrStaleDate() {
        val due = ZonedDateTime.parse("2026-12-29T20:00:00+03:00")
        assertTrue(isCycleReminderDue(profile, CycleReminder.PeriodStart, due, due.plusMinutes(20)))
        assertFalse(isCycleReminderDue(profile, CycleReminder.PeriodStart, due, due.minusSeconds(1)))
        assertFalse(isCycleReminderDue(profile, CycleReminder.PeriodStart, due, due.plusDays(1)))
        assertFalse(isCycleReminderDue(profile.copy(preferences = profile.preferences.copy(reminderMinute = 600)),
            CycleReminder.PeriodStart, due, due))
    }

    @Test fun cycleOnlyNeedsPermissionAndRejectsEarlierDeliveryAfterRescheduling() {
        val prefs = WettyPreferences(cycleReminders = setOf(CycleReminder.PeriodEnd), reminderMinute = 21 * 60)
        assertTrue(prefs.hasReminders)
        assertFalse(WettyPreferences().hasReminders)
        val current = profile.copy(periods = history.dropLast(1) + Period(last), preferences = prefs)
        val old = ZonedDateTime.parse("2026-12-05T20:00:00+03:00")
        assertFalse(isCycleReminderDue(current, CycleReminder.PeriodEnd, old, old))
        assertEquals(old.plusHours(1), nextCycleReminder(current, CycleReminder.PeriodEnd, old))
    }

    @Test fun dailyAndMonthlySchedulesNeedNoCycleHistoryAndSkipPastTimes() {
        val empty = Profile(null, emptyList(), profile.preferences.copy(calendarForecast = false))
        val now = ZonedDateTime.parse("2026-12-31T20:01:00+03:00")
        val tomorrow = now.plusDays(1).withMinute(0)
        for (kind in listOf(CycleReminder.Medication, CycleReminder.Contraception, CycleReminder.Summary)) {
            assertEquals(tomorrow, nextCycleReminder(empty, kind, now))
            assertTrue(isCycleReminderDue(empty, kind, tomorrow, tomorrow.plusMinutes(5)))
            assertFalse(isCycleReminderDue(empty, kind, tomorrow, tomorrow.plusDays(1)))
        }
        assertEquals(tomorrow.plusDays(14), nextCycleReminder(empty, CycleReminder.Backup, now))
        assertEquals(tomorrow.plusMonths(1), nextCycleReminder(empty, CycleReminder.Summary, tomorrow))
        assertNotEquals(cycleReminderKey(empty, CycleReminder.Medication, last),
            cycleReminderKey(empty, CycleReminder.Medication, last.plusDays(1)))
    }
}
