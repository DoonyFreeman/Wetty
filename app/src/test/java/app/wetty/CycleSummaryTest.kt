package app.wetty

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CycleSummaryTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val from = today.minusMonths(3)

    @Test fun cycleAndBleedingSamplesStaySeparateAtCutoff() {
        val history = listOf(
            Period(from.minusDays(31), from.minusDays(24)),
            Period(from, from.plusDays(3)),
            Period(from.plusDays(27)),
            Period(from.plusDays(57), from.plusDays(61)),
            Period(today, today.plusDays(1)),
            Period(today.plusDays(30))
        )
        val summary = history.cycleSummary(today, AnalyticsRange.Quarter)
        assertEquals(listOf(27L, 30L, 35L), summary.cycles.map { it.days })
        assertEquals(31L, summary.averageDays)
        assertEquals(35L, summary.lastDays)
        assertEquals(27L, summary.shortest)
        assertEquals(35L, summary.longest)
        assertEquals(8L, summary.spread)
        assertEquals(2, summary.bleedingCount)
        assertEquals(5L, summary.averageBleedingDays)

        val rows = CycleReport.build(AnalyticsRange.Quarter, today, setOf(ReportSection.Summary),
            history, emptyMap()).blocks.single().rows
        assertTrue("Средняя длина цикла · 31 день" in rows)
        assertTrue("Разница между минимумом и максимумом · 8 дней" in rows)
        assertTrue("Средняя длительность месячных · 5 дней" in rows)
    }

    @Test fun currentPeriodCanHaveKnownDurationBeforeAnyCycleCompletes() {
        val summary = listOf(Period(today, today)).cycleSummary(today, AnalyticsRange.All)
        assertNull(summary.averageDays)
        assertNull(summary.lastDays)
        assertNull(summary.spread)
        assertEquals(1L, summary.averageBleedingDays)
    }

    @Test fun oldAndUnknownDurationsAreNotZeroes() {
        val summary = listOf(Period(from.minusDays(20), from.minusDays(19)), Period(today))
            .cycleSummary(today, AnalyticsRange.Quarter)
        assertTrue(summary.cycles.isEmpty())
        assertNull(summary.averageBleedingDays)
        assertEquals(0, summary.bleedingCount)
    }
}
