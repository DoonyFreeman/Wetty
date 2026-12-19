package app.wetty

import java.time.LocalDate

private const val observedCycles = 6
private const val minimumRecordedCycles = 3
private const val minimumRepeats = 2
private const val daysBeforeStart = 5L

internal enum class DiarySymptom(val title: String, val inSentence: String) {
    Sleepiness("Сонливость", "сонливость"),
    Fatigue("Усталость", "усталость"),
    Pain("Боль", "боль"),
    Bloating("Вздутие", "вздутие"),
    Headache("Головная боль", "головную боль"),
    Nausea("Тошнота", "тошноту")
}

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
    symptoms: Map<LocalDate, Set<DiarySymptom>>
): CycleObservation? {
    val recorded = windows.map { window ->
        window.filter { symptoms[it].orEmpty().isNotEmpty() }
    }.filter { it.isNotEmpty() }
    if (recorded.size < minimumRecordedCycles) return null

    val repeats = DiarySymptom.entries.associateWith { symptom ->
        recorded.count { cycle -> cycle.any { symptom in symptoms[it].orEmpty() } }
    }
    val top = repeats.maxByOrNull { it.value } ?: return null
    if (top.value < minimumRepeats) return null
    return CycleObservation(
        symptom = top.key,
        matchingCycles = top.value,
        recordedCycles = recorded.size,
        start = recorded.first().first(),
        end = recorded.last().last(),
        dates = recorded.flatten().filter { top.key in symptoms[it].orEmpty() }.asReversed()
    )
}
