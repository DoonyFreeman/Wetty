package app.wetty

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun DiaryFields(
    category: DiaryCategory,
    shown: DayEntry,
    enabled: Boolean,
    diary: DiaryViewModel,
    date: LocalDate,
    save: (DayEntry) -> Unit
) {
    when (category) {
        DiaryCategory.Mood -> DiaryMoodChoices(shown[category], enabled) { name ->
            save(shown.withMood(name))
        }
        DiaryCategory.Symptoms -> {
            SymptomSection(
                shown.recordedSymptoms, enabled,
                onToggle = { symptom ->
                    val current = shown.recordedSymptoms[symptom]
                    save(shown.withSymptom(symptom, if (current?.isPresent == true) null else SymptomMark.Present))
                },
                onDetails = { diary.symptomEditor = DiaryViewModel.SymptomEditor(date) }
            )
            CustomSymptoms(shown, enabled, save)
            if (shown.unrecognizedSymptoms.size < 24) {
                TextButton(enabled = enabled, onClick = {
                    diary.editor = DiaryViewModel.Editor(date, category, "")
                }) { Label("Добавить свой симптом", 15, true, Berry) }
            }
        }
        DiaryCategory.Intimacy -> {
            val editor = diary.intimacyEditor?.takeIf { it.date == date }
            if (editor != null) {
                val index = editor.index
                Label(if (index == null) "Новая запись" else "Запись ${index + 1}", 16, true)
                IntimacyFields(editor.event, enabled, onChange = { diary.intimacyEditor = editor.copy(event = it) })
                RoseButton("Сохранить", Modifier.fillMaxWidth(), enabled = enabled, onClick = {
                    diary.intimacyEditor = null
                    if (index != null) save(shown.editIntimacyEvent(index, editor.event))
                    else if (shown.recordedIntimacy.size < MAX_INTIMACY_EVENTS_PER_DAY) {
                        save(shown.copy(intimacyEvents = shown.intimacyEvents + editor.event))
                    }
                })
                TextButton(onClick = { diary.intimacyEditor = null }) { Label("Отмена", 15) }
                if (index != null) TextButton(enabled = enabled, onClick = {
                    diary.intimacyEditor = null
                    save(shown.editIntimacyEvent(index, null))
                }) { Label("Удалить запись", 15, color = Berry) }
            } else IntimacySection(
                shown, enabled,
                onMark = { save(shown.toggleSimpleIntimacy()) },
                onAdd = { diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, null, IntimacyEvent()) },
                onEdit = { index ->
                    val event = shown.recordedIntimacy[index]
                    diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, index, event)
                },
                onLibido = { save(shown.copy(libido = it)) }
            )
        }
        DiaryCategory.Medication, DiaryCategory.Metrics -> {
            if (category == DiaryCategory.Metrics) {
                MeasurementSection(shown.measurements, enabled) { kind ->
                    diary.measurementEditor = DiaryViewModel.MeasurementEditor(
                        date, kind, shown.measurements[kind]?.localized.orEmpty()
                    )
                }
            }
            val values = shown[category]
            values.forEachIndexed { index, value ->
                Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Label(value, 16)
                    TextButton(enabled = enabled, onClick = {
                        save(shown.with(category, values.filterIndexed { i, _ -> i != index }))
                    }) { Label("Убрать запись", 13, color = Berry) }
                }
            }
            if (values.size < 24) {
                TextButton(enabled = enabled, onClick = {
                    diary.editor = DiaryViewModel.Editor(date, category, "")
                }) {
                    val action = if (category == DiaryCategory.Metrics) "Добавить свой показатель"
                    else "Добавить запись"
                    Label(action, 15, true, Berry)
                }
            } else {
                Label("До 24 записей на день", 14)
            }
        }
        DiaryCategory.Discharge -> DischargeSection(shown.discharge, enabled) {
            diary.dischargeEditor = DiaryViewModel.DischargeEditor(date, shown.discharge)
        }
        DiaryCategory.Note -> {
            shown[category].firstOrNull()?.let { Label(it, 16) }
            TextButton(enabled = enabled, onClick = {
                diary.editor = DiaryViewModel.Editor(date, category, shown[category].firstOrNull().orEmpty())
            }) {
                Label(if (shown[category].isEmpty()) "Написать заметку" else "Изменить заметку",
                    15, true, Berry)
            }
        }
    }
}
