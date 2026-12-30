package app.wetty

import java.time.LocalDate
import java.time.YearMonth

internal data class SymptomAnalytics(
    val statistics: SymptomStatistics,
    val completedWindows: Int,
    val observations: List<CycleObservation>
)

internal data class SymptomDayCounts(val present: Int, val absent: Int)

internal data class SymptomStatistics(
    val recordedDays: Int,
    val daysWithSymptoms: Int,
    val bySymptom: Map<DiarySymptom, SymptomDayCounts>,
    val marksByDate: Map<LocalDate, Map<DiarySymptom, SymptomMark>>
)

internal fun symptomStatistics(
    diary: Map<LocalDate, DayEntry>,
    today: LocalDate,
    range: AnalyticsRange
): SymptomStatistics {
    val from = range.months?.let(today::minusMonths)
    val counts = mutableMapOf<DiarySymptom, SymptomDayCounts>()
    val marksByDate = mutableMapOf<LocalDate, Map<DiarySymptom, SymptomMark>>()
    var daysWithSymptoms = 0
    for ((date, entry) in diary) {
        if (date > today || (from != null && date < from)) continue
        val marks = entry.recordedSymptoms
        if (marks.isEmpty()) continue
        marksByDate[date] = marks
        if (marks.values.any { it.isPresent }) daysWithSymptoms++
        for ((symptom, mark) in marks) {
            val previous = counts[symptom] ?: SymptomDayCounts(0, 0)
            counts[symptom] = if (mark.isPresent) previous.copy(present = previous.present + 1)
            else previous.copy(absent = previous.absent + 1)
        }
    }
    return SymptomStatistics(marksByDate.size, daysWithSymptoms, counts, marksByDate)
}

internal data class SymptomHeatmapDay(val date: LocalDate, val mark: SymptomMark?)

internal fun symptomHeatmapDays(
    month: YearMonth,
    from: LocalDate,
    through: LocalDate,
    symptom: DiarySymptom,
    marksByDate: Map<LocalDate, Map<DiarySymptom, SymptomMark>>
): List<SymptomHeatmapDay?> {
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val slots = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    return List(slots) { index ->
        val dayOfMonth = index - offset + 1
        if (dayOfMonth !in 1..month.lengthOfMonth()) return@List null
        val date = month.atDay(dayOfMonth)
        if (date !in from..through) return@List null
        SymptomHeatmapDay(date, marksByDate[date]?.get(symptom))
    }
}

internal fun SymptomStatistics.topSymptoms(): List<Pair<DiarySymptom, Int>> =
    DiarySymptom.entries.mapNotNull { symptom ->
        bySymptom[symptom]?.present?.takeIf { it > 0 }?.let { symptom to it }
    }.sortedByDescending { it.second }.take(3)
