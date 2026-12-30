package app.wetty

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickIntimacyTest {
    @Test fun tappingAgainRemovesOnlyThePlainMark() {
        val original = DayEntry(libido = Libido.Low).withMood("Грусть")
        val marked = original.toggleSimpleIntimacy()
        assertEquals(listOf(IntimacyEvent()), marked.recordedIntimacy)
        assertEquals(original, marked.toggleSimpleIntimacy())
        assertEquals(marked, marked.toggleSimpleIntimacy().toggleSimpleIntimacy())
    }

    @Test fun protectsLegacyDetailsAndMultipleEvents() {
        for (day in listOf(
            DayEntry().with(DiaryCategory.Intimacy, listOf("Близость")),
            DayEntry(intimacyEvents = listOf(IntimacyEvent(CondomUse.Used))),
            DayEntry(intimacyEvents = listOf(IntimacyEvent(contraception = setOf(Contraception.Pill)))),
            DayEntry(intimacyEvents = List(2) { IntimacyEvent() })
        )) assertEquals(day, day.toggleSimpleIntimacy())
    }
}
