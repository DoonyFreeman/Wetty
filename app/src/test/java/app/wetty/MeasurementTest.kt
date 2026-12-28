package app.wetty

import org.junit.Assert.*
import org.junit.Test

class MeasurementTest {
    @Test
    fun acceptsEitherDecimalSeparatorAndKeepsHundredths() {
        val value = Measurement.parse(" 36,42 ")!!
        assertEquals(value, Measurement.parse("36.42"))
        assertEquals("36.42", value.decimal)
        assertEquals("36,42", value.localized)
        assertEquals("64,5", Measurement.parse("64,50")!!.localized)
        assertEquals("0,5", Measurement.parse(",5")!!.localized)
    }

    @Test
    fun rejectsMissingAndInvalidValuesWithoutRounding() {
        for (invalid in listOf("", " ", "0", "0.00", "-1", "64.", "36.425", "3,6.4", "1e2", "NaN", "36 °C", "1000000")) {
            assertNull(invalid, Measurement.parse(invalid))
        }
    }
}
