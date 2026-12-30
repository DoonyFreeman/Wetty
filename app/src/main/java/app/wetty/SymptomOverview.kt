package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun SymptomOverview(stats: SymptomStatistics) {
    val rows = remember(stats) { stats.topSymptoms() }
    if (rows.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().lightCard().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EditorialText("Частые симптомы", 21, Modifier.semantics { heading() }, bold = true)
        EditorialText("Дни с симптомом за выбранный период", 14)
        rows.forEach { (symptom, count) ->
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    EditorialText(symptom.title, 16, Modifier.weight(1f).padding(end = 8.dp))
                    Label(daysLabel(count.toLong()), 15, true)
                }
                Box(Modifier.fillMaxWidth().height(7.dp).background(Berry.copy(.1f), Capsule)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / rows.first().second)
                        .background(Berry, Capsule))
                }
            }
        }
    }
}
