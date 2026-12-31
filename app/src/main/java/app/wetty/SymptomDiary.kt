package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun SymptomSection(
    marks: Map<DiarySymptom, SymptomMark>,
    enabled: Boolean,
    onToggle: (DiarySymptom) -> Unit,
    onDetails: () -> Unit
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val frequent = DiarySymptom.entries.take(4)
    val visible = if (showAll) DiarySymptom.entries else DiarySymptom.entries.filter {
        it in frequent || marks[it]?.isPresent == true
    }
    DiaryChoices(visible, enabled, { marks[it]?.isPresent == true }, { it.title }, onToggle)
    for ((symptom, mark) in marks) {
        if (mark != SymptomMark.Present) {
            Label("${symptom.title} · ${mark.label}", 14)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
            onClick = { showAll = !showAll },
            modifier = Modifier.semantics { stateDescription = if (showAll) "Все симптомы" else "Частые и отмеченные симптомы" }
        ) { Label(if (showAll) "Свернуть" else "Ещё", 14, true, Berry) }
        TextButton(onClick = onDetails, enabled = enabled) {
            Label("Уточнить или отметить отсутствие", 14, true, Berry)
        }
    }
}

@Composable
internal fun SymptomEditorDialog(
    editor: DiaryViewModel.SymptomEditor,
    onSelect: (DiarySymptom) -> Unit,
    onMark: (SymptomMark?) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Label("Уточнить симптом", 22, true) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Label("Выбери симптом", 16, true)
                DiaryChoices(DiarySymptom.entries, true, { it == editor.symptom }, { it.title }, onSelect)
                if (editor.symptom != null) {
                    Label("Как было в этот день?", 16, true, Berry)
                    DiaryChoices(
                        SymptomMark.entries + listOf(null),
                        true, { it == editor.mark }, { it?.label ?: "Без отметки" }, onMark
                    )
                    Label("«Не было» учитывается только для выбранного симптома.", 13)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = editor.symptom != null, modifier = Modifier.padding(end = 4.dp)) {
                Label("Сохранить", 16, true)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Label("Отмена", 16) } }
    )
}

@Composable
internal fun CustomSymptoms(day: DayEntry, enabled: Boolean, onChange: (DayEntry) -> Unit) {
    val labels = day.unrecognizedSymptoms
    if (labels.isEmpty()) return
    Label("Свои симптомы · нажми, чтобы убрать", 14)
    DiaryChoices(labels.indices.toList(), enabled, { true }, { labels[it] }) {
        onChange(day.withoutCustomSymptom(it))
    }
    if (labels.size >= 24) Label("До 24 своих симптомов на день", 14)
}

@Composable
internal fun CustomSymptomField(day: DayEntry, text: String, enabled: Boolean, onChange: (String) -> Unit) {
    val invalid = text.isNotBlank() && day.withCustomSymptom(text) == null
    OutlinedTextField(
        value = text, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        onValueChange = { if (it.length <= 120) onChange(it) },
        label = { Label("Свой симптом", 14) }, singleLine = true, isError = invalid,
        supportingText = {
            Label(when {
                text.trim().length > 60 -> "Сократи название до 60 символов"
                invalid -> "Проверь название. Возможно, такой симптом уже есть в списке."
                else -> "Только за этот день · до 60 символов"
            }, 13)
        }
    )
}
