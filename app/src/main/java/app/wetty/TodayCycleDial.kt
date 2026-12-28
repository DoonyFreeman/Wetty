package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val ringRadius = .447f

@Composable
internal fun TodayCycleDial(
    window: CycleDialWindow?,
    periods: List<Period>,
    forecast: CalendarForecast?,
    today: LocalDate,
    selected: LocalDate,
    day: Long?,
    periodDay: Boolean,
    status: String?,
    countdown: Long?,
    viewport: LayoutBoundsHolder,
    canBlink: Boolean,
    reaction: Int?,
    onReactionEnd: () -> Unit,
    enabled: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onOpenCalendar: (LocalDate) -> Unit,
    onDetails: () -> Unit
) {
    val selectDate = rememberUpdatedState(onSelectDate)
    val showDetails = rememberUpdatedState(onDetails)
    val days = remember(window, periods, forecast) {
        window?.tickDates()?.map { date -> date?.let { periods.cycleDate(it, forecast) } }
    }
    val tickCount = days?.size ?: 60
    val dialCaption = when {
        countdown != null -> "До месячных"
        day != null -> if (periodDay) "День месячных" else "День цикла"
        periods.isEmpty() -> "Дата начала не указана"
        else -> "До отмеченного начала"
    }
    val dialValue = countdown?.let { "≈ ${daysLabel(it)}" } ?: day?.toString()

    val density = LocalDensity.current
    val fontScale = density.fontScale
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    // Reserve room for the week, action, mood row and system bars on short phones.
    val maxDial = if (fontScale > 1.4f) (windowHeight - 565.dp).coerceIn(206.dp, 300.dp)
        else (windowHeight - 495.dp).coerceIn(254.dp, 350.dp)
    BoxWithConstraints(Modifier.widthIn(max = maxDial).fillMaxWidth(.94f)) {
        val diameter = maxWidth
        val separateText = diameter / fontScale < (if (countdown != null) 254.dp else 180.dp)
        val estimate = forecast?.period?.takeIf { countdown != null }
        val mascotSize = when {
            separateText -> diameter * .68f
            estimate != null -> (diameter * .50f - 88.dp * (fontScale - 1f)).coerceIn(84.dp, diameter * .56f)
            else -> minOf(diameter * .59f, diameter * .81f - 82.dp * fontScale)
        }

        @Composable
        fun DialText() {
            Label(dialCaption, if (countdown == null) 18 else 17, true)
            dialValue?.let { Label(it, if (countdown == null) 38 else 30, true, Berry) }
            if (estimate != null) {
                DialForecastDates(estimate, enabled, separateText, onOpenCalendar)
            }
        }
        val gesture = if (enabled) Modifier.pointerInput(window) {
            detectTapGestures { point ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val vector = point - center
                val radius = minOf(size.width, size.height) * ringRadius
                val distance = vector.getDistance()
                val touchMargin = 24.dp.toPx()
                when {
                    window != null && abs(distance - radius) <= touchMargin -> {
                        val angle = atan2(vector.x.toDouble(), -vector.y.toDouble()) * 180 / PI
                        selectDate.value(window.dateAtAngle(angle))
                    }
                    distance < radius -> showDetails.value()
                }
            }
        } else Modifier
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().heightIn(min = diameter).then(gesture), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize().semantics { hideFromAccessibility() }) {
                    val radius = size.minDimension * ringRadius
                    drawCircle(Brush.radialGradient(
                        listOf(Color(0xFFFFD8E6), Color(0xFFFFE9ED), Color.Transparent), center, radius * 1.15f
                    ), radius * 1.15f)
                    val width = radius * 5.65f / tickCount
                    val height = radius * .088f
                    val corner = CornerRadius(height * .31f)
                    val track = listOf(Color(0xFFFF9DC3), Color(0xFFFFC7A5), Color(0xFFD1B7FA),
                        Color(0xFFFFAEDC), Color(0xFFFF9DC3))
                    repeat(tickCount) { index ->
                        val tick = days?.get(index)
                        rotate(360f * index / tickCount) {
                            val topLeft = Offset(center.x - width / 2, center.y - radius - height / 2)
                            when {
                                tick?.recorded != null -> drawRoundRect(Berry, topLeft, Size(width, height), corner)
                                tick?.estimate == CalendarEstimate.Period -> {
                                    val stroke = 1.15.dp.toPx()
                                    drawRoundRect(CalendarBand.Predicted.color, topLeft, Size(width, height), corner, style = Stroke(stroke))
                                }
                                tick?.estimate == CalendarEstimate.Fertile ->
                                    drawRoundRect(CalendarBand.Fertile.color, topLeft, Size(width, height), corner)
                                else -> {
                                    val position = index * 4f / tickCount
                                    val start = position.toInt()
                                    val tint = lerp(track[start], track[start + 1], position - start)
                                    drawRoundRect(Brush.verticalGradient(
                                        listOf(lerp(tint, Color.White, .35f), tint),
                                        topLeft.y, topLeft.y + height
                                    ), topLeft, Size(width, height), corner)
                                }
                            }
                        }
                    }
                    if (window != null) {
                        val radians = window.angleOf(selected) * PI / 180
                        val point = center + Offset((sin(radians) * radius).toFloat(), (-cos(radians) * radius).toFloat())
                        drawCircle(Color.White, 9.dp.toPx(), point)
                        drawCircle(Brush.radialGradient(
                            listOf(Color(0xFFFF99C1), Berry), point - Offset(2.dp.toPx(), 3.dp.toPx()), 10.dp.toPx()
                        ), 8.dp.toPx(), point)
                        drawCircle(Color(0xFFFFB8D7), 2.dp.toPx(), point + Offset(-1.dp.toPx(), -2.dp.toPx()))
                    }
                }
                Column(
                    Modifier.fillMaxWidth(.68f).offset(y = if (!separateText && estimate != null) (-5).dp else 0.dp)
                        .padding(vertical = diameter * .035f)
                        .clearAndSetSemantics {
                            role = Role.Button
                            contentDescription = "Кольцо цикла. ${selected.format(fullDate)}"
                            val dayDescription = day?.let { "$it-й ${if (periodDay) "день месячных" else "день цикла"}" }
                            val countdownDescription = countdown?.let { "До месячных примерно ${daysLabel(it)}" }
                            stateDescription = listOfNotNull(countdownDescription, dayDescription, status,
                                estimate?.forecastDateLinks()?.joinToString(" ") { it.label })
                                .ifEmpty { listOf(dialCaption) }.joinToString(". ")
                            if (enabled) {
                                onClick("Открыть сведения о дне") { onDetails(); true }
                                customActions = buildList {
                                    if (window != null && selected > window.first) {
                                        add(CustomAccessibilityAction("Предыдущий день") {
                                            onSelectDate(selected.minusDays(1))
                                            true
                                        })
                                    }
                                    if (window != null && selected < minOf(today, window.last)) {
                                        add(CustomAccessibilityAction("Следующий день") {
                                            onSelectDate(selected.plusDays(1))
                                            true
                                        })
                                    }
                                    forecast?.period?.let { range ->
                                        add(CustomAccessibilityAction("Открыть начало прогноза месячных") {
                                            onOpenCalendar(range.start)
                                            true
                                        })
                                        if (range.endInclusive != range.start) {
                                            add(CustomAccessibilityAction("Открыть конец прогноза месячных") {
                                                onOpenCalendar(range.endInclusive)
                                                true
                                            })
                                        }
                                    }
                                }
                            } else {
                                disabled()
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TodayWetty(canBlink, viewport, Modifier.size(mascotSize), reaction, onReactionEnd)
                    if (!separateText) DialText()
                }
            }
            if (separateText) {
                Column(Modifier.clearAndSetSemantics { hideFromAccessibility() },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    DialText()
                }
            }
        }
    }
}

private val shortDialDate = java.time.format.DateTimeFormatter.ofPattern("d MMM", analyticsLocale)

@Composable
private fun DialForecastDates(
    range: ClosedRange<LocalDate>,
    enabled: Boolean,
    separateText: Boolean,
    open: (LocalDate) -> Unit
) {
    val links = range.forecastDateLinks()
    FlowRow(
        Modifier.offset(y = if (separateText) 0.dp else (-8).dp),
        horizontalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        links.forEachIndexed { index, link ->
            if (index > 0) Label("–", 13)
            val label = if (links.size == 1 && range.start != range.endInclusive) {
                "${range.start.dayOfMonth}–${range.endInclusive.format(shortDialDate)}"
            } else link.date.format(shortDialDate)
            Box(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(enabled = enabled) { open(link.date) },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.background(LocalWettyPalette.current.glassTint, Capsule)
                    .padding(horizontal = 9.dp, vertical = 3.dp)) {
                    Label(label, 13, true)
                }
            }
        }
    }
}
