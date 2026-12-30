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
}
