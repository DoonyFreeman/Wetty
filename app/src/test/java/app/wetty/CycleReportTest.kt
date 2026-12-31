package app.wetty

import org.junit.Assert.*
import java.time.LocalDate
import org.junit.Test

class CycleReportTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val cutoff = today.minusMonths(3)

    @Test
    fun historyAndSummaryUseAnalyticsCutoffAndKeepUnknownEnd() {
        val periods = listOf(
            Period(cutoff.minusDays(28), cutoff.minusDays(24)),
            Period(cutoff, cutoff.plusDays(4)),
            Period(cutoff.plusDays(30)),
            Period(today.plusDays(1))
        )
        val report = CycleReport.build(AnalyticsRange.Quarter, today, defaultReportSections, periods, emptyMap())

        assertEquals(cutoff, report.from)
        assertEquals(today, report.through)
        val summary = report.blocks.first { it.section == ReportSection.Summary }.rows
        assertTrue(summary.any { it.contains("30 дней") })
        val history = report.blocks.first { it.section == ReportSection.History }.rows
        assertEquals(2, history.size)
        assertTrue(history[0].contains("26.09.2026"))
        assertTrue(history[0].contains("30.09.2026"))
        assertTrue(history[1].contains("конец не указан"))
    }

    @Test
    fun intimateEntriesAndNotesRequireIndependentSelection() {
        val diary = mapOf(
            cutoff.minusDays(1) to DayEntry(mapOf(DiaryCategory.Note to listOf("до периода"))),
            today to DayEntry(mapOf(
                DiaryCategory.Note to listOf("личный текст"),
                DiaryCategory.Intimacy to listOf("личная отметка"),
                DiaryCategory.Symptoms to listOf("головная боль")
            )),
            today.plusDays(1) to DayEntry(mapOf(DiaryCategory.Symptoms to listOf("после периода")))
        )
        fun report(vararg sections: ReportSection) =
            CycleReport.build(AnalyticsRange.Quarter, today, sections.toSet(), emptyList(), diary)
                .blocks.flatMap { it.rows }.joinToString("\n")

        assertFalse(defaultReportSections.any { it in setOf(ReportSection.Notes, ReportSection.Intimacy) })
        assertTrue(report(ReportSection.Diary).contains("головная боль"))
        assertFalse(report(ReportSection.Diary).contains("после периода"))
        assertFalse(report(ReportSection.Diary).contains("личн"))
        assertTrue(report(ReportSection.Notes).contains("личный текст"))
        assertFalse(report(ReportSection.Notes).contains("личная отметка"))
        assertFalse(report(ReportSection.Notes).contains("до периода"))
        assertTrue(report(ReportSection.Intimacy).contains("личная отметка"))
        assertFalse(report(ReportSection.Intimacy).contains("личный текст"))
    }

    @Test
    fun modernIntimacyReportsOnlyTheDayAndRequiresOptIn() {
        val diary = mapOf(
            today.minusDays(1) to DayEntry(libido = Libido.Low),
            today to DayEntry(
                intimacyEvents = listOf(IntimacyEvent(CondomUse.NotUsed, setOf(Contraception.Pill), "Личный комментарий")),
                libido = Libido.High
            )
        )
        fun rows(sections: Set<ReportSection>) =
            CycleReport.build(AnalyticsRange.All, today, sections, emptyList(), diary).blocks.flatMap { it.rows }

        assertTrue(rows(defaultReportSections + ReportSection.Diary).isEmpty())
        assertEquals(listOf("26.12.2026 · Близость\nЕсть отметка"), rows(setOf(ReportSection.Intimacy)))
    }

    @Test
    fun dischargeDetailsStayOutOfAllPdfSections() {
        val diary = mapOf(today to DayEntry(
            discharge = Discharge(setOf(DischargeTexture.Creamy), DischargeColor.White, DischargeAmount.Light)
        ))
        val report = CycleReport.build(AnalyticsRange.All, today, ReportSection.entries.toSet(), emptyList(), diary)
        assertFalse(report.hasData)
    }

    @Test
    fun measurementsAndCustomMetricsOnlyAppearInTheSelectedDiarySection() {
        val diary = mapOf(
            today.minusDays(2) to DayEntry(),
            today.minusDays(1) to DayEntry(measurements = mapOf(MeasurementKind.Weight to Measurement.parse("64,5")!!)),
            today to DayEntry(
                entries = mapOf(DiaryCategory.Metrics to listOf("Своя отметка")),
                measurements = mapOf(MeasurementKind.BasalTemperature to Measurement.parse("36,42")!!)
            )
        )
        fun rows(sections: Set<ReportSection>) =
            CycleReport.build(AnalyticsRange.All, today, sections, emptyList(), diary).blocks.flatMap { it.rows }

        assertTrue(rows(ReportSection.entries.toSet() - ReportSection.Diary).isEmpty())
        assertEquals(listOf(
            "25.12.2026 · Показатели\nВес · 64,5 кг",
            "26.12.2026 · Показатели\nБазальная температура · 36,42 °C\nСвоя отметка"
        ), rows(setOf(ReportSection.Diary)))
    }

    @Test
    fun reportWithNoMatchingDataCannotBeSaved() {
        val report = CycleReport.build(AnalyticsRange.All, today, defaultReportSections,
            emptyList(), emptyMap())
        assertNull(report.from)
        assertFalse(report.hasData)
    }

    @Test fun ownSymptomsRequireDiarySectionInReport() {
        val diary = mapOf(today to requireNotNull(DayEntry().withCustomSymptom("Личная отметка")))
        fun rows(sections: Set<ReportSection>) =
            CycleReport.build(AnalyticsRange.All, today, sections, emptyList(), diary).blocks.flatMap { it.rows }
        assertTrue(rows(ReportSection.entries.toSet() - ReportSection.Diary).isEmpty())
        assertEquals(listOf("26.12.2026 · Симптомы\nЛичная отметка"), rows(setOf(ReportSection.Diary)))
    }
}
