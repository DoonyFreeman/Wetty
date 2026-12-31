package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val historyMonth = DateTimeFormatter.ofPattern("LLLL", analyticsLocale)
private val historyDate = DateTimeFormatter.ofPattern("d MMM yyyy", analyticsLocale)
private val bleedingBar = Brush.verticalGradient(listOf(Color(0xFFFF87B3), Color(0xFFD52B71), Color(0xFFBB225E)))

@Composable
internal fun CycleHistoryCard(
    summary: CycleSummary,
    current: Period?,
    shownRows: Int,
    saving: Boolean,
    add: () -> Unit,
    edit: (LocalDate) -> Unit,
    onMore: () -> Unit
) {
    val page = remember(summary, shownRows) { summary.historyPage(shownRows) }
    Column(Modifier.fillMaxWidth().lightCard().roseResize().padding(horizontal = 15.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.weight(1f).semantics { heading() }) { Label("История циклов", 22, true) }
            TextButton(onClick = add, enabled = !saving, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Label("+ Добавить", 14, true, Berry)
            }
        }
        if (page.rows.isNotEmpty()) {
            page.rows.forEach { cycle ->
                CycleRow(cycle, page.maxDays, saving) { edit(cycle.period.start) }
            }
            if (page.hasMore) {
                TextButton(onClick = onMore, enabled = !saving) { Label("Показать ещё", 15, true, Berry) }
            }
            if (page.hasBleeding) {
                FlowRow(
                    Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegendItem("Месячные", Color(0xFFD93177))
                    LegendItem("Длина цикла", Color(0xFFB084C8))
                }
            }
        } else if (current == null) {
            Label("Добавь дату начала месячных.", 15)
        }
    }
    if (current != null) {
        Row(
            Modifier.fillMaxWidth().lightCard().clickable(enabled = !saving, role = Role.Button) { edit(current.start) }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Label("Текущий цикл", 16, true)
                Label("Начало · " + current.start.format(fullDate), 14)
            }
            Label("›", 23, true, Berry)
        }
    }
}

@Composable
private fun CycleRow(cycle: CompletedCycle, maxDays: Float, saving: Boolean, onEdit: () -> Unit) {
    val start = cycle.period.start
    Row(
        Modifier.fillMaxWidth().clip(Capsule).clickable(enabled = !saving, role = Role.Button, onClick = onEdit)
            .heightIn(min = 48.dp).padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Label(start.format(historyMonth).replaceFirstChar { it.uppercase() }, 15, true)
            Label(start.format(historyDate), 12)
        }
        val bleeding = cycle.period.bleedingDays
        Box(Modifier.weight(.9f)) {
            Box(
                Modifier.fillMaxWidth(cycle.days / maxDays).height(11.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFFF1DDF9), Color(0xFFD8B6EA))), Capsule)
            ) {
                if (bleeding != null) {
                    Box(Modifier.fillMaxWidth(bleeding.toFloat() / cycle.days).height(11.dp).background(bleedingBar, Capsule))
                }
            }
        }
        Box(Modifier.widthIn(min = 70.dp), contentAlignment = Alignment.CenterEnd) {
            Label(daysLabel(cycle.days), 15, true, Berry)
        }
    }
}

@Composable
private fun LegendItem(title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(9.dp).background(color, Capsule))
        Label(title, 12)
    }
}
