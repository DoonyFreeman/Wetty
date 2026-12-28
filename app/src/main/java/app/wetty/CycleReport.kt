package app.wetty

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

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
            val history = periods.filter { inRange(it.start) }
            val cycles = periods.completedCycles(today, range)
            val diaryDays = diary.filterKeys(::inRange).toSortedMap()
            val blocks = ReportSection.entries.filter { it in sections }.map { section ->
                val rows = when (section) {
                    ReportSection.Summary -> summary(cycles, history, today)
                    ReportSection.History -> history.map { period ->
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

        private fun summary(cycles: List<CompletedCycle>, history: List<Period>, today: LocalDate): List<String> {
            val lengths = cycles.map { it.days }
            val bleeding = history.filter { it.end != null && it.end <= today }.mapNotNull { it.bleedingDays }
            return buildList {
                if (lengths.isNotEmpty()) {
                    add("Завершённых циклов · ${lengths.size}")
                    add("Средняя длина цикла · ${daysLabel(lengths.average().roundToLong())}")
                    add("Последний завершённый цикл · ${daysLabel(lengths.last())}")
                    add("Минимум · ${daysLabel(lengths.min())}, максимум · ${daysLabel(lengths.max())}")
                    add("Разница между минимумом и максимумом · ${daysLabel(lengths.max() - lengths.min())}")
                } else if (bleeding.isNotEmpty()) {
                    add("Завершённых циклов за этот период нет.")
                }
                if (bleeding.isNotEmpty()) {
                    add("Средняя длительность месячных · ${daysLabel(bleeding.average().roundToLong())}")
                    add("Записей с известным концом · ${bleeding.size}")
                }
            }
        }
    }
}
