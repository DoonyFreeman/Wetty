package app.wetty

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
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
    var saved by rememberSaveable {
        val entry = initialPreview?.takeIf { it > today && forecast?.estimateOn(it) != null }
        mutableStateOf(CalendarPosition(selected, YearMonth.from(entry ?: selected), entry))
    }
    var showYear by rememberSaveable { mutableStateOf(false) }
    val position = saved.resolve(selected, today, forecast)
    val month = position.month
    val preview = position.preview
    val currentMonth = YearMonth.from(today)
    val previewingFuture = !showYear && (preview != null || month > currentMonth)
    BackHandler(enabled && showYear) { showYear = false }
    DisposableEffect(previewingFuture) {
        onPreviewingFuture(previewingFuture)
        onDispose { onPreviewingFuture(false) }
    }
    SideEffect { if (saved != position) saved = position }

    fun openMonth(target: YearMonth) {
        val next = position.openMonth(target, today)
        saved = next
        if (next.selected != selected) onSelectDate(next.selected)
    }

    Column(
        Modifier.fillMaxSize().contentEntrance(showYear).verticalScroll(key(showYear) { rememberScrollState() })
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
                    saved = position.copy(preview = null)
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
                        saved = position.copy(preview = date)
                    } else {
                        saved = position.copy(preview = null)
                        onSelectDate(date)
                    }
                },
                onEditPeriod = onEditPeriod,
                onOpenDiary = onOpenDiary
            )
        }
    }
}
