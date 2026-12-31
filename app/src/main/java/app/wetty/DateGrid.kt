package app.wetty

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))
internal val calendarWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val dayShape = RoundedCornerShape(14.dp)
private val dayFill = Brush.verticalGradient(listOf(Color(0xFFFF98BD), Color(0xFFD52E75), Color(0xFFBA215F)))
private val dayRim = Brush.linearGradient(listOf(Color.White, Color(0xFFFFB8D7), Color(0xFFF990B6)))
private val cardFill = Brush.verticalGradient(
    0f to Color(0xFFFFF8FA), .29f to Color(0xFFFFECF3),
    .76f to Color(0xFFFBE0ED), 1f to Color(0xFFFFF3F8)
)
private val cardRim = Brush.linearGradient(
    0f to Color.White, .24f to Color(0xFFFBE6FF), .55f to Color(0xFFF7BDD8), 1f to Color.White
)

internal enum class CalendarBand(val height: Int, val color: Color) {
    Recorded(34, Berry.copy(alpha = .21f)),
    Predicted(40, Color(0xFFA93665)),
    Fertile(38, Color(0xFFB4DEFA))
}

@Composable
internal fun CalendarBandMarker(band: CalendarBand) {
    Canvas(Modifier.size(width = 22.dp, height = 13.dp)) {
        drawCalendarBand(band, 0f, size.width)
    }
}

private fun DrawScope.drawCalendarBand(band: CalendarBand, left: Float, width: Float) {
    val dashed = band == CalendarBand.Predicted
    val stroke = if (dashed) 1.dp.toPx() else 0f
    val height = minOf(band.height.dp.toPx(), size.height) - 2 * stroke
    if (height <= 0f || width <= 2 * stroke) return
    drawRoundRect(
        band.color,
        topLeft = Offset(left + stroke, (size.height - height) / 2),
        size = Size(width - 2 * stroke, height),
        cornerRadius = CornerRadius(height / 2),
        style = if (dashed) Stroke(
            width = 2 * stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        ) else Fill
    )
}

@Composable
internal fun DateGrid(
    today: LocalDate,
    chosen: LocalDate?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    markedStarts: Set<LocalDate> = emptySet(),
    initialDate: LocalDate = chosen ?: today,
    select: (LocalDate) -> Unit
) {
    var viewedMonth by rememberSaveable { mutableStateOf(YearMonth.from(initialDate)) }
    DateMonthGrid(
        today, chosen, minOf(viewedMonth, YearMonth.from(today)), enabled, modifier,
        markedStarts = markedStarts, onMonthChange = { viewedMonth = it }, select = select
    )
}

@Composable
internal fun DateMonthGrid(
    today: LocalDate,
    chosen: LocalDate?,
    month: YearMonth,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    periods: List<Period> = emptyList(),
    markedStarts: Set<LocalDate> = emptySet(),
    intimacyDates: Set<LocalDate> = emptySet(),
    forecast: CalendarForecast? = null,
    onMonthChange: (YearMonth) -> Unit,
    select: (LocalDate) -> Unit
) {
    val latestMonth = YearMonth.from(forecast?.period?.endInclusive ?: today)
    val first = month.atDay(1)
    val last = minOf(month.atEndOfMonth(), today)
    val offset = first.dayOfWeek.value - 1
    val monthPeriods = remember(periods, first, last) {
        periods.filter { it.recordedDaysWithin(first, last) != null }
    }
    val cardShape = RoundedCornerShape(30.dp)
    Column(
        modifier.shadow(8.dp, cardShape, spotColor = Berry.copy(alpha = .33f))
            .background(cardFill, cardShape).border(2.dp, cardRim, cardShape)
            .padding(3.dp).border(.75.dp, Color.White.copy(alpha = .8f), RoundedCornerShape(27.dp))
            .padding(horizontal = 3.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalendarArrow("Предыдущий месяц", previous = true, enabled = enabled) { onMonthChange(month.minusMonths(1)) }
            Box(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
                Label(month.format(monthFormat).replaceFirstChar { it.uppercase() }, 21, true)
            }
            CalendarArrow("Следующий месяц", previous = false, enabled = enabled && month < latestMonth) {
                onMonthChange(month.plusMonths(1))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
            calendarWeekdays.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Label(it, 14, true, Plum.copy(alpha = .76f))
                }
            }
        }
        Column(Modifier.contentEntrance(month).roseResize().selectableGroup()) {
            repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                val weekStart = first.plusDays((week * 7 - offset).toLong())
                val weekFirst = maxOf(first, weekStart)
                val weekLast = minOf(last, weekStart.plusDays(6))
                val ranges = monthPeriods.mapNotNull { it.recordedDaysWithin(weekFirst, weekLast) }
                val weekEnd = minOf(month.atEndOfMonth(), weekStart.plusDays(6))
                val bands = buildList {
                    forecast?.fertile?.let { add(CalendarBand.Fertile to it) }
                    forecast?.period?.let { add(CalendarBand.Predicted to it) }
                    ranges.forEach { add(CalendarBand.Recorded to it) }
                }
                Box(Modifier.fillMaxWidth()) {
                    if (bands.isNotEmpty()) {
                        Canvas(Modifier.matchParentSize()) {
                            val cellWidth = size.width / 7
                            val inset = 2.dp.toPx()
                            for ((band, range) in bands) {
                                val firstDate = maxOf(weekFirst, range.start)
                                val lastDate = minOf(weekEnd, range.endInclusive)
                                if (firstDate > lastDate) continue
                                val start = (firstDate.toEpochDay() - weekStart.toEpochDay()).toInt()
                                val end = (lastDate.toEpochDay() - weekStart.toEpochDay()).toInt()
                                val left = if (layoutDirection == LayoutDirection.Ltr) start else 6 - end
                                drawCalendarBand(
                                    band, left * cellWidth + inset, (end - start + 1) * cellWidth - 2 * inset
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = week * 7 + column - offset + 1
                            val cell = Modifier.weight(1f).heightIn(min = 48.dp)
                            if (day in 1..month.lengthOfMonth()) {
                                val date = month.atDay(day)
                                val estimate = forecast?.estimateOn(date)
                                CalendarDay(
                                    date, today, date == chosen,
                                    period = ranges.any { date in it },
                                    startsPeriod = date in markedStarts || monthPeriods.any { it.start == date },
                                    intimacy = date in intimacyDates,
                                    estimate = estimate,
                                    enabled = enabled && (date <= today || estimate != null),
                                    modifier = cell
                                ) { select(date) }
                            } else {
                                Spacer(cell)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarArrow(label: String, previous: Boolean, enabled: Boolean, move: () -> Unit) {
    IconButton(
        onClick = move,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label }
    ) {
        Box(
            Modifier.size(34.dp).background(Color(0xFFFAD1E3), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_welcome_arrow), null,
                Modifier.size(18.dp).graphicsLayer { scaleX = if (previous) -1f else 1f },
                tint = Plum.copy(alpha = if (enabled) 1f else .38f)
            )
        }
    }
}

@Composable
private fun CalendarDay(
    date: LocalDate,
    today: LocalDate,
    active: Boolean,
    period: Boolean,
    startsPeriod: Boolean,
    intimacy: Boolean,
    estimate: CalendarEstimate?,
    enabled: Boolean,
    modifier: Modifier,
    select: () -> Unit
) {
    val highlight by animateFloatAsState(if (active) 1f else 0f, tween(150), label = "calendar selection")
    Box(
        modifier.clip(dayShape).selectable(active, enabled = enabled, role = Role.Button, onClick = select)
            .semantics {
                contentDescription = buildString {
                    if (date == today) append("Сегодня, ")
                    append(date.format(fullDate))
                    if (startsPeriod) append(", начало месячных") else if (period) append(", месячные")
                    if (estimate != null) append(", ${estimate.title}")
                    if (intimacy) append(", есть отметка о близости")
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (date == today && !active) {
            Box(Modifier.matchParentSize().padding(3.dp).border(1.dp, Berry, dayShape))
        }
        val selection = if (estimate == null) Modifier.matchParentSize().padding(3.dp)
        else Modifier.fillMaxWidth().padding(horizontal = 5.dp).height(32.dp)
        Box(
            selection.graphicsLayer {
                alpha = highlight
                scaleX = .88f + .12f * highlight
                scaleY = scaleX
            }.background(dayFill, dayShape).border(1.dp, dayRim, dayShape)
        )
        if (startsPeriod) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                .size(4.dp).background(if (active) Color.White else Berry, CircleShape))
        }
        Label(
            date.dayOfMonth.toString(), 17, true,
            when {
                active -> Color.White
                date > today && estimate == null -> Plum.copy(alpha = .32f)
                else -> Plum
            }
        )
        if (intimacy) {
            Image(
                painterResource(R.drawable.quick_intimacy), null,
                Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 4.dp).size(12.dp)
            )
        }
    }
}
