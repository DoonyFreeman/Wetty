package app.wetty

import java.time.LocalDate

internal const val recentObservationCycles = 6
private const val minimumFeaturedCycles = 3
private const val minimumRepeats = 2
private const val daysBeforeStart = 5L

internal data class CycleObservation(
    val symptom: DiarySymptom,
    val matchingCycles: Int,
    val recordedCycles: Int,
    val start: LocalDate,
    val end: LocalDate,
    val dates: List<LocalDate>
)

internal fun List<Period>.observationWindows(
    today: LocalDate,
    from: LocalDate? = null
): List<List<LocalDate>> =
    asSequence().takeWhile { it.start <= today }.zipWithNext()
        .map { (period, next) ->
            (daysBeforeStart downTo 1).map(next.start::minusDays).filter { it >= period.start }
        }
        .filter { it.isNotEmpty() && (from == null || it.first() >= from) }
        .toList()

internal fun findObservation(
    windows: List<List<LocalDate>>,
    symptoms: Map<LocalDate, Map<DiarySymptom, SymptomMark>>
): CycleObservation? =
    findObservations(windows, symptoms).firstOrNull { it.recordedCycles >= minimumFeaturedCycles }

internal fun findObservations(
    windows: List<List<LocalDate>>,
    symptoms: Map<LocalDate, Map<DiarySymptom, SymptomMark>>
): List<CycleObservation> = DiarySymptom.entries.mapNotNull { symptom ->
    val recorded = windows.mapNotNull { window ->
        window.mapNotNull { date -> symptoms[date]?.get(symptom)?.let { date to it } }
            .takeIf { it.isNotEmpty() }
    }
    val matching = recorded.mapNotNull { cycle ->
        cycle.filter { (_, mark) -> mark.isPresent }.takeIf { it.isNotEmpty() }
    }
    if (matching.size < minimumRepeats) return@mapNotNull null
    CycleObservation(
        symptom = symptom,
        matchingCycles = matching.size,
        recordedCycles = recorded.size,
        start = recorded.first().first().first,
        end = recorded.last().last().first,
        dates = matching.flatten().map { it.first }.asReversed()
    )
}.sortedByDescending { it.matchingCycles }
