package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SetupTest {
    private val today = LocalDate.of(2026, 12, 18)

    @Test fun optionalFieldsStayUnknown() {
        assertEquals(Profile(null, emptyList()), profileFrom("   ", null, today))
    }

    @Test fun rejectsFutureStart() {
        assertNull(profileFrom("Аня", today.plusDays(1), today))
    }

    @Test fun dayCountIncludesStartAndCrossesYearBoundary() {
        val profile = profileFrom("  Аня ", today, today)!!
        assertEquals("Аня", profile.name)
        assertEquals(1L, profile.dayOn(today))
        assertEquals(15L, profile.dayOn(LocalDate.of(2027, 1, 1)))
        assertNull(profile.dayOn(today.minusDays(1)))
    }
}
