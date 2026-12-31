package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Locale

internal val analyticsLocale: Locale = Locale.forLanguageTag("ru")

@Composable
internal fun AnalyticsScreen(
    store: ProfileStore,
    periods: List<Period>,
    today: LocalDate,
    saving: Boolean,
    edit: (LocalDate) -> Unit,
    add: () -> Unit,
    export: (AnalyticsRange) -> Unit,
    openDiary: (LocalDate) -> Unit
) {
    var range by rememberSaveable { mutableStateOf(AnalyticsRange.HalfYear) }
    var shownRows by rememberSaveable(range) { mutableIntStateOf(3) }
    var expandedSymptomId by rememberSaveable(range) { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    var showSummary by rememberSaveable(range) { mutableStateOf(false) }
    val symptoms = rememberRead(store, today, range) { store.observeSymptomAnalytics(range, today) }
    val measurements = rememberRead(store, today, range) { store.observeMeasurements(range, today) }

    // A shorter loading layout would clamp the saved scroll offset before the cards return.
    val waitingForHistory = symptoms.loading || measurements.loading
    if (waitingForHistory && scroll.value > 0) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val summary = remember(periods, today, range) { periods.cycleSummary(today, range) }
    val current = periods.lastOrNull { it.start <= today }
    Column(
        Modifier.fillMaxSize().contentEntrance(range).verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 6.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.semantics { heading() }) { Label("Аналитика", 31) }
            TextButton(onClick = { export(range) }, enabled = !saving) { Label("Отчёт PDF", 15, true, Berry) }
        }
        RoseSegments(AnalyticsRange.entries.map { it.title }, range.ordinal, !saving) {
            range = AnalyticsRange.entries[it]
        }
        CycleSummaryCard(summary, periods.size >= 2, saving, showSummary) { showSummary = !showSummary }
        symptoms.data?.statistics?.let { SymptomOverview(it) }
        MeasurementAnalyticsCard(measurements.data, measurements.failed, range, today) { measurements.retry() }
        CycleHistoryCard(summary, current, shownRows, saving, add, edit) { shownRows += 12 }
        SymptomAnalyticsCards(
            symptoms.data, symptoms.failed, today, range, expandedSymptomId,
            onExpandedChange = { expandedSymptomId = it },
            onRetry = symptoms::retry,
            openDiary = openDiary
        )
    }
}
