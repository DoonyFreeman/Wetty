package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

private val chartMonth = DateTimeFormatter.ofPattern("LLL", analyticsLocale)
private val chartRose = Color(0xFFD12771)
private const val tickCount = 4

@Composable
internal fun CycleChart(cycles: List<CompletedCycle>) {
    var selectedStart by rememberSaveable { mutableLongStateOf(cycles.last().period.start.toEpochDay()) }
    val selected = cycles.indexOfFirst { it.period.start.toEpochDay() == selectedStart }.takeIf { it >= 0 }
        ?: cycles.lastIndex
    val min = cycles.minOf { it.days }
    val max = cycles.maxOf { it.days }
    val step = (max - min + 7) / tickCount
    val low = (min - step).coerceAtLeast(0)
    val tick = maxOf(step, (max - low + 4) / tickCount)
    val span = tick * tickCount
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val top = 38.dp * fontScale
    val plotHeight = 122.dp
    val markers = List(tickCount + 1) { low + tick * (tickCount - it) }
    val scroll = rememberScrollState()

    fun fraction(cycle: CompletedCycle) = (cycle.days - low).toFloat() / span

    Row(Modifier.fillMaxWidth().padding(top = 5.dp)) {
        Box(Modifier.widthIn(min = 29.dp).height(top + plotHeight + 15.dp).clearAndSetSemantics { }) {
            markers.forEachIndexed { index, value ->
                Box(Modifier.align(Alignment.TopEnd).offset(y = top + plotHeight * (index.toFloat() / tickCount) - 8.dp)
                    .padding(end = 4.dp)) {
                    Label(value.toString(), 12, color = Plum.copy(alpha = .75f))
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val cell = maxOf(maxWidth / cycles.size, 49.dp * fontScale)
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
                            val axisColor = Plum.copy(alpha = .22f)
                            drawLine(axisColor, Offset(0f, yTop), Offset(0f, size.height), 1.dp.toPx())
                            drawLine(axisColor, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                            repeat(tickCount + 1) { index ->
                                val y = yTop + plotHeight.toPx() * index / tickCount
                                drawLine(axisColor, Offset(0f, y), Offset(5.dp.toPx(), y), 1.dp.toPx())
                            }

                            fun Path.trace() {
                                moveTo(positions.first().x, positions.first().y)
                                positions.zipWithNext().forEach { (from, to) ->
                                    val mid = (from.x + to.x) / 2
                                    cubicTo(mid, from.y, mid, to.y, to.x, to.y)
                                }
                            }
                            if (positions.size > 1) {
                                val area = Path().apply {
                                    trace()
                                    lineTo(positions.last().x, size.height)
                                    lineTo(positions.first().x, size.height)
                                    close()
                                }
                                drawPath(area, Brush.verticalGradient(
                                    listOf(chartRose.copy(alpha = .49f), Color(0xFFFF83B4).copy(alpha = .05f)), yTop, size.height
                                ))
                                drawPath(Path().apply { trace() }, chartRose, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                            }
                            val active = positions[selected]
                            drawLine(chartRose.copy(alpha = .67f), active, Offset(active.x, size.height), 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                            positions.forEachIndexed { index, position ->
                                val radius = if (index == selected) 8.dp.toPx() else 6.dp.toPx()
                                drawCircle(Color(0x66D0276D), radius * 1.16f, position + Offset(0f, 1.5.dp.toPx()))
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFFFFBFF), Color(0xFFF97FAF), Color(0xFFD32C72)),
                                        position - Offset(radius * .27f, radius * .42f), radius * 1.5f
                                    ),
                                    radius, position
                                )
                                drawCircle(Color(0xFFFFDBEE), radius, position, style = Stroke(.9.dp.toPx()))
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
                                            .offset(y = top + plotHeight * (1f - fraction(cycle)) - (27.dp * fontScale))
                                            .clearAndSetSemantics { }
                                    ) {
                                        if (isSelected) {
                                            Box(Modifier.background(chartRose, Capsule)
                                                .border(1.dp, Color(0xFFFFBCDB), Capsule).padding(horizontal = 5.dp, vertical = 1.dp)) {
                                                Label(duration, 12, true, Color.White)
                                            }
                                        } else Label(cycle.days.toString(), 14, true)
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
