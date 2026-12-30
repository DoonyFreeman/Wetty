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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

private val additionalMoods = listOf(
    "Тревога", "Раздражение", "Нежность", "Злость", "Апатия", "Воодушевление"
)

private val moods = mapOf(
    "Радость" to Pair(R.drawable.wetty_mood_joy, R.drawable.wetty_mood_joy_static),
    "Спокойствие" to Pair(R.drawable.wetty_mood_calm, R.drawable.wetty_mood_calm_static),
    "Удивление" to Pair(R.drawable.wetty_mood_surprise, R.drawable.wetty_mood_surprise_static),
    "Грусть" to Pair(R.drawable.wetty_mood_sad, R.drawable.wetty_mood_sad_static)
)

@Composable
internal fun DiaryMoodChoices(
    selected: List<String>, enabled: Boolean, keepClearButton: Boolean = false, onSelect: (String?) -> Unit
) {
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
                                Modifier.size(64.dp).moodShadow().then(
                                    if (active) Modifier.background(Color.White.copy(.65f), Capsule).border(2.dp, Berry, Capsule)
                                    else Modifier
                                ), contentAlignment = Alignment.Center
                            ) {
                                WettyArtwork(artwork.first, artwork.second, displaySize = 61.dp,
                                    active = active && reaction == name, onFinished = { reaction = null })
                            }
                            Label(name, 12, active, if (active) Berry else Plum)
                        }
                    }
                }
            }
        }
    }
    DiaryChoices(additionalMoods, enabled, { it == current }, { it }) { name ->
        if (name != current) onSelect(name)
    }
    if (current != null || keepClearButton) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onSelect(null) }, enabled = enabled && current != null) {
                Label("Снять отметку", 14, true, if (current != null) Berry else Plum.copy(.6f))
            }
        }
    }
}

private fun Modifier.moodShadow() = drawWithCache {
    val foot = Offset(size.width / 2, size.height * .91f)
    val shadow = Brush.radialGradient(
        listOf(Berry.copy(.32f), Berry.copy(.14f), Color.Transparent),
        center = foot, radius = size.width * .47f
    )
    onDrawBehind {
        scale(1f, .16f, foot) { drawCircle(shadow, radius = size.width * .47f, center = foot) }
    }
}
