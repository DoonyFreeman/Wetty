package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun QuickFields(
    store: ProfileStore,
    diary: DiaryViewModel,
    date: LocalDate,
    today: LocalDate,
    enabled: Boolean,
    onMark: () -> Unit,
    onClose: () -> Unit
) {
    val read = rememberRead(store, date) { store.observeDiary(date) }
    val layout = rememberRead(store) { store.quickLayout }
    val pending = diary.pending?.takeIf { it.date == date }
    val written = diary.written?.takeIf { it.date == date }
    val shown = pending?.entry ?: written?.entry ?: read.data
    val ready = enabled && !diary.saving && diary.pending == null
    val editable = ready && date <= today && !read.failed
    LaunchedEffect(read.data, written) {
        if (written != null && written.entry == read.data) diary.acknowledge(written)
    }
    fun save(next: DayEntry) {
        if (editable && diary.pending == null && !diary.saving) diary.save(store, date, next)
    }

    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        QuickSettingsButton(store, ready, "Настроить")
        if (diary.saving) Label("Сохраняем…", 14)
        else if (pending == null && shown?.isEmpty == false) Label("✓ Сохранено", 14, true, Berry)
    }
    if (date > today) Label("Дата на телефоне изменилась. Этот день пока доступен только для просмотра.", 15)
    when {
        read.failed || layout.failed -> {
            Label("Не удалось открыть панель.", 16)
            TextButton(onClick = { read.retry(); layout.retry() }) { Label("Повторить", 15) }
        }
        shown == null || layout.loading -> CircularProgressIndicator()
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                layout.data?.visible?.forEach { item ->
                    key(item) {
                        val category = item.category
                        when (category) {
                            null -> TextButton(enabled = editable, onClick = onMark) { Label("Месячные", 17, true, Berry) }
                            DiaryCategory.Intimacy -> QuickIntimacy(shown, editable, diary, date, ::save)
                            else -> Column(Modifier.fillMaxWidth().background(Color.White.copy(.8f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Row(Modifier.semantics(mergeDescendants = true) { heading() },
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(category.icon), null, Modifier.size(32.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Label(category.title, 18, true)
                                }
                                DiaryFields(category, shown, editable, diary, date, ::save, quick = true)
                            }
                        }
                    }
                }
            }
            if (enabled && date <= today) DiaryEditors(diary, date, shown, ::save)
        }
    }
    Spacer(Modifier.height(10.dp))
    RoseButton("Готово", Modifier.fillMaxWidth(), enabled = ready, onClick = onClose)
    if (pending != null && !diary.saving) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Label("Не удалось сохранить отметку", 20, true) },
            confirmButton = {
                TextButton(enabled = date <= today, onClick = { diary.save(store, date, pending.entry) }) {
                    Label("Повторить", 15, true, Berry)
                }
            },
            dismissButton = { TextButton(onClick = diary::cancelPending) { Label("Отменить правку", 15) } }
        )
    }
}

@Composable
private fun QuickIntimacy(
    shown: DayEntry, enabled: Boolean, diary: DiaryViewModel, date: LocalDate, save: (DayEntry) -> Unit
) {
    val events = shown.recordedIntimacy
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(if (shown.hasIntimacy) Color(0xFFFFDFEC) else Color.White)) {
        val toggle = if (shown.canToggleIntimacy) Modifier.toggleable(shown.hasIntimacy, enabled, Role.Checkbox) {
            save(shown.toggleSimpleIntimacy())
        } else Modifier
        Row(Modifier.fillMaxWidth().then(toggle).heightIn(min = 54.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.quick_intimacy), null, Modifier.size(36.dp))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) { Label("Близость", 18, true) }
            if (shown.canToggleIntimacy) androidx.compose.material3.Checkbox(shown.hasIntimacy, null)
            else Label("Записей: ${events.size}", 14, true)
        }
        // Keep the toggle in place even when this is the only section in a bottom-aligned sheet.
        if (events.size <= 1) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(modifier = Modifier.weight(1f), enabled = enabled, onClick = {
                    diary.intimacyEditor = DiaryViewModel.IntimacyEditor(
                        date, events.indices.firstOrNull(), events.firstOrNull() ?: IntimacyEvent()
                    )
                }) { Label("Подробности", 14, true, Berry) }
                if (events.isNotEmpty()) {
                    TextButton(modifier = Modifier.weight(1f), enabled = enabled, onClick = {
                        diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, null, IntimacyEvent())
                    }) { Label("+ Ещё случай", 14, true, Berry) }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
            FlowRow {
                events.forEachIndexed { index, event ->
                    TextButton(enabled = enabled, onClick = {
                        diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, index, event)
                    }) {
                        Label("Запись ${index + 1}", 14, true, Berry)
                    }
                }
                if (events.size < MAX_INTIMACY_EVENTS_PER_DAY) {
                    TextButton(enabled = enabled, onClick = {
                        diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, null, IntimacyEvent())
                    }) { Label("+ Ещё случай", 14, true, Berry) }
                }
            }
        }
    }
}
