package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun QuickFields(
    store: ProfileStore,
    diary: DiaryViewModel,
    date: LocalDate,
    today: LocalDate,
    enabled: Boolean,
    draft: DiaryViewModel.QuickDraft?,
    onMark: () -> Unit,
    onClose: () -> Unit
) {
    val read = rememberRead(store, date) { store.observeDiary(date) }
    val layout = rememberRead(store) { store.quickLayout }
    val pending = diary.pending?.takeIf { it.date == date }
    val ready = enabled && !diary.saving && diary.pending == null && diary.written == null
    val editable = ready && date <= today && !read.failed
    val written = diary.written
    LaunchedEffect(written, enabled) {
        if (written?.date == date && enabled) onClose()
    }

    if (date > today) Label("Дата на телефоне изменилась. Этот день пока доступен только для просмотра.", 15)
    val original = read.data
    when {
        read.failed || (draft == null && layout.failed) -> {
            Label("Не удалось открыть панель.", 16)
            TextButton(onClick = { read.retry(); layout.retry() }) { Label("Повторить", 15) }
        }
        original == null || (draft == null && layout.loading) -> CircularProgressIndicator()
        draft == null -> {
            QuickSettingsButton(store, ready, "Настроить")
            QuickTiles(layout.data?.visible.orEmpty(), editable) { item ->
                if (item.category == null) onMark()
                else diary.beginQuick(date, item.category, original)
            }
        }
        else -> {
            val shown = draft.entry
            fun commit(next: DayEntry) {
                if (!editable || diary.pending != null || diary.saving || diary.written != null) return
                diary.changeQuick(next)
                diary.save(store, date, next)
            }
            if (draft.category == DiaryCategory.Intimacy) {
                QuickIntimacy(original, shown, editable, diary)
            } else {
                Column(Modifier.fillMaxWidth().background(Color.White.copy(.8f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)) {
                    DiaryFields(draft.category, shown, editable, diary, date, diary::changeQuick, quick = true)
                }
            }
            Spacer(Modifier.height(10.dp))
            RoseButton(if (diary.saving) "Сохраняем…" else "Сохранить", Modifier.fillMaxWidth(),
                enabled = editable && shown != original, onClick = { commit(shown) })
            if (enabled && date <= today) {
                DiaryEditors(diary, date, shown, ::commit, onCancelDirect = onClose, remove = diary::changeQuick)
            }
        }
    }
    if (pending != null && !diary.saving) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Label("Не удалось сохранить отметку", 20, true) },
            confirmButton = {
                TextButton(enabled = date <= today, onClick = { diary.save(store, date, pending.entry) }) {
                    Label("Повторить", 15, true, Berry)
                }
            },
            dismissButton = { TextButton(onClick = { diary.cancelPending(); onClose() }) { Label("Отменить правку", 15) } }
        )
    }
}
