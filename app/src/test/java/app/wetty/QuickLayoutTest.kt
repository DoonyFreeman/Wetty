package app.wetty

import org.junit.Assert.*
import org.junit.Test

class QuickLayoutTest {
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

    @Test fun favoritesKeepTapOrderAndNeverHideExistingMarks() {
        val old = QuickLayout().toggle(QuickItem.Note).move(QuickItem.Note, -1)
        val layout = QuickLayout.decode(old.encode()).pin(DiarySymptom.Acne).pin(DiarySymptom.Pain)
        assertEquals(layout, QuickLayout.decode(layout.encode()))
        assertEquals(old.visible, layout.visible)
        assertEquals(listOf(DiarySymptom.Acne, DiarySymptom.Pain, DiarySymptom.Fatigue),
            layout.choices(setOf(DiarySymptom.Fatigue, DiarySymptom.Acne), false))
        assertEquals(DiarySymptom.entries.toSet(), layout.choices(emptySet(), true).toSet())
        assertEquals(old, layout.pin(DiarySymptom.Acne).pin(DiarySymptom.Pain))
        assertEquals(DiarySymptom.entries, old.choices(emptySet(), false))
        assertEquals(listOf(DiarySymptom.Acne), QuickLayout.decode(old.encode() + "|acne,unknown,acne").favorites)
    }
}
