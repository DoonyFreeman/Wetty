package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val heatmapMonth = DateTimeFormatter.ofPattern("LLLL yyyy", analyticsLocale)
private val heatmapCell = RoundedCornerShape(8.dp)

private enum class HeatmapState(val label: String, val foreground: Color, val fill: Color) {
    Present("Был симптом", Color.White, Color(0xFFA9235B)),
    Absent("Не было", Color(0xFF3D4269), Color(0xFFE2E5FA)),
    Unmarked("Без отметки", Color(0xFF665963), Color(0xFFFFFBFD))
}

@Composable
internal fun SymptomHeatmap(stats: SymptomStatistics, today: LocalDate, range: AnalyticsRange) {
    val symptoms = DiarySymptom.entries.filter { it in stats.bySymptom }
    var selectedId by rememberSaveable(range) { mutableStateOf<String?>(null) }
    var selectedMonth by rememberSaveable(range) { mutableStateOf<String?>(null) }
    val symptom = symptoms.firstOrNull { it.id == selectedId } ?: symptoms.first()
    val from = remember(stats, today, range) {
        range.months?.let(today::minusMonths)
            ?: YearMonth.from(stats.marksByDate.keys.minOrNull() ?: today).atDay(1)
    }
    val latestWithMark = remember(stats, symptom) {
        stats.marksByDate.keys.filter { symptom in stats.marksByDate.getValue(it) }.maxOrNull()
    }
    val firstMonth = YearMonth.from(from)
    val lastMonth = YearMonth.from(today)
    val month = (selectedMonth?.let(YearMonth::parse) ?: YearMonth.from(latestWithMark ?: today))
        .coerceIn(firstMonth, lastMonth)
    val days = remember(stats, month, from, today, symptom) {
        symptomHeatmapDays(month, from, today, symptom, stats.marksByDate)
    }

    Column(Modifier.contentEntrance(symptom to month), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.semantics { heading() }) { EditorialText("Тепловая карта симптомов", 19, bold = true) }
        SymptomPicker(symptoms, symptom) {
            selectedId = it.id
            selectedMonth = null
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            for (state in HeatmapState.entries) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(19.dp).background(state.fill, heatmapCell)
                            .border(1.dp, state.foreground.copy(alpha = .45f), heatmapCell),
                        contentAlignment = Alignment.Center
                    ) { HeatmapMarker(state) }
                    EditorialText(state.label, 14)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CalendarArrow("Предыдущий месяц карты", previous = true, enabled = month > firstMonth) {
                selectedMonth = month.minusMonths(1).toString()
            }
            Box(
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                contentAlignment = Alignment.Center
            ) {
                Label(month.format(heatmapMonth).replaceFirstChar { it.uppercase() }, 17, true)
            }
            CalendarArrow("Следующий месяц карты", previous = false, enabled = month < lastMonth) {
                selectedMonth = month.plusMonths(1).toString()
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (weekday in calendarWeekdays) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label(weekday, 13, true) }
            }
        }
        for (week in days.chunked(7)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (day in week) {
                    val cell = Modifier.weight(1f)
                    if (day == null) Spacer(cell) else HeatmapCell(day, cell)
                }
            }
        }
    }
}

@Composable
private fun SymptomPicker(
    symptoms: List<DiarySymptom>,
    selected: DiarySymptom,
    onSelect: (DiarySymptom) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if (symptoms.size == 1) {
            EditorialText(selected.title, 16, bold = true)
        } else {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.background(Color(0xFFFFEAF3), Capsule).heightIn(min = 48.dp)
            ) { Label("Симптом: ${selected.title} ⌄", 15, true, Berry) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (symptom in symptoms) {
                    DropdownMenuItem(
                        text = { EditorialText(symptom.title, 16, bold = symptom == selected) },
                        onClick = {
                            expanded = false
                            if (symptom != selected) onSelect(symptom)
                        },
                        modifier = Modifier.semantics { this.selected = symptom == selected }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapCell(day: SymptomHeatmapDay, modifier: Modifier) {
    val state = when (day.mark) {
        null -> HeatmapState.Unmarked
        SymptomMark.Absent -> HeatmapState.Absent
        else -> HeatmapState.Present
    }
    Column(
        modifier
            .background(state.fill, heatmapCell)
            .border(1.dp, state.foreground.copy(alpha = .45f), heatmapCell)
            .clearAndSetSemantics { contentDescription = "${day.date.format(fullDate)}. ${state.label}" }
            .heightIn(min = 38.dp).padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Label(day.date.dayOfMonth.toString(), 13, state != HeatmapState.Unmarked, state.foreground)
        HeatmapMarker(state)
    }
}

@Composable
private fun HeatmapMarker(state: HeatmapState) {
    Canvas(Modifier.size(11.dp)) {
        when (state) {
            HeatmapState.Present -> drawCircle(state.foreground, radius = 3.5.dp.toPx())
            HeatmapState.Absent -> drawRoundRect(
                state.foreground,
                topLeft = center.copy(x = 1.dp.toPx(), y = center.y - 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
            HeatmapState.Unmarked -> drawCircle(
                state.foreground, radius = 3.dp.toPx(), style = Stroke(1.dp.toPx())
            )
        }
    }
}
