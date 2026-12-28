package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onOpenDiary: (LocalDate) -> Unit,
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
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.padding(start = 8.dp, end = 8.dp).semantics { heading() }) { Label("Календарь", 30) }
            val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.1f
            Box(if (largeText) Modifier.fillMaxWidth() else Modifier.width(164.dp)) {
                RoseSegments(listOf("Месяц", "Год"), if (showYear) 1 else 0, enabled) {
                    previewDay = null
                    showYear = it == 1
                }
            }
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
    onOpenDiary: (LocalDate) -> Unit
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
        if (selected > today || month <= YearMonth.from(today)) {
            CalendarDayCard(store, selected, today, profile.dayOn(selected),
                profile.periods.cycleDate(selected, forecast), enabled, onEditPeriod, onOpenDiary)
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
    }
}

@Composable
private fun CalendarLegendBand(band: CalendarBand, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CalendarBandMarker(band)
        Label(title, 14)
    }
}
