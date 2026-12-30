package app.wetty

import java.time.LocalDate

internal data class MeasurementPoint(val date: LocalDate, val value: Measurement)

internal class MeasurementTimeline(
    val from: LocalDate,
    val through: LocalDate,
    val points: List<MeasurementPoint>
) {
    val segments = points.zipWithNext().filter { (first, second) ->
        second.date.toEpochDay() - first.date.toEpochDay() == 1L
    }

    fun xAt(date: LocalDate): Float {
        val span = through.toEpochDay() - from.toEpochDay()
        return if (span == 0L) .5f else (date.toEpochDay() - from.toEpochDay()).toFloat() / span
    }
}

internal fun measurementTimeline(
    from: LocalDate?,
    through: LocalDate,
    readings: List<MeasurementPoint>
): MeasurementTimeline {
    val points = readings.filter { (date) -> (from == null || date >= from) && date <= through }
        .sortedBy { it.date }
    return MeasurementTimeline(from ?: points.firstOrNull()?.date ?: through, through, points)
}

// ProfileStore already restricts these series to the selected date range.
internal fun Map<MeasurementKind, List<MeasurementPoint>>.chartKind(choice: MeasurementKind?): MeasurementKind =
    choice ?: MeasurementKind.entries.firstOrNull { !this[it].isNullOrEmpty() } ?: MeasurementKind.Weight
