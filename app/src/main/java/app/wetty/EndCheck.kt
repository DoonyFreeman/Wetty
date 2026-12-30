package app.wetty

import java.time.LocalDate

// This is a question, never a recorded or predicted end. With no history, ask from day two.
internal fun Profile.endCheckDate(): LocalDate? {
    val current = periods.lastOrNull()?.takeIf { it.end == null } ?: return null
    val durations = periods.asReversed().asSequence().mapNotNull { it.bleedingDays }
        .take(6).sorted().toList()
    val days = durations.getOrNull(durations.size / 2) ?: 2L
    val usual = current.start.plusDays((days - 1).coerceIn(1, 13))
    val deferred = preferences.endCheckAfter?.takeIf { preferences.endCheckStart == current.start }
    return maxOf(usual, deferred ?: usual)
}

internal fun Profile.shouldAskForEnd(today: LocalDate): Boolean {
    val due = endCheckDate() ?: return false
    return today in due..maxOf(due, periods.last().start.plusDays(13))
}

internal val CycleReminder.message: String
    get() = when (this) {
        CycleReminder.BeforePeriod -> "Примерно через два дня начнётся ожидаемый диапазон месячных."
        CycleReminder.PeriodStart -> "Сегодня первый день ожидаемого диапазона. Если месячные начались, можно отметить их в календаре."
        CycleReminder.PeriodEnd -> "Месячные закончились? Уточни последний день на экране «Сегодня»."
        CycleReminder.FertileWindow -> "Сегодня начало предполагаемого фертильного окна. $forecastNotice"
        CycleReminder.MissingPeriod -> "Ожидаемый диапазон начала прошёл. Если месячные уже начались, можно добавить дату."
    }
