package app.wetty

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale.forLanguageTag("ru")
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)

@Composable
fun DateGrid(today: LocalDate, chosen: LocalDate?, select: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(chosen ?: today)) }
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    Column(Modifier.fillMaxWidth().padding(12.dp).glass().padding(horizontal = 6.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ month = month.minusMonths(1) }, Modifier.semantics { contentDescription = "Предыдущий месяц" }) { Label("‹", 24) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Label(month.format(monthFormat).replaceFirstChar { it.uppercase() }, 19, true)
            }
            TextButton({ month = month.plusMonths(1) }, Modifier.semantics { contentDescription = "Следующий месяц" },
                enabled = month < YearMonth.from(today)) { Label("›", 24, color = if (month < YearMonth.from(today)) Plum else Plum.copy(.28f)) }
        }
        Row {
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label(it, 14) }
            }
        }
        repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
            Row {
                repeat(7) { column ->
                    val date = first.plusDays((week * 7 + column - offset).toLong())
                    val active = date == chosen
                    val enabled = date <= today
                    Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        if (YearMonth.from(date) == month) {
                            Box(Modifier.size(46.dp).clip(CircleShape)
                                .background(if (active) Berry else Color.Transparent)
                                .clickable(enabled, role = Role.Button) { select(date) }
                                .semantics { contentDescription = date.format(dayFormat); selected = active },
                                contentAlignment = Alignment.Center) {
                                Label(date.dayOfMonth.toString(), 17, true, when {
                                    active -> Color.White
                                    !enabled -> Plum.copy(.32f)
                                    else -> Plum
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}
