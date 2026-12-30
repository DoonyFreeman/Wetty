package app.wetty

import org.junit.Assert.*
import org.junit.Test

class QuickLayoutTest {
    @Test fun tilesDistinguishRecordedAbsenceFromAnEmptyDayAndKeepLegacyEntries() {
        val entry = DayEntry(
            entries = mapOf(DiaryCategory.Intimacy to listOf("Да"), DiaryCategory.Note to listOf("Тест")),
            symptomMarks = mapOf(DiarySymptom.Pain to SymptomMark.Absent),
            measurements = mapOf(MeasurementKind.Weight to Measurement.parse("64")!!)
        )
        assertEquals(
            listOf(QuickItem.Intimacy, QuickItem.Symptoms, QuickItem.Metrics, QuickItem.Note),
            QuickItem.entries.filter { it.hasRecord(entry, false) }
        )
        assertEquals(listOf(QuickItem.Period), QuickItem.entries.filter { it.hasRecord(DayEntry(), true) })
        assertTrue(QuickItem.entries.none { it.hasRecord(DayEntry(), false) })
    }

    @Test fun libidoAloneDoesNotCheckTheQuickIntimacyToggle() {
        val entry = DayEntry(libido = Libido.Low)
        assertFalse(QuickItem.Intimacy.hasRecord(entry, false))
        val marked = entry.toggleSimpleIntimacy()
        assertTrue(QuickItem.Intimacy.hasRecord(marked, false))
        assertEquals(entry, marked.toggleSimpleIntimacy())
    }

    @Test fun defaultsAndRecovery() {
        val expected = listOf(QuickItem.Intimacy, QuickItem.Symptoms, QuickItem.Mood, QuickItem.Discharge)
        for (raw in listOf(null, "", "unknown", "Mood,Mood", "-Mood")) {
            assertEquals(expected, QuickLayout.decode(raw).visible)
        }
    }

    @Test fun hiddenSectionsKeepTheirPositionAndLastSectionCannotBeHidden() {
        val layout = QuickLayout().toggle(QuickItem.Note).move(QuickItem.Note, -1).toggle(QuickItem.Mood)
        val restored = QuickLayout.decode(layout.encode())
        assertEquals(layout, restored)
        assertFalse(QuickItem.Mood in restored.visible)
        assertTrue(restored.order.indexOf(QuickItem.Note) < restored.order.indexOf(QuickItem.Metrics))
        val one = restored.visible.drop(1).fold(restored) { value, item -> value.toggle(item) }
        assertEquals(one, one.toggle(one.visible.single()))
        assertEquals(one, one.move(one.order.first(), -1))
    }
}
