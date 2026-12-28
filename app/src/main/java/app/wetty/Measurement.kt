package app.wetty

import java.math.BigDecimal

internal enum class MeasurementKind(val id: String, val title: String, val unit: String) {
    Weight("weight", "Вес", "кг"),
    BodyTemperature("body_temperature", "Температура тела", "°C"),
    BasalTemperature("basal_temperature", "Базальная температура", "°C");

    fun format(value: Measurement): String = "${value.localized} $unit"
}

@JvmInline
internal value class Measurement private constructor(val hundredths: Int) {
    val decimal: String get() = formatHundredths(hundredths)
    val localized: String get() = decimal.replace('.', ',')

    companion object {
        const val MAX_INPUT_LENGTH = 9
        private val decimalPattern = Regex("[0-9]{0,6}([.,][0-9]{1,2})?")

        fun parse(input: String): Measurement? {
            val text = input.trim()
            if (text.isEmpty() || !decimalPattern.matches(text)) return null
            val hundredths = text.replace(',', '.').toBigDecimal().movePointRight(2).intValueExact()
            return if (hundredths > 0) Measurement(hundredths) else null
        }
    }
}

internal fun formatHundredths(hundredths: Int): String =
    BigDecimal.valueOf(hundredths.toLong(), 2).stripTrailingZeros().toPlainString()
