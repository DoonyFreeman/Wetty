package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun EndCheckCard(
    start: LocalDate,
    today: LocalDate,
    enabled: Boolean,
    choose: (LocalDate?) -> Unit,
    defer: (LocalDate) -> Unit
) {
    Column(
        Modifier.fillMaxWidth(.94f).padding(vertical = 8.dp).roseFramedGlass().padding(16.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.semantics { heading() }) { Label("Месячные закончились?", 20, true) }
        Label("Начало · " + start.format(fullDate), 15)
        Label("Выбери последний день месячных и проверь даты перед сохранением.", 15)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { choose(today) }, enabled = enabled) { Label("Сегодня", 16, true, Berry) }
            TextButton(onClick = { choose(today.minusDays(1)) }, enabled = enabled) { Label("Вчера", 16, true, Berry) }
        }
        TextButton(onClick = { choose(null) }, enabled = enabled) { Label("Другая дата", 16, true, Berry) }
        TextButton(onClick = { defer(today.plusDays(1)) }, enabled = enabled) {
            Label("Ещё продолжаются", 16, true, Berry)
        }
        TextButton(onClick = { defer(today.plusDays(2)) }, enabled = enabled) {
            Label("Спросить через два дня", 16, true, Berry)
        }
    }
}
