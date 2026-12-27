package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.catch
import java.io.IOException
import java.time.LocalDate

@Composable
internal fun SymptomAnalyticsCards(
    store: ProfileStore,
    today: LocalDate,
    range: AnalyticsRange
) {
    var retry by remember { mutableIntStateOf(0) }
    var analytics by remember(store, today, range, retry) { mutableStateOf<SymptomAnalytics?>(null) }
    var failed by remember(store, today, range, retry) { mutableStateOf(false) }
    LaunchedEffect(store, today, range, retry) {
        store.observeSymptomAnalytics(range, today).catch {
            if (it !is IOException) throw it
            failed = true
        }.collect { analytics = it }
    }

    val data = analytics
    if (!failed && data != null) {
        SymptomObservationsCard(data.observations, data.completedWindows, range)
    }
    val current = data?.statistics

    Column(
        Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(Modifier.semantics { heading() }) { Label("Симптомы по дням", 22, true) }
        when {
            failed -> {
                Label("Не удалось загрузить отметки о симптомах.", 15)
                TextButton(onClick = { retry++ }) { Label("Повторить", 15, true, Berry) }
            }
            current == null -> CircularProgressIndicator(Modifier.padding(6.dp))
            current.recordedDays == 0 -> Label("За выбранный период нет отметок о симптомах.", 15)
            else -> {
                Label("Дней с отметками · ${current.recordedDays}", 16, true)
                Label("Дней с симптомами · ${current.daysWithSymptoms}", 15)
                Label("Учитываются только сделанные отметки. Пропущенные дни в подсчёт не входят.", 14)
                HorizontalDivider()
                SymptomHeatmap(current, today, range)
                for (symptom in DiarySymptom.entries) {
                    val counts = current.bySymptom[symptom] ?: continue
                    HorizontalDivider()
                    EditorialText(symptom.title, 16, bold = true)
                    val parts = listOfNotNull(
                        counts.present.takeIf { it > 0 }?.let { "Был · ${daysLabel(it.toLong())}" },
                        counts.absent.takeIf { it > 0 }?.let { "Отмечено отсутствие · ${daysLabel(it.toLong())}" }
                    )
                    EditorialText(parts.joinToString("\n"), 14)
                }
            }
        }
    }
}
