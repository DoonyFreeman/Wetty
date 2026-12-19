package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

private val symptoms = listOf("Сонливость", "Усталость", "Боль", "Вздутие", "Головная боль", "Тошнота")
private val moods = mapOf(
    "Радость" to R.drawable.wetty_mood_joy,
    "Спокойствие" to R.drawable.wetty_mood_calm,
    "Удивление" to R.drawable.wetty_mood_surprise,
    "Грусть" to R.drawable.wetty_mood_sad
)

@Composable
internal fun DiaryScreen(
    store: ProfileStore,
    date: LocalDate,
    today: LocalDate,
    cycleDay: Long?,
    initialCategory: DiaryCategory?,
    onSelectDate: (LocalDate) -> Unit,
    onLock: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    var entry by remember { mutableStateOf<DayEntry?>(null) }
    var expanded by remember { mutableStateOf(initialCategory) }
    var retryRead by remember { mutableIntStateOf(0) }
    var readFailed by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<DayEntry?>(null) }
    var saving by remember { mutableStateOf(false) }
    var entryEditor by remember { mutableStateOf<DiaryCategory?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val shown = pending ?: entry
    val enabled = entry != null && !saving && pending == null

    LaunchedEffect(retryRead) {
        readFailed = false
        try {
            entry = store.diary(date)
            initialCategory?.let { category ->
                // Keep the summary visible when the first two sections are opened.
                if (category.ordinal > 1) list.scrollToItem(category.ordinal + 1)
            }
        } catch (_: IOException) {
            readFailed = true
        }
    }

    fun save(next: DayEntry) {
        if (saving) return
        pending = next
        saving = true
        onLock(true)
        scope.launch {
            try {
                store.saveDiary(date, next)
                entry = next
                pending = null
                onLock(false)
            } catch (_: IOException) {
                // Keep this draft visible for retry.
            } finally {
                saving = false
            }
        }
    }

    fun close() {
        if (!saving && pending == null) onClose()
    }

    BackHandler { close() }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DiaryArrow("Назад", previous = true, enabled = !saving && pending == null, onClick = ::close)
            Box(Modifier.weight(1f).semantics { heading() }) { Label("Дневник", 27) }
            val status = when {
                saving -> "Сохраняем…"
                pending != null -> "Ошибка записи"
                entry != null -> "✓ Сохранено"
                else -> null
            }
            status?.let {
                Box(Modifier.background(Color(0xFFFAD1E3), Capsule).padding(horizontal = 9.dp, vertical = 5.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }) { Label(it, 13, true) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DiaryArrow("Предыдущий день", previous = true, enabled = enabled) {
                onSelectDate(date.minusDays(1))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.background(Color(0xFFFAD1E3), Capsule).padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Label(date.format(fullDate), 18, true)
                }
            }
            DiaryArrow("Следующий день", previous = false, enabled = enabled && date < today) {
                onSelectDate(date.plusDays(1))
            }
        }
        if (cycleDay != null) Label("$cycleDay-й день цикла", 15)
        pending?.takeUnless { saving }?.let { draft ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { save(draft) }) { Label("Повторить", 15, true, Berry) }
                TextButton(onClick = { pending = null; onLock(false) }) { Label("Отменить правку", 15) }
            }
        }

        when {
            readFailed -> {
                Label("Не удалось открыть записи за этот день.", 16)
                TextButton(onClick = { retryRead++ }) { Label("Повторить", 15, true, Berry) }
            }
            shown == null -> CircularProgressIndicator(Modifier.padding(16.dp))
            else -> LazyColumn(
                state = list,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp)
            ) {
                item { DiarySummary(shown) }
                items(DiaryCategory.entries, key = { it.name }) { category ->
                    DiarySection(category, expanded == category,
                        onToggle = { expanded = if (expanded == category) null else category }
                    ) {
                        when (category) {
                            DiaryCategory.Mood -> FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                moods.forEach { (name, image) ->
                                    val selected = name in shown[category]
                                    Column(
                                        Modifier.background(
                                            if (selected) Color(0xFFFFC1DB) else Color(0xFFFFE7F1), Capsule
                                        ).toggleable(selected, enabled = enabled, role = Role.Checkbox) {
                                            save(shown.toggle(category, name))
                                        }.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(painterResource(image), null, Modifier.size(39.dp))
                                        Label(name, 12, selected)
                                    }
                                }
                            }
                            DiaryCategory.Symptoms, DiaryCategory.Intimacy -> FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                val options = if (category == DiaryCategory.Symptoms) symptoms else listOf("Близость")
                                options.forEach { name ->
                                    val selected = name in shown[category]
                                    FilterChip(
                                        selected = selected, enabled = enabled,
                                        onClick = { save(shown.toggle(category, name)) },
                                        label = { Label(name, 14, selected, if (selected && enabled) Color.White else Plum) },
                                        shape = Capsule,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = Color(0xFFFCE4EE), selectedContainerColor = Berry
                                        )
                                    )
                                }
                            }
                            DiaryCategory.Medication, DiaryCategory.Metrics -> {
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
                                    TextButton(enabled = enabled, onClick = { entryEditor = category }) {
                                        Label("Добавить запись", 15, true, Berry)
                                    }
                                } else {
                                    Label("До 24 записей на день", 14)
                                }
                            }
                            DiaryCategory.Note -> {
                                shown[category].firstOrNull()?.let { Label(it, 16) }
                                TextButton(enabled = enabled, onClick = { entryEditor = category }) {
                                    Label(if (shown[category].isEmpty()) "Написать заметку" else "Изменить заметку",
                                        15, true, Berry)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val category = entryEditor
    if (category != null && shown != null) {
        DiaryTextEditor(category, shown[category].firstOrNull().orEmpty(), onClose = { entryEditor = null }) { value ->
            entryEditor = null
            val values = if (category == DiaryCategory.Note) listOfNotNull(value.ifBlank { null })
            else shown[category] + value
            save(shown.with(category, values))
        }
    }
}

@Composable
private fun DiarySummary(entry: DayEntry) {
    val badges = entry[DiaryCategory.Mood] + entry[DiaryCategory.Symptoms] +
        entry[DiaryCategory.Intimacy] + listOf(
            DiaryCategory.Medication, DiaryCategory.Metrics, DiaryCategory.Note
        ).filter { entry[it].isNotEmpty() }.map { it.title }
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp).glass().padding(16.dp)) {
            Label("Мои отметки", 21, true)
            Spacer(Modifier.height(6.dp))
            if (badges.isEmpty()) {
                Label("За этот день пока нет отметок", 15)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    badges.forEach { name ->
                        Box(Modifier.background(Color(0xFFF8BDD6), Capsule).padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Label(name, 14, true)
                        }
                    }
                }
            }
        }
        Image(
            painterResource(R.drawable.wetty_peek), null,
            Modifier.align(Alignment.TopEnd).padding(end = 16.dp).size(width = 64.dp, height = 48.dp)
        )
    }
}

@Composable
private fun DiarySection(
    category: DiaryCategory,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().glass()) {
        Row(
            Modifier.fillMaxWidth().toggleable(expanded, role = Role.Button, onValueChange = { onToggle() })
                .semantics { stateDescription = if (expanded) "Раскрыто" else "Свёрнуто" }
                .heightIn(min = 53.dp).padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(category.icon), null, Modifier.size(31.dp))
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) { Label(category.title, 19, true) }
            Icon(painterResource(R.drawable.ic_welcome_arrow), null, Modifier.size(16.dp)
                .graphicsLayer { rotationZ = if (expanded) -90f else 90f }, tint = Plum)
        }
        if (expanded) {
            HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Color.White)
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), content = content)
        }
    }
}

@Composable
private fun DiaryArrow(label: String, previous: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(painterResource(R.drawable.ic_welcome_arrow), label, Modifier.size(19.dp)
            .graphicsLayer { scaleX = if (previous) -1f else 1f },
            tint = Plum.copy(alpha = if (enabled) 1f else .38f))
    }
}

@Composable
private fun DiaryTextEditor(
    category: DiaryCategory,
    existing: String,
    onClose: () -> Unit,
    onSave: (String) -> Unit
) {
    val note = category == DiaryCategory.Note
    var value by remember { mutableStateOf(if (note) existing else "") }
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
                onValueChange = { if (it.length <= if (note) 1000 else 120) value = it },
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
