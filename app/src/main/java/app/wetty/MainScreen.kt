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
    diary: DiaryViewModel,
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
    val diaryLocked = diary.saving || diary.pending != null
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

    fun closeDiary() {
        diary.editor = null
        diary.intimacyEditor = null
        diary.symptomEditor = null
        diary.written?.let(diary::acknowledge)
        diaryEpoch = null
    }

    fun openCalendar(date: LocalDate) {
        calendarPreviewEpoch = date.takeIf { it > today }?.toEpochDay()
        if (date <= today) selectDate(date)
        tabState.removeState(MainTab.Calendar.name)
        tab = MainTab.Calendar
    }

    LaunchedEffect(openReminderDiary, saving, diaryLocked, diaryDate, editorEpoch, addingPeriod) {
        if (!openReminderDiary || saving || diaryLocked || diaryDate != null || editorEpoch != null || addingPeriod) {
            return@LaunchedEffect
        }
        settings = null
        tab = MainTab.Today
        selectDate(today)
        openDiary(category = null, date = today)
        onReminderOpened()
    }

    fun backFromSettings() {
        settings = if (settings == SettingsPage.Groups) null else SettingsPage.Groups
    }

    BackHandler(enabled = diaryDate == null && (diaryLocked || !saving && (adding || settings != null || tab != MainTab.Today))) {
        when {
            diaryLocked -> Unit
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
                                store, diary, profile, today, selected, forecast, saving || adding || diaryLocked,
                                canBlink = !adding && editorEpoch == null,
                                onSelectDate = ::selectDate,
                                onOpenCalendar = ::openCalendar,
                                onMark = ::editPeriod, onOpenDiary = { openDiary(null, it) }, onSettings = { settings = SettingsPage.Groups }
                            )
                            MainTab.Calendar -> CalendarScreen(
                                store, profile, today, selected, forecast, enabled = !saving && !adding,
                                initialPreview = calendarPreviewEpoch?.let(LocalDate::ofEpochDay),
                                onSelectDate = ::selectDate, onEditPeriod = ::editPeriod,
                                onOpenDiary = { openDiary(null, it) },
                                onPreviewingFuture = { previewingFuture = it }
                            )
                            MainTab.Analytics -> AnalyticsScreen(
                                store, profile.periods, today, saving || adding, edit = ::editPeriod,
                                add = { addingPeriod = true; editorEpoch = today.toEpochDay() },
                                export = onReport,
                                openDiary = { date -> openDiary(DiaryCategory.Symptoms, date) }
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
                closeDiary()
                adding = false
                settings = null
                tab = it
            },
            onAdd = {
                diaryDate?.let(::selectDate)
                closeDiary()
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
