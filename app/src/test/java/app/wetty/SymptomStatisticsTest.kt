package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SymptomStatisticsTest {
    private val today = LocalDate.of(2026, 12, 27)

    @Test
    fun overviewRanksOnlyPresentDaysAndSkipsAbsences() {
        val marks = mapOf(
            DiarySymptom.Headache to SymptomMark.Mild,
            DiarySymptom.Pain to SymptomMark.Absent,
            DiarySymptom.Fatigue to SymptomMark.Strong
        )
        val stats = symptomStatistics(mapOf(
            today to DayEntry(symptomMarks = marks),
            today.minusDays(3) to DayEntry(symptomMarks = mapOf(DiarySymptom.Fatigue to SymptomMark.Mild))
        ), today, AnalyticsRange.All)
        assertEquals(listOf(DiarySymptom.Fatigue to 2, DiarySymptom.Headache to 1), stats.topSymptoms())
    }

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
    fun heatmapOnlyShowsMarksForTheSelectedSymptomAndDatesInRange() {
        val fatigue = DiarySymptom.Fatigue
        val today = LocalDate.of(2028, 2, 28)
        val first = today.minusMonths(3)
        val diary = mapOf(
            first.minusDays(1) to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Strong)),
            first to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Absent)),
            today.minusDays(3) to DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Усталость"))),
            today.minusDays(2) to DayEntry(symptomMarks = mapOf(DiarySymptom.Headache to SymptomMark.Absent)),
            today.minusDays(1) to DayEntry(mapOf(DiaryCategory.Mood to listOf("Радость"))),
            today to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Mild)),
            today.plusDays(1) to DayEntry(symptomMarks = mapOf(fatigue to SymptomMark.Absent))
        )
        val stats = symptomStatistics(diary, today, AnalyticsRange.Quarter)
        val days = symptomHeatmapDays(YearMonth.from(today), first, today, fatigue, stats.marksByDate)
        assertNull(days.first()) // February 1 is a Tuesday.
        assertEquals(SymptomMark.Present, days.first { it?.date == today.minusDays(3) }?.mark)
        assertNull(days.first { it?.date == today.minusDays(2) }?.mark)
        assertNull(days.first { it?.date == today.minusDays(1) }?.mark)
        assertEquals(SymptomMark.Mild, days.first { it?.date == today }?.mark)
        assertFalse(days.any { it?.date == today.plusDays(1) }) // February 29 is outside the range.

        val boundary = symptomHeatmapDays(YearMonth.from(first), first, today, fatigue, stats.marksByDate)
        assertEquals(first, boundary.filterNotNull().first().date)
        assertEquals(SymptomMark.Absent, boundary.filterNotNull().first().mark)

        val gap = symptomHeatmapDays(YearMonth.of(2027, 12), first, today, fatigue, stats.marksByDate)
        assertEquals(31, gap.filterNotNull().size)
        assertTrue(gap.filterNotNull().all { it.mark == null })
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
