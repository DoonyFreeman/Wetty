package app.wetty

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import java.time.LocalDate

@Composable
internal fun DiaryEditors(
    diary: DiaryViewModel,
    date: LocalDate,
    shown: DayEntry,
    save: (DayEntry) -> Unit,
    onCancelDirect: () -> Unit = {},
    remove: (DayEntry) -> Unit = save
) {
    val symptomEditor = diary.symptomEditor?.takeIf { it.date == date }
    if (symptomEditor != null) {
        SymptomEditorDialog(
            editor = symptomEditor,
            onSelect = { symptom ->
                diary.symptomEditor = symptomEditor.copy(symptom = symptom, mark = shown.recordedSymptoms[symptom])
            },
            onMark = { diary.symptomEditor = symptomEditor.copy(mark = it) },
            onDismiss = { diary.symptomEditor = null },
            onSave = {
                val symptom = symptomEditor.symptom
                diary.symptomEditor = null
                if (symptom != null) save(shown.withSymptom(symptom, symptomEditor.mark))
            }
        )
    }

    val intimacyEditor = diary.intimacyEditor?.takeIf { it.date == date }
    if (intimacyEditor != null) {
        IntimacyEditorDialog(
            event = intimacyEditor.event,
            onChange = { diary.intimacyEditor = intimacyEditor.copy(event = it) },
            onDismiss = { diary.intimacyEditor = null },
            onSave = {
                diary.intimacyEditor = null
                val index = intimacyEditor.index
                if (index != null) save(shown.editIntimacyEvent(index, intimacyEditor.event))
                else if (shown.recordedIntimacy.size < MAX_INTIMACY_EVENTS_PER_DAY) {
                    save(shown.copy(intimacyEvents = shown.intimacyEvents + intimacyEditor.event))
                }
            },
            onRemove = if (intimacyEditor.index == null) null else ({
                diary.intimacyEditor = null
                remove(shown.editIntimacyEvent(intimacyEditor.index, null))
            })
        )
    }

    val dischargeEditor = diary.dischargeEditor?.takeIf { it.date == date }
    if (dischargeEditor != null) {
        fun saveDischarge(record: Discharge) {
            diary.dischargeEditor = null
            val next = shown.copy(discharge = record)
            if (record.isEmpty) remove(next) else save(next)
        }

        DischargeEditorDialog(
            draft = dischargeEditor.draft,
            onChange = { diary.dischargeEditor = dischargeEditor.copy(draft = it) },
            onDismiss = { diary.dischargeEditor = null; onCancelDirect() },
            onSave = { saveDischarge(dischargeEditor.draft) },
            onRemove = if (shown.discharge.isEmpty) null else ({ saveDischarge(Discharge()) })
        )
    }

    val measurementEditor = diary.measurementEditor?.takeIf { it.date == date }
    if (measurementEditor != null) {
        val kind = measurementEditor.kind
        fun saveMeasurement(value: Measurement?) {
            diary.measurementEditor = null
            val next = shown.withMeasurement(kind, value)
            if (value == null) remove(next) else save(next)
        }

        MeasurementEditorDialog(
            kind = kind,
            input = measurementEditor.text,
            onChange = { diary.measurementEditor = measurementEditor.copy(text = it.take(120)) },
            onDismiss = { diary.measurementEditor = null },
            onSave = ::saveMeasurement,
            onRemove = if (kind in shown.measurements) ({ saveMeasurement(null) }) else null
        )
    }

    val editor = diary.editor?.takeIf { it.date == date }
    if (editor != null) {
        val category = editor.category
        DiaryTextEditor(category, editor.text, onChange = { diary.editor = editor.copy(text = it) },
            onClose = {
                diary.editor = null
                if (category == DiaryCategory.Note ||
                    (category == DiaryCategory.Medication && shown[category].isEmpty())
                ) onCancelDirect()
            }) { value ->
            diary.editor = null
            val values = if (category == DiaryCategory.Note) listOfNotNull(value.ifBlank { null })
            else shown[category] + value
            save(shown.with(category, values))
        }
    }
}

@Composable
private fun DiaryTextEditor(
    category: DiaryCategory,
    value: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    onSave: (String) -> Unit
) {
    val note = category == DiaryCategory.Note
    val label = when (category) {
        DiaryCategory.Medication -> "Название и доза по желанию"
        DiaryCategory.Metrics -> "Показатель, значение и единица"
        else -> "Текст заметки"
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Label(category.title, 22, true) },
        text = {
            OutlinedTextField(
                value = value, label = { Label(label, 14) },
                onValueChange = { if (it.length <= if (note) 1000 else 120) onChange(it) },
                minLines = if (note) 3 else 1, maxLines = if (note) 6 else 3
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.trim()) }, enabled = note || value.isNotBlank()) {
                Label("Сохранить", 16, true)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Label("Отмена", 16) } }
    )
}
