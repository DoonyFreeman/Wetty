package app.wetty

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.time.LocalDate

@Composable
internal fun FloImportDialog(store: ProfileStore, model: FloImportViewModel, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        model.open(it, context.contentResolver, store)
    }

    fun pick() {
        model.beginPicking()
        try {
            // Some document providers report Flo's JSON as plain text or binary data.
            picker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            model.pickerFailed()
        }
    }

    fun dismiss() {
        if (!model.locked) {
            model.reset()
            close()
        }
    }

    val step = model.step
    Dialog(onDismissRequest = ::dismiss, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialText("Импорт из Flo", 22, Modifier.semantics { heading() }, bold = true)
                key(step::class) {
                    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (step) {
                            is FloImportStep.Pick -> {
                                item { EditorialText("Выбери распакованный JSON, полученный от Flo. Сначала ты увидишь даты и пропуски.", 16) }
                                step.error?.let { item { FloStatus(it) } }
                            }
                            is FloImportStep.Preview -> {
                                val (additions, skipped) = step.dates
                                step.status?.let { item { FloStatus(it) } }
                                item { EditorialText("К добавлению — ${additions.size} · Пропущено — ${skipped.size}", 16, bold = true) }
                                if (additions.isEmpty()) item { EditorialText("Нет новых дат для сохранения.", 15) }
                                items(additions) { period ->
                                    Label(floDatesLabel(period.start, period.end), 15)
                                }
                                if (skipped.isNotEmpty()) {
                                    item { EditorialText("Пропущенные записи", 17, Modifier.semantics { heading() }, bold = true) }
                                    items(skipped) { row ->
                                        Column {
                                            Label("Запись №${row.number} · ${floDatesLabel(row.start, row.end, showMissingEnd = false)}", 15)
                                            Label(row.reason.label, 14)
                                        }
                                    }
                                }
                                with(step.export) {
                                    if (notes > 0 || diary > 0 || otherFields > 0) {
                                        item {
                                            val details = listOfNotNull(
                                                "заметки — $notes".takeIf { notes > 0 },
                                                "отметки дневника — $diary".takeIf { diary > 0 },
                                                "прочие поля — $otherFields".takeIf { otherFields > 0 }
                                            )
                                            EditorialText("Вне импорта: " + details.joinToString(", ") + ".", 15)
                                        }
                                    }
                                }
                            }
                            FloImportStep.Busy, FloImportStep.Picking -> item {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(24.dp))
                                    FloStatus("Подожди немного…")
                                }
                            }
                            is FloImportStep.Done -> item { FloStatus("Добавлено записей: ${step.count}.") }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = ::dismiss, enabled = !model.locked) {
                        Label(if (step is FloImportStep.Done) "Готово" else "Отмена", 15, true, Berry)
                    }
                    when {
                        step is FloImportStep.Pick -> TextButton(onClick = ::pick) { Label("Выбрать файл", 15, true, Berry) }
                        step is FloImportStep.Preview && step.dates.additions.isNotEmpty() -> {
                            TextButton(onClick = { model.save(store) }) { Label("Сохранить даты", 15, true, Berry) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloStatus(value: String) {
    EditorialText(value, 15, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

private fun floDatesLabel(start: LocalDate?, end: LocalDate?, showMissingEnd: Boolean = true): String = when {
    start == null && end == null -> "Без даты"
    start == null -> "Окончание " + end?.format(fullDate)
    end == null -> start.format(fullDate) + if (showMissingEnd) " · окончание не указано" else ""
    start == end -> start.format(fullDate)
    else -> start.format(fullDate) + " — " + end.format(fullDate)
}
