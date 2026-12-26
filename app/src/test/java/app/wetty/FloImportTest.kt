package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FloImportTest {
    private val today = date("2026-04-15")

    @Test fun preservesCalendarDateInFloTimestamps() {
        val expected = date("2026-01-31")
        assertEquals(expected, parseFloDate("2026-01-31"))
        assertEquals(expected, parseFloDate("2026-01-31 00:00:00.0"))
        assertEquals(expected, parseFloDate("2026-01-31T23:00:00-03:00"))
        assertEquals(expected, parseFloDate("2026-01-31T23:00:00-0300"))
        assertNull(parseFloDate("2026-02-29"))
        assertNull(parseFloDate("2026-01-31garbage"))
    }

    @Test fun neverOverwritesExistingPeriodsAndRepeatAddsNothing() {
        val saved = period("2026-02-02", "2026-02-06")
        val january = period("2026-01-01", "2026-01-05")
        val march = period("2026-03-01")
        val export = FloExport(listOf(
            row(1, january),
            row(2, period("2026-02-01", "2026-02-02")),
            row(3, period("2026-02-02")),
            row(4, march),
            row(5, january),
            row(6, saved)
        ), emptyList(), 0, 0, 0)
        val result = export.preview(listOf(saved), today)
        assertEquals(listOf(january, march), result.additions)
        assertEquals(
            listOf(FloSkip.Overlap, FloSkip.Overlap, FloSkip.Duplicate, FloSkip.Duplicate),
            result.skipped.map { it.reason }
        )
        val repeated = export.preview(listOf(january, saved, march), today)
        assertTrue(repeated.additions.isEmpty())
        assertEquals(4, repeated.skipped.count { it.reason == FloSkip.Duplicate })
    }

    @Test fun preservesFileOrderForOverlappingRowsAndReportsFutureAndInvalidDates() {
        val earlier = period("2026-01-01", "2026-01-10")
        val firstInFile = period("2026-01-10", "2026-01-12")
        val future = period("2026-04-14", "2026-04-16")
        val invalid = FloSkipped(4, date("2026-03-10"), null, FloSkip.InvalidEnd)
        val result = FloExport(
            listOf(row(1, firstInFile), row(2, earlier), row(3, future)),
            listOf(invalid), 0, 0, 0
        ).preview(emptyList(), today)
        assertEquals(listOf(firstInFile), result.additions)
        assertEquals(listOf(2, 3, 4), result.skipped.map { it.number })
        assertEquals(listOf(FloSkip.Overlap, FloSkip.Future, FloSkip.InvalidEnd), result.skipped.map { it.reason })
    }

    private fun date(value: String) = LocalDate.parse(value)
    private fun period(start: String, end: String? = null) = Period(date(start), end?.let(::date))
    private fun row(number: Int, period: Period) = FloRow(number, period)
}
