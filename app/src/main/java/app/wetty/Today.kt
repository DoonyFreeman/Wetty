package app.wetty

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale.forLanguageTag("ru")
private val todayMonth = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
private val todayWeekday = DateTimeFormatter.ofPattern("EE", locale)

@Composable
internal fun Today(
    store: ProfileStore,
    diary: DiaryViewModel,
    profile: Profile,
    today: LocalDate,
    selected: LocalDate,
    forecast: CalendarForecast?,
    saving: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onOpenCalendar: (LocalDate) -> Unit,
    onChooseEnd: (LocalDate, LocalDate?) -> Unit,
    onDeferEnd: (LocalDate, LocalDate) -> Unit,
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
    val unavailable = remember(profile.periods, today, forecast, profile.preferences.calendarForecast) {
        if (profile.preferences.calendarForecast && forecast == null) profile.periods.forecastUnavailable(today) else ""
    }
    val dial = remember(profile.periods, selected, today, forecast) {
        profile.todayDial(selected, today, forecast)
    }
    val recordedPeriod = dial.date.recorded
    val cycleDay = dial.cycleDay
    val status = dial.date.title(selected)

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
        AnimatedVisibility(visible = selected != today,
            enter = expandVertically(tween(180)),
            exit = shrinkVertically(tween(150))) {
            TextButton(onClick = { onSelectDate(today) }, enabled = !saving && selected != today) { Label("Сегодня", 15, true, Berry) }
        }

        Spacer(Modifier.height(4.dp))
        TodayCycleDial(
            dial, profile.periods, forecast, today, selected,
            viewport = viewport,
            reaction = reaction,
            onReactionEnd = { reaction = null },
            canBlink = !showCycleDetails,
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
                if (cycleDay != null && (recordedPeriod != null || dial.countdown != null)) {
                    Label(listOfNotNull("$cycleDay-й день цикла", status).joinToString(" · "), 15)
                } else {
                    status?.let { Label(it, 15, color = Berry) }
                }
            }
        }
        if (selected == today && lastStart != null && profile.shouldAskForEnd(today)) {
            EndCheckCard(lastStart, today, enabled = !saving,
                choose = { onChooseEnd(lastStart, it) }, defer = { onDeferEnd(lastStart, it) })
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
            TodayForecastCard(forecast, unavailable, today, enabled = !saving, onOpenForecast = onOpenCalendar)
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
            store, selected, today, cycleDay, dial.date, dial.window,
            forecastEnabled = profile.preferences.calendarForecast,
            hasForecast = forecast != null,
            forecastUnavailableText = unavailable,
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
