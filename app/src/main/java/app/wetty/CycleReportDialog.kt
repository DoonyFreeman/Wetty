package app.wetty

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.time.LocalDate

@Composable
internal fun CycleReportDialog(store: ProfileStore, model: CycleReportViewModel, today: LocalDate, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
        model.save(context, it)
    }
    fun dismiss() {
        if (!model.locked) {
            model.reset(AnalyticsRange.HalfYear)
            close()
        }
    }

    Dialog(
        onDismissRequest = ::dismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier.fillMaxWidth().contentEntrance(model.step::class).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorialText("Отчёт PDF", 24, Modifier.semantics { heading() }, bold = true)
                when (val step = model.step) {
                    is ReportStep.Options -> {
                        LazyColumn(Modifier.weight(1f, fill = false)) {
                            item {
                                EditorialText("За какой период", 18, Modifier.semantics { heading() }, bold = true)
                                Column(Modifier.selectableGroup()) {
                                    AnalyticsRange.entries.forEach { range ->
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .selectable(step.range == range, role = Role.RadioButton) {
                                                    model.configure(step.copy(range = range))
                                                }
                                                .heightIn(min = 48.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(step.range == range, onClick = null, modifier = Modifier.padding(8.dp))
                                            EditorialText(range.title, 16)
                                        }
                                    }
                                }
                            }
                            item { EditorialText("Что включить", 18, Modifier.semantics { heading() }, bold = true) }
                            items(ReportSection.entries) { section ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .toggleable(section in step.sections, role = Role.Checkbox) { checked ->
                                            val sections = if (checked) step.sections + section else step.sections - section
                                            model.configure(step.copy(sections = sections))
                                        }
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(section in step.sections, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                                    EditorialText(section.title, 16)
                                }
                            }
                            step.error?.let { error -> item { ReportStatus(error) } }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ReportAction("Закрыть", click = ::dismiss)
                            ReportAction("Предпросмотр", step.sections.isNotEmpty()) { model.preview(store, today) }
                        }
                    }
                    is ReportStep.Preview -> {
                        LazyColumn(
                            Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            item {
                                EditorialText("Предпросмотр", 18, Modifier.semantics { heading() }, bold = true)
                                EditorialText(step.report.periodLabel, 16)
                                if (step.report.hasData) {
                                    EditorialText("PDF без пароля. Если выберешь облако, сервис получит отчёт. Удаление профиля не удалит файл.", 15)
                                }
                            }
                            for (block in step.report.blocks) {
                                item { EditorialText(block.section.title, 17, Modifier.semantics { heading() }, bold = true) }
                                items(block.rows.ifEmpty { listOf(CycleReport.EMPTY_SECTION) }) { row ->
                                    EditorialText(row, 15)
                                }
                            }
                            step.error?.let { error -> item { ReportStatus(error) } }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ReportAction("Назад", !step.choosing, model::edit)
                            ReportAction("Сохранить PDF", step.report.hasData && !step.choosing) {
                                if (model.chooseDestination()) {
                                    try {
                                        picker.launch("Wetty.pdf")
                                    } catch (_: ActivityNotFoundException) {
                                        model.destinationUnavailable()
                                    }
                                }
                            }
                        }
                    }
                    is ReportStep.Working -> {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        ReportStatus(step.message)
                    }
                    ReportStep.Saved -> {
                        ReportStatus("PDF сохранён в выбранной папке.")
                        ReportAction("Готово", click = ::dismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportAction(text: String, enabled: Boolean = true, click: () -> Unit) {
    TextButton(onClick = click, enabled = enabled) {
        EditorialText(text, 16, bold = true, color = if (enabled) Berry else Plum.copy(alpha = .55f))
    }
}

@Composable
private fun ReportStatus(text: String) {
    EditorialText(text, 16, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
