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
            PeriodFields(
                original, Period(LocalDate.ofEpochDay(startDay), endDay?.let(LocalDate::ofEpochDay)),
                periods, today, saving, chooseEnd, onClose, onSave
            ) {
                startDay = it.start.toEpochDay()
                endDay = it.end?.toEpochDay()
            }
        }
    }
}

@Composable
internal fun PeriodFields(
    original: Period?,
    period: Period,
    periods: List<Period>,
    today: LocalDate,
    saving: Boolean,
    chooseEnd: Boolean,
    onClose: () -> Unit,
    onSave: (Period?, Period?, () -> Unit, () -> Unit) -> Unit,
    inlinePanel: Boolean = false,
    onChange: (Period) -> Unit
) {
    var choosingEnd by rememberSaveable { mutableStateOf(chooseEnd) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val start = period.start
    val end = period.end
    val validation = periods.periodError(period, original, today)

    fun save(replacement: Period?) {
        failed = false
        onSave(original, replacement, { failed = true }, onClose)
    }

    if (inlinePanel && delete) {
        Label("Удалить запись о месячных?", 18, true)
        Label("Длина соседних циклов пересчитается. Дневник сохранится.", 15)
        if (failed) Label("Не удалось удалить запись. Попробуй ещё раз.", 15, true, Berry)
        TextButton(enabled = !saving, onClick = { save(null) }) { Label("Удалить", 16, true, Berry) }
        TextButton(enabled = !saving, onClick = { delete = false; failed = false }) { Label("Отмена", 16) }
        return
    }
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
            onChange(if (choosingEnd) period.copy(end = day) else period.copy(start = day))
        }
    }
    if (choosingEnd && end != null) {
        TextButton(onClick = { onChange(period.copy(end = null)); failed = false }, enabled = !saving) { Label("Убрать конец", 15) }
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
        enabled = !saving && validation == null && (!inlinePanel || original != period),
        onClick = { save(period) }
    )
    FlowRow(horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = onClose, enabled = !saving) { Label("Отмена", 15) }
        if (original != null) {
            TextButton(onClick = { failed = false; delete = true }, enabled = !saving) { Label("Удалить запись", 15, true, Berry) }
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
