package app.wetty

import android.util.JsonReader
import android.util.JsonToken
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.TreeMap

internal enum class FloSkip(val label: String) {
    InvalidStart("Нет корректной даты начала"),
    InvalidEnd("Некорректная дата окончания"),
    Reversed("Окончание раньше начала"),
    Future("Дата в будущем"),
    Duplicate("Такая запись уже есть"),
    Overlap("Пересекается с другой записью")
}

internal data class FloRow(val number: Int, val period: Period)

internal data class FloSkipped(val number: Int, val start: LocalDate?, val end: LocalDate?, val reason: FloSkip)

internal data class FloPreview(val additions: List<Period>, val skipped: List<FloSkipped>)

internal data class FloExport(
    val rows: List<FloRow>,
    val invalid: List<FloSkipped>,
    val notes: Int,
    val diary: Int,
    val otherFields: Int
) {
    fun preview(existing: List<Period>, today: LocalDate): FloPreview {
        val occupied = TreeMap<LocalDate, Period>()
        existing.forEach { occupied[it.start] = it }
        val additions = mutableListOf<Period>()
        val skipped = invalid.toMutableList()
        for ((number, period) in rows) {
            val end = period.end ?: period.start
            val previous = occupied.floorEntry(period.start)?.value
            val next = occupied.higherKey(period.start)
            val reason = when {
                end > today -> FloSkip.Future
                previous == period -> FloSkip.Duplicate
                previous != null && (previous.end ?: previous.start) >= period.start -> FloSkip.Overlap
                next != null && next <= end -> FloSkip.Overlap
                else -> null
            }
            if (reason == null) {
                additions += period
                occupied[period.start] = period
            } else {
                skipped += FloSkipped(number, period.start, period.end, reason)
            }
        }
        return FloPreview(additions.sortedBy { it.start }, skipped.sortedBy { it.number })
    }
}

internal class FloFormatException : IOException()
internal class FloSizeException : IOException()

private const val FLO_MAX_BYTES = 16 * 1024 * 1024
private const val FLO_MAX_ROWS = 10_000
private val compactOffset = Regex("([+-]\\d{2})(\\d{2})$")

internal fun parseFloDate(value: String): LocalDate? {
    val date = value.trim()
    if (date.length !in 10..40 || date[4] != '-' || date[7] != '-') return null
    return try {
        if (date.length == 10) return LocalDate.parse(date)
        if (date[10] != ' ' && date[10] != 'T') return null
        val timestamp = (date.take(10) + "T" + date.substring(11)).replace(compactOffset, "$1:$2")
        // Keep the calendar day in the export, including when it gives an offset.
        if (timestamp.endsWith("Z") || timestamp.indexOfAny(charArrayOf('+', '-'), 11) >= 0) {
            OffsetDateTime.parse(timestamp).toLocalDate()
        } else {
            LocalDateTime.parse(timestamp).toLocalDate()
        }
    } catch (_: DateTimeException) {
        null
    }
}

internal fun readFloExport(input: InputStream): FloExport =
    JsonReader(InputStreamReader(FloInput(input), Charsets.UTF_8.newDecoder())).use { json ->
        if (json.peek() != JsonToken.BEGIN_OBJECT) throw FloFormatException()
        val rows = mutableListOf<FloRow>()
        val invalid = mutableListOf<FloSkipped>()
        var foundOperational = false
        var foundCycles = false
        var notes = 0
        var diary = 0
        var otherFields = 0

        json.beginObject()
        while (json.hasNext()) {
            when (json.nextName()) {
                "operationalData" -> {
                    if (foundOperational || json.peek() != JsonToken.BEGIN_OBJECT) throw FloFormatException()
                    foundOperational = true
                    json.beginObject()
                    while (json.hasNext()) {
                        when (json.nextName()) {
                            "cycles" -> {
                                if (foundCycles || json.peek() != JsonToken.BEGIN_ARRAY) throw FloFormatException()
                                foundCycles = true
                                json.beginArray()
                                var number = 0
                                while (json.hasNext()) {
                                    if (++number > FLO_MAX_ROWS) throw FloSizeException()
                                    otherFields += json.readFloRow(number, rows, invalid)
                                }
                                json.endArray()
                            }
                            "notes" -> notes += json.countIgnored()
                            "point_events_manual_v2" -> diary += json.countIgnored()
                            else -> { json.skipFloValue(); otherFields++ }
                        }
                    }
                    json.endObject()
                }
                "point_events_manual_v2" -> diary += json.countIgnored()
                "pointEventsManualData" -> {
                    if (json.peek() == JsonToken.BEGIN_OBJECT) {
                        json.beginObject()
                        while (json.hasNext()) {
                            if (json.nextName() == "point_events_manual_v2") {
                                diary += json.countIgnored()
                            } else {
                                json.skipFloValue()
                                otherFields++
                            }
                        }
                        json.endObject()
                    } else {
                        json.skipFloValue()
                        otherFields++
                    }
                }
                else -> { json.skipFloValue(); otherFields++ }
            }
        }
        json.endObject()
        if (!foundCycles || json.peek() != JsonToken.END_DOCUMENT) throw FloFormatException()
        FloExport(rows, invalid, notes, diary, otherFields)
    }

private fun JsonReader.readFloRow(number: Int, rows: MutableList<FloRow>, invalid: MutableList<FloSkipped>): Int {
    if (peek() != JsonToken.BEGIN_OBJECT) {
        skipFloValue()
        invalid += FloSkipped(number, null, null, FloSkip.InvalidStart)
        return 0
    }

    var start: LocalDate? = null
    var end: LocalDate? = null
    var foundStart = false
    var foundEnd = false
    var invalidEnd = false
    var ignored = 0
    beginObject()
    while (hasNext()) {
        when (nextName()) {
            "period_start_date" -> {
                if (foundStart) throw FloFormatException()
                foundStart = true
                start = readFloDate()
            }
            "period_end_date" -> {
                if (foundEnd) throw FloFormatException()
                foundEnd = true
                val hasValue = peek() != JsonToken.NULL
                end = readFloDate()
                invalidEnd = hasValue && end == null
            }
            else -> { skipFloValue(); ignored++ }
        }
    }
    endObject()
    when {
        start == null -> invalid += FloSkipped(number, null, end, FloSkip.InvalidStart)
        invalidEnd -> invalid += FloSkipped(number, start, null, FloSkip.InvalidEnd)
        end != null && end < start -> invalid += FloSkipped(number, start, end, FloSkip.Reversed)
        else -> rows += FloRow(number, Period(start, end))
    }
    return ignored
}

private fun JsonReader.readFloDate(): LocalDate? {
    if (peek() == JsonToken.STRING) return parseFloDate(nextString())
    skipFloValue()
    return null
}

private fun JsonReader.countIgnored(): Int {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        val count = if (peek() == JsonToken.NULL) 0 else 1
        skipFloValue()
        return count
    }
    beginArray()
    var count = 0
    while (hasNext()) {
        skipFloValue()
        count++
    }
    endArray()
    return count
}

private fun JsonReader.skipFloValue(depth: Int = 0) {
    if (depth >= 48) throw FloFormatException()
    when (peek()) {
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            while (hasNext()) skipFloValue(depth + 1)
            endArray()
        }
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            while (hasNext()) {
                nextName()
                skipFloValue(depth + 1)
            }
            endObject()
        }
        else -> skipValue()
    }
}

private class FloInput(input: InputStream) : FilterInputStream(input) {
    private var remaining = FLO_MAX_BYTES

    override fun read(): Int {
        val byte = super.read()
        if (byte >= 0 && remaining-- == 0) throw FloSizeException()
        return byte
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0) return read()
        val count = super.read(buffer, offset, minOf(length, remaining))
        if (count > 0) remaining -= count
        return count
    }
}
