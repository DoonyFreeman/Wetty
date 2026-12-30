package app.wetty

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// IDs remain stable because Android uses them for alarms and notifications.
enum class CycleReminder(internal val id: String, internal val requestCode: Int, internal val title: String, internal val recurring: Boolean = false) {
    BeforePeriod("before_period", 11, "За два дня до ожидаемого начала"),
    PeriodStart("period_start", 12, "В первый день ожидаемого диапазона"),
    PeriodEnd("period_end", 13, "Уточнить окончание месячных"),
    FertileWindow("fertile_window", 14, "О предполагаемом фертильном окне"),
    MissingPeriod("missing_period", 15, "Уточнить начало после ожидаемого диапазона"),
    Medication("medication", 16, "Лекарства · ежедневно", true),
    Contraception("contraception", 17, "Контрацепция · ежедневно", true),
    Summary("summary", 18, "Обзор записей · 1-го числа", true),
    Backup("backup", 19, "Резервная копия · 15-го числа", true)
}

internal val WettyPreferences.hasReminders: Boolean
    get() = diaryReminder || cycleReminders.isNotEmpty()

internal fun cycleReminderDates(profile: Profile): Map<CycleReminder, LocalDate> = buildMap {
    profile.endCheckDate()?.let { put(CycleReminder.PeriodEnd, it) }
    if (!profile.preferences.calendarForecast) return@buildMap
    // Calculate at the last confirmed end to preserve the original interval as days pass.
    val last = profile.periods.lastOrNull() ?: return@buildMap
    val reference = last.end ?: return@buildMap
    val forecast = profile.periods.calendarForecast(reference) ?: return@buildMap
    put(CycleReminder.BeforePeriod, forecast.period.start.minusDays(2))
    put(CycleReminder.PeriodStart, forecast.period.start)
    // Calendar's period interval includes bleeding duration. Missing start uses cycle lengths only.
    val longest = profile.periods.takeLast(7).completedCycles(reference, AnalyticsRange.All).maxOf { it.days }
    put(CycleReminder.MissingPeriod, last.start.plusDays(longest + 1))
    forecast.fertile?.start?.let { put(CycleReminder.FertileWindow, it) }
}

internal fun nextCycleReminder(profile: Profile, kind: CycleReminder, now: ZonedDateTime): ZonedDateTime? {
    if (kind !in profile.preferences.cycleReminders) return null
    if (kind.recurring) {
        val next = nextReminder(now, profile.preferences.reminderMinute)
        val day = when (kind) {
            CycleReminder.Summary -> 1
            CycleReminder.Backup -> 15
            else -> return next
        }
        val date = next.toLocalDate().withDayOfMonth(day)
        val month = if (date < next.toLocalDate()) date.plusMonths(1) else date
        return month.atTime(LocalTime.ofSecondOfDay(profile.preferences.reminderMinute * 60L)).atZone(now.zone)
    }
    val date = cycleReminderDates(profile)[kind] ?: return null
    val due = date.atTime(LocalTime.ofSecondOfDay(profile.preferences.reminderMinute * 60L)).atZone(now.zone)
    return due.takeIf { it.isAfter(now) }
}

internal fun isCycleReminderDue(
    profile: Profile, kind: CycleReminder, due: ZonedDateTime, now: ZonedDateTime
): Boolean {
    if (kind !in profile.preferences.cycleReminders || due.toLocalDate() != now.toLocalDate() || due.isAfter(now)) return false
    if (kind.recurring) return nextCycleReminder(profile, kind, due.minusSeconds(1)) == due
    val expected = cycleReminderDates(profile)[kind] ?: return false
    return due == expected.atTime(LocalTime.ofSecondOfDay(profile.preferences.reminderMinute * 60L)).atZone(now.zone)
}

internal fun cycleReminderKey(profile: Profile, kind: CycleReminder, date: LocalDate): String =
    if (kind.recurring) date.toString() else
    "${profile.lastStart}:${if (kind == CycleReminder.PeriodEnd) profile.preferences.endCheckAfter else null}"

internal val CycleReminder.message: String
    get() = when (this) {
        CycleReminder.Medication -> "Напоминание о лекарствах. Проверь свои записи о приёме."
        CycleReminder.Contraception -> "Твоё запланированное напоминание о контрацепции."
        CycleReminder.Summary -> "Начался новый месяц. Можно посмотреть записи и графики в аналитике."
        CycleReminder.Backup -> "Проверь, есть ли у тебя свежая зашифрованная копия дневника."
        CycleReminder.BeforePeriod -> "Примерно через два дня начнётся ожидаемый диапазон месячных."
        CycleReminder.PeriodStart -> "Сегодня первый день ожидаемого диапазона. Если месячные начались, можно отметить их в календаре."
        CycleReminder.PeriodEnd -> "Месячные закончились? Уточни последний день на экране «Сегодня»."
        CycleReminder.FertileWindow -> "Сегодня начало предполагаемого фертильного окна. $forecastNotice"
        CycleReminder.MissingPeriod -> "Ожидаемый диапазон начала прошёл. Если месячные уже начались, можно добавить дату."
    }
