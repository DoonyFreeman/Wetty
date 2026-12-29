package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun TodayMood(store: ProfileStore, diary: DiaryViewModel, date: LocalDate, enabled: Boolean, isToday: Boolean, onMore: () -> Unit, onJoy: () -> Unit) {
    val read = rememberRead(store, date) { store.observeDiary(date) }
    val entry = read.data
    var joyRequested by remember(date) { mutableStateOf(false) }
    LaunchedEffect(entry) {
        if (joyRequested && entry?.get(DiaryCategory.Mood)?.singleOrNull() == "Радость") {
            joyRequested = false
            onJoy()
        }
    }

    Column(
        Modifier.fillMaxWidth(.94f)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(start = 32.dp).semantics { heading() }, contentAlignment = Alignment.Center) {
                Label(if (isToday) "Как ты сегодня?" else "Настроение", 18, true)
            }
            TextButton(onClick = onMore, enabled = enabled, contentPadding = PaddingValues(4.dp)) {
                Label("Ещё", 14, true, Berry)
            }
        }
        DiaryMoodChoices(entry?.get(DiaryCategory.Mood).orEmpty(), enabled && entry != null) {
            joyRequested = it == "Радость" && entry?.get(DiaryCategory.Mood)?.singleOrNull() != it
            diary.setMood(store, date, it)
        }
        if (read.failed) {
            TextButton(onClick = read::retry, enabled = enabled) { Label("Повторить загрузку настроения", 14, true, Berry) }
        } else if (diary.moodErrorDay == date) {
            Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Label("Не удалось сохранить настроение. Нажми на отметку ещё раз.", 14)
            }
        }
    }
}
