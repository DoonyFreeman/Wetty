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
}
