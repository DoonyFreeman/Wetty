package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun MainScreen(
    store: ProfileStore,
    profile: Profile,
    today: LocalDate,
    saving: Boolean,
    error: Boolean,
    onMark: (LocalDate) -> Unit,
    onEdit: () -> Unit,
    onEditDate: () -> Unit,
    onDelete: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Today) }
    val tabState = rememberSaveableStateHolder()
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var diaryEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var diaryCategory by rememberSaveable { mutableStateOf<DiaryCategory?>(null) }
    var diaryLocked by remember { mutableStateOf(false) }
    val diaryDate = diaryEpoch?.let(LocalDate::ofEpochDay)
    var confirmDate by remember { mutableStateOf<LocalDate?>(null) }
    val selected = selectedEpoch?.let(LocalDate::ofEpochDay)?.coerceAtMost(today) ?: today
    val lastStart = profile.lastStart

    fun selectDate(date: LocalDate) {
        selectedEpoch = if (date == today) null else date.toEpochDay()
    }

    fun openDiary(category: DiaryCategory?) {
        adding = false
        diaryCategory = category
        diaryEpoch = selected.toEpochDay()
    }

    BackHandler(enabled = !saving && diaryDate == null && (adding || tab != MainTab.Today)) {
        if (adding) adding = false else tab = MainTab.Today
    }

    Column(
        Modifier.widthIn(max = 520.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (diaryDate != null) {
                key(diaryDate) {
                    DiaryScreen(
                        store, diaryDate, today, profile.dayOn(diaryDate), diaryCategory,
                        onSelectDate = {
                            selectDate(it)
                            diaryEpoch = it.toEpochDay()
                        },
                        onLock = { diaryLocked = it },
                        onClose = { diaryEpoch = null }
                    )
                }
            } else {
                Box(
                    Modifier.fillMaxSize().then(
                        if (adding) Modifier.blur(2.dp).clearAndSetSemantics { hideFromAccessibility() } else Modifier
                    )
                ) {
                    tabState.SaveableStateProvider(tab.name) {
                        when (tab) {
                            MainTab.Today -> Today(
                                profile, today, selected, saving,
                                onSelectDate = ::selectDate,
                                onMark = { confirmDate = it },
                                onEdit = onEdit, onEditDate = onEditDate, onDelete = onDelete
                            )
                            MainTab.Calendar -> MainTabPage(tab.label) {
                                DateGrid(today, selected, enabled = !saving, modifier = Modifier.fillMaxWidth(), select = ::selectDate)
                                Column(
                                    Modifier.fillMaxWidth().padding(top = 16.dp).glass().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Label(selected.format(fullDate), 21, true)
                                    Spacer(Modifier.height(6.dp))
                                    val day = profile.dayOn(selected)
                                    Label(when {
                                        selected == lastStart -> "Начало месячных"
                                        day != null -> "День цикла · " + day
                                        lastStart != null -> "До отмеченного начала"
                                        else -> "Дата начала не указана"
                                    }, 16)
                                    TextButton(onClick = { openDiary(null) }, enabled = !saving) {
                                        Label("Открыть дневник", 15, true, Berry)
                                    }
                                }
                            }
                            MainTab.Analytics -> MainTabPage(tab.label) {
                                Column(
                                    Modifier.fillMaxWidth().glass().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Label("История цикла", 21, true)
                                    Spacer(Modifier.height(8.dp))
                                    if (lastStart != null) Label(lastStart.format(fullDate), 26, true, Berry)
                                    Label(
                                        if (lastStart == null) "Добавь дату начала месячных через +."
                                        else "Последнее начало месячных",
                                        16
                                    )
                                }
                            }
                            MainTab.ForYou -> MainTabPage(tab.label) {
                                Column(
                                    Modifier.fillMaxWidth().glass().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(painterResource(R.drawable.wetty_reading), null, Modifier.size(145.dp))
                                    Label("Как вести дневник цикла", 22, true)
                                    Spacer(Modifier.height(8.dp))
                                    Label("Когда начнутся месячные, выбери дату и нажми +. Последнюю отметку можно посмотреть на главной или в календаре.", 17)
                                }
                            }
                        }
                    }
                }

                QuickAddOverlay(
                    adding, selected, !saving, onClose = { adding = false },
                    onMark = {
                        adding = false
                        if (selected == lastStart) onEditDate() else confirmDate = selected
                    },
                    onCategory = ::openDiary
                )
            }
        }
        if (error) {
            Box(Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Label("Не удалось сохранить данные. Попробуй ещё раз.", 15, true)
            }
        }
        RoseBottomBar(
            selected = tab, adding = adding, enabled = !saving && !diaryLocked,
            onSelect = {
                diaryEpoch = null
                adding = false
                tab = it
            },
            onAdd = {
                diaryEpoch = null
                adding = !adding
            }
        )
    }

    confirmDate?.let { date ->
        AlertDialog(
            onDismissRequest = { confirmDate = null },
            title = { Label("Отметить начало месячных?", 22, true) },
            text = {
                Column {
                    Label(date.format(fullDate), 18, true)
                    if (lastStart != null) {
                        Spacer(Modifier.height(8.dp))
                        Label("В профиле будет сохранена новая дата вместо " + lastStart.format(fullDate) + ".", 15)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmDate = null; onMark(date) }) { Label("Сохранить", 16, true) }
            },
            dismissButton = { TextButton(onClick = { confirmDate = null }) { Label("Отмена", 16) } }
        )
    }
}

@Composable
private fun MainTabPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.align(Alignment.Start).padding(bottom = 16.dp).semantics { heading() }) {
            Label(title, 30)
        }
        content()
    }
}
