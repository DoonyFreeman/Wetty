package app.wetty

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth

internal data class CalendarPosition(
    val selected: LocalDate,
    val month: YearMonth = YearMonth.from(selected),
    val preview: LocalDate? = null
) : Serializable {
    fun openMonth(target: YearMonth, today: LocalDate): CalendarPosition {
        val current = YearMonth.from(today)
        return when {
            target > current -> CalendarPosition(selected, target)
            target == YearMonth.from(selected) -> CalendarPosition(selected)
            target == current -> CalendarPosition(today)
            else -> CalendarPosition(target.atDay(1))
        }
    }

    // Reconcile restored state with changes made on another tab or at midnight.
    fun resolve(date: LocalDate, today: LocalDate, forecast: CalendarForecast?): CalendarPosition {
        val current = YearMonth.from(today)
        val latest = YearMonth.from(forecast?.period?.endInclusive ?: today)
        if (date != selected || month > latest) return CalendarPosition(date)
        val explicit = preview?.takeIf {
            it > today && YearMonth.from(it) == month && forecast?.estimateOn(it) != null
        }
        if (explicit != null) return this
        if (month <= current) return CalendarPosition(date)
        val firstPeriodDay = forecast?.period?.let { range ->
            maxOf(range.start, month.atDay(1)).takeIf { it <= month.atEndOfMonth() && it in range }
        }
        return copy(preview = firstPeriodDay)
    }
}
