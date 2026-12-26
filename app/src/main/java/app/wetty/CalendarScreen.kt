package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CalendarScreen(
    store: ProfileStore,
    profile: Profile,
    today: LocalDate,
    selected: LocalDate,
    forecast: CalendarForecast?,
    enabled: Boolean,
    initialPreview: LocalDate?,
    onSelectDate: (LocalDate) -> Unit,
    onEditPeriod: (LocalDate) -> Unit,
    onOpenDiary: () -> Unit,
    onPreviewingFuture: (Boolean) -> Unit
) {
    val forecastEntry = initialPreview?.takeIf { it > today && forecast?.estimateOn(it) != null }
    val selectedDay = selected.toEpochDay()
    var monthSelection by rememberSaveable { mutableLongStateOf(selectedDay) }
    val selectedMonth = YearMonth.from(selected)
    var viewedMonth by rememberSaveable { mutableStateOf(YearMonth.from(forecastEntry ?: selected)) }
    var showYear by rememberSaveable { mutableStateOf(false) }
    var previewDay by rememberSaveable { mutableStateOf(forecastEntry?.toEpochDay()) }
    val currentMonth = YearMonth.from(today)
    val latestMonth = YearMonth.from(forecast?.period?.endInclusive ?: today)
    val month = minOf(if (monthSelection == selectedDay) viewedMonth else selectedMonth, latestMonth)
    val preview = previewDay?.let(LocalDate::ofEpochDay)?.takeIf {
        it > today && YearMonth.from(it) == month && forecast?.estimateOn(it) != null
    } ?: forecast?.period?.takeIf { month > currentMonth }?.let { range ->
        maxOf(range.start, month.atDay(1)).takeIf { it <= month.atEndOfMonth() && it in range }
    }

    val previewingFuture = !showYear && (preview != null || month > currentMonth)
    BackHandler(enabled && showYear) { showYear = false }
    DisposableEffect(previewingFuture) {
        onPreviewingFuture(previewingFuture)
        onDispose { onPreviewingFuture(false) }
    }
    SideEffect {
        if (monthSelection != selectedDay) {
            viewedMonth = selectedMonth
            previewDay = null
            monthSelection = selectedDay
        }
    }

    fun openMonth(target: YearMonth) {
        viewedMonth = target
        previewDay = null
        if (target <= currentMonth && target != selectedMonth) {
            val date = if (target == currentMonth) today else target.atDay(1)
            monthSelection = date.toEpochDay()
            onSelectDate(date)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(key(showYear) { rememberScrollState() })
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.padding(start = 8.dp).semantics { heading() }) { Label("Календарь", 30) }
        RoseSegments(listOf("Месяц", "Год"), if (showYear) 1 else 0, enabled) {
            previewDay = null
            showYear = it == 1
        }
        if (showYear) {
            CalendarYear(store, profile.periods, today, minOf(month, currentMonth), enabled) { target ->
                openMonth(target)
                showYear = false
            }
        } else {
            CalendarMonth(
                store, profile, today, preview ?: selected, month, forecast, enabled,
                onMonthChange = ::openMonth,
                onSelectDate = { date ->
                    if (date > today) {
                        previewDay = date.toEpochDay()
                    } else {
                        previewDay = null
                        onSelectDate(date)
                    }
                },
                onEditPeriod = onEditPeriod,
                onOpenDiary = onOpenDiary
            )
        }
    }
}

@Composable
private fun CalendarMonth(
    store: ProfileStore,
    profile: Profile,
    today: LocalDate,
    selected: LocalDate,
    month: YearMonth,
    forecast: CalendarForecast?,
    enabled: Boolean,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditPeriod: (LocalDate) -> Unit,
    onOpenDiary: () -> Unit
) {
    var monthRetry by remember { mutableIntStateOf(0) }
    var intimacyDates by remember(month, today, monthRetry) { mutableStateOf(emptySet<LocalDate>()) }
    var monthFailed by remember(month, today, monthRetry) { mutableStateOf(false) }
    LaunchedEffect(store, month, today, monthRetry) {
        try {
            intimacyDates = store.calendarIntimacyDates(month, today)
        } catch (_: IOException) {
            monthFailed = true
        }
    }
    val period = profile.periods.firstOrNull { it.recordedDaysWithin(selected, selected) != null }
    val estimate = forecast?.estimateOn(selected)
    val showsPeriod = forecast?.period?.let { it.start <= month.atEndOfMonth() && it.endInclusive >= month.atDay(1) } == true
    val showsFertile = forecast?.fertile?.let { it.start <= month.atEndOfMonth() && it.endInclusive >= month.atDay(1) } == true

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DateMonthGrid(
            today, selected, month, enabled, Modifier.fillMaxWidth(),
            periods = profile.periods,
            intimacyDates = intimacyDates,
            forecast = forecast,
            onMonthChange = onMonthChange,
            select = onSelectDate
        )
        FlowRow(
            Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CalendarLegendBand(CalendarBand.Recorded, "Записанные месячные")
            if (showsPeriod) CalendarLegendBand(CalendarBand.Predicted, CalendarEstimate.Period.title)
            if (showsFertile) CalendarLegendBand(CalendarBand.Fertile, CalendarEstimate.Fertile.title)
            if (intimacyDates.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Image(painterResource(R.drawable.quick_intimacy), null, Modifier.size(19.dp))
                    Label("Близость", 14)
                }
            }
        }
        if (monthFailed) {
            TextButton(onClick = { monthRetry++ }, enabled = enabled) { Label("Повторить загрузку отметок месяца", 14, true, Berry) }
        }
        if (showsPeriod || showsFertile) {
            Box(Modifier.padding(horizontal = 8.dp)) {
                Label(forecastNotice, 14)
            }
        } else if (profile.preferences.calendarForecast && forecast == null && month == YearMonth.from(today)) {
            Box(Modifier.padding(horizontal = 8.dp)) {
                Label(forecastUnavailable, 14)
            }
        }
        if (selected > today) {
            Column(
                Modifier.fillMaxWidth().roseFramedGlass().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Label(selected.format(fullDate).replaceFirstChar { it.uppercase() }, 22, true)
                estimate?.let { Label(it.title, 15, true) }
                Label("Запись можно добавить, когда наступит этот день.", 15)
            }
        } else if (month <= YearMonth.from(today)) {
            CalendarDaySheet(
                store, selected, profile.dayOn(selected), period, estimate, enabled,
                onEditPeriod = { onEditPeriod(period?.start ?: selected) },
                onOpenDiary = onOpenDiary
            )
        }
    }
}

@Composable
private fun CalendarLegendBand(band: CalendarBand, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CalendarBandMarker(band)
        Label(title, 14)
    }
}

@Composable
private fun CalendarDaySheet(
    store: ProfileStore,
    date: LocalDate,
    cycleDay: Long?,
    period: Period?,
    estimate: CalendarEstimate?,
    enabled: Boolean,
    onEditPeriod: () -> Unit,
    onOpenDiary: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().roseFramedGlass()) {
        Row(
            Modifier.fillMaxWidth().toggleable(expanded, enabled = enabled, role = Role.Button) { expanded = it }
                .semantics { stateDescription = if (expanded) "Карточка раскрыта" else "Карточка свёрнута" }
                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(date.format(fullDate).replaceFirstChar { it.uppercase() }, 22, true)
                Label(if (cycleDay == null) "Нет данных о дне цикла" else "$cycleDay-й день цикла", 15)
                val periodDetail = when {
                    period?.start == date -> "Начало месячных"
                    period?.end == date -> "Окончание месячных"
                    period != null -> "Месячные"
                    else -> estimate?.title
                }
                if (periodDetail != null) Label(periodDetail, 15, true)
            }
            Icon(
                painterResource(R.drawable.ic_settings_chevron), null,
                Modifier.size(18.dp).graphicsLayer { rotationZ = if (expanded) -90f else 90f },
                tint = Plum
            )
        }
        AnimatedVisibility(visible = expanded, enter = fadeIn(tween(130)), exit = fadeOut(tween(90))) {
            CalendarDayDetails(store, date, period, enabled && expanded, onEditPeriod, onOpenDiary)
        }
    }
}

@Composable
private fun CalendarDayDetails(
    store: ProfileStore,
    date: LocalDate,
    period: Period?,
    enabled: Boolean,
    onEditPeriod: () -> Unit,
    onOpenDiary: () -> Unit
) {
    var retry by remember { mutableIntStateOf(0) }
    var entry by remember(date, retry) { mutableStateOf<DayEntry?>(null) }
    var failed by remember(date, retry) { mutableStateOf(false) }
    LaunchedEffect(store, date, retry) {
        try {
            entry = store.diary(date)
        } catch (_: IOException) {
            failed = true
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.semantics { heading() }) { Label("Мои отметки", 19, true) }
                val badges = entry?.summaryBadges
                when {
                    failed -> {
                        Label("Не удалось загрузить отметки.", 15)
                        TextButton(onClick = { retry++ }, enabled = enabled) { Label("Повторить", 14, true, Berry) }
                    }
                    badges == null -> Label("Загружаем отметки…", 15)
                    badges.isEmpty() -> Label("За этот день пока нет отметок", 15)
                    else -> DiaryBadges(badges)
                }
            }
            Image(painterResource(R.drawable.wetty_today), null, Modifier.size(66.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onOpenDiary, enabled = enabled) {
                Label(if (entry?.entries?.isEmpty() == true) "+ Добавить отметку" else "Открыть дневник", 15, true, Berry)
            }
            TextButton(onClick = onEditPeriod, enabled = enabled) {
                Label(if (period == null) "Отметить месячные" else "Изменить даты", 15, true, Berry)
            }
        }
    }
}
