package app.wetty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun SymptomAnalyticsCards(
    analytics: SymptomAnalytics?,
    failed: Boolean,
    today: LocalDate,
    range: AnalyticsRange,
    expandedId: String?,
    onExpandedChange: (String?) -> Unit,
    onRetry: () -> Unit,
    openDiary: (LocalDate) -> Unit
) {
    if (!failed && analytics != null) {
        SymptomObservationsCard(
            analytics.observations, analytics.completedWindows, expandedId, onExpandedChange, openDiary
        )
    }
    val current = analytics?.statistics

    Column(
        Modifier.fillMaxWidth().roseFramedGlass().padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(Modifier.semantics { heading() }) { Label("Симптомы по дням", 22, true) }
        when {
            failed -> {
                Label("Не удалось загрузить отметки о симптомах.", 15)
                TextButton(onClick = onRetry) { Label("Повторить", 15, true, Berry) }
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
