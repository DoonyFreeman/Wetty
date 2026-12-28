package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.flow.catch
import java.io.IOException
import java.time.LocalDate

@Composable
internal fun CycleDayDialog(
    store: ProfileStore,
    date: LocalDate,
    today: LocalDate,
    cycleDay: Long?,
    cycleDate: CycleDate,
    window: CycleDialWindow?,
    forecastEnabled: Boolean,
    hasForecast: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onClose: () -> Unit,
    onOpenDiary: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).roseFramedGlass(opaque = true).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).semantics { heading() }) { EditorialText("О цикле", 24, bold = true) }
                WettyArtwork(R.drawable.wetty_tap, R.drawable.wetty_blink_static, Modifier.size(58.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DialDateArrow(previous = true, enabled = true) { onSelectDate(date.minusDays(1)) }
                val dateLabel = date.format(fullDate)
                Box(
                    Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = dateLabel
                        liveRegion = LiveRegionMode.Polite
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Label(dateLabel, 17, true)
                }
                DialDateArrow(previous = false, enabled = date < today) { onSelectDate(date.plusDays(1)) }
            }
            if (cycleDay == null) {
                EditorialText("Для этого дня нет записанного начала цикла.", 15)
            } else {
                EditorialText("$cycleDay-й день цикла · начало ${window?.first?.format(fullDate).orEmpty()}", 15)
            }
            cycleDate.title(date)?.let { EditorialText(it, 17, bold = true) }
            when {
                forecastEnabled && !hasForecast -> EditorialText(forecastUnavailable, 14)
                hasForecast -> EditorialText(
                    "Для прогноза учитывается длина недавних циклов. $forecastNotice", 14
                )
                else -> EditorialText("Прогноз выключен в настройках цикла.", 14)
            }
            key(date) { DayMarks(store, date, enabled = true) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenDiary) { Label("Открыть дневник", 15, true, Berry) }
                TextButton(onClick = onClose) { Label("Закрыть", 15) }
            }
        }
    }
}

@Composable
private fun DialDateArrow(previous: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(R.drawable.ic_welcome_arrow),
            if (previous) "Предыдущий день цикла" else "Следующий день цикла",
            Modifier.size(19.dp).graphicsLayer { scaleX = if (previous) -1f else 1f },
            tint = Plum.copy(alpha = if (enabled) 1f else .38f)
        )
    }
}

@Composable
internal fun DayMarks(store: ProfileStore, date: LocalDate, enabled: Boolean) {
    var retry by remember { mutableIntStateOf(0) }
    var entry by remember(retry) { mutableStateOf<DayEntry?>(null) }
    var failed by remember(retry) { mutableStateOf(false) }
    LaunchedEffect(store, date, retry) {
        store.observeDiary(date).catch {
            if (it !is IOException) throw it
            failed = true
        }.collect { entry = it }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.semantics { heading() }) { EditorialText("Мои отметки", 19, bold = true) }
        val badges = entry?.summaryBadges
        when {
            failed -> {
                EditorialText("Не удалось загрузить отметки.", 15)
                TextButton(onClick = { retry++ }, enabled = enabled) { Label("Повторить", 14, true, Berry) }
            }
            badges == null -> EditorialText("Загружаем отметки…", 15)
            badges.isEmpty() -> EditorialText(
                if (entry?.isEmpty == false) "Есть запись в дневнике" else "За этот день пока нет отметок", 15
            )
            else -> DiaryBadges(badges)
        }
    }
}
