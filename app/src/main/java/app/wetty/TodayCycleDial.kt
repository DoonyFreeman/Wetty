package app.wetty

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
    selected: LocalDate,
    day: Long?,
    periodDay: Boolean,
    countdown: Long?,
    viewport: LayoutBoundsHolder,
    canBlink: Boolean,
    enabled: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onDetails: () -> Unit
) {
    val selectDate = rememberUpdatedState(onSelectDate)
    val showDetails = rememberUpdatedState(onDetails)
    val tickCount = (window?.days ?: 48).coerceIn(1, 60).toInt()
    val days = remember(window, periods, forecast, tickCount) {
        window?.let { span ->
            List(tickCount) { index -> periods.cycleDate(span.dateAtAngle(360.0 * index / tickCount), forecast) }
        }
    }

    BoxWithConstraints(Modifier.widthIn(max = 350.dp).fillMaxWidth(.94f)) {
        val diameter = maxWidth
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
        Box(Modifier.fillMaxWidth().heightIn(min = diameter).then(gesture), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize().semantics { hideFromAccessibility() }) {
                val radius = size.minDimension * ringRadius
                drawCircle(Brush.radialGradient(
                    listOf(Color(0xFFFFD8E6), Color(0xFFFFE9ED), Color.Transparent), center, radius * 1.15f
                ), radius * 1.15f)
                val width = (radius * 3.65f / tickCount).coerceIn(radius * .06f, radius * .15f)
                val height = radius * .069f
                val corner = CornerRadius(height * .31f)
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
                            else -> drawRoundRect(Color(0xFFF2C4D7), topLeft, Size(width, height), corner)
                        }
                    }
                }
                if (window != null) {
                    val radians = window.angleOf(selected) * PI / 180
                    val point = center + Offset((sin(radians) * radius).toFloat(), (-cos(radians) * radius).toFloat())
                    drawCircle(Color.White, 9.dp.toPx(), point)
                    drawCircle(Berry, 6.7.dp.toPx(), point)
                    drawCircle(Color(0xFFFFB8D7), 2.dp.toPx(), point + Offset(-1.dp.toPx(), -2.dp.toPx()))
                }
            }
            Column(
                Modifier.fillMaxWidth(.68f).padding(vertical = diameter * .11f)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        if (!enabled) disabled()
                        onClick("О цикле за выбранный день") {
                            if (enabled) onDetails()
                            enabled
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TodayWetty(canBlink, viewport, Modifier.size(diameter * .54f))
                if (countdown != null) {
                    Label("До месячных", 17, true)
                    Label("≈ ${daysLabel(countdown)}", 32, true, Berry)
                } else if (day != null) {
                    Label(if (periodDay) "День месячных" else "День цикла", 18, true)
                    Label(day.toString(), 44, true, Berry)
                } else {
                    Label(if (periods.isEmpty()) "Дата начала не указана" else "До отмеченного начала", 18, true)
                }
            }
        }
    }
}
