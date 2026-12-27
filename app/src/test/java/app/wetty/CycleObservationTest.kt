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
        val windows = history.observationWindows(day(212))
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
        assertEquals(4, observation.recordedCycles)
        assertEquals(day(25), observation.start)
        assertEquals(day(115), observation.end)
        assertEquals(listOf(day(55), day(26), day(25)), observation.dates)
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
