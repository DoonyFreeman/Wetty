package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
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
    onPeriodChange: (Period?, Period?, () -> Unit, () -> Unit) -> Unit,
    onSaveName: (String, () -> Unit) -> Unit,
    onPreferences: (WettyPreferences) -> Unit,
    onDelete: () -> Unit,
    onTransfer: () -> Unit,
    onReport: (AnalyticsRange) -> Unit,
    onImportFlo: () -> Unit,
    openReminderDiary: Boolean,
    onReminderOpened: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Today) }
    val tabState = rememberSaveableStateHolder()
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var calendarPreviewEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var previewingFuture by remember { mutableStateOf(false) }
    var diaryEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var diaryCategory by rememberSaveable { mutableStateOf<DiaryCategory?>(null) }
    var diaryLocked by remember { mutableStateOf(false) }
    val diaryDate = diaryEpoch?.let(LocalDate::ofEpochDay)
    var editorEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingPeriod by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val selected = selectedEpoch?.let(LocalDate::ofEpochDay)?.coerceAtMost(today) ?: today
    val lastStart = profile.lastStart
    val forecastEnabled = profile.preferences.calendarForecast
    val forecast = remember(profile.periods, forecastEnabled, today) {
        if (forecastEnabled) profile.periods.calendarForecast(today) else null
    }

    fun editPeriod(date: LocalDate) {
        addingPeriod = false
        editorEpoch = date.toEpochDay()
    }

    fun selectDate(date: LocalDate) {
        selectedEpoch = if (date == today) null else date.toEpochDay()
    }

    fun openDiary(category: DiaryCategory?, date: LocalDate = selected) {
        adding = false
        diaryCategory = category
        diaryEpoch = date.toEpochDay()
    }

    LaunchedEffect(openReminderDiary, saving, diaryDate, editorEpoch, addingPeriod) {
        if (!openReminderDiary || saving || diaryDate != null || editorEpoch != null || addingPeriod) return@LaunchedEffect
        settings = null
        tab = MainTab.Today
        selectDate(today)
        openDiary(category = null, date = today)
        onReminderOpened()
    }

    fun backFromSettings() {
        settings = if (settings == SettingsPage.Groups) null else SettingsPage.Groups
    }

    BackHandler(enabled = !saving && diaryDate == null && (adding || settings != null || tab != MainTab.Today)) {
        when {
            adding -> adding = false
            settings != null -> backFromSettings()
            else -> tab = MainTab.Today
        }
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
                    val settingsPage = settings
                    if (settingsPage != null) {
                        tabState.SaveableStateProvider(settingsPage) {
                            SettingsScreen(
                                settingsPage, profile, enabled = !saving && !adding,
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
                                profile, today, selected, forecast, saving,
                                canBlink = !adding && editorEpoch == null,
                                onSelectDate = ::selectDate,
                                onOpenForecast = { date ->
                                    calendarPreviewEpoch = date.takeIf { it > today }?.toEpochDay()
                                    if (date <= today) selectDate(date)
                                    tabState.removeState(MainTab.Calendar.name)
                                    tab = MainTab.Calendar
                                },
                                onMark = ::editPeriod, onSettings = { settings = SettingsPage.Groups }
                            )
                            MainTab.Calendar -> CalendarScreen(
                                store, profile, today, selected, forecast, enabled = !saving && !adding,
                                initialPreview = calendarPreviewEpoch?.let(LocalDate::ofEpochDay),
                                onSelectDate = ::selectDate, onEditPeriod = ::editPeriod,
                                onOpenDiary = { openDiary(null) },
                                onPreviewingFuture = { previewingFuture = it }
                            )
                            MainTab.Analytics -> AnalyticsScreen(
                                profile.periods, today, saving, edit = ::editPeriod,
                                add = { addingPeriod = true; editorEpoch = today.toEpochDay() },
                                export = onReport
                            )
                            MainTab.ForYou -> ForYouScreen(store, profile.periods, today, adding) { date ->
                                openDiary(DiaryCategory.Symptoms, date)
                            }
                        }
                    }
                }

                QuickAddOverlay(
                    adding, selected, !saving, onClose = { adding = false },
                    onMark = {
                        adding = false
                        editPeriod(selected)
                    },
                    onCategory = { openDiary(it) }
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
            addEnabled = adding || !previewingFuture,
            onSelect = {
                diaryEpoch = null
                adding = false
                settings = null
                tab = it
            },
            onAdd = {
                diaryEpoch = null
                adding = !adding
            }
        )
    }

    editorEpoch?.let { epoch ->
        val date = LocalDate.ofEpochDay(epoch)
        key(epoch) {
            PeriodEditor(
                date, addingPeriod, profile.periods, today, saving,
                onClose = { editorEpoch = null },
                onSave = onPeriodChange
            )
        }
    }
}
