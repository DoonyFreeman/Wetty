package app.wetty

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.catch
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

internal val analyticsLocale: Locale = Locale.forLanguageTag("ru")
private val historyMonth = DateTimeFormatter.ofPattern("LLLL", analyticsLocale)
private val historyDate = DateTimeFormatter.ofPattern("d MMM yyyy", analyticsLocale)
private val bleedingBar = Brush.verticalGradient(listOf(Color(0xFFFF87B3), Color(0xFFD52B71), Color(0xFFBB225E)))
@Composable
internal fun RoseSegments(
    options: List<String>,
    selected: Int,
    enabled: Boolean,
    weights: List<Float> = List(options.size) { 1f },
    onSelect: (Int) -> Unit
) {
    val palette = LocalWettyPalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measuredWidths = options.map { textMeasurer.measure(it, labelStyle, softWrap = false).size.width }
        val innerWidth = maxWidth - 6.dp
        val fitsSingleRow = measuredWidths.indices.all { index ->
            val available = with(density) { (innerWidth * weights[index] / weights.sum() - 16.dp).toPx() }
            measuredWidths[index] <= available
        }
        val shape = if (fitsSingleRow) Capsule else RoundedCornerShape(24.dp)
        if (!fitsSingleRow) {
            val halfWidth = with(density) { ((innerWidth - 4.dp) / 2 - 16.dp).toPx() }
            val columns = if (measuredWidths.all { it <= halfWidth }) 2 else 1
            Column(
                Modifier.fillMaxWidth().background(palette.glassTint, shape)
                    .border(1.dp, Color.White, shape).padding(3.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.indices.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { index ->
                            val active = index == selected
                            Box(
                                Modifier.weight(1f).then(if (active) Modifier.background(
                                    Brush.verticalGradient(listOf(Color(0xFFC52365), Color(0xFFAC1953))), Capsule
                                ) else Modifier).selectable(active, enabled, role = Role.Tab) { onSelect(index) }
                                    .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) { Label(options[index], 14, active, if (active) Color.White else Plum) }
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            BoxWithConstraints(
                Modifier.fillMaxWidth().background(palette.glassTint, shape)
                    .border(1.dp, Color.White, shape).padding(3.dp)
            ) {
                val unit = maxWidth / weights.sum()
                val motion = tween<androidx.compose.ui.unit.Dp>(210, easing = FastOutSlowInEasing)
                val width by animateDpAsState(unit * weights[selected], motion, label = "segment width")
                val offset by animateDpAsState(unit * weights.take(selected).sum(), motion, label = "segment offset")
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Box(Modifier.matchParentSize().drawWithCache {
                    val fill = Brush.verticalGradient(listOf(Color(0xFFC52365), Color(0xFFAC1953)), endY = size.height)
                    onDrawBehind {
                        val pillWidth = width.toPx()
                        val left = if (rtl) size.width - offset.toPx() - pillWidth else offset.toPx()
                        drawRoundRect(fill, Offset(left, 0f), Size(pillWidth, size.height), CornerRadius(size.height / 2))
                    }
                })
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    options.forEachIndexed { index, text ->
                        val active = index == selected
                        Box(
                            Modifier.weight(weights[index])
                                .selectable(active, enabled, role = Role.Tab) { onSelect(index) }
                                .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) { Label(text, 14, active, if (active) Color.White else Plum) }
                    }
                }
            }
        }
    }
}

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
    var retrySymptoms by remember { mutableIntStateOf(0) }
    var symptoms by remember(store, today, range, retrySymptoms) { mutableStateOf<SymptomAnalytics?>(null) }
    var symptomsFailed by remember(store, today, range, retrySymptoms) { mutableStateOf(false) }
    LaunchedEffect(store, today, range, retrySymptoms) {
        store.observeSymptomAnalytics(range, today).catch {
            if (it !is IOException) throw it
            symptomsFailed = true
        }.collect { symptoms = it }
    }

    var retryMeasurements by remember { mutableIntStateOf(0) }
    var measurements by remember(store, today, range, retryMeasurements) {
        mutableStateOf<Map<MeasurementKind, List<MeasurementPoint>>?>(null)
    }
    var measurementsFailed by remember(store, today, range, retryMeasurements) { mutableStateOf(false) }
    LaunchedEffect(store, today, range, retryMeasurements) {
        store.observeMeasurements(range, today).catch {
            if (it !is IOException) throw it
            measurementsFailed = true
        }.collect { measurements = it }
    }

    // A shorter loading layout would clamp the saved scroll offset before the cards return.
    val waitingForHistory = symptoms == null && !symptomsFailed || measurements == null && !measurementsFailed
    if (waitingForHistory && scroll.value > 0) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val cycles = remember(periods, today, range) { periods.completedCycles(today, range) }
    val current = periods.lastOrNull { it.start <= today }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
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
        Column(Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp)) {
            Box(Modifier.semantics { heading() }) { Label("Длина цикла", 23, true) }
            if (cycles.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Label(
                    if (periods.size < 2) "График появится после двух отметок начала."
                    else "За этот период нет завершённых циклов.",
                    16
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Label(daysLabel(cycles.map { it.days }.average().roundToLong()), 34, true, Berry)
                    Label("в среднем", 16)
                }
                CycleChart(cycles)
                val count = cycles.size
                Label("Завершённые циклы · $count", 13)
            }
        }
        SymptomAnalyticsCards(
            symptoms, symptomsFailed, today, range, expandedSymptomId,
            onExpandedChange = { expandedSymptomId = it },
            onRetry = { retrySymptoms++ },
            openDiary = openDiary
        )
        Column(Modifier.fillMaxWidth().roseFramedGlass().padding(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.weight(1f).semantics { heading() }) { Label("История циклов", 22, true) }
                TextButton(onClick = add, enabled = !saving, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Label("+ Добавить", 14, true, Berry)
                }
            }
            if (cycles.isNotEmpty()) {
                val maxDays = cycles.maxOf { it.days }.toFloat()
                cycles.asReversed().take(shownRows).forEach { cycle ->
                    CycleRow(cycle, maxDays, saving) { edit(cycle.period.start) }
                }
                if (cycles.size > shownRows) {
                    TextButton(onClick = { shownRows += 12 }, enabled = !saving) { Label("Показать ещё", 15, true, Berry) }
                }
                if (cycles.any { it.period.bleedingDays != null }) {
                    FlowRow(
                        Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LegendItem("Месячные", Color(0xFFD93177))
                        LegendItem("Длина цикла", Color(0xFFB084C8))
                    }
                }
            } else if (current == null) {
                Label("Добавь дату начала месячных.", 15)
            }
        }
        if (current != null) {
            Row(
                Modifier.fillMaxWidth().roseFramedGlass().clickable(enabled = !saving, role = Role.Button) { edit(current.start) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Label("Текущий цикл", 16, true)
                    Label("Начало · " + current.start.format(fullDate), 14)
                }
                Label("›", 23, true, Berry)
            }
        }
        MeasurementAnalyticsCard(measurements, measurementsFailed, range, today) { retryMeasurements++ }
    }
}

@Composable
private fun CycleRow(cycle: CompletedCycle, maxDays: Float, saving: Boolean, onEdit: () -> Unit) {
    val start = cycle.period.start
    Row(
        Modifier.fillMaxWidth().clip(Capsule).clickable(enabled = !saving, role = Role.Button, onClick = onEdit)
            .heightIn(min = 48.dp).padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Label(start.format(historyMonth).replaceFirstChar { it.uppercase() }, 15, true)
            Label(start.format(historyDate), 12)
        }
        val bleeding = cycle.period.bleedingDays
        Box(Modifier.weight(.9f)) {
            Box(
                Modifier.fillMaxWidth(cycle.days / maxDays).height(11.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFFF1DDF9), Color(0xFFD8B6EA))), Capsule)
            ) {
                if (bleeding != null) {
                    Box(Modifier.fillMaxWidth(bleeding.toFloat() / cycle.days).height(11.dp).background(bleedingBar, Capsule))
                }
            }
        }
        Box(Modifier.widthIn(min = 70.dp), contentAlignment = Alignment.CenterEnd) {
            Label(daysLabel(cycle.days), 15, true, Berry)
        }
    }
}

@Composable
private fun LegendItem(title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(9.dp).background(color, Capsule))
        Label(title, 12)
    }
}
