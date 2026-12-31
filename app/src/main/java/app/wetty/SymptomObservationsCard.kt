package app.wetty

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun SymptomObservationsCard(
    observations: List<CycleObservation>,
    completedWindows: Int,
    expandedId: String?,
    onExpandedChange: (String?) -> Unit,
    openDiary: (LocalDate) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().lightCard().roseResize().padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        EditorialText("Симптомы перед месячными", 22, Modifier.semantics { heading() }, bold = true)
        when {
            completedWindows < 2 ->
                EditorialText("Для сравнения нужны два завершённых цикла в выбранном периоде.", 15)
            observations.isEmpty() ->
                EditorialText("Пока нет симптомов, отмеченных перед месячными в двух или более циклах.", 15)
            else -> {
                EditorialText(
                    "Смотрим записи за пять дней до отмеченного начала месячных. Считаем только " +
                        "циклы с отметкой об этом симптоме, включая «Не было».",
                    14
                )
                for (observation in observations) {
                    HorizontalDivider()
                    EditorialText(observation.symptom.title, 16, bold = true)
                    EditorialText(
                        "Отмечен в ${observation.matchingCycles} из ${observation.recordedCycles} циклов с отметками",
                        15
                    )
                    val expanded = expandedId == observation.symptom.id
                    val action = if (expanded) "Скрыть даты" else "Показать даты"
                    TextButton(onClick = { onExpandedChange(if (expanded) null else observation.symptom.id) }) {
                        Box(Modifier.clearAndSetSemantics { contentDescription = "$action · ${observation.symptom.title}" }) {
                            Label(action, 14, true, Berry)
                        }
                    }
                    if (expanded) {
                        for (date in observation.dates) {
                            val label = date.format(fullDate)
                            Row(
                                Modifier.fillMaxWidth().glass()
                                    .clickable(role = Role.Button) { openDiary(date) }
                                    .clearAndSetSemantics { contentDescription = "Открыть дневник за $label" }
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorialText(label, 16, Modifier.weight(1f), bold = true, color = Berry)
                                Label("›", 22, true, Berry)
                            }
                        }
                    }
                }
            }
        }
    }
}
