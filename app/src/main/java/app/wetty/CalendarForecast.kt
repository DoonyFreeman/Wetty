package app.wetty

import java.time.LocalDate

internal const val forecastNotice = "Оценка по датам цикла. Не подходит для контрацепции."
internal sealed interface CalendarForecastResult {
    data class Available(val forecast: CalendarForecast) : CalendarForecastResult

    enum class Unavailable(val explanation: String) : CalendarForecastResult {
        MoreStarts("Для прогноза нужны даты начала четырёх месячных, чтобы посчитать три полных цикла."),
        CurrentEnd("Отметь дату окончания последних месячных, когда они закончатся. После этого приложение сможет проверить историю для прогноза."),
        FutureEnd("В последней записи конец месячных позже сегодняшнего дня. Проверь дату окончания."),
        CycleLength("В последних циклах есть интервалы короче 21 или длиннее 35 дней. Приложение пока не строит прогноз для такой истории."),
        CycleVariation("Длина последних циклов различается более чем на 7 дней. Приложение пока не строит прогноз для такой истории."),
        MoreEnds("Для прогноза нужны минимум три записи с датами окончания месячных. Добавь только те даты, которые знаешь."),
        BleedingDuration("Длительность месячных в одной из последних записей выходит за пределы 1–7 дней. Приложение пока не строит прогноз для такой истории."),
        Expired("Предыдущий прогноз уже закончился. Если месячные начались, отметь их фактические даты. Приложение не сдвигает прогноз автоматически.")
    }
}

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

internal fun List<Period>.calendarForecast(today: LocalDate): CalendarForecast? =
    (calendarForecastResult(today) as? CalendarForecastResult.Available)?.forecast

internal fun List<Period>.forecastUnavailable(today: LocalDate): String =
    (calendarForecastResult(today) as? CalendarForecastResult.Unavailable)?.explanation.orEmpty()

internal fun List<Period>.calendarForecastResult(today: LocalDate): CalendarForecastResult {
    val recent = takeLast(7)
    if (recent.size < 4) return CalendarForecastResult.Unavailable.MoreStarts
    val current = recent.last()
    val recordedEnd = current.end ?: return CalendarForecastResult.Unavailable.CurrentEnd
    if (recordedEnd > today) return CalendarForecastResult.Unavailable.FutureEnd

    val lengths = recent.completedCycles(today, AnalyticsRange.All).map { it.days }
    if (lengths.size < 3) return CalendarForecastResult.Unavailable.MoreStarts
    if (lengths.any { it !in 21L..35L }) return CalendarForecastResult.Unavailable.CycleLength
    val shortest = lengths.min()
    val longest = lengths.max()
    if (longest - shortest > 7) return CalendarForecastResult.Unavailable.CycleVariation

    val durations = recent.mapNotNull { it.bleedingDays }.sorted()
    if (durations.size < 3) return CalendarForecastResult.Unavailable.MoreEnds
    if (durations.any { it !in 1L..7L }) return CalendarForecastResult.Unavailable.BleedingDuration
    val duration = durations[durations.size / 2]

    val earliestStart = current.start.plusDays(shortest)
    val latestStart = current.start.plusDays(longest)
    if (today > latestStart) return CalendarForecastResult.Unavailable.Expired

    // ASRM's calendar estimate places ovulation on cycle day (length - 14).
    // Day 1 is the recorded start. Include the five preceding days.
    val fertileStart = maxOf(earliestStart.minusDays(20), recordedEnd.plusDays(1))
    val fertileEnd = latestStart.minusDays(15)
    return CalendarForecastResult.Available(CalendarForecast(
        maxOf(today, earliestStart)..latestStart.plusDays(duration - 1),
        (fertileStart..fertileEnd).takeUnless { it.isEmpty() }
    ))
}
