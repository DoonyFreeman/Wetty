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
    onConfigure: () -> Unit,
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
        pending != null && !diary.saving -> {
            Label("Не удалось сохранить отметку", 16, true)
            TextButton(enabled = enabled && date <= today, onClick = { diary.save(store, date, pending.entry) }) {
                Label("Повторить", 15, true, Berry)
            }
            TextButton(onClick = { diary.cancelPending(); onClose() }) { Label("Отменить правку", 15) }
        }
        read.failed || (draft == null && layout.failed) -> {
            Label("Не удалось открыть панель.", 16)
            TextButton(onClick = { read.retry(); layout.retry() }) { Label("Повторить", 15) }
        }
        original == null || (draft == null && layout.loading) -> CircularProgressIndicator()
        draft == null -> {
            TextButton(enabled = ready, onClick = onConfigure) { Label("Настроить", 15, true, Berry) }
            QuickTiles(layout.data?.visible.orEmpty(), editable) { item ->
                if (item.category == null) onMark()
                else diary.beginQuick(date, item.category, original)
            }
        }
        else -> {
            val result = draft.result()
            Column(Modifier.fillMaxWidth().background(Color.White.copy(.88f), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickDiaryFields(original, draft, editable, diary, layout.data ?: QuickLayout())
            }
            Spacer(Modifier.height(10.dp))
            RoseButton(if (diary.saving) "Сохраняем…" else "Сохранить", Modifier.fillMaxWidth(),
                enabled = editable && result != null && result != original, onClick = {
                    if (result != null && diary.pending == null && diary.written == null) diary.save(store, date, result)
                })
        }
    }
}
