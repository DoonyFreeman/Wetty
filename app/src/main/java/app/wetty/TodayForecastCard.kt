package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun TodayForecastCard(
    forecast: CalendarForecast?,
    unavailable: String,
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
            Label(unavailable, 14)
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
