package app.wetty

import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Period(val start: LocalDate, val end: LocalDate? = null) {
    val bleedingDays: Long? get() = end?.let { ChronoUnit.DAYS.between(start, it) + 1 }
}

internal fun Period.recordedDaysWithin(first: LocalDate, last: LocalDate): ClosedRange<LocalDate>? {
    val visible = maxOf(start, first)..minOf(end ?: start, last)
    return visible.takeUnless { it.isEmpty() }
}

internal fun LocalDate.canRecord(clock: Clock = Clock.systemDefaultZone()) = this <= LocalDate.now(clock)

internal fun List<Period>.periodEditorDate(date: LocalDate): LocalDate =
    cycleDate(date, null).recorded?.start ?: date

internal data class CompletedCycle(val period: Period, val days: Long)

internal enum class AnalyticsRange(val title: String, val months: Long?) {
    Quarter("3 мес", 3), HalfYear("6 мес", 6), Year("Год", 12), All("Всё время", null)
}

internal fun List<Period>.completedCycles(today: LocalDate, range: AnalyticsRange): List<CompletedCycle> {
    val since = range.months?.let(today::minusMonths)
    return asSequence()
        .takeWhile { it.start <= today }
        .zipWithNext()
        .filter { (period, _) -> since == null || period.start >= since }
        .map { (period, next) -> CompletedCycle(period, ChronoUnit.DAYS.between(period.start, next.start)) }
        .toList()
}

internal fun List<Period>.periodError(period: Period, original: Period?, today: LocalDate): String? {
    if (original != null && original !in this) return "Запись уже изменилась. Открой её заново."
    if (period.start > today || (period.end != null && period.end > today)) {
        return "Выбери сегодняшнюю или прошедшую дату."
    }
    if (period.end != null && period.end < period.start) return "Конец не может быть раньше начала."
    val others = filterNot { it == original }
    if (others.any { it.start == period.start }) return "Это начало уже отмечено."
    if (others.any { it.start <= (period.end ?: period.start) && period.start <= (it.end ?: it.start) }) {
        return "Даты пересекаются с другой записью."
    }
    return null
}

internal fun daysLabel(days: Long): String {
    val suffix = when {
        days % 100 in 11..14 -> "дней"
        days % 10 == 1L -> "день"
        days % 10 in 2..4 -> "дня"
        else -> "дней"
    }
    return "$days $suffix"
}
