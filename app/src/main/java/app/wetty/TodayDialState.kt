package app.wetty

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.temporal.ChronoUnit.DAYS

internal data class TodayDialState(
    val date: CycleDate,
    val window: CycleDialWindow?,
    val cycleDay: Long?,
    val countdown: Long?,
    val estimate: ClosedRange<LocalDate>?,
    val caption: String,
    val value: String?,
    val description: String
)

internal fun Profile.todayDial(
    selected: LocalDate, today: LocalDate, forecast: CalendarForecast?
): TodayDialState {
    val date = periods.cycleDate(selected, forecast)
    val cycleDay = dayOn(selected)
    val day = date.recorded?.let { DAYS.between(it.start, selected) + 1 } ?: cycleDay
    val estimate = forecast?.period?.takeIf { selected == today && date.recorded == null }
    val countdown = estimate?.start?.takeIf { it > today }?.let { DAYS.between(today, it) }
    val dayLabel = if (date.recorded != null) "день месячных" else "день цикла"
    val caption = when {
        countdown != null -> "До месячных"
        day != null -> dayLabel.replaceFirstChar { it.uppercase() }
        periods.isEmpty() -> "Дата начала не указана"
        else -> "До отмеченного начала"
    }
    val description = listOfNotNull(
        countdown?.let { "До месячных примерно ${daysLabel(it)}" },
        day?.let { "$it-й $dayLabel" },
        date.title(selected),
        estimate?.takeIf { countdown != null }?.forecastDateLinks()?.joinToString(" ") { it.label }
    ).ifEmpty { listOf(caption) }.joinToString(". ")
    return TodayDialState(
        date, periods.cycleDialWindow(selected, today, forecast), cycleDay, countdown, estimate,
        caption, countdown?.let { "≈ ${daysLabel(it)}" } ?: day?.toString(), description
    )
}

private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

internal data class ForecastDateLink(val label: String, val date: LocalDate)

internal fun ClosedRange<LocalDate>.forecastDateLinks(): List<ForecastDateLink> {
    val end = endInclusive.format(fullDate)
    return when {
        start == endInclusive -> listOf(ForecastDateLink(end, start))
        start.year != endInclusive.year || start.month != endInclusive.month -> {
            val first = start.format(if (start.year == endInclusive.year) dayAndMonth else fullDate)
            listOf(ForecastDateLink("с $first", start), ForecastDateLink("по $end", endInclusive))
        }
        else -> listOf(ForecastDateLink("${start.dayOfMonth}–$end", start))
    }
}
