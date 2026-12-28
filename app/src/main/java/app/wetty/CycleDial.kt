package app.wetty

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS
import kotlin.math.roundToLong

internal data class CycleDate(val recorded: Period?, val estimate: CalendarEstimate?) {
    fun title(date: LocalDate): String? = when {
        recorded?.start == date -> "Начало месячных"
        recorded?.end == date -> "Окончание месячных"
        recorded != null -> "Записанные месячные"
        else -> estimate?.title
    }
}

internal fun List<Period>.cycleDate(date: LocalDate, forecast: CalendarForecast?): CycleDate {
    val recorded = firstOrNull { it.recordedDaysWithin(date, date) != null }
    return CycleDate(recorded, if (recorded == null) forecast?.estimateOn(date) else null)
}

internal data class CycleDialWindow(val first: LocalDate, val last: LocalDate) {
    val days = DAYS.between(first, last) + 1

    // Empty slots complete the visual track without adding days to the cycle.
    fun tickDates(): List<LocalDate?> {
        val count = days.coerceIn(60, 72).toInt()
        if (days > count) return List(count) { dateAtAngle(360.0 * it / count) }
        val slots = MutableList<LocalDate?>(count) { null }
        repeat(days.toInt()) { index ->
            slots[(index * count.toDouble() / days).roundToLong().toInt()] = first.plusDays(index.toLong())
        }
        return slots
    }

    fun angleOf(date: LocalDate): Float = (360.0 * DAYS.between(first, date) / days).toFloat()

    fun dateAtAngle(angle: Double): LocalDate {
        val clockwise = (angle % 360 + 360) % 360
        return first.plusDays((clockwise * days / 360).roundToLong() % days)
    }
}

internal fun List<Period>.cycleDialWindow(
    selected: LocalDate, today: LocalDate, forecast: CalendarForecast?
): CycleDialWindow? {
    val index = indexOfLast { it.start <= selected }
    if (index < 0) return null
    val last = getOrNull(index + 1)?.start?.minusDays(1)
        ?: maxOf(today, forecast?.period?.endInclusive ?: today)
    return CycleDialWindow(this[index].start, last)
}
