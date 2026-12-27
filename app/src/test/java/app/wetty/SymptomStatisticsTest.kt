package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SymptomStatisticsTest {
    private val today = LocalDate.of(2026, 12, 27)

    @Test
    fun onlyExplicitAbsenceCountsAndSeveralSymptomsShareOneDay() {
        val fatigue = DiarySymptom.Fatigue
        val headache = DiarySymptom.Headache
        val diary = mapOf(
            today to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Absent, headache to SymptomMark.Mild)),
            today.minusDays(1) to DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Усталость", "Усталость"))),
            today.minusDays(2) to DayEntry(mapOf(DiaryCategory.Mood to listOf("Радость"))),
            today.minusDays(4) to DayEntry(symptomMarks = mapOf(headache to SymptomMark.Absent)),
            today.plusDays(1) to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Absent)),
            today.minusMonths(3).minusDays(1) to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Absent)),
            today.minusMonths(3) to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Strong))
        )
        val stats = symptomStatistics(diary, today, AnalyticsRange.Quarter)
        assertEquals(4, stats.recordedDays)
        assertEquals(3, stats.daysWithSymptoms)
        assertEquals(SymptomDayCounts(2, 1), stats.bySymptom[fatigue])
        assertEquals(SymptomDayCounts(1, 1), stats.bySymptom[headache])
        assertNull(stats.bySymptom[DiarySymptom.Pain])
    }

    @Test
    fun clearingOneLegacyMarkPreservesOtherMarksAndUnrecognizedLabels() {
        val fatigue = DiarySymptom.Fatigue
        val original = DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Усталость", "Тошнота", "Другое")))
        val updated = original.withSymptom(fatigue, SymptomMark.Absent)
        assertEquals(mapOf(DiarySymptom.Nausea to SymptomMark.Present, fatigue to SymptomMark.Absent), updated.recordedSymptoms)
        assertEquals(setOf(DiarySymptom.Nausea), updated.presentSymptoms)
        assertEquals(listOf("Тошнота", "Другое"), updated[DiaryCategory.Symptoms])
        val cleared = updated.withSymptom(fatigue, null)
        assertEquals(mapOf(DiarySymptom.Nausea to SymptomMark.Present), cleared.recordedSymptoms)
    }
}
