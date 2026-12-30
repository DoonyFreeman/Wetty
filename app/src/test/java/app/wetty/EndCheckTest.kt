package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class EndCheckTest {
    private val start = LocalDate.of(2026, 12, 29)
    private val open = Profile(null, listOf(Period(start)))

    @Test fun neverInventsAnEndOrCountsAnOpenPeriod() {
        assertNull(Profile(null, emptyList()).endCheckDate())
        assertNull(open.copy(periods = listOf(Period(start, start))).endCheckDate())
        assertEquals(start.plusDays(1), open.endCheckDate())
        assertNull(open.periods.single().bleedingDays)
    }

    @Test fun usesOnlyKnownDurationsWithInclusiveDatesAcrossNewYear() {
        val history = listOf(4L, null, 6L, 5L).mapIndexed { i, length ->
            val day = start.minusDays((4 - i) * 28L)
            Period(day, length?.let { day.plusDays(it - 1) })
        }
        assertEquals(LocalDate.of(2027, 1, 2), open.copy(periods = history + open.periods).endCheckDate())
    }

    @Test fun postponementDoesNotChangeHistoryOrApplyToAnotherStart() {
        val later = open.copy(preferences = open.preferences.copy(endCheckStart = start, endCheckAfter = start.plusDays(3)))
        assertEquals(start.plusDays(3), later.endCheckDate())
        assertEquals(open.periods, later.periods)
        assertEquals(start.plusDays(2), later.copy(periods = listOf(Period(start.plusDays(1)))).endCheckDate())
        assertFalse(later.shouldAskForEnd(start.plusDays(2)))
        assertTrue(later.shouldAskForEnd(start.plusDays(3)))
        assertFalse(later.shouldAskForEnd(start.plusMonths(2)))
    }
}
