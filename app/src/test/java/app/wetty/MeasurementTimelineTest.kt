package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MeasurementTimelineTest {
    private val today = LocalDate.of(2026, 12, 31)
    private fun point(daysAgo: Long, value: String) =
        MeasurementPoint(today.minusDays(daysAgo), Measurement.parse(value)!!)

    @Test
    fun opensAvailableSeriesInStableOrderAndHonorsExplicitEmptyChoice() {
        val readings = mapOf(
            MeasurementKind.BasalTemperature to listOf(point(0, "36.4")),
            MeasurementKind.Weight to emptyList(),
            MeasurementKind.BodyTemperature to listOf(point(1, "36.8"))
        )
        assertEquals(MeasurementKind.BodyTemperature, readings.chartKind(null))
        assertEquals(MeasurementKind.Weight, readings.chartKind(MeasurementKind.Weight))
        assertEquals(MeasurementKind.Weight, emptyMap<MeasurementKind, List<MeasurementPoint>>().chartKind(null))
    }

    @Test
    fun keepsActualDatesAndBreaksTheLineAcrossMissingDays() {
        val earliest = point(7, "65")
        val adjacent = point(6, "64,9")
        val latest = point(0, "64,5")
        val timeline = measurementTimeline(today.minusDays(8), today, listOf(latest, earliest, adjacent))

        assertEquals(listOf(earliest, adjacent, latest), timeline.points)
        assertEquals(listOf(earliest to adjacent), timeline.segments)
        assertEquals(.125f, timeline.xAt(earliest.date), 0.0001f)
        assertEquals(.25f, timeline.xAt(adjacent.date), 0.0001f)
        assertEquals(1f, timeline.xAt(latest.date), 0.0001f)
    }

    @Test
    fun periodIncludesItsBoundariesAndExcludesEarlierAndFutureValues() {
        val from = today.minusMonths(3)
        val first = MeasurementPoint(from, Measurement.parse("36,42")!!)
        val last = point(0, "36,7")
        val timeline = measurementTimeline(from, today, listOf(
            point(-1, "99"), last, first, first.copy(date = from.minusDays(1))
        ))

        assertEquals(listOf(first, last), timeline.points)
        assertTrue(timeline.segments.isEmpty())
        assertEquals(0f, timeline.xAt(first.date), 0.0001f)
        assertEquals(1f, timeline.xAt(last.date), 0.0001f)
    }

    @Test
    fun wholeHistoryUsesFirstReadingAndHandlesSingleAndEmptySeries() {
        val one = point(0, "36,42")
        val multiple = measurementTimeline(null, today, listOf(one, point(20, "36,4")))
        assertEquals(today.minusDays(20), multiple.from)

        val single = measurementTimeline(null, today, listOf(one))
        assertEquals(today, single.from)
        assertEquals(.5f, single.xAt(today), 0.0001f)
        assertTrue(single.segments.isEmpty())

        val empty = measurementTimeline(null, today, emptyList())
        assertTrue(empty.points.isEmpty())
        assertTrue(empty.segments.isEmpty())
    }
}
