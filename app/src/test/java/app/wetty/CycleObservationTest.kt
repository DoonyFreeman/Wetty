package app.wetty

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CycleObservationTest {
    private val first = LocalDate.of(2026, 6, 1)
    private fun day(offset: Long) = first.plusDays(offset)
    private fun marked(symptom: DiarySymptom) = mapOf(symptom to SymptomMark.Present)

    @Test fun windowsUseOnlyLatestCompletedCyclesAndStayInsideTheirBounds() {
        val history = (0L..210L step 30).map { Period(day(it)) } + Period(day(212)) + Period(day(240))
        val windows = history.observationWindows(day(212)).takeLast(recentObservationCycles)
        assertEquals(6, windows.size)
        assertEquals(listOf(85L, 86L, 87L, 88L, 89L).map(::day), windows.first())
        assertEquals(listOf(day(210), day(211)), windows.last())
        assertFalse(windows.flatten().contains(day(212)))
    }

    @Test fun repeatedDaysCountOnceAndMissingCyclesAreExcluded() {
        val windows = (0L..150L step 30).map { cycle -> listOf(day(cycle + 25), day(cycle + 26)) }
        val symptoms = mapOf(
            day(25) to marked(DiarySymptom.Fatigue),
            day(26) to marked(DiarySymptom.Fatigue),
            day(55) to marked(DiarySymptom.Fatigue),
            day(85) to marked(DiarySymptom.Pain),
            day(115) to mapOf(DiarySymptom.Fatigue to SymptomMark.Absent),
            day(117) to marked(DiarySymptom.Fatigue)
        )
        val observation = findObservation(windows, symptoms)!!
        assertEquals(DiarySymptom.Fatigue, observation.symptom)
        assertEquals(2, observation.matchingCycles)
        assertEquals(3, observation.recordedCycles)
        assertEquals(day(25), observation.start)
        assertEquals(day(115), observation.end)
        assertEquals(listOf(day(55), day(26), day(25)), observation.dates)
    }

    @Test fun comparisonUsesOnlyCyclesWithMarksForTheSameSymptom() {
        val windows = (0L..150L step 30).map { cycle -> listOf(day(cycle + 25), day(cycle + 26)) }
        val fatigue = DiarySymptom.Fatigue
        val headache = DiarySymptom.Headache
        val marks = mapOf(
            day(25) to mapOf(fatigue to SymptomMark.Absent, headache to SymptomMark.Mild),
            day(26) to marked(fatigue),
            day(55) to mapOf(fatigue to SymptomMark.Strong, headache to SymptomMark.Absent),
            day(85) to marked(headache),
            day(115) to mapOf(fatigue to SymptomMark.Absent),
            day(147) to marked(fatigue)
        )
        val observations = findObservations(windows, marks)
        assertEquals(listOf(fatigue, headache), observations.map { it.symptom })
        assertEquals(listOf(2, 2), observations.map { it.matchingCycles })
        assertEquals(listOf(3, 3), observations.map { it.recordedCycles })
        assertEquals(listOf(day(55), day(26)), observations.first().dates)
        assertEquals(observations, findObservations(windows.dropLast(1), marks))
        val afterRemovingAbsence = findObservations(windows, marks - day(115))
        assertEquals(2, afterRemovingAbsence.first().recordedCycles)
        assertEquals(2, afterRemovingAbsence.first().matchingCycles)
    }

    @Test fun analyticsExcludesCutOffWindowsAndCanReadMoreThanSixCycles() {
        val history = (0L..240L step 30).map { Period(day(it)) }
        assertEquals(8, history.observationWindows(day(240), from = day(25)).size)
        val windows = history.observationWindows(day(210), from = day(26))
        assertEquals(6, windows.size)
        assertEquals(day(55), windows.first().first())
        assertEquals(day(209), windows.last().last())
    }

    @Test fun noObservationFromOneRecordedCycleOrUnrelatedDates() {
        val windows = listOf(listOf(day(28)), listOf(day(58)), listOf(day(88)))
        assertNull(findObservation(windows, mapOf(
            day(28) to marked(DiarySymptom.Fatigue),
            day(58) to marked(DiarySymptom.Fatigue),
            day(89) to marked(DiarySymptom.Fatigue)
        )))
        assertNull(findObservation(windows, mapOf(
            day(28) to marked(DiarySymptom.Fatigue),
            day(58) to marked(DiarySymptom.Headache),
            day(88) to marked(DiarySymptom.Bloating)
        )))
    }
}
