package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.catch
import java.io.IOException
import java.time.LocalDate

private val moods = mapOf(
    "Радость" to Pair(R.drawable.wetty_mood_joy, R.drawable.wetty_mood_joy_static),
    "Спокойствие" to Pair(R.drawable.wetty_mood_calm, R.drawable.wetty_mood_calm_static),
    "Удивление" to Pair(R.drawable.wetty_mood_surprise, R.drawable.wetty_mood_surprise_static),
    "Грусть" to Pair(R.drawable.wetty_mood_sad, R.drawable.wetty_mood_sad_static)
)

@Composable
internal fun DiaryScreen(
    store: ProfileStore,
    diary: DiaryViewModel,
    date: LocalDate,
    today: LocalDate,
    cycleDay: Long?,
    initialCategory: DiaryCategory?,
    onSelectDate: (LocalDate) -> Unit,
    onClose: () -> Unit
) {
    var entry by remember { mutableStateOf<DayEntry?>(null) }
    var expanded by rememberSaveable { mutableStateOf(initialCategory) }
    var retryRead by remember { mutableIntStateOf(0) }
    var readFailed by remember { mutableStateOf(false) }
    val pending = diary.pending?.takeIf { it.date == date }?.entry
    val written = diary.written?.takeIf { it.date == date }
    val saving = diary.saving
    val list = rememberLazyListState()
    val shown = pending ?: written?.entry ?: entry
    val ready = shown != null && !saving && pending == null && !readFailed
    val enabled = ready && date <= today

    LaunchedEffect(retryRead) {
        readFailed = false
        store.observeDiary(date).catch {
            if (it !is IOException) throw it
            readFailed = true
        }.collect { entry = it }
    }
    LaunchedEffect(entry, written) {
        if (written != null && written.entry == entry) diary.acknowledge(written)
    }

    var initialScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(list, entry != null) {
        if (entry != null && !initialScroll) {
            initialCategory?.takeIf { it.ordinal >= DiaryCategory.Intimacy.ordinal }?.let { list.scrollToItem(it.ordinal + 1) }
            initialScroll = true
        }
    }

    fun save(next: DayEntry) = diary.save(store, date, next)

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
                shown?.isEmpty == false -> "✓ Сохранено"
                else -> null
            }
            status?.let {
                Box(Modifier.background(Color(0xFFFAD1E3), Capsule).padding(horizontal = 9.dp, vertical = 5.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }) { Label(it, 13, true) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DiaryArrow("Предыдущий день", previous = true, enabled = ready) {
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
        if (date > today) {
            Label("Дата на телефоне изменилась. Этот день пока доступен только для просмотра.", 15, true, Berry)
        }
        pending?.takeUnless { saving }?.let { draft ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = date <= today, onClick = { save(draft) }) { Label("Повторить", 15, true, Berry) }
                TextButton(onClick = diary::cancelPending) { Label("Отменить правку", 15) }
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
                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp)
            ) {
                item { DiarySummary(shown) }
                items(DiaryCategory.entries, key = { it.name }) { category ->
                    DiarySection(category, expanded == category,
                        onToggle = { expanded = if (expanded == category) null else category }
                    ) {
                        when (category) {
                            DiaryCategory.Mood -> DiaryMoodChoices(shown[category], enabled) { name ->
                                save(shown.withMood(name))
                            }
                            DiaryCategory.Symptoms -> SymptomSection(
                                shown.recordedSymptoms, enabled,
                                onToggle = { symptom ->
                                    val current = shown.recordedSymptoms[symptom]
                                    save(shown.withSymptom(symptom, if (current?.isPresent == true) null else SymptomMark.Present))
                                },
                                onDetails = { diary.symptomEditor = DiaryViewModel.SymptomEditor(date) }
                            )
                            DiaryCategory.Intimacy -> IntimacySection(
                                shown, enabled,
                                onMark = { save(shown.copy(intimacyEvents = shown.intimacyEvents + IntimacyEvent())) },
                                onEdit = { index ->
                                    val event = shown.recordedIntimacy[index]
                                    diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, index, event)
                                },
                                onLibido = { save(shown.copy(libido = it)) }
                            )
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
                }
            }
        }
    }

    // Keep an open draft in memory while its date is temporarily in the future.
    if (date > today) return
    val symptomEditor = diary.symptomEditor?.takeIf { it.date == date }
    if (symptomEditor != null && shown != null) {
        SymptomEditorDialog(
            editor = symptomEditor,
            onSelect = { symptom ->
                diary.symptomEditor = symptomEditor.copy(symptom = symptom, mark = shown.recordedSymptoms[symptom])
            },
            onMark = { diary.symptomEditor = symptomEditor.copy(mark = it) },
            onDismiss = { diary.symptomEditor = null },
            onSave = {
                val symptom = symptomEditor.symptom
                diary.symptomEditor = null
                if (symptom != null) save(shown.withSymptom(symptom, symptomEditor.mark))
            }
        )
    }

    val intimacyEditor = diary.intimacyEditor?.takeIf { it.date == date }
    if (intimacyEditor != null && shown != null) {
        IntimacyEditorDialog(
            event = intimacyEditor.event,
            onChange = { diary.intimacyEditor = intimacyEditor.copy(event = it) },
            onDismiss = { diary.intimacyEditor = null },
            onSave = {
                diary.intimacyEditor = null
                save(shown.editIntimacyEvent(intimacyEditor.index, intimacyEditor.event))
            },
            onRemove = {
                diary.intimacyEditor = null
                save(shown.editIntimacyEvent(intimacyEditor.index, null))
            }
        )
    }

    val dischargeEditor = diary.dischargeEditor?.takeIf { it.date == date }
    if (dischargeEditor != null && shown != null) {
        fun saveDischarge(record: Discharge) {
            diary.dischargeEditor = null
            save(shown.copy(discharge = record))
        }

        DischargeEditorDialog(
            draft = dischargeEditor.draft,
            onChange = { diary.dischargeEditor = dischargeEditor.copy(draft = it) },
            onDismiss = { diary.dischargeEditor = null },
            onSave = { saveDischarge(dischargeEditor.draft) },
            onRemove = if (shown.discharge.isEmpty) null else ({ saveDischarge(Discharge()) })
        )
    }

    val measurementEditor = diary.measurementEditor?.takeIf { it.date == date }
    if (measurementEditor != null && shown != null) {
        val kind = measurementEditor.kind
        fun saveMeasurement(value: Measurement?) {
            diary.measurementEditor = null
            save(shown.withMeasurement(kind, value))
        }

        MeasurementEditorDialog(
            kind = kind,
            input = measurementEditor.text,
            onChange = { diary.measurementEditor = measurementEditor.copy(text = it.take(120)) },
            onDismiss = { diary.measurementEditor = null },
            onSave = ::saveMeasurement,
            onRemove = if (kind in shown.measurements) ({ saveMeasurement(null) }) else null
        )
    }

    val editor = diary.editor?.takeIf { it.date == date }
    if (editor != null && shown != null) {
        val category = editor.category
        DiaryTextEditor(category, editor.text, onChange = { diary.editor = editor.copy(text = it) },
            onClose = { diary.editor = null }) { value ->
            diary.editor = null
            val values = if (category == DiaryCategory.Note) listOfNotNull(value.ifBlank { null })
            else shown[category] + value
            save(shown.with(category, values))
        }
    }
}

@Composable
internal fun DiaryMoodChoices(selected: List<String>, enabled: Boolean, onSelect: (String?) -> Unit) {
    var reaction by remember { mutableStateOf<String?>(null) }
    val current = selected.singleOrNull()
    if (selected.size > 1) {
        Label("Ранее отмечено: ${selected.distinct().joinToString()}. Новый выбор заменит эти отметки.", 14)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth / LocalDensity.current.fontScale < 304.dp
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            moods.entries.chunked(if (compact) 2 else 4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (name, artwork) ->
                        val active = current == name
                        Column(
                            Modifier.weight(if (!compact && name == "Спокойствие") 1.25f else 1f)
                                .clip(RoundedCornerShape(14.dp))
                                .selectable(active, enabled, role = Role.RadioButton) {
                                    if (!active) {
                                        reaction = name
                                        onSelect(name)
                                    }
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(56.dp).then(
                                    if (active) Modifier.background(Color.White.copy(.65f), Capsule).border(2.dp, Berry, Capsule)
                                    else Modifier
                                ), contentAlignment = Alignment.Center
                            ) {
                                WettyArtwork(artwork.first, artwork.second, Modifier.size(52.dp),
                                    active = active && reaction == name, onFinished = { reaction = null })
                            }
                            Label(name, 12, active, if (active) Berry else Plum)
                        }
                    }
                }
            }
        }
    }
    if (current != null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onSelect(null) }, enabled = enabled) {
                Label("Снять отметку", 14, true, Berry)
            }
        }
    }
}

@Composable
private fun DiarySummary(entry: DayEntry) {
    val badges = entry.summaryBadges + listOfNotNull(
        "Либидо".takeIf { entry.libido != null },
        "Отмечено отсутствие симптома".takeIf { SymptomMark.Absent in entry.recordedSymptoms.values }
    )
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 44.dp).roseFramedGlass().padding(14.dp)) {
            Box(Modifier.fillMaxWidth().padding(end = 82.dp).heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) {
                Label("Мои отметки", 21, true)
            }
            Spacer(Modifier.height(6.dp))
            if (badges.isEmpty()) {
                Label("За этот день пока нет отметок", 15)
            } else {
                DiaryBadges(badges)
            }
        }
        Image(
            painterResource(R.drawable.wetty_calendar_joy), null,
            Modifier.align(Alignment.TopEnd).padding(end = 10.dp).size(100.dp)
        )
    }
}

@Composable
internal fun DiaryBadges(badges: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        badges.forEach { name ->
            Box(Modifier.background(Color(0xFFF8BDD6), Capsule).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Label(name, 14, true)
            }
        }
    }
}

@Composable
private fun DiarySection(
    category: DiaryCategory,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalWettyPalette.current
    val first = category == DiaryCategory.entries.first()
    val last = category == DiaryCategory.entries.last()
    val shape = RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp, topEnd = if (first) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp, bottomEnd = if (last) 24.dp else 0.dp
    )
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
            lerp(Color.White, palette.glassTint, .24f), palette.glassTint.copy(alpha = .80f)
        )), shape).border(1.dp, Color.White.copy(alpha = .9f), shape)
    ) {
        Row(
            Modifier.fillMaxWidth().toggleable(expanded, role = Role.Button, onValueChange = { onToggle() })
                .semantics { stateDescription = if (expanded) "Раскрыто" else "Свёрнуто" }
                .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(category.icon), null, Modifier.size(31.dp))
            Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { Label(category.title, 18, true) }
            Icon(painterResource(R.drawable.ic_settings_chevron), null, Modifier.size(15.dp)
                .graphicsLayer { rotationZ = if (expanded) -90f else 90f }, tint = Plum)
        }
        if (expanded) {
            HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = Color.White)
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), content = content)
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
    value: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    onSave: (String) -> Unit
) {
    val note = category == DiaryCategory.Note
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
                onValueChange = { if (it.length <= if (note) 1000 else 120) onChange(it) },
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
