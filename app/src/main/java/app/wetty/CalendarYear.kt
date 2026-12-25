package app.wetty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun CalendarYear(
    store: ProfileStore,
    periods: List<Period>,
    today: LocalDate,
    viewedMonth: YearMonth,
    enabled: Boolean,
    openMonth: (YearMonth) -> Unit
) {
    var yearSelection by rememberSaveable { mutableIntStateOf(viewedMonth.year) }
    val year = minOf(yearSelection, today.year)
    var retry by remember { mutableIntStateOf(0) }
    var diaryDates by remember(year, today, retry) { mutableStateOf<Set<LocalDate>?>(null) }
    var failed by remember(year, today, retry) { mutableStateOf(false) }
    LaunchedEffect(store, year, today, retry) {
        try {
            diaryDates = store.calendarDiaryDates(year, today)
        } catch (_: IOException) {
            failed = true
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CalendarArrow("Предыдущий год", previous = true, enabled = enabled) { yearSelection = year - 1 }
        Box(
            Modifier.weight(1f).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            contentAlignment = Alignment.Center
        ) { Label(year.toString(), 24, true) }
        CalendarArrow("Следующий год", previous = false, enabled = enabled && year < today.year) {
            yearSelection = year + 1
        }
    }
    FlowRow(
        Modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(12.dp).background(Berry, CircleShape))
            Label("Месячные", 14)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(12.dp).border(1.dp, Plum, CircleShape))
            Label("Запись в дневнике", 14)
        }
    }
    if (failed) {
        TextButton(onClick = { retry++ }, enabled = enabled) { Label("Повторить загрузку записей", 14, true, Berry) }
    } else if (diaryDates == null) {
        Label("Загружаем записи…", 14)
    }

    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0 until 6) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (column in 0 until 2) {
                    val month = YearMonth.of(year, row * 2 + column + 1)
                    YearMonthCard(
                        month, today, periods, diaryDates,
                        active = month == viewedMonth,
                        enabled = enabled && month <= YearMonth.from(today),
                        modifier = Modifier.weight(1f)
                    ) { openMonth(month) }
                }
            }
        }
    }
}

@Composable
private fun YearMonthCard(
    month: YearMonth,
    today: LocalDate,
    periods: List<Period>,
    diaryDates: Set<LocalDate>?,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    open: () -> Unit
) {
    val first = month.atDay(1)
    val last = minOf(today, month.atEndOfMonth())
    val dates = remember(first, last) { (first.toEpochDay()..last.toEpochDay()).map(LocalDate::ofEpochDay) }
    val ranges = remember(first, last, periods) { periods.mapNotNull { it.recordedDaysWithin(first, last) } }
    val periodDays = remember(dates, ranges) { dates.filter { date -> ranges.any { date in it } }.toSet() }
    val diaryDays = remember(dates, diaryDates) { diaryDates?.let { dates.filter(it::contains).toSet() } }
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ru"))
        .replaceFirstChar { it.uppercase() }
    val shape = RoundedCornerShape(30.dp)
    Column(
        modifier.roseFramedGlass().clip(shape).selectable(active, enabled, role = Role.Button, onClick = open)
            .semantics {
                stateDescription = when {
                    first > today -> "Будущий месяц"
                    diaryDays == null -> "Дней месячных — ${periodDays.size}"
                    else -> "Дней месячных — ${periodDays.size}, дней с записями в дневнике — ${diaryDays.size}"
                }
            }.then(if (active) Modifier.border(1.dp, Berry, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label(name, 16, true, Plum.copy(alpha = if (first > today) .55f else 1f))
        Canvas(Modifier.fillMaxWidth().height(62.dp)) {
            val width = size.width / 7
            val height = size.height / 6
            val radius = minOf(width, height) * .35f
            val stroke = 1.dp.toPx()
            val offset = first.dayOfWeek.value - 1
            for (day in 1..month.lengthOfMonth()) {
                val index = offset + day - 1
                val date = month.atDay(day)
                val center = Offset((index % 7 + .5f) * width, (index / 7 + .5f) * height)
                val recordedPeriod = date in periodDays
                drawCircle(
                    if (recordedPeriod) Berry else Plum.copy(alpha = if (date > today) .09f else .22f),
                    if (recordedPeriod) radius * .72f else radius * .4f,
                    center
                )
                if (diaryDays?.contains(date) == true) {
                    drawCircle(Plum, radius, center, style = Stroke(stroke))
                }
            }
        }
    }
}
