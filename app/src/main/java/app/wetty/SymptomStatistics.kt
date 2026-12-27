package app.wetty

import java.time.LocalDate

internal data class SymptomDayCounts(val present: Int, val absent: Int)

internal data class SymptomStatistics(
    val recordedDays: Int,
    val daysWithSymptoms: Int,
    val bySymptom: Map<DiarySymptom, SymptomDayCounts>
)

internal fun symptomStatistics(
    diary: Map<LocalDate, DayEntry>,
    today: LocalDate,
    range: AnalyticsRange
): SymptomStatistics {
    val from = range.months?.let(today::minusMonths)
    val counts = mutableMapOf<DiarySymptom, SymptomDayCounts>()
    var recordedDays = 0
    var daysWithSymptoms = 0
    for ((date, entry) in diary) {
        if (date > today || (from != null && date < from)) continue
        val marks = entry.recordedSymptoms
        if (marks.isEmpty()) continue
        recordedDays++
        if (marks.values.any { it.isPresent }) daysWithSymptoms++
        for ((symptom, mark) in marks) {
            val previous = counts[symptom] ?: SymptomDayCounts(0, 0)
            counts[symptom] = if (mark.isPresent) previous.copy(present = previous.present + 1)
            else previous.copy(absent = previous.absent + 1)
        }
    }
    return SymptomStatistics(recordedDays, daysWithSymptoms, counts)
}
