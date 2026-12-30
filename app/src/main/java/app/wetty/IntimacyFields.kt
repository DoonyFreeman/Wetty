package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun QuickIntimacy(original: DayEntry, day: DayEntry, enabled: Boolean, diary: DiaryViewModel) {
    val saved = original.recordedIntimacy
    val events = day.recordedIntimacy
    var index by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().background(Color.White.copy(.88f), RoundedCornerShape(20.dp))
        .padding(horizontal = 14.dp, vertical = 8.dp)) {
        if (events.size < saved.size) {
            Label("Запись ${index + 1} будет удалена", 16, true)
            TextButton(enabled = enabled, onClick = { diary.changeQuick(original) }) {
                Label("Вернуть запись", 15, true, Berry)
            }
            return@Column
        }
        val adding = index == saved.size
        if (saved.size > 1 || adding && saved.isNotEmpty()) {
            DiaryChoices(saved.indices.toList(), enabled && day == original, { it == index }, {
                "Запись ${it + 1}"
            }) { index = it }
            if (adding) Label("Новая запись", 16, true)
        }
        val event = events.getOrNull(index)
        key(index) {
            IntimacyFields(event, enabled, onChange = { diary.changeQuickEvent(index, it) },
                onUnmark = if (adding || original.canToggleIntimacy) ({
                    diary.changeQuickEvent(index, null)
                }) else null)
        }
        if (!adding) {
            FlowRow {
                if (saved.size < MAX_INTIMACY_EVENTS_PER_DAY) {
                    val canAdd = enabled && day == original
                    TextButton(enabled = canAdd, onClick = { index = saved.size }) {
                        Label("+ Ещё случай", 14, true, if (canAdd) Berry else Plum.copy(alpha = .5f))
                    }
                }
                if (!original.canToggleIntimacy) {
                    TextButton(enabled = enabled, onClick = { diary.changeQuickEvent(index, null) }) {
                        Label("Удалить запись", 14, color = Berry)
                    }
                }
            }
        }
    }
}

@Composable
internal fun IntimacyFields(
    event: IntimacyEvent?,
    enabled: Boolean,
    onChange: (IntimacyEvent) -> Unit,
    onUnmark: (() -> Unit)? = null
) {
    val current = event ?: IntimacyEvent()
    var explicitMark by rememberSaveable { mutableStateOf(event != null) }
    fun update(next: IntimacyEvent) {
        if (!explicitMark && next == IntimacyEvent() && onUnmark != null) onUnmark()
        else onChange(next)
    }
    var methods by rememberSaveable { mutableStateOf(false) }
    var comment by rememberSaveable { mutableStateOf(false) }
    DiaryChoices(CondomUse.entries, enabled, { it == event?.condom }, {
        if (it == CondomUse.Unknown) "Не уточнять" else it.label
    }) {
        if (it == CondomUse.Unknown && event == IntimacyEvent() && onUnmark != null) {
            explicitMark = false
            onUnmark()
        } else {
            explicitMark = true
            onChange(current.copy(condom = it))
        }
    }
    val selected = current.contraception
    Disclosure("Другие методы контрацепции", enabled, methods, { methods = !methods })
    if (methods) {
        DiaryChoices(Contraception.entries, enabled, { it in selected }, { it.label }) {
            update(current.toggle(it))
        }
    } else if (selected.isNotEmpty()) {
        Label(selected.joinToString { it.label }, 14)
    }
    Disclosure(if (comment || current.comment.isEmpty()) "Личный комментарий" else "Изменить комментарий",
        enabled, comment, { comment = !comment })
    if (comment) {
        OutlinedTextField(
            value = current.comment,
            onValueChange = { if (it.length <= MAX_INTIMACY_COMMENT) update(current.copy(comment = it)) },
            modifier = Modifier.fillMaxWidth(), enabled = enabled,
            label = { Label("Только для тебя", 14) },
            supportingText = { Label("${current.comment.length} / $MAX_INTIMACY_COMMENT", 12) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            minLines = 2, maxLines = 5, shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun Disclosure(title: String, enabled: Boolean, expanded: Boolean, toggle: () -> Unit) {
    HorizontalDivider(color = Plum.copy(alpha = .10f))
    Row(Modifier.fillMaxWidth().toggleable(expanded, enabled, Role.Button) { toggle() }
        .semantics { stateDescription = if (expanded) "Раскрыто" else "Свёрнуто" }
        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Label(title, 15, true, Berry) }
        Icon(painterResource(R.drawable.ic_settings_chevron), null,
            Modifier.size(16.dp).graphicsLayer { rotationZ = if (expanded) -90f else 90f }, tint = Berry)
    }
}
