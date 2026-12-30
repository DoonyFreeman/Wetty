package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate

@Composable
internal fun PeriodEditor(
    date: LocalDate,
    addingNew: Boolean,
    periods: List<Period>,
    today: LocalDate,
    saving: Boolean,
    chooseEnd: Boolean,
    suggestedEnd: LocalDate?,
    onClose: () -> Unit,
    onSave: (Period?, Period?, () -> Unit, () -> Unit) -> Unit
) {
    val original = remember { periods.firstOrNull { !addingNew && it.start == date } }
    var startDay by rememberSaveable { mutableLongStateOf(date.toEpochDay()) }
    var endDay by rememberSaveable { mutableStateOf((original?.end ?: suggestedEnd)?.toEpochDay()) }
    var choosingEnd by rememberSaveable { mutableStateOf(chooseEnd) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val start = LocalDate.ofEpochDay(startDay)
    val end = endDay?.let(LocalDate::ofEpochDay)
    val period = Period(start, end)
    val validation = periods.periodError(period, original, today)

    fun save(replacement: Period?) {
        failed = false
        onSave(original, replacement, { failed = true }, onClose)
    }

    Dialog(
        onDismissRequest = { if (!saving) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth(.96f).padding(vertical = 12.dp)
                .glass().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Label(if (original == null) "Отметить месячные" else "Изменить даты", 25, true)
            Spacer(Modifier.height(8.dp))
            RoseSegments(
                options = listOf("Начало", "Конец"),
                selected = if (choosingEnd) 1 else 0,
                enabled = !saving,
                onSelect = { choosingEnd = it == 1 }
            )
            Spacer(Modifier.height(8.dp))
            Label(
                if (!choosingEnd) start.format(fullDate)
                else end?.format(fullDate) ?: "Конец можно указать позже",
                16, true
            )
            key(choosingEnd) {
                DateGrid(
                    today, if (choosingEnd) end else start, enabled = !saving,
                    modifier = Modifier.fillMaxWidth(), initialDate = if (choosingEnd) end ?: start else start
                ) { day ->
                    failed = false
                    if (choosingEnd) endDay = day.toEpochDay() else startDay = day.toEpochDay()
                }
            }
            if (choosingEnd && end != null) {
                TextButton(onClick = { endDay = null; failed = false }, enabled = !saving) { Label("Убрать конец", 15) }
            }
            val message = validation ?: if (failed) "Не удалось сохранить даты. Попробуй ещё раз." else null
            if (message != null) {
                Box(Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Label(message, 15, true, Berry)
                }
            }
            RoseButton(
                "Сохранить",
                Modifier.fillMaxWidth(.88f).padding(top = 12.dp),
                enabled = !saving && validation == null,
                onClick = { save(period) }
            )
            Row(horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onClose, enabled = !saving) { Label("Отмена", 15) }
                if (original != null) {
                    TextButton(onClick = { delete = true }, enabled = !saving) { Label("Удалить запись", 15, true, Berry) }
                }
            }
        }
    }
    if (delete) {
        AlertDialog(
            onDismissRequest = { delete = false },
            title = { Label("Удалить запись о месячных?", 22, true) },
            text = { Label("Длина соседних циклов пересчитается. Дневник сохранится.") },
            confirmButton = {
                TextButton(onClick = { delete = false; save(null) }) { Label("Удалить", 16, true, Berry) }
            },
            dismissButton = { TextButton(onClick = { delete = false }) { Label("Отмена", 16) } }
        )
    }
}
