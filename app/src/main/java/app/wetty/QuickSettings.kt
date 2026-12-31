package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun QuickSettingsButton(store: ProfileStore, enabled: Boolean, label: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(enabled = enabled, onClick = { open = true }) { Label(label, 15, true, Berry) }
    if (open) QuickSettingsEditor(store, enabled) { open = false }
}

@Composable
internal fun QuickSettingsEditor(store: ProfileStore, enabled: Boolean, panel: DiaryViewModel? = null, close: () -> Unit) {
    val read = rememberRead(store) { store.quickLayout }
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val layout = draft?.let(QuickLayout::decode) ?: read.data
    var showFavorites by rememberSaveable { mutableStateOf(false) }
    var dialogSaving by remember { mutableStateOf(false) }
    var dialogFailed by remember { mutableStateOf(false) }
    val saving = panel?.saving ?: dialogSaving
    val failed = panel?.layoutFailed ?: dialogFailed
    val scope = rememberCoroutineScope()
    fun save() {
        if (layout == null || saving) return
        if (panel != null) return panel.saveQuickLayout(store, layout)
        dialogSaving = true
        scope.launch {
            try {
                store.saveQuickLayout(layout)
                close()
            } catch (_: IOException) {
                dialogFailed = true
            } finally {
                dialogSaving = false
            }
        }
    }
    val fields: @Composable () -> Unit = {
        Label("Выбери хотя бы один раздел. Скрытые записи останутся в дневнике.", 15)
        if (read.failed) {
            Label("Не удалось загрузить настройки.", 15)
            TextButton(onClick = read::retry) { Label("Повторить", 15) }
        } else if (layout == null) CircularProgressIndicator()
        layout?.order?.forEachIndexed { index, item ->
            key(item) {
                val checked = item !in layout.hidden
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).heightIn(min = 48.dp)
                            .toggleable(checked, enabled = enabled && !saving && (!checked || layout.visible.size > 1),
                                role = Role.Checkbox) { draft = layout.toggle(item).encode() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked, onCheckedChange = null)
                        Spacer(Modifier.width(6.dp))
                        Label(item.title, 15, checked)
                    }
                    for (offset in listOf(-1, 1)) {
                        val up = offset < 0
                        IconButton(
                            enabled = enabled && !saving && index + offset in layout.order.indices,
                            onClick = { draft = layout.move(item, offset).encode() }
                        ) {
                            Icon(painterResource(R.drawable.ic_welcome_arrow),
                                "${item.title} — " + if (up) "выше" else "ниже",
                                Modifier.size(18.dp).graphicsLayer { rotationZ = if (up) -90f else 90f })
                        }
                    }
                }
            }
        }
        if (layout != null && QuickItem.Symptoms in layout.visible) {
            Disclosure("Избранные симптомы · ${layout.favorites.size}", enabled && !saving, showFavorites) {
                showFavorites = !showFavorites
            }
            if (showFavorites) {
                Label("Выбери симптомы в нужном порядке. Если ничего не выбрать, будут видны все.", 14)
                DiaryChoices(DiarySymptom.entries, enabled && !saving, { it in layout.favorites }, {
                    val position = layout.favorites.indexOf(it)
                    if (position < 0) it.title else "${position + 1} · ${it.title}"
                }) { draft = layout.pin(it).encode() }
            }
        }
        TextButton(enabled = enabled && !saving, onClick = { draft = QuickLayout().encode() }) {
            Label("Вернуть исходный вид", 15, true, Berry)
        }
        if (failed) Label("Не удалось сохранить. Попробуй ещё раз.", 15, true, Berry)
    }
    val canSave = enabled && layout != null && !saving
    if (panel != null) {
        Column(Modifier.fillMaxWidth().roseResize()) { fields() }
        RoseButton("Сохранить", Modifier.fillMaxWidth(), enabled = canSave, onClick = ::save)
        TextButton(enabled = enabled && !saving, onClick = close) { Label("Отмена", 16) }
    } else {
        AlertDialog(
            onDismissRequest = { if (!saving) close() },
            title = { Label("Панель «+»", 23, true) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()).roseResize()) { fields() } },
            confirmButton = {
                TextButton(enabled = canSave, onClick = ::save) { Label("Сохранить", 16, true, Berry) }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = close) { Label("Отмена", 16) } }
        )
    }
}
