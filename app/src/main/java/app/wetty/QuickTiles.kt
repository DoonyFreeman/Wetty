package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun QuickTiles(
    items: List<QuickItem>,
    enabled: Boolean,
    onOpen: (QuickItem) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 244.dp) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight().tileGlass(item, shape).clip(shape)
                                .clickable(enabled, role = Role.Button) { onOpen(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = item.category?.icon ?: R.drawable.ic_tab_calendar
                            if (columns == 1) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(icon), null, Modifier.size(36.dp))
                                    EditorialText(item.title, 16, Modifier.weight(1f).padding(start = 10.dp), true)
                                }
                            } else {
                                Column(Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painterResource(icon), null, Modifier.size(48.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Label(item.title, 16, true)
                                }
                            }
                        }
                    }
                    if (row.size < columns && items.size > 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private val tileColors = mapOf(
    QuickItem.Symptoms to Color(0xFFA8EBDD),
    QuickItem.Mood to Color(0xFFFFDEA5),
    QuickItem.Intimacy to Color(0xFFFFB8D5),
    QuickItem.Medication to Color(0xFFC9CBF8),
    QuickItem.Metrics to Color(0xFFE0C0F5),
    QuickItem.Period to Color(0xFFFFB8CC),
    QuickItem.Discharge to Color(0xFFBDE4FC),
    QuickItem.Note to Color(0xFFFFCBBB)
)

private fun Modifier.tileGlass(item: QuickItem, shape: RoundedCornerShape): Modifier {
    val tint = tileColors.getValue(item)
    return this
        .shadow(4.dp, shape, clip = false, ambientColor = Berry, spotColor = Berry.copy(alpha = .30f))
        .background(Brush.verticalGradient(listOf(
            lerp(Color.White, tint, .18f), lerp(Color.White, tint, .78f),
            lerp(Color.White, tint, .56f)
        )), shape)
        .drawWithCache {
            val upper = Path().apply {
                moveTo(size.width * .07f, size.height * .36f)
                cubicTo(size.width * .07f, size.height * .12f, size.width * .14f, size.height * .08f,
                    size.width * .37f, size.height * .08f)
                lineTo(size.width * .70f, size.height * .08f)
            }
            val lower = Path().apply {
                moveTo(size.width * .93f, size.height * .64f)
                cubicTo(size.width * .93f, size.height * .88f, size.width * .85f, size.height * .93f,
                    size.width * .66f, size.height * .93f)
            }
            val upperLight = Brush.linearGradient(
                listOf(Color.White.copy(alpha = .95f), Color.White.copy(alpha = .08f)),
                Offset(size.width * .08f, 0f), Offset(size.width * .70f, size.height * .12f)
            )
            val lowerLight = Brush.linearGradient(
                listOf(Color.White.copy(alpha = .12f), Color.White.copy(alpha = .85f)),
                Offset(size.width * .66f, size.height), Offset(size.width, size.height * .64f)
            )
            onDrawBehind {
                drawPath(upper, upperLight, style = Stroke(2.dp.toPx()))
                drawPath(lower, lowerLight, style = Stroke(1.25.dp.toPx()))
            }
        }
        .border(
            1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = .48f), Color.White)),
            shape
        )
}
