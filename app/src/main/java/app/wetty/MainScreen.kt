package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    diary: DiaryViewModel,
    updates: UpdateViewModel,
    onPeriodChange: (Period?, Period?, () -> Unit, () -> Unit) -> Unit,
    onSaveName: (String, () -> Unit) -> Unit,
    onPreferences: (WettyPreferences) -> Unit,
    onDelete: () -> Unit,
    onTransfer: () -> Unit,
    onReport: (AnalyticsRange) -> Unit,
    onImportFlo: () -> Unit,
    modalOpen: Boolean,
    openCycle: CycleReminder?,
    openReminderDiary: Boolean,
    onReminderOpened: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Today) }
    val tabState = rememberSaveableStateHolder()
    var dates by rememberSaveable { mutableStateOf(MainDates()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var quickCategory by rememberSaveable { mutableStateOf<DiaryCategory?>(null) }
    var quickDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var previewingFuture by remember { mutableStateOf(false) }
    var diaryEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var diaryCategory by rememberSaveable { mutableStateOf<DiaryCategory?>(null) }
    val diaryLocked = diary.saving || diary.pending != null
    val diaryDate = diaryEpoch?.let(LocalDate::ofEpochDay)
    var editor by rememberSaveable { mutableStateOf<PeriodRoute?>(null) }
    var settings by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { updates.check() }
    var notice by rememberSaveable { mutableStateOf<CycleReminder?>(null) }
    if (notice == null && openCycle == null && settings == null && diaryDate == null && !modalOpen && !adding && editor == null && !openReminderDiary) {
        UpdatePrompt(updates)
    }
    val selected = dates.selected(today)
    val lastStart = profile.lastStart
    val forecastEnabled = profile.preferences.calendarForecast
    val forecast = remember(profile.periods, forecastEnabled, today) {
        if (forecastEnabled) profile.periods.calendarForecast(today) else null
    }

    fun editPeriod(date: LocalDate) {
        editor = PeriodRoute(profile.periods.periodEditorDate(date), adding = false)
    }

    fun selectDate(date: LocalDate) {
        dates = dates.select(date, today)
    }

    fun openDiary(category: DiaryCategory?, date: LocalDate = selected) {
        adding = false
        diaryCategory = category
        diaryEpoch = date.toEpochDay()
    }

    fun closeDiary() {
        diary.dismissEditors()
        diary.written?.let(diary::acknowledge)
        diaryEpoch = null
    }

    fun openCalendar(date: LocalDate) {
        dates = dates.openCalendar(date, today)
        tabState.removeState(MainTab.Calendar.name)
        tab = MainTab.Calendar
    }

    LaunchedEffect(openReminderDiary, openCycle, saving, diaryLocked, diaryDate, editor, adding) {
        if ((!openReminderDiary && openCycle == null) || saving || diaryLocked || diaryDate != null || editor != null || adding) {
            return@LaunchedEffect
        }
        settings = null
        tab = MainTab.Today
        selectDate(today)
        adding = false
        if (openReminderDiary) openDiary(category = null, date = today)
        else if (openCycle != null && openCycle in profile.preferences.cycleReminders &&
            (openCycle.recurring || cycleReminderDates(profile)[openCycle] == today)
        ) {
            notice = openCycle
        }
        onReminderOpened()
    }

    fun backFromSettings() {
        settings = if (settings == SettingsPage.Groups) null else SettingsPage.Groups
    }

    BackHandler(enabled = diaryDate == null && (diaryLocked || !saving && (adding || settings != null || tab != MainTab.Today))) {
        when {
            diaryLocked -> Unit
            adding && quickCategory != null -> quickCategory = null
            adding -> adding = false
            settings != null -> backFromSettings()
            else -> tab = MainTab.Today
        }
    }

    Column(
        Modifier.widthIn(max = 520.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().screenEntrance(ScreenPosition(tab, settings, diaryDate != null))) {
            if (diaryDate != null) {
                key(diaryDate) {
                    DiaryScreen(
                        store, diary, diaryDate, today, profile.dayOn(diaryDate), diaryCategory,
                        onSelectDate = {
                            diary.written?.let(diary::acknowledge)
                            selectDate(it)
                            diaryEpoch = it.toEpochDay()
                        },
                        onClose = ::closeDiary
                    )
                }
            } else {
                val quickDate = LocalDate.ofEpochDay(quickDay)
                QuickAddHost(
                    adding, quickDate, today, store, diary, !saving,
                    category = quickCategory, onCategory = { quickCategory = it },
                    periodRecorded = adding && profile.periods.cycleDate(quickDate, null).recorded != null,
                    backgroundBlocked = modalOpen || editor != null,
                    onClose = { if (!diary.saving && diary.pending == null) adding = false },
                    onMark = {
                        adding = false
                        editPeriod(LocalDate.ofEpochDay(quickDay))
                    }
                ) {
                    val settingsPage = settings
                    if (settingsPage != null) {
                        tabState.SaveableStateProvider(settingsPage) {
                            SettingsScreen(
                                settingsPage, store, updates, profile, enabled = !saving && !adding,
                                back = ::backFromSettings,
                                open = {
                                    if (it == SettingsPage.Name) tabState.removeState(it)
                                    settings = it
                                },
                                saveName = { name -> onSaveName(name) { settings = SettingsPage.Groups } },
                                setPreferences = onPreferences,
                                editPeriod = { editPeriod(lastStart ?: today) },
                                openHistory = { settings = null; tab = MainTab.Analytics },
                                deleteProfile = onDelete,
                                transfer = onTransfer,
                                importFlo = onImportFlo
                            )
                        }
                    } else tabState.SaveableStateProvider(tab.name) {
                        when (tab) {
                            MainTab.Today -> Today(
                                store, diary, profile, today, selected, forecast, saving || adding || diaryLocked,
                                onSelectDate = ::selectDate,
                                onOpenCalendar = ::openCalendar,
                                onChooseEnd = { start, end ->
                                    editor = PeriodRoute(start, adding = false, chooseEnd = true, suggestedEnd = end)
                                },
                                onDeferEnd = { start, after ->
                                    onPreferences(profile.preferences.copy(endCheckStart = start, endCheckAfter = after))
                                },
                                onMark = ::editPeriod, onOpenDiary = { openDiary(null, it) }, onSettings = { settings = SettingsPage.Groups }
                            )
                            MainTab.Calendar -> CalendarScreen(
                                store, profile, today, selected, forecast, enabled = !saving && !adding,
                                initialPreview = dates.calendarPreview,
                                onSelectDate = ::selectDate, onEditPeriod = ::editPeriod,
                                onOpenDiary = { openDiary(null, it) },
                                onPreviewingFuture = { previewingFuture = it }
                            )
                            MainTab.Analytics -> AnalyticsScreen(
                                store, profile.periods, today, saving || adding, edit = ::editPeriod,
                                add = { editor = PeriodRoute(today, adding = true) },
                                export = onReport,
                                openDiary = { date -> openDiary(DiaryCategory.Symptoms, date) }
                            )
                            MainTab.ForYou -> ForYouScreen(store, profile.periods, today, adding) { date ->
                                openDiary(DiaryCategory.Symptoms, date)
                            }
                        }
                    }
                }
            }
        }
        if (error) {
            Box(Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Label("Не удалось сохранить данные. Попробуй ещё раз.", 15, true)
            }
        }
        RoseBottomBar(
            selected = tab, adding = adding, enabled = !saving && !diaryLocked,
            addEnabled = adding || !previewingFuture,
            onSelect = {
                closeDiary()
                adding = false
                settings = null
                tab = it
            },
            onAdd = {
                if (!adding) {
                    quickCategory = null
                    quickDay = (diaryDate ?: selected).toEpochDay()
                }
                diaryDate?.let(::selectDate)
                closeDiary()
                adding = !adding
            }
        )
    }

    notice?.let { kind ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { notice = null },
            title = { Label("Напоминание Ветти", 20, true) },
            text = { EditorialText(kind.message, 16) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    notice = null
                    when (kind) {
                        CycleReminder.Summary -> tab = MainTab.Analytics
                        CycleReminder.Backup -> settings = SettingsPage.Transfer
                        CycleReminder.Medication -> openDiary(DiaryCategory.Medication, today)
                        else -> Unit
                    }
                }) { Label(when (kind) {
                    CycleReminder.Summary -> "К аналитике"
                    CycleReminder.Backup -> "К переносу данных"
                    CycleReminder.Medication -> "В дневник"
                    else -> "Понятно"
                }, 16, true, Berry) }
            }
        )
    }
    editor?.let { route ->
        key(route) {
            PeriodEditor(
                route.date, route.adding, profile.periods, today, saving,
                chooseEnd = route.chooseEnd, suggestedEnd = route.suggestedEnd,
                onClose = { editor = null },
                onSave = onPeriodChange
            )
        }
    }
}
