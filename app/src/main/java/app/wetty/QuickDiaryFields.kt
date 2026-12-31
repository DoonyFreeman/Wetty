package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun QuickDiaryFields(original: DayEntry, draft: DiaryViewModel.QuickDraft, enabled: Boolean, diary: DiaryViewModel, layout: QuickLayout) {
    val day = draft.entry
    when (val category = draft.category) {
        DiaryCategory.Intimacy -> QuickIntimacy(original, day, enabled, diary)
        DiaryCategory.Mood -> DiaryMoodChoices(day[category], enabled, keepClearButton = true) {
            diary.changeQuick(day.withMood(it))
        }
        DiaryCategory.Symptoms -> QuickSymptoms(draft, enabled, diary, layout)
        DiaryCategory.Discharge -> {
            DischargeFields(day.discharge, enabled) { diary.changeQuick(day.copy(discharge = it)) }
            if (!day.discharge.isEmpty) TextButton(enabled = enabled, onClick = {
                diary.changeQuick(day.copy(discharge = Discharge()))
            }) { Label("Снять отметку", 15, true, Berry) }
        }
        DiaryCategory.Note, DiaryCategory.Medication, DiaryCategory.Metrics -> {
            if (category == DiaryCategory.Metrics) QuickMeasurements(draft, enabled, diary)
            val note = category == DiaryCategory.Note
            val values = day[category]
            if (!note) values.forEachIndexed { index, value ->
                Label(value, 16)
                TextButton(enabled = enabled, onClick = {
                    diary.changeQuick(day.with(category, values.filterIndexed { i, _ -> i != index }))
                }) { Label("Убрать запись", 14, color = Berry) }
            }
            if (!note && values.size >= 24) {
                Label("До 24 записей на день", 14)
                return
            }
            if (category == DiaryCategory.Metrics) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                Disclosure(if (draft.text.isBlank()) "Свой показатель" else "Свой показатель · заполнено",
                    enabled, expanded) { expanded = !expanded }
                if (!expanded) return
            }
            val limit = if (note) 1000 else 120
            val label = when (category) {
                DiaryCategory.Medication -> "Название и доза по желанию"
                DiaryCategory.Metrics -> "Показатель, значение и единица"
                else -> "Текст заметки"
            }
            OutlinedTextField(
                value = draft.text, enabled = enabled, modifier = Modifier.fillMaxWidth(),
                onValueChange = { text -> if (text.length <= limit) diary.updateQuick { it.copy(text = text) } },
                label = { Label(label, 14) }, shape = RoundedCornerShape(16.dp),
                supportingText = { Label("${draft.text.length} / $limit", 12) },
                minLines = if (note) 3 else 1, maxLines = if (note) 6 else 3,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false)
            )
        }
    }
}

@Composable
private fun QuickMeasurements(draft: DiaryViewModel.QuickDraft, enabled: Boolean, diary: DiaryViewModel) {
    for (kind in MeasurementKind.entries) {
        val input = draft.inputs[kind] ?: draft.entry.measurements[kind]?.localized.orEmpty()
        val invalid = input.isNotEmpty() && Measurement.parse(input) == null
        OutlinedTextField(
            value = input, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            onValueChange = { text ->
                if (text.length <= 120) diary.updateQuick { it.copy(inputs = it.inputs + (kind to text)) }
            },
            label = { Label("${kind.title}, ${kind.unit}", 14) },
            isError = invalid, singleLine = true, shape = RoundedCornerShape(16.dp),
            supportingText = if (invalid) {
                { Label("Введи число больше нуля. До 6 цифр и до 2 знаков после запятой.", 13) }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    if (draft.entry.measurements.isNotEmpty()) Label("Чтобы убрать показатель, очисти его поле.", 14)
}

@Composable
private fun QuickSymptoms(draft: DiaryViewModel.QuickDraft, enabled: Boolean, diary: DiaryViewModel, layout: QuickLayout) {
    val marks = draft.entry.recordedSymptoms
    var details by rememberSaveable { mutableStateOf(false) }
    Disclosure("Уточнить или отметить отсутствие", enabled, details) { details = !details }
    if (details) Label("Выбери симптом, затем укажи его силу или «Не было» ниже.", 14)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visible = layout.choices(marks.keys, expanded)
    if (expanded || visible.size < DiarySymptom.entries.size) {
        Disclosure("Все симптомы", enabled, expanded) { expanded = !expanded }
    }
    DiaryChoices(visible, enabled, {
        if (details) it == draft.symptom else marks[it]?.isPresent == true
    }, { it.title }) { symptom ->
        diary.updateQuick { current ->
            val old = current.entry.recordedSymptoms[symptom]
            val entry = if (details) current.entry
                else current.entry.withSymptom(symptom, if (old?.isPresent == true) null else SymptomMark.Present)
            current.copy(entry = entry, symptom = symptom)
        }
    }
    val symptom = draft.symptom?.takeIf { it in visible }
    if (details && symptom != null) {
        Label(symptom.title, 16, true, Berry)
        DiaryChoices(SymptomMark.entries + listOf(null), enabled, { it == marks[symptom] },
            { it?.label ?: "Без отметки" }) { mark ->
            diary.changeQuick(draft.entry.withSymptom(symptom, mark))
        }
    }
    for ((name, mark) in marks) {
        if (details || mark != SymptomMark.Present) Label("${name.title} · ${mark.label}", 14)
    }
    CustomSymptoms(draft.entry, enabled, diary::changeQuick)
    if (draft.entry.unrecognizedSymptoms.size < 24) {
        CustomSymptomField(draft.entry, draft.text, enabled) { text ->
            diary.updateQuick { it.copy(text = text) }
        }
    }
}
