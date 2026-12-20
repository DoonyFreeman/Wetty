package app.wetty

import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

internal const val DEFAULT_REMINDER_MINUTE = 20 * 60

internal fun nextReminder(now: ZonedDateTime, minute: Int): ZonedDateTime {
    val time = LocalTime.ofSecondOfDay(minute * 60L)
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

internal fun isReminderDue(now: ZonedDateTime, minute: Int, expected: Instant): Boolean {
    val due = now.toLocalDate().atTime(LocalTime.ofSecondOfDay(minute * 60L)).atZone(now.zone).toInstant()
    return expected == due && !now.toInstant().isBefore(due)
}
