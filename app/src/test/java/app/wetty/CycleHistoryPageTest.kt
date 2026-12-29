package app.wetty

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CycleHistoryPageTest {
    @Test fun recentRowsKeepScaleOfEntireRange() {
        val today = LocalDate.of(2026, 12, 31)
        val periods = listOf(90L, 56L, 29L, 0L).map { Period(today.minusDays(it)) }
        val summary = periods.cycleSummary(today, AnalyticsRange.All)
        val page = summary.historyPage(2)
        assertEquals(listOf(29L, 27L), page.rows.map { it.days })
        assertEquals(34f, page.maxDays)
        assertTrue(page.hasMore)
        assertFalse(page.hasBleeding)
        assertFalse(summary.historyPage(3).hasMore)
        assertTrue(emptyList<Period>().cycleSummary(today, AnalyticsRange.All).historyPage(3).rows.isEmpty())
    }
}
