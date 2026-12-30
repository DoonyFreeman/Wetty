package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun IntimacySection(
    entry: DayEntry,
    enabled: Boolean,
    onMark: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Int) -> Unit,
    onLibido: (Libido?) -> Unit
) {
    val events = entry.recordedIntimacy
    if (entry.canToggleIntimacy) {
        DiaryChoices(listOf(Unit), enabled, { entry.hasIntimacy },
            { if (entry.hasIntimacy) "Снять отметку близости" else "Отметить близость" }
        ) { onMark() }
    }
    events.forEachIndexed { index, event ->
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val description = if (index == 0 && entry.hasLegacyIntimacy) "Отметка за день · Нет подробностей"
            else "Запись ${index + 1} · ${event.condom.label}"
            Label(description, 16, true)
            if (event.contraception.isNotEmpty()) {
                Label(event.contraception.joinToString { it.label }, 14)
            }
            TextButton(enabled = enabled, onClick = { onEdit(index) }) {
                Label("Изменить запись ${index + 1}", 14, color = Berry)
            }
        }
        HorizontalDivider(color = Color.White)
    }
    if (events.isNotEmpty() && events.size < MAX_INTIMACY_EVENTS_PER_DAY) {
        TextButton(enabled = enabled, onClick = onAdd) {
            Label("Добавить ещё один случай", 15, true, Berry)
        }
    } else if (events.size >= MAX_INTIMACY_EVENTS_PER_DAY) {
        Label("До $MAX_INTIMACY_EVENTS_PER_DAY записей на день", 14)
    }
    Column(Modifier.padding(top = 8.dp)) {
        Box(Modifier.semantics { heading() }) { Label("Либидо", 17, true) }
        DiaryChoices(listOf(null) + Libido.entries, enabled, { it == entry.libido }, { it?.label ?: "Не указано" }) {
            if (it != entry.libido) onLibido(it)
        }
    }
}

@Composable
internal fun IntimacyEditorDialog(
    event: IntimacyEvent,
    onChange: (IntimacyEvent) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onRemove: (() -> Unit)?
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Label("Запись о близости", 22, true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.semantics { heading() }) { Label("Презерватив", 17, true) }
                DiaryChoices(CondomUse.entries, true, { it == event.condom }, { it.label }) {
                    onChange(event.copy(condom = it))
                }
                Box(Modifier.semantics { heading() }) { Label("Другие методы контрацепции", 17, true) }
                DiaryChoices(Contraception.entries, true, { it in event.contraception }, { it.label }) {
                    onChange(event.toggle(it))
                }
                if (onRemove != null) TextButton(onClick = onRemove) { Label("Удалить запись", 15, color = Berry) }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Label("Сохранить", 16, true) } },
        dismissButton = { TextButton(onClick = onDismiss) { Label("Отмена", 16) } }
    )
}

@Composable
internal fun <T> DiaryChoices(
    options: List<T>,
    enabled: Boolean,
    isSelected: (T) -> Boolean,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalWettyPalette.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        options.forEach { option ->
            val selected = isSelected(option)
            FilterChip(
                selected = selected,
                enabled = enabled,
                onClick = { onSelect(option) },
                label = { Label(label(option), 14, selected, if (selected && enabled) Color.White else Plum) },
                shape = Capsule,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = palette.glassTint.copy(alpha = .46f), selectedContainerColor = Berry
                )
            )
        }
    }
}
