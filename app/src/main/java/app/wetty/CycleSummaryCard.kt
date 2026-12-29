package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

@Composable
internal fun CycleSummaryCard(
    summary: CycleSummary,
    hasMultiplePeriods: Boolean,
    saving: Boolean,
    showSummary: Boolean,
    onToggle: () -> Unit
) {
    val cycles = summary.cycles
    Column(Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp)) {
        Box(Modifier.semantics { heading() }) { Label("Длина цикла", 23, true) }
        if (summary.averageDays == null) {
            Spacer(Modifier.height(8.dp))
            Label(
                if (!hasMultiplePeriods) "График появится после двух отметок начала."
                else "За этот период нет завершённых циклов.",
                16
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Label(daysLabel(summary.averageDays), 34, true, Berry)
                Label("в среднем", 16)
            }
            CycleChart(cycles)
        }
        if (cycles.isNotEmpty() || summary.bleedingCount > 0) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (cycles.isNotEmpty()) Label("Завершённые циклы · ${cycles.size}", 13)
                TextButton(
                    onClick = onToggle, enabled = !saving,
                    modifier = Modifier.semantics { stateDescription = if (showSummary) "Раскрыто" else "Свёрнуто" }
                ) {
                    Label(if (showSummary) "Скрыть сводку" else "Сводка", 15, true, Berry)
                }
            }
            if (showSummary) CycleDetails(summary)
        }
    }
}

@Composable
private fun CycleDetails(summary: CycleSummary) {
    Column(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .46f),
            androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        summary.lastDays?.let { SummaryValue("Последний завершённый цикл", daysLabel(it)) }
        summary.shortest?.let { SummaryValue("Самый короткий", daysLabel(it)) }
        summary.longest?.let { SummaryValue("Самый длинный", daysLabel(it)) }
        summary.spread?.let { SummaryValue("Разница", daysLabel(it)) }
        if (summary.averageBleedingDays == null) {
            EditorialText("Для расчёта длительности месячных нужна дата окончания.", 14)
        } else {
            SummaryValue("Месячные в среднем", daysLabel(summary.averageBleedingDays))
            EditorialText("Записей с известным концом ·\u00a0${summary.bleedingCount}", 14)
        }
    }
}

@Composable
private fun SummaryValue(title: String, value: String) {
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        EditorialText(title, 15, Modifier.padding(end = 8.dp))
        EditorialText(value, 15, bold = true, color = Berry)
    }
}
