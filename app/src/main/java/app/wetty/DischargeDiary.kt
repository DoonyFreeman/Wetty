package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun DischargeSection(record: Discharge, enabled: Boolean, onEdit: () -> Unit) {
    if (!record.isEmpty) {
        val labels = DischargeTexture.entries.filter { it in record.textures }.map { it.label } +
            listOfNotNull(record.color?.label, record.amount?.label)
        Label(labels.joinToString(" · "), 16)
    }
    TextButton(enabled = enabled, onClick = onEdit) {
        Label(if (record.isEmpty) "Отметить выделения" else "Изменить отметку", 15, true, Berry)
    }
}

@Composable
internal fun DischargeEditorDialog(
    draft: Discharge,
    onChange: (Discharge) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onRemove: (() -> Unit)?
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Label("Выделения", 22, true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DischargeFields(draft, true, onChange)
                if (onRemove != null) {
                    TextButton(onClick = onRemove) { Label("Удалить отметку", 15, color = Berry) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !draft.isEmpty, onClick = onSave) { Label("Сохранить", 16, true) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Label("Отмена", 16) } }
    )
}

@Composable
internal fun DischargeFields(draft: Discharge, enabled: Boolean, onChange: (Discharge) -> Unit) {
    Label("Можно выбрать несколько признаков. Цвет и количество — по одному, если хочешь.", 15)
    Box(Modifier.semantics { heading() }) { Label("Характер", 17, true) }
    DiaryChoices(DischargeTexture.entries, enabled, { it in draft.textures }, { it.label }) {
        onChange(draft.toggle(it))
    }
    Box(Modifier.semantics { heading() }) { Label("Цвет", 17, true) }
    DiaryChoices(DischargeColor.entries, enabled, { it == draft.color }, { it.label }) {
        onChange(draft.copy(color = it.takeUnless { option -> option == draft.color }))
    }
    Box(Modifier.semantics { heading() }) { Label("Количество", 17, true) }
    DiaryChoices(DischargeAmount.entries, enabled, { it == draft.amount }, { it.label }) {
        onChange(draft.copy(amount = it.takeUnless { option -> option == draft.amount }))
    }
}
