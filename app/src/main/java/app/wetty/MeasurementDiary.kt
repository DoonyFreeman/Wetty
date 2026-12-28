package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun MeasurementSection(
    values: Map<MeasurementKind, Measurement>,
    enabled: Boolean,
    onEdit: (MeasurementKind) -> Unit
) {
    for (kind in MeasurementKind.entries) {
        TextButton(
            enabled = enabled,
            onClick = { onEdit(kind) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth()) {
                Label(kind.title, 16, true, Berry)
                Label(values[kind]?.let(kind::format) ?: "Добавить · ${kind.unit}", 14)
            }
        }
    }
}

@Composable
internal fun MeasurementEditorDialog(
    kind: MeasurementKind,
    input: String,
    onChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Measurement) -> Unit,
    onRemove: (() -> Unit)?
) {
    val value = Measurement.parse(input)
    val invalid = input.isNotBlank() && value == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Label(kind.title, 22, true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { onChange(it) },
                    label = { Label("Значение, ${kind.unit}", 14) },
                    supportingText = if (invalid) {
                        { Label("Введи число больше нуля. До 6 цифр и до 2 знаков после запятой.", 13) }
                    } else null,
                    isError = invalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onRemove != null) {
                    TextButton(onClick = onRemove) { Label("Удалить показатель", 15, color = Berry) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = { value?.let(onSave) }) {
                Label("Сохранить", 16, true, if (value != null) Plum else Plum.copy(alpha = .38f))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Label("Отмена", 16) } }
    )
}
