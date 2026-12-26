package app.wetty

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.rotate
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
    onSettings: () -> Unit
) {
    val viewport = remember { LayoutBoundsHolder() }
    val lastStart = profile.lastStart
    val starts = remember(profile.periods) { profile.periods.mapTo(mutableSetOf()) { it.start } }
    val recordedPeriod = profile.periods.firstOrNull { it.recordedDaysWithin(selected, selected) != null }
    val cycleDay = profile.dayOn(selected)
    val expectedStart = forecast?.period?.start
        ?.takeIf { selected == today && recordedPeriod == null && it > today }

    Column(
        Modifier.widthIn(max = 520.dp).fillMaxSize().layoutBounds(viewport).verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, start = 6.dp),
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
            modifier = Modifier.padding(vertical = 5.dp).semantics { contentDescription = "Открыть календарь" },
            contentPadding = PaddingValues(0.dp)
        ) {
            Box(Modifier.background(Color(0xFFFAD1E3), Capsule).padding(horizontal = 18.dp, vertical = 7.dp)) {
                Label(selected.format(todayMonth).replaceFirstChar { it.uppercase() } + "  ⌄", 17, true)
            }
        }
        TodayWeek(today, selected, starts, enabled = !saving, onSelect = onSelectDate)
        if (selected != today) {
            TextButton(onClick = { onSelectDate(today) }, enabled = !saving) { Label("Сегодня", 15, true, Berry) }
        }

        Spacer(Modifier.height(12.dp))
        CycleCircle(
            day = recordedPeriod?.let { ChronoUnit.DAYS.between(it.start, selected) + 1 } ?: cycleDay,
            periodDay = recordedPeriod != null,
            countdown = expectedStart?.let { ChronoUnit.DAYS.between(today, it) },
            recorded = lastStart != null, viewport = viewport,
            canBlink = canBlink && profile.preferences.animateWetty
        )
        Spacer(Modifier.height(8.dp))
        Label(selected.format(fullDate), 17, true)
        if (cycleDay != null && (recordedPeriod != null || expectedStart != null)) {
            Label("$cycleDay-й день цикла", 15)
        }
        Spacer(Modifier.height(12.dp))
        RoseButton(
            if (recordedPeriod != null) "Изменить даты месячных" else "Отметить месячные",
            Modifier.fillMaxWidth(.94f),
            enabled = !saving
        ) {
            onMark(recordedPeriod?.start ?: selected)
        }
        key(selected) { TodayMood(store, diary, selected, enabled = !saving) }
        if (profile.preferences.calendarForecast) {
            TodayForecastCard(forecast, today, enabled = !saving, onOpenForecast = onOpenCalendar)
        }
        if (lastStart != null) {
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

}

@Composable
private fun TodayMood(store: ProfileStore, diary: DiaryViewModel, date: LocalDate, enabled: Boolean) {
    var entry by remember { mutableStateOf<DayEntry?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(store, date, retry) {
        failed = false
        store.observeDiary(date).catch {
            if (it !is IOException) throw it
            failed = true
        }.collect { entry = it }
    }

    Column(
        Modifier.fillMaxWidth(.94f).padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.semantics { heading() }) { Label("Настроение", 18, true) }
        DiaryMoodChoices(entry?.get(DiaryCategory.Mood).orEmpty(), enabled && !failed && entry != null) {
            diary.toggleMood(store, date, it)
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
                    Brush.verticalGradient(listOf(Color(0xFFE9538F), Berry)),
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
                    .heightIn(min = 60.dp).padding(vertical = 5.dp),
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

@Composable
private fun CycleCircle(
    day: Long?,
    periodDay: Boolean,
    countdown: Long?,
    recorded: Boolean,
    viewport: LayoutBoundsHolder,
    canBlink: Boolean
) {
    BoxWithConstraints(Modifier.widthIn(max = 350.dp).fillMaxWidth(.94f)) {
        val diameter = maxWidth
        Column(
            Modifier.fillMaxWidth().heightIn(min = diameter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize().semantics { hideFromAccessibility() }) {
                    val radius = size.minDimension * .464f
                    val halo = Brush.radialGradient(
                        listOf(Color(0xFFFFD8E6), Color(0xFFFFE9ED), Color.Transparent),
                        center, radius * 1.15f
                    )
                    drawCircle(halo, radius * 1.15f)

                    val count = 60
                    val dashWidth = radius * .089f
                    val dashHeight = radius * .075f
                    val corner = CornerRadius(dashHeight * .24f)
                    repeat(count) { index ->
                        val color = if (index < count / 2) {
                            lerp(Color(0xFFFFB6D1), Color(0xFFF7D6BA), index / 30f)
                        } else {
                            lerp(Color(0xFFD9C6F0), Color(0xFFFBB2D1), (index - 30) / 30f)
                        }
                        rotate(360f * index / count) {
                            val topLeft = Offset(center.x - dashWidth / 2, center.y - radius - dashHeight / 2)
                            drawRoundRect(Color.White.copy(alpha = .84f), topLeft, Size(dashWidth, dashHeight), corner)
                            val edge = radius * .007f
                            drawRoundRect(
                                color, topLeft + Offset(edge, edge),
                                Size(dashWidth - edge * 2, dashHeight - edge * 2), corner
                            )
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth(.72f).heightIn(min = diameter).padding(
                        top = diameter * .07f, bottom = diameter * .09f
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    TodayWetty(canBlink, viewport, Modifier.size(diameter * .60f))
                    if (countdown != null) {
                        Label("До месячных", 17, true)
                        Label("≈ ${daysLabel(countdown)}", 32, true, Berry)
                    } else if (day != null) {
                        Label(if (periodDay) "День месячных" else "День цикла", 18, true)
                        Label(day.toString(), 44, true, Berry)
                    } else {
                        Label(if (recorded) "До отмеченного начала" else "Дата начала не указана", 18, true)
                    }
                }
            }
        }
    }
}
