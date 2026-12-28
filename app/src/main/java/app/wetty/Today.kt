package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.catch
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val locale = Locale.forLanguageTag("ru")
private val todayMonth = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
private val todayWeekday = DateTimeFormatter.ofPattern("EE", locale)
private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", locale)

@Composable
internal fun Today(
    store: ProfileStore,
    diary: DiaryViewModel,
    profile: Profile,
    today: LocalDate,
    selected: LocalDate,
    forecast: CalendarForecast?,
    saving: Boolean,
    canBlink: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onOpenCalendar: (LocalDate) -> Unit,
    onMark: (LocalDate) -> Unit,
    onOpenDiary: (LocalDate) -> Unit,
    onSettings: () -> Unit
) {
    val viewport = remember { LayoutBoundsHolder() }
    var showCycleDetails by rememberSaveable { mutableStateOf(false) }
    var reaction by remember { mutableStateOf<Int?>(null) }
    var previousPeriods by remember { mutableStateOf(profile.periods) }
    LaunchedEffect(profile.periods) {
        if (previousPeriods != profile.periods) reaction = R.drawable.wetty_save
        previousPeriods = profile.periods
    }
    val lastStart = profile.lastStart
    val starts = remember(profile.periods) { profile.periods.mapTo(mutableSetOf()) { it.start } }
    val cycleDate = profile.periods.cycleDate(selected, forecast)
    val recordedPeriod = cycleDate.recorded
    val window = remember(profile.periods, selected, today, forecast) {
        profile.periods.cycleDialWindow(selected, today, forecast)
    }
    val cycleDay = profile.dayOn(selected)
    val expectedStart = forecast?.period?.start
        ?.takeIf { selected == today && recordedPeriod == null && it > today }

    Column(
        Modifier.widthIn(max = 520.dp).fillMaxSize().layoutBounds(viewport).verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).semantics { heading() }) {
                Label(profile.name?.let { "Привет, $it!" } ?: "Привет!", 30)
            }
            IconButton(onClick = onSettings, enabled = !saving) {
                Icon(painterResource(R.drawable.ic_settings), "Настройки", tint = Plum,
                    modifier = Modifier.size(26.dp))
            }
        }

        TextButton(
            onClick = { onOpenCalendar(selected) },
            enabled = !saving,
            modifier = Modifier.semantics { contentDescription = "Открыть календарь" },
            contentPadding = PaddingValues(0.dp)
        ) {
            Row(
                Modifier.background(LocalWettyPalette.current.glassTint, Capsule)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Label(selected.format(todayMonth).replaceFirstChar { it.uppercase() }, 17, true)
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(R.drawable.ic_settings_chevron), null, Modifier.size(14.dp).rotate(90f), tint = Plum)
            }
        }
        TodayWeek(today, selected, starts, enabled = !saving, onSelect = onSelectDate)
        if (selected != today) {
            TextButton(onClick = { onSelectDate(today) }, enabled = !saving) { Label("Сегодня", 15, true, Berry) }
        }

        Spacer(Modifier.height(4.dp))
        TodayCycleDial(
            window, profile.periods, forecast, today, selected,
            day = recordedPeriod?.let { ChronoUnit.DAYS.between(it.start, selected) + 1 } ?: cycleDay,
            periodDay = recordedPeriod != null,
            status = cycleDate.title(selected),
            countdown = expectedStart?.let { ChronoUnit.DAYS.between(today, it) },
            viewport = viewport,
            reaction = reaction,
            onReactionEnd = { reaction = null },
            canBlink = canBlink && !showCycleDetails && profile.preferences.animateWetty,
            enabled = !saving,
            onSelectDate = { date ->
                if (date <= today) onSelectDate(date)
                else if (forecast?.estimateOn(date) != null) onOpenCalendar(date)
            },
            onOpenCalendar = onOpenCalendar,
            onDetails = { showCycleDetails = true }
        )
        TextButton(
            onClick = { showCycleDetails = true }, enabled = !saving,
            modifier = Modifier.clearAndSetSemantics { hideFromAccessibility() },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label(selected.format(fullDate), 17, true)
                    Icon(painterResource(R.drawable.ic_settings_chevron), null,
                        Modifier.size(14.dp), tint = Berry)
                }
                if (cycleDay != null && (recordedPeriod != null || expectedStart != null)) {
                    Label(listOfNotNull("$cycleDay-й день цикла", cycleDate.title(selected)).joinToString(" · "), 15)
                } else {
                    cycleDate.title(selected)?.let { Label(it, 15, color = Berry) }
                }
            }
        }
        RoseButton(
            if (recordedPeriod != null) "Изменить даты месячных" else "Отметить месячные",
            Modifier.fillMaxWidth(.94f),
            enabled = !saving
        ) {
            onMark(recordedPeriod?.start ?: selected)
        }
        key(selected) {
            TodayMood(store, diary, selected, enabled = !saving, isToday = selected == today,
                onMore = { onOpenDiary(selected) }) {
                reaction = R.drawable.wetty_hop_joy
            }
        }
        if (selected == today && profile.preferences.calendarForecast) {
            TodayForecastCard(forecast, today, enabled = !saving, onOpenForecast = onOpenCalendar)
        }
        if (selected == today && lastStart != null) {
            Column(
                Modifier.fillMaxWidth(.94f).padding(top = 24.dp).glass().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Label("Последнее начало месячных", 15)
                Spacer(Modifier.height(3.dp))
                Label(lastStart.format(fullDate), 19, true, Berry)
            }
        }
    }

    if (showCycleDetails) {
        CycleDayDialog(
            store, selected, today, cycleDay, cycleDate, window,
            forecastEnabled = profile.preferences.calendarForecast,
            hasForecast = forecast != null,
            onSelectDate = onSelectDate,
            onClose = {
                showCycleDetails = false
                reaction = R.drawable.wetty_return_smile
            },
            onOpenDiary = {
                showCycleDetails = false
                onOpenDiary(selected)
            }
        )
    }
}

@Composable
private fun TodayMood(store: ProfileStore, diary: DiaryViewModel, date: LocalDate, enabled: Boolean, isToday: Boolean, onMore: () -> Unit, onJoy: () -> Unit) {
    var joyRequested by remember { mutableStateOf(false) }
    var entry by remember { mutableStateOf<DayEntry?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(store, date, retry) {
        failed = false
        store.observeDiary(date).catch {
            if (it !is IOException) throw it
            failed = true
        }.collect {
            entry = it
            if (joyRequested && it[DiaryCategory.Mood].singleOrNull() == "Радость") {
                joyRequested = false
                onJoy()
            }
        }
    }

    Column(
        Modifier.fillMaxWidth(.94f)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(start = 32.dp).semantics { heading() }, contentAlignment = Alignment.Center) {
                Label(if (isToday) "Как ты сегодня?" else "Настроение", 18, true)
            }
            TextButton(onClick = onMore, enabled = enabled, contentPadding = PaddingValues(4.dp)) {
                Label("Ещё", 14, true, Berry)
            }
        }
        DiaryMoodChoices(entry?.get(DiaryCategory.Mood).orEmpty(), enabled && !failed && entry != null) {
            joyRequested = it == "Радость" && entry?.get(DiaryCategory.Mood)?.singleOrNull() != it
            diary.setMood(store, date, it)
        }
        if (failed) {
            TextButton(onClick = { retry++ }, enabled = enabled) { Label("Повторить загрузку настроения", 14, true, Berry) }
        } else if (diary.moodErrorDay == date) {
            Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Label("Не удалось сохранить настроение. Нажми на отметку ещё раз.", 14)
            }
        }
    }
}

@Composable
private fun TodayForecastCard(
    forecast: CalendarForecast?,
    today: LocalDate,
    enabled: Boolean,
    onOpenForecast: (LocalDate) -> Unit
) {
    Column(
        Modifier.fillMaxWidth(.94f).padding(top = 24.dp).roseFramedGlass().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.semantics { heading() }) { Label("Прогноз цикла", 21, true) }
        if (forecast == null) {
            Label(forecastUnavailable, 14)
        } else {
            ForecastDates(CalendarBand.Predicted, CalendarEstimate.Period.title, forecast.period, enabled, onOpenForecast)
            forecast.fertile?.let { range ->
                ForecastDates(
                    CalendarBand.Fertile, CalendarEstimate.Fertile.title, range, enabled, onOpenForecast,
                    past = range.endInclusive < today
                )
            }
            Label(forecastNotice, 14)
        }
    }
}

@Composable
private fun ForecastDates(
    band: CalendarBand,
    title: String,
    dates: ClosedRange<LocalDate>,
    enabled: Boolean,
    onOpenForecast: (LocalDate) -> Unit,
    past: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalendarBandMarker(band)
            Label(title, 15, true)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dates.forecastDateLinks().forEach { link ->
                TextButton(
                    onClick = { onOpenForecast(link.date) },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Label(link.label, 17, true, if (enabled) Berry else Plum.copy(alpha = .46f))
                    Icon(
                        painterResource(R.drawable.ic_settings_chevron), null,
                        Modifier.padding(start = 4.dp).size(12.dp),
                        tint = if (enabled) Berry else Plum.copy(alpha = .46f)
                    )
                }
            }
        }
        if (past) Label("Это окно уже прошло", 14)
    }
}

internal data class ForecastDateLink(val label: String, val date: LocalDate)

internal fun ClosedRange<LocalDate>.forecastDateLinks(): List<ForecastDateLink> {
    val end = endInclusive.format(fullDate)
    return when {
        start == endInclusive -> listOf(ForecastDateLink(end, start))
        start.year != endInclusive.year || start.month != endInclusive.month -> {
            val first = start.format(if (start.year == endInclusive.year) dayAndMonth else fullDate)
            listOf(ForecastDateLink("с $first", start), ForecastDateLink("по $end", endInclusive))
        }
        else -> listOf(ForecastDateLink("${start.dayOfMonth}–$end", start))
    }
}

@Composable
private fun TodayWeek(
    today: LocalDate,
    selected: LocalDate,
    starts: Set<LocalDate>,
    enabled: Boolean,
    onSelect: (LocalDate) -> Unit
) {
    val monday = selected.minusDays((selected.dayOfWeek.value - 1).toLong())
    val shape = RoundedCornerShape(15.dp)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(7) { index ->
            val date = monday.plusDays(index.toLong())
            val active = date == selected
            val foreground = when {
                active -> Color.White
                date > today -> Plum.copy(alpha = .46f)
                else -> Plum
            }
            val fill = when {
                active -> Modifier.background(
                    roseSelection(),
                    shape
                ).border(1.dp, Color(0xFFFFAAAB), shape)
                date == today -> Modifier.border(1.dp, Berry, shape)
                else -> Modifier
            }
            Column(
                Modifier.weight(1f).clip(shape).then(fill)
                    .selectable(active, enabled && date <= today, role = Role.Button) { onSelect(date) }
                    .semantics {
                        contentDescription = buildString {
                            if (date == today) append("Сегодня, ")
                            append(date.format(fullDate))
                            if (date in starts) append(", начало месячных")
                        }
                    }
                    .heightIn(min = 52.dp).padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Label(date.format(todayWeekday).take(2).replaceFirstChar { it.uppercase() }, 13, true, foreground)
                Label(date.dayOfMonth.toString(), 19, true, foreground)
                Box(
                    Modifier.size(4.dp).background(
                        if (date in starts) foreground else Color.Transparent, Capsule
                    )
                )
            }
        }
    }
}
