package app.wetty

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun CalendarDayCard(
    store: ProfileStore,
    date: LocalDate,
    today: LocalDate,
    cycleDay: Long?,
    cycleDate: CycleDate,
    enabled: Boolean,
    onEditPeriod: (LocalDate) -> Unit,
    onOpenDiary: (LocalDate) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val chevron by animateFloatAsState(
        if (expanded) -90f else 90f, tween(150, easing = FastOutSlowInEasing), label = "Карточка дня"
    )
    val canWrite = date <= today
    Column(Modifier.fillMaxWidth().roseFramedGlass()) {
        val dragHandle = if (enabled) Modifier.pointerInput(Unit) {
            var travel = 0f
            detectVerticalDragGestures(
                onDragStart = { travel = 0f },
                onDragEnd = {
                    val threshold = 18.dp.toPx()
                    if (travel < -threshold) expanded = true
                    if (travel > threshold) expanded = false
                }
            ) { _, delta -> travel += delta }
        } else Modifier
        Box(
            Modifier.fillMaxWidth().height(28.dp).then(dragHandle),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(width = 38.dp, height = 4.dp).background(Plum.copy(alpha = .39f), Capsule))
        }
        Row(
            Modifier.fillMaxWidth().clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = if (expanded) "Свернуть карточку" else "Раскрыть карточку"
            ) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "Карточка раскрыта" else "Карточка свёрнута" }
                .heightIn(min = 48.dp).padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EditorialText(date.format(fullDate), 22, bold = true)
                if (canWrite) {
                    EditorialText(if (cycleDay == null) "Нет данных о дне цикла" else "$cycleDay-й день цикла", 15)
                }
                cycleDate.title(date)?.let { title ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        val band = when {
                            cycleDate.recorded != null -> CalendarBand.Recorded
                            cycleDate.estimate == CalendarEstimate.Period -> CalendarBand.Predicted
                            else -> CalendarBand.Fertile
                        }
                        CalendarBandMarker(band)
                        EditorialText(title, 15, bold = true)
                    }
                }
            }
            Icon(painterResource(R.drawable.ic_settings_chevron), null,
                Modifier.size(18.dp).graphicsLayer { rotationZ = chevron }, tint = Plum)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(160)) + slideInVertically(tween(180, easing = FastOutSlowInEasing)) { it / 12 },
            exit = fadeOut(tween(95)) + slideOutVertically(tween(120, easing = FastOutSlowInEasing)) { it / 14 }
        ) {
            val accessibility = if (expanded) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }
            Column(
                Modifier.fillMaxWidth().then(accessibility).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (canWrite) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { key(date) { DayMarks(store, date, enabled && expanded) } }
                        Image(painterResource(R.drawable.wetty_calendar_joy), null, Modifier.size(104.dp), colorFilter = wettyStillLight)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onOpenDiary(date) }, enabled = enabled && expanded) {
                            Label("Открыть дневник", 15, true, Berry)
                        }
                        TextButton(onClick = { onEditPeriod(cycleDate.recorded?.start ?: date) }, enabled = enabled && expanded) {
                            Label(if (cycleDate.recorded == null) "Отметить месячные" else "Изменить даты", 15, true, Berry)
                        }
                    }
                } else {
                    EditorialText("Запись можно добавить, когда наступит этот день.", 15, Modifier.padding(bottom = 6.dp))
                }
            }
        }
    }
}
