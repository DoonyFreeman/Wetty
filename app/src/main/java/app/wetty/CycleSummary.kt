package app.wetty

import java.time.LocalDate
import kotlin.math.roundToLong

// The latest period can already have an end even though its cycle is still open.
internal class CycleSummary(
    val history: List<Period>,
    val cycles: List<CompletedCycle>,
    durations: List<Long>
) {
    val averageDays = cycles.takeIf { it.isNotEmpty() }?.map { it.days }?.average()?.roundToLong()
    val lastDays = cycles.lastOrNull()?.days
    val shortest = cycles.minOfOrNull { it.days }
    val longest = cycles.maxOfOrNull { it.days }
    val spread = if (shortest != null && longest != null) longest - shortest else null
    val bleedingCount = durations.size
    val averageBleedingDays = durations.takeIf { it.isNotEmpty() }?.average()?.roundToLong()
}

internal fun List<Period>.cycleSummary(today: LocalDate, range: AnalyticsRange): CycleSummary {
    val since = range.months?.let(today::minusMonths)
    val history = filter { it.start <= today && (since == null || it.start >= since) }
    val durations = history.mapNotNull { period ->
        if (period.end != null && period.end <= today) period.bleedingDays else null
    }
    return CycleSummary(history, history.completedCycles(today, AnalyticsRange.All), durations)
}
