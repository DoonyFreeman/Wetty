package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class DiaryCodecTest {
    @Test fun newSymptomsKeepSeverityAndLegacyValuesWhenMoodChanges() {
        val raw = """{"Mood":["Радость"],"Symptoms":["Сонливость","Старая отметка"],
            "symptom_marks":{"dryness":"moderate","dizziness":"absent"}}"""
        val entry = DiaryCodec.decode(raw).withMood("Тревога")
        val restored = DiaryCodec.decode(DiaryCodec.encode(entry))
        assertEquals(entry, restored)
        assertEquals(setOf("Сонливость", "Сухость"), restored.presentSymptoms.map { it.title }.toSet())
        assertEquals(listOf("Тревога", "Сонливость", "Сухость", "Старая отметка"), restored.summaryBadges)
        assertTrue(SymptomMark.Absent in restored.recordedSymptoms.values)
    }

    private val mixed = """{
        "Mood":["Радость","Грусть"],"Note":["Тест\n2"],"Symptoms":["Старая отметка"],
        "Metrics":["Тест"],"Intimacy":["Близость"],"Medication":["A"],
        "intimacy_events":[{"condom":"used","methods":["pill"]}],"libido":"medium",
        "symptom_marks":{"fatigue":"absent"},"discharge":{"color":"white"},
        "measurements":{"basal_temperature":"36.42","weight":"64.5"}
    }"""

    @Test fun changingMoodPreservesLegacyAndStructuredFields() {
        val entry = DiaryCodec.decode(mixed)
        assertEquals(2, entry[DiaryCategory.Mood].size)
        assertEquals(2, entry.recordedIntimacy.size)
        assertEquals(Libido.Medium, entry.libido)
        assertEquals(DischargeColor.White, entry.discharge.color)
        assertEquals("36.42", entry.measurements[MeasurementKind.BasalTemperature]?.decimal)
        assertEquals("Тест\n2", entry[DiaryCategory.Note].single())
        val edited = entry.withMood("Грусть")
        assertEquals(edited, DiaryCodec.decode(DiaryCodec.encode(edited)))
        assertEquals(entry.entries - DiaryCategory.Mood, edited.entries - DiaryCategory.Mood)
    }

    @Test fun selectiveReadIgnoresUnrelatedInvalidDataButFullReadFails() {
        val raw = mixed.replace("36.42", "invalid")
        val symptoms = DiaryCodec.decode(raw, setOf(DiaryCategory.Symptoms))
        assertEquals(DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Старая отметка")),
            symptomMarks = mapOf(DiarySymptom.Fatigue to SymptomMark.Absent)), symptoms)
        assertThrows(IOException::class.java) { DiaryCodec.decode(raw) }
        assertThrows(IOException::class.java) { DiaryCodec.decode("invalid") }
    }

    @Test fun calendarDoesNotCountLibidoAlone() {
        assertTrue(DiaryCodec.hasIntimacy("""{"Intimacy":["Близость"]}"""))
        assertTrue(DiaryCodec.hasIntimacy("""{"intimacy_events":[{"condom":"used","methods":[]}]}"""))
        assertFalse(DiaryCodec.hasIntimacy("""{"libido":"low"}"""))
    }
}
