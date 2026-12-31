package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReadingPicksTest {
    private val today = LocalDate.of(2026, 1, 3)
    private fun day(symptom: DiarySymptom) = DayEntry().withSymptom(symptom, SymptomMark.Mild)

    @Test fun recentDistinctTopicsKeepLatestEvidenceAcrossYearBoundary() {
        val records = mapOf(
            today.plusDays(1) to day(DiarySymptom.Cramps),
            today to day(DiarySymptom.Headache),
            today.minusDays(1) to day(DiarySymptom.Headache),
            today.minusDays(13) to DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Вздутие"))),
            today.minusDays(14) to day(DiarySymptom.Insomnia)
        )
        val picks = readingPicks(today, records::get)
        assertEquals(listOf(Article.Headache, Article.Bloating), picks.filter { it.reason != null }.map { it.article })
        assertEquals(today, picks.first().date)
        assertEquals(3, picks.map { it.article }.distinct().size)
    }

    @Test fun noInferenceFromAbsenceGapsNotesOrUnknownLabels() {
        val entry = DayEntry(mapOf(DiaryCategory.Symptoms to listOf("Бессонница", "Другое"),
            DiaryCategory.Note to listOf("Тревога"), DiaryCategory.Mood to listOf("Свой текст")),
            symptomMarks = mapOf(DiarySymptom.Insomnia to SymptomMark.Absent))
        val defaults = readingPicks(today) { null }
        assertEquals(defaults, readingPicks(today) { entry })
        assertTrue(defaults.all { it.reason == null })
    }

    @Test fun deletingMoodRemovesExplanationAndKeepsOtherTopics() {
        val mood = DayEntry(mapOf(DiaryCategory.Mood to listOf("Тревога")))
        val records = mutableMapOf(today to mood, today.minusDays(1) to day(DiarySymptom.Sleepiness))
        assertEquals(Article.Breathing, readingPicks(today, records::get).first().article)
        records.remove(today)
        val picks = readingPicks(today, records::get)
        assertEquals(Article.Sleep, picks.first().article)
        assertEquals(1, picks.count { it.reason != null })
    }

    @Test fun additionalTopicsRequireAnExplicitPositiveMark() {
        for ((symptom, id) in mapOf(
            DiarySymptom.Nausea to "nausea", DiarySymptom.BackPain to "back_pain",
            DiarySymptom.Constipation to "constipation", DiarySymptom.Dizziness to "dizziness",
            DiarySymptom.BreastTenderness to "breast_pain", DiarySymptom.Dryness to "dryness"
        )) {
            val pick = readingPicks(today) { day(symptom) }.first()
            assertEquals(id, pick.article.id)
            assertEquals(symptom.title, pick.reason)
            val absent = DayEntry().withSymptom(symptom, SymptomMark.Absent)
            assertEquals(readingPicks(today) { null }, readingPicks(today) { absent })
        }
    }
}
