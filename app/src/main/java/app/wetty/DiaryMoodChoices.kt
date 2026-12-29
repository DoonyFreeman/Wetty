package app.wetty

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

private val moods = mapOf(
    "Радость" to Pair(R.drawable.wetty_mood_joy, R.drawable.wetty_mood_joy_static),
    "Спокойствие" to Pair(R.drawable.wetty_mood_calm, R.drawable.wetty_mood_calm_static),
    "Удивление" to Pair(R.drawable.wetty_mood_surprise, R.drawable.wetty_mood_surprise_static),
    "Грусть" to Pair(R.drawable.wetty_mood_sad, R.drawable.wetty_mood_sad_static)
)

@Composable
internal fun DiaryMoodChoices(selected: List<String>, enabled: Boolean, onSelect: (String?) -> Unit) {
    var reaction by remember { mutableStateOf<String?>(null) }
    val current = selected.singleOrNull()
    if (selected.size > 1) {
        Label("Ранее отмечено: ${selected.distinct().joinToString()}. Новый выбор заменит эти отметки.", 14)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth / LocalDensity.current.fontScale < 304.dp
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            moods.entries.chunked(if (compact) 2 else 4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (name, artwork) ->
                        val active = current == name
                        Column(
                            Modifier.weight(if (!compact && name == "Спокойствие") 1.25f else 1f)
                                .clip(RoundedCornerShape(14.dp))
                                .selectable(active, enabled, role = Role.RadioButton) {
                                    if (!active) {
                                        reaction = name
                                        onSelect(name)
                                    }
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(56.dp).then(
                                    if (active) Modifier.background(Color.White.copy(.65f), Capsule).border(2.dp, Berry, Capsule)
                                    else Modifier
                                ), contentAlignment = Alignment.Center
                            ) {
                                WettyArtwork(artwork.first, artwork.second, displaySize = 52.dp,
                                    active = active && reaction == name, onFinished = { reaction = null })
                            }
                            Label(name, 12, active, if (active) Berry else Plum)
                        }
                    }
                }
            }
        }
    }
    if (current != null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onSelect(null) }, enabled = enabled) {
                Label("Снять отметку", 14, true, Berry)
            }
        }
    }
}
