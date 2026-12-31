package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val measurementInk = Color(0xFF176D77)
private val chartDate = DateTimeFormatter.ofPattern("dd.MM.yy", analyticsLocale)

@Composable
internal fun MeasurementAnalyticsCard(
    readings: Map<MeasurementKind, List<MeasurementPoint>>?,
    failed: Boolean,
    range: AnalyticsRange,
    today: LocalDate,
    onRetry: () -> Unit
) {
    var choice by rememberSaveable(range) { mutableStateOf<MeasurementKind?>(null) }
    val kind = readings.orEmpty().chartKind(choice)
    var showReadings by rememberSaveable(range, kind) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().lightCard().contentEntrance(kind).roseResize().padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.semantics { heading() }) { Label("Измерения", 23, true) }
        when {
            failed -> {
                Label("Не удалось открыть показатели.", 16)
                TextButton(onClick = onRetry) { Label("Повторить", 15, true, Berry) }
            }
            readings == null -> CircularProgressIndicator()
            readings.values.all { it.isEmpty() } -> Label("За этот период замеров нет.", 15)
            else -> {
                RoseSegments(
                    listOf("Вес", "Темп. тела", "Базальная"),
                    kind.ordinal,
                    enabled = true,
                    weights = listOf(.75f, 1f, 1.25f)
                ) {
                    choice = MeasurementKind.entries[it]
                    showReadings = false
                }
                val timeline = remember(readings, kind, range, today) {
                    measurementTimeline(range.months?.let(today::minusMonths), today, readings[kind].orEmpty())
                }
                val last = timeline.points.lastOrNull()
                if (last == null) {
                    Label("За этот период записей нет.", 16)
                } else {
                    Box(Modifier.semantics { heading() }) { Label(kind.title, 17, true) }
                    FlowRow(
                        Modifier.clearAndSetSemantics {
                            contentDescription = "Последний замер. " + last.description(kind)
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Label(kind.format(last.value), 30, true, measurementInk)
                        Label(last.date.format(fullDate), 14)
                    }
                    MeasurementPlot(kind, timeline)
                    if (timeline.segments.size < timeline.points.size - 1) {
                        Label("Разрывы линии — дни без замеров.", 13)
                    }
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Label("Записей · ${timeline.points.size}", 14)
                        TextButton(onClick = { showReadings = true }) { Label("Все записи", 15, true, Berry) }
                    }
                    if (showReadings) {
                        MeasurementReadingsDialog(kind, timeline.points) { showReadings = false }
                    }
                }
            }
        }
    }
}

private fun MeasurementPoint.description(kind: MeasurementKind) =
    "${kind.title}, ${date.format(fullDate)}, ${kind.format(value)}"

@Composable
private fun MeasurementPlot(kind: MeasurementKind, timeline: MeasurementTimeline) {
    val min = timeline.points.minOf { it.value.hundredths }
    val max = timeline.points.maxOf { it.value.hundredths }
    val step = maxOf(1, (max - min + 2) / 3)
    val span = step * 4
    val low = ((min + max - span) / 2).coerceAtLeast(0)
    val height = 126.dp

    // Axis ticks can look like recorded values when visited separately by a screen reader.
    val period = if (timeline.from == timeline.through) timeline.from.format(fullDate)
        else "с ${timeline.from.format(fullDate)} по ${timeline.through.format(fullDate)}"
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "График. ${kind.title}, $period. Замеров за период — ${timeline.points.size}."
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            Modifier.height(height),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            for (tick in listOf(low + span, low + span / 2, low)) {
                Label(formatHundredths(tick).replace('.', ','), 12)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.fillMaxWidth().height(height).padding(vertical = 8.dp)) {
                val inset = 5.dp.toPx()
                fun pointAt(point: MeasurementPoint): Offset {
                    val x = inset + (size.width - 2 * inset).coerceAtLeast(0f) * timeline.xAt(point.date)
                    val y = size.height * (1f - (point.value.hundredths - low).toFloat() / span)
                    return Offset(x, y)
                }
                for (line in 0..2) {
                    val y = size.height * line / 2
                    drawLine(Plum.copy(alpha = .21f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                timeline.segments.forEach { (first, second) ->
                    drawLine(measurementInk, pointAt(first), pointAt(second), 2.dp.toPx(), cap = StrokeCap.Round)
                }
                val radius = if (timeline.points.size > 80) 2.dp.toPx() else 3.5.dp.toPx()
                timeline.points.forEach { point -> drawCircle(measurementInk, radius, pointAt(point)) }
            }
            if (timeline.from == timeline.through) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Label(timeline.through.format(chartDate), 12)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Label(timeline.from.format(chartDate), 12)
                    Label(timeline.through.format(chartDate), 12)
                }
            }
        }
    }
}

@Composable
private fun MeasurementReadingsDialog(kind: MeasurementKind, points: List<MeasurementPoint>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Label(kind.title, 22, true) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(points.asReversed(), key = { it.date.toEpochDay() }) { point ->
                    FlowRow(
                        Modifier.fillMaxWidth().clearAndSetSemantics {
                            contentDescription = point.description(kind)
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Label(point.date.format(fullDate), 15)
                        Label(kind.format(point.value), 16, true)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Label("Закрыть", 16, true) } }
    )
}
