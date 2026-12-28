package app.wetty

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DayBoundaryTest {
    private val date = LocalDate.of(2026, 12, 31)

    @Test fun editorUsesWholeRecordedIntervalButDoesNotGuessAnEnd() {
        val history = listOf(Period(date.minusDays(2), date), Period(date.plusDays(5)))
        for (i in 0L..2L) assertEquals(date.minusDays(2), history.periodEditorDate(date.minusDays(i)))
        for (i in listOf(1L, 5L, 6L)) assertEquals(date.plusDays(i), history.periodEditorDate(date.plusDays(i)))
    }

    @Test fun midnightAndZoneChangeRespectOriginalDiaryDate() {
        val before = Clock.fixed(Instant.parse("2026-12-31T23:59:00Z"), ZoneId.of("UTC"))
        val after = Clock.offset(before, java.time.Duration.ofMinutes(2))
        val draft = date.plusDays(1)
        assertFalse(draft.canRecord(before))
        assertTrue(draft.canRecord(after))
        assertFalse(draft.canRecord(after.withZone(ZoneId.of("America/New_York"))))
        assertTrue(date.canRecord(after))
    }
}
