package app.wetty

import java.time.LocalDate

private const val observedCycles = 6
private const val minimumRecordedCycles = 3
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

internal fun List<Period>.observationWindows(today: LocalDate): List<List<LocalDate>> =
    asSequence().takeWhile { it.start <= today }.zipWithNext().toList().takeLast(observedCycles)
        .map { (period, next) ->
            (daysBeforeStart downTo 1).map(next.start::minusDays).filter { it >= period.start }
        }

internal fun findObservation(
    windows: List<List<LocalDate>>,
    symptoms: Map<LocalDate, Map<DiarySymptom, SymptomMark>>
): CycleObservation? {
    val recorded = windows.map { window ->
        window.filter { symptoms[it].orEmpty().isNotEmpty() }
    }.filter { it.isNotEmpty() }
    if (recorded.size < minimumRecordedCycles) return null

    val repeats = DiarySymptom.entries.associateWith { symptom ->
        recorded.count { cycle -> cycle.any { symptoms[it]?.get(symptom)?.isPresent == true } }
    }
    val top = repeats.maxByOrNull { it.value } ?: return null
    if (top.value < minimumRepeats) return null
    return CycleObservation(
        symptom = top.key,
        matchingCycles = top.value,
        recordedCycles = recorded.size,
        start = recorded.first().first(),
        end = recorded.last().last(),
        dates = recorded.flatten().filter { symptoms[it]?.get(top.key)?.isPresent == true }.asReversed()
    )
}
