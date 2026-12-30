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
}
