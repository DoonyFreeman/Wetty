package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class QuickDraftTest {
    private val date = LocalDate.of(2026, 12, 31)

    @Test fun dismissingAQuickEditDropsChangesAndNestedEditors() {
        val diary = DiaryViewModel()
        val original = DayEntry().withMood("Грусть")
        diary.beginQuick(date, DiaryCategory.Symptoms, original)
        diary.changeQuick(original.withSymptom(DiarySymptom.Pain, SymptomMark.Present))
        diary.symptomEditor = DiaryViewModel.SymptomEditor(date)
        assertNull(diary.pending)
        assertNull(diary.written)
        assertFalse(diary.saving)
        diary.dismissEditors()
        assertNull(diary.quickDraft)
        assertNull(diary.symptomEditor)
        diary.beginQuick(date, DiaryCategory.Mood, original)
        assertEquals(original, diary.quickDraft?.entry)
    }

    @Test fun aSecondTapCannotSwitchAnOpenCategoryOrReplaceItsDraft() {
        val diary = DiaryViewModel()
        val original = DayEntry(libido = Libido.Low)
        diary.beginQuick(date, DiaryCategory.Intimacy, original)
        diary.changeQuick(original.toggleSimpleIntimacy())
        diary.beginQuick(date.plusDays(1), DiaryCategory.Mood, DayEntry())
        val draft = requireNotNull(diary.quickDraft)
        assertEquals(date, draft.date)
        assertEquals(DiaryCategory.Intimacy, draft.category)
        assertTrue(draft.entry.hasIntimacy)
        diary.changeQuick(draft.entry.toggleSimpleIntimacy())
        assertEquals(original, diary.quickDraft?.entry)
        diary.clear()
        assertNull(diary.quickDraft)
    }

    @Test fun inlineChangesEditOneEventAndOnlyAppendAtTheRequestedPosition() {
        val diary = DiaryViewModel()
        val first = IntimacyEvent(CondomUse.Used, comment = "Первый")
        val original = DayEntry(intimacyEvents = listOf(first))
        diary.beginQuick(date, DiaryCategory.Intimacy, original)
        val second = IntimacyEvent(CondomUse.Failed)
        diary.changeQuickEvent(1, second)
        diary.changeQuickEvent(1, second.copy(comment = "Второй"))
        assertEquals(listOf(first, second.copy(comment = "Второй")), diary.quickDraft?.entry?.recordedIntimacy)
        diary.changeQuickEvent(1, null)
        assertEquals(original, diary.quickDraft?.entry)
        diary.changeQuickEvent(0, null)
        diary.dismissEditors()
        diary.beginQuick(date, DiaryCategory.Intimacy, original)
        assertEquals(original, diary.quickDraft?.entry)
    }

    @Test fun inlineEditsRespectLegacyOffsetsAndDailyLimit() {
        val diary = DiaryViewModel()
        val original = DayEntry(mapOf(DiaryCategory.Intimacy to listOf("Близость")),
            List(MAX_INTIMACY_EVENTS_PER_DAY - 1) { IntimacyEvent(CondomUse.Used) })
        diary.beginQuick(date, DiaryCategory.Intimacy, original)
        diary.changeQuickEvent(MAX_INTIMACY_EVENTS_PER_DAY, IntimacyEvent())
        assertEquals(original, diary.quickDraft?.entry)
        diary.changeQuickEvent(0, IntimacyEvent(comment = "Тест"))
        val edited = requireNotNull(diary.quickDraft).entry
        assertFalse(edited.hasLegacyIntimacy)
        assertEquals(original.intimacyEvents, edited.intimacyEvents.drop(1))
    }

    @Test fun noQuickTileStartsADiaryDialog() {
        val diary = DiaryViewModel()
        for (category in DiaryCategory.entries) {
            diary.beginQuick(date, category, DayEntry())
            assertNull(diary.editor)
            assertNull(diary.dischargeEditor)
            assertNull(diary.measurementEditor)
            assertNull(diary.symptomEditor)
            diary.dismissEditors()
        }
    }

    @Test fun measurementsCommitTogetherOrNotAtAll() {
        val weight = MeasurementKind.Weight
        val temp = MeasurementKind.BodyTemperature
        val day = DayEntry().withMood("Грусть").withMeasurement(weight, Measurement.parse("55"))
        val draft = DiaryViewModel.QuickDraft(date, DiaryCategory.Metrics, day,
            text = "  пример  ", inputs = mapOf(weight to "", temp to "36,123"))
        assertNull(draft.result())
        val valid = draft.copy(inputs = draft.inputs + (temp to "36,7"))
        val expected = day.withMeasurement(weight, null).withMeasurement(temp, Measurement.parse("36.7"))
            .with(DiaryCategory.Metrics, listOf("пример"))
        assertEquals(expected, valid.result())
        assertEquals(expected, valid.result())
    }

    @Test fun textIsReplacedForNotesAndAppendedForMedicationOnlyOnSave() {
        val note = DiaryCategory.Note
        val meds = DiaryCategory.Medication
        val day = DayEntry().with(note, listOf("Текст")).with(meds, listOf("А"))
        val diary = DiaryViewModel()
        diary.beginQuick(date, note, day)
        assertEquals("Текст", diary.quickDraft?.text)
        diary.updateQuick { it.copy(text = " ") }
        assertEquals(day.with(note, emptyList()), diary.quickDraft?.result())
        diary.dismissEditors()
        diary.beginQuick(date, meds, day)
        assertEquals(day, diary.quickDraft?.result())
        diary.updateQuick { it.copy(text = " Б ") }
        assertEquals(day.with(meds, listOf("А", "Б")), diary.quickDraft?.result())
        assertNull(diary.pending)
        assertNull(diary.quickDraft?.copy(entry = day.with(meds, List(24) { "А" }))?.result())
    }

    @Test fun periodTileEditsTheContainingPeriodAndDismissDropsItsDraft() {
        val diary = DiaryViewModel()
        val saved = Period(date.minusDays(3), date)
        diary.beginQuickPeriod(date.minusDays(1), listOf(saved))
        val draft = requireNotNull(diary.quickPeriod)
        assertEquals(saved, draft.original)
        draft.period = saved.copy(end = null)
        diary.beginQuick(date, DiaryCategory.Note, DayEntry())
        assertNull(diary.quickDraft)
        diary.dismissEditors()
        assertNull(diary.quickPeriod)
        diary.beginQuickPeriod(date, listOf(saved))
        assertEquals(saved, diary.quickPeriod?.period)
        diary.dismissEditors()
        diary.beginQuickPeriod(date.plusDays(5), listOf(saved))
        assertNull(diary.quickPeriod?.original)
        assertEquals(Period(date.plusDays(5)), diary.quickPeriod?.period)
    }

    @Test fun customSymptomLimitDoesNotBlockRemovingAnOldMark() {
        val full = DayEntry(mapOf(DiaryCategory.Symptoms to List(24) { "Вариант $it" }))
        assertNull(full.withCustomSymptom("Ещё один"))
        assertNull(DayEntry().withCustomSymptom("\u200B"))
        assertNotNull(full.withoutCustomSymptom(0).withCustomSymptom("Ещё один"))
    }

    @Test fun ownSymptomsPreserveLegacyMarksAndRejectDuplicates() {
        val category = DiaryCategory.Symptoms
        val old = DayEntry(mapOf(category to listOf("Боль", "Старый симптом")))
            .withSymptom(DiarySymptom.Fatigue, SymptomMark.Absent)
        fun draft(text: String) = DiaryViewModel.QuickDraft(date, category, old, text).result()
        assertEquals(old, draft("   "))
        for (invalid in listOf(" боль ", "УСталость", "старый   симптом", "а".repeat(61))) {
            assertNull(draft(invalid))
        }
        val added = requireNotNull(draft("  Мой   симптом "))
        assertEquals(listOf("Старый симптом", "Мой симптом"), added.unrecognizedSymptoms)
        assertEquals(old.recordedSymptoms, added.recordedSymptoms)
        assertEquals(old, added.withoutCustomSymptom(1))
        assertEquals(added, DiaryCodec.decode(DiaryCodec.encode(added)))
        assertEquals(readingPicks(date) { old }, readingPicks(date) { added })
    }
}
