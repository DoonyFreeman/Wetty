package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate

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
    val read = rememberRead(store, date) { store.observeDiary(date) }
    val entry = read.data
    var expanded by rememberSaveable { mutableStateOf(initialCategory) }
    val pending = diary.pending?.takeIf { it.date == date }?.entry
    val written = diary.written?.takeIf { it.date == date }
    val saving = diary.saving
    val list = rememberLazyListState()
    val shown = pending ?: written?.entry ?: entry
    val ready = shown != null && !saving && pending == null && !read.failed
    val enabled = ready && date <= today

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
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DiaryArrow("Назад", previous = true, enabled = !saving && pending == null, onClick = ::close)
                Box(Modifier.semantics { heading() }) { Label("Дневник", 27) }
            }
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
            read.failed -> {
                Label("Не удалось открыть записи за этот день.", 16)
                TextButton(onClick = read::retry) { Label("Повторить", 15, true, Berry) }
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
                                onMark = { save(shown.toggleSimpleIntimacy()) },
                                onAdd = { diary.intimacyEditor = DiaryViewModel.IntimacyEditor(date, null, IntimacyEvent()) },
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
    if (date <= today && shown != null) DiaryEditors(diary, date, shown, ::save)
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
            Modifier.align(Alignment.TopEnd).padding(end = 10.dp).size(100.dp), colorFilter = wettyStillLight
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
