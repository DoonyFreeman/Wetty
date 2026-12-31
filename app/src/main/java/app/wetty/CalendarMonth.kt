package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CalendarMonth(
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
    val marks = rememberRead(store, month, today) { store.calendarIntimacyDates(month, today) }
    val intimacyDates = marks.data.orEmpty()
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
        if (marks.failed) {
            TextButton(onClick = marks::retry, enabled = enabled) { Label("Повторить загрузку отметок месяца", 14, true, Berry) }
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
                Label(profile.periods.forecastUnavailable(today), 14)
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
