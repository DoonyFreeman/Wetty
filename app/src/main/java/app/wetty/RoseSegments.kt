package app.wetty

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun RoseSegments(
    options: List<String>,
    selected: Int,
    enabled: Boolean,
    weights: List<Float> = List(options.size) { 1f },
    onSelect: (Int) -> Unit
) {
    val palette = LocalWettyPalette.current
    val light = palette == WettyPalette.LightRose
    val selection = if (light) SolidColor(Color.White) else roseSelection()
    val activeInk = if (light) Berry else Color.White
    val track = if (light) Color(0xFFF1E9ED) else palette.glassTint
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
                Modifier.fillMaxWidth().background(track, shape)
                    .border(1.dp, Color.White, shape).padding(3.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.indices.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { index ->
                            val active = index == selected
                            Box(
                                Modifier.weight(1f).then(if (active) Modifier.background(
                                    selection, Capsule
                                ) else Modifier).selectable(active, enabled, role = Role.Tab) { onSelect(index) }
                                    .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) { Label(options[index], 14, active, if (active) activeInk else Plum) }
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            BoxWithConstraints(
                Modifier.fillMaxWidth().background(track, shape)
                    .border(1.dp, Color.White, shape).padding(3.dp)
            ) {
                val unit = maxWidth / weights.sum()
                val motion = tween<androidx.compose.ui.unit.Dp>(210, easing = FastOutSlowInEasing)
                val width by animateDpAsState(unit * weights[selected], motion, label = "segment width")
                val offset by animateDpAsState(unit * weights.take(selected).sum(), motion, label = "segment offset")
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Box(Modifier.matchParentSize().drawWithCache {
                    onDrawBehind {
                        val pillWidth = width.toPx()
                        val left = if (rtl) size.width - offset.toPx() - pillWidth else offset.toPx()
                        drawRoundRect(selection, Offset(left, 0f), Size(pillWidth, size.height), CornerRadius(size.height / 2))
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
                        ) { Label(text, 14, active, if (active) activeInk else Plum) }
                    }
                }
            }
        }
    }
}
