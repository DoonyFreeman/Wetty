package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

private val chartMonth = DateTimeFormatter.ofPattern("LLL", analyticsLocale)
private const val tickCount = 4

@Composable
internal fun CycleChart(cycles: List<CompletedCycle>) {
    var selectedStart by rememberSaveable { mutableLongStateOf(cycles.last().period.start.toEpochDay()) }
    val selected = cycles.indexOfFirst { it.period.start.toEpochDay() == selectedStart }.takeIf { it >= 0 }
        ?: cycles.lastIndex
    val min = cycles.minOf { it.days }
    val max = cycles.maxOf { it.days }
    // Centre the range with at least one day of headroom on either side.
    val tick = (max - min + 2 + tickCount - 1) / tickCount
    val span = tick * tickCount
    val low = ((max + min - span) / 2).coerceAtLeast(0)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val top = 34.dp * fontScale
    val plotHeight = maxOf(112.dp, 80.dp * fontScale)
    val markers = List(tickCount + 1) { low + tick * (tickCount - it) }
    val scroll = rememberScrollState()

    fun fraction(cycle: CompletedCycle) = (cycle.days - low).toFloat() / span

    Row(Modifier.fillMaxWidth().padding(top = 5.dp)) {
        Box(Modifier.widthIn(min = 29.dp).height(top + plotHeight + 15.dp).clearAndSetSemantics { }) {
            markers.forEachIndexed { index, value ->
                Box(Modifier.align(Alignment.TopEnd).offset(y = top + plotHeight * (index.toFloat() / tickCount) - 8.dp * fontScale)
                    .padding(end = 4.dp)) {
                    Label(value.toString(), 12, color = Plum.copy(alpha = .82f))
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val cell = maxOf(maxWidth / cycles.size, 52.dp * fontScale)
            val scrollDensity = LocalDensity.current
            val groupWidth = cell * cycles.size
            LaunchedEffect(cycles.first().period.start, cycles.last().period.start, groupWidth, maxWidth) {
                val pointRight = cell * (selected + 1)
                with(scrollDensity) {
                    scroll.scrollTo((pointRight - maxWidth).coerceAtLeast(0.dp).roundToPx())
                }
            }
            Box(Modifier.horizontalScroll(scroll)) {
                Column(Modifier.width(groupWidth).selectableGroup()) {
                    Box(Modifier.fillMaxWidth().height(top + plotHeight)) {
                        Canvas(Modifier.matchParentSize()) {
                            val yTop = top.toPx()
                            val xStep = size.width / cycles.size
                            val positions = cycles.mapIndexed { index, cycle ->
                                Offset(xStep * (index + .5f), size.height - plotHeight.toPx() * fraction(cycle))
                            }
                            repeat(tickCount + 1) { index ->
                                val y = yTop + plotHeight.toPx() * index / tickCount
                                drawLine(Plum.copy(.14f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                            positions.zipWithNext().forEach { (from, to) ->
                                drawLine(Berry, from, to, 2.5.dp.toPx(), cap = StrokeCap.Round)
                            }
                            val active = positions[selected]
                            drawLine(Berry.copy(alpha = .67f), active, Offset(active.x, size.height), 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                            positions.forEachIndexed { index, position ->
                                val radius = if (index == selected) 7.dp.toPx() else 4.dp.toPx()
                                drawCircle(Color.White, radius + 1.5.dp.toPx(), position)
                                drawCircle(Berry, radius, position)
                                if (index == selected) drawCircle(Color.White, 3.dp.toPx(), position)
                            }
                        }
                        Row(Modifier.matchParentSize()) {
                            cycles.forEachIndexed { index, cycle ->
                                val isSelected = index == selected
                                val duration = daysLabel(cycle.days)
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().selectable(isSelected, role = Role.Button) {
                                        selectedStart = cycle.period.start.toEpochDay()
                                    }.semantics { contentDescription = "${cycle.period.start.format(fullDate)}, $duration" }
                                ) {
                                    Box(
                                        Modifier.align(Alignment.TopCenter)
                                            .offset(y = top + plotHeight * (1f - fraction(cycle)) - (31.dp * fontScale))
                                            .clearAndSetSemantics { }
                                    ) {
                                        if (isSelected) {
                                            Box(Modifier.background(Berry, Capsule)
                                                .padding(horizontal = 7.dp, vertical = 1.dp)) {
                                                Label(cycle.days.toString(), 13, true, Color.White)
                                            }
                                        } else Box(Modifier.background(Color.White, Capsule).padding(horizontal = 3.dp)) {
                                            Label(cycle.days.toString(), 14, true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics { }) {
                        cycles.forEach { cycle ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Label(
                                    "${cycle.period.start.dayOfMonth} " +
                                        cycle.period.start.format(chartMonth).take(3).replaceFirstChar { it.uppercase() },
                                    12
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
