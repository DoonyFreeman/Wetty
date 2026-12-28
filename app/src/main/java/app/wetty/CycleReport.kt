package app.wetty

import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal enum class ReportSection(val title: String, val categories: List<DiaryCategory> = emptyList()) {
    Summary("Сводка по циклам"),
    History("История месячных"),
    Diary("Самочувствие, лекарства и показатели", listOf(
        DiaryCategory.Mood, DiaryCategory.Symptoms, DiaryCategory.Medication, DiaryCategory.Metrics
    )),
    Notes("Личные заметки", listOf(DiaryCategory.Note)),
    Intimacy("Отметки о близости", listOf(DiaryCategory.Intimacy))
}

internal val defaultReportSections = setOf(ReportSection.Summary, ReportSection.History)
private val reportDate = DateTimeFormatter.ofPattern("dd.MM.uuuu", analyticsLocale)

internal data class ReportBlock(val section: ReportSection, val rows: List<String>)

internal data class CycleReport(val from: LocalDate?, val through: LocalDate, val blocks: List<ReportBlock>) {
    val hasData: Boolean get() = blocks.any { it.rows.isNotEmpty() }

    val periodLabel: String
        get() = from?.let { "С ${it.format(reportDate)} по ${through.format(reportDate)}" }
            ?: "Всё время по ${through.format(reportDate)}"

    companion object {
        const val TITLE = "Отчёт о цикле"
        const val EMPTY_SECTION = "За этот период записей нет."

        fun build(
            range: AnalyticsRange,
            today: LocalDate,
            sections: Set<ReportSection>,
            periods: List<Period>,
            diary: Map<LocalDate, DayEntry>
        ): CycleReport {
            val since = range.months?.let(today::minusMonths)
            fun inRange(date: LocalDate) = (since == null || date >= since) && date <= today
            val summary = periods.cycleSummary(today, range)
            val diaryDays = diary.filterKeys(::inRange).toSortedMap()
            val blocks = ReportSection.entries.filter { it in sections }.map { section ->
                val rows = when (section) {
                    ReportSection.Summary -> summary.reportRows()
                    ReportSection.History -> summary.history.map { period ->
                        val end = period.end?.takeIf { it <= today }
                        val ending = end?.format(reportDate) ?: "конец не указан"
                        val duration = period.bleedingDays?.takeIf { end != null }?.let { " · ${daysLabel(it)}" }.orEmpty()
                        "${period.start.format(reportDate)} — $ending$duration"
                    }
                    else -> diaryDays.flatMap { (date, entry) ->
                        section.categories.mapNotNull { category ->
                            val recorded = when (category) {
                                DiaryCategory.Symptoms -> entry.recordedSymptoms.map { (symptom, mark) ->
                                    if (mark == SymptomMark.Present) symptom.title else "${symptom.title} · ${mark.label}"
                                } + entry.unrecognizedSymptoms.filter { it.isNotBlank() }
                                DiaryCategory.Metrics -> MeasurementKind.entries.mapNotNull { kind ->
                                    entry.measurements[kind]?.let { "${kind.title} · ${kind.format(it)}" }
                                } + entry[category].filter { it.isNotBlank() }
                                else -> entry[category].filter { it.isNotBlank() }
                            }
                            val values = if (category == DiaryCategory.Intimacy && entry.hasIntimacy && recorded.isEmpty()) {
                                listOf("Есть отметка")
                            } else recorded
                            values.takeIf { it.isNotEmpty() }?.let {
                                "${date.format(reportDate)} · ${category.title}\n${it.joinToString("\n")}"
                            }
                        }
                    }
                }
                ReportBlock(section, rows)
            }
            return CycleReport(since, today, blocks)
        }

        private fun CycleSummary.reportRows(): List<String> = buildList {
            if (averageDays != null) {
                add("Завершённых циклов · ${cycles.size}")
                add("Средняя длина цикла · ${daysLabel(averageDays)}")
                add("Последний завершённый цикл · ${daysLabel(checkNotNull(lastDays))}")
                add("Минимум · ${daysLabel(checkNotNull(shortest))}, максимум · ${daysLabel(checkNotNull(longest))}")
                add("Разница между минимумом и максимумом · ${daysLabel(checkNotNull(spread))}")
            } else if (bleedingCount > 0) {
                add("Завершённых циклов за этот период нет.")
            }
            if (averageBleedingDays != null) {
                add("Средняя длительность месячных · ${daysLabel(averageBleedingDays)}")
                add("Записей с известным концом · $bleedingCount")
            }
        }
    }
}
