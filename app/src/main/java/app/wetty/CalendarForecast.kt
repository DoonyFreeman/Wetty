package app.wetty

import java.time.LocalDate

internal const val forecastNotice = "Оценка по датам цикла. Не подходит для контрацепции."
internal const val forecastUnavailable =
    "Прогноз пока недоступен. Для оценки нужны регулярные записи о начале и конце месячных."

internal enum class CalendarEstimate(val title: String) {
    Period("Прогноз месячных"),
    Fertile("Возможное фертильное окно")
}

internal data class CalendarForecast(
    val period: ClosedRange<LocalDate>,
    val fertile: ClosedRange<LocalDate>?
) {
    fun estimateOn(date: LocalDate): CalendarEstimate? = when {
        date in period -> CalendarEstimate.Period
        fertile?.contains(date) == true -> CalendarEstimate.Fertile
        else -> null
    }
}

internal fun List<Period>.calendarForecast(today: LocalDate): CalendarForecast? {
    val recent = takeLast(7)
    if (recent.size < 4) return null
    val current = recent.last()
    val recordedEnd = current.end ?: return null
    if (recordedEnd > today) return null

    val lengths = recent.completedCycles(today, AnalyticsRange.All).map { it.days }
    if (lengths.size < 3 || lengths.any { it !in 21L..35L }) return null
    val shortest = lengths.min()
    val longest = lengths.max()
    if (longest - shortest > 7) return null

    val durations = recent.mapNotNull { it.bleedingDays }.sorted()
    if (durations.size < 3 || durations.any { it !in 1L..7L }) return null
    val duration = durations[durations.size / 2]

    val earliestStart = current.start.plusDays(shortest)
    val latestStart = current.start.plusDays(longest)
    if (today > latestStart) return null

    // ASRM's calendar estimate places ovulation on cycle day (length - 14).
    // Day 1 is the recorded start. Include the five preceding days.
    val fertileStart = maxOf(earliestStart.minusDays(20), recordedEnd.plusDays(1))
    val fertileEnd = latestStart.minusDays(15)
    return CalendarForecast(
        maxOf(today, earliestStart)..latestStart.plusDays(duration - 1),
        (fertileStart..fertileEnd).takeUnless { it.isEmpty() }
    )
}
